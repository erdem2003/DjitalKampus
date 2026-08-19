package com.bitirmeprojesi.universitynet.data.meeting

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bitirmeprojesi.universitynet.data.push.PushNotifications
import com.bitirmeprojesi.universitynet.data.repository.MeetingRepository
import com.bitirmeprojesi.universitynet.data.socket.AppSocketManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Çalan arama — ekranın çizmesi için gereken her şey. */
data class GelenArama(
    val meetingId: String,
    val roomId: String,
    val odaTipi: String?,           // 'dm' | 'group'
    val video: Boolean,
    val kimlik: AramaKimligi,
)

/** Bildirimdeki "Kabul et"ten gelen istek. Uygulama daha yeni doğuyor olabilir. */
data class KabulIstegi(val meetingId: String?, val roomId: String?)

/**
 * NEDEN VAR: "telefon çalıyor" durumunun sahibi.
 *
 * Bu iş bir ekranın içinde YAŞAYAMAZ — daha önce tam olarak öyleydi ve sonucu şuydu:
 * `call.started` olayını dinleyen tek yer `MeetingViewModel.odayiIzle` idi ve o, AÇIK
 * SOHBETİN oda id'sine göre süzüyordu. Yani kullanıcı Ana Sayfa'daysa, Derslerim'deyse
 * ya da başka bir sohbetteyse gelen arama uygulamada HİÇ görünmüyordu. Aynı gerekçe
 * `AppSocketManager`'da zaten yazılıydı ("bu iş ekranın bileşimde olmasına bağlı olamaz").
 *
 * SINIR — bu sınıf ile `MeetingViewModel` arasındaki ayrım net tutulmalı:
 *      merkez  → "telefon ÇALIYOR" (zil, çalan ekranın verisi, kabul/reddet kararı)
 *      VM      → "KONUŞUYORUZ"     (LiveKit odası, katılımcılar, mikrofon/kamera)
 * LiveKit `Room` bilerek burada DEĞİL: singleton'da yaşasaydı sızıntısı uygulama ömrü
 * boyunca sürerdi ve `onCleared` emniyet kemeri tamamen kaybolurdu.
 *
 * İKİ YOL BİRBİRİNİ DIŞLIYOR (mimarinin güzel yanı):
 *   uygulama ÖN PLANDA  → soket açık → sunucu presence görüp push'u BASTIRIR →
 *                         yalnız bu sınıf çalar (kendi döngüsel zilimizle).
 *   uygulama ARKADA/ÖLÜ → soket kapalı → yalnız FCM → CallStyle bildirimi çalar.
 * Presence TTL 60 sn olduğu için dar bir pencerede İKİSİ birden olabilir; o yüzden
 * ekran açılırken bildirimi de iptal ediyoruz (`aramaBildirimId` ortak).
 */
@Singleton
class GelenAramaMerkezi @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val socket: AppSocketManager,
    private val cozucu: AramaKimlikCozucu,
    private val zil: AramaZili,
    private val repo: MeetingRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Doluysa çalan ekran çizilir. */
    var gelenArama by mutableStateOf<GelenArama?>(null)
        private set

    /**
     * Bildirimden "Kabul et"e basıldı — çağrı katmanı bunu görünce aramaya bağlanır.
     * Uygulama o an TAMAMEN KAPALI olabilir (süreç yeni doğuyor, ViewModel yok), o yüzden
     * istek burada bekliyor: `MainActivity` yalnız buraya yazıyor, bileşim hazır olunca
     * katman okuyup tüketiyor. Soğuk ve sıcak başlangıç böylece TEK yoldan akıyor.
     */
    var bekleyenKabul by mutableStateOf<KabulIstegi?>(null)
        private set

    /**
     * Zaten bir aramanın içinde miyiz? `MeetingViewModel` günceller.
     *
     * NEDEN GEREKLİ: `katil()` başındaki `if (baglaniyor || baglandi) return` ikinci
     * aramayı SESSİZCE yutuyor. Katman global olunca bu görünür bir hataya dönüşürdü:
     * telefon çalar, kullanıcı kabul eder, hiçbir şey olmaz. Bunun yerine hiç çalmadan
     * otomatik reddediyoruz → arayan "meşgul" görüp düşüyor. ("Bitir ve cevapla" sonraki tur.)
     */
    // @Volatile: ana iş parçacığındaki ViewModel yazıyor, IO'daki toplayıcı okuyor.
    @Volatile
    var mesgul: Boolean = false

    /**
     * Cevaplanmış / reddedilmiş / bitmiş aramaların kimlikleri.
     *
     * NEDEN VAR — CİHAZDA GÖRÜLEN HATA: "kabul/reddet'e basıyorum, bildirim yukarıda
     * kalıyor". Sebep bir YARIŞ: soket olayı ANINDA geliyor (uygulama açıkken çalan
     * ekran hemen çiziliyor), FCM push ise bir iki saniye sonra düşüyor. Kullanıcı
     * düğmeye bastıktan SONRA gelen push, cevaplanmış bir aramanın bildirimini çiziyor
     * ve `setOngoing(true)` olduğu için 60 saniyelik zaman aşımına kadar orada duruyordu.
     * Sunucu aramaları presence bastırmasından MUAF tuttuğu için (kaçırılmış arama
     * yanlış negatifi kabul edilemez) bu push çevrimiçiyken de geliyor — yani yarış
     * istisna değil, NORMAL durum.
     *
     * Defter küçük tutuluyor: yalnız son birkaç arama önemli, sonsuza kadar büyümemeli.
     */
    private val islenmisAramalar = LinkedHashSet<String>()

    /** Bu arama için bildirim çizilmeli mi? `UniNetMessagingService` push'tan önce sorar. */
    fun pushGosterilsinMi(meetingId: String?, roomId: String?): Boolean {
        // YALNIZ meetingId'ye bakılıyor, roomId'ye DEĞİL — ve bu fark önemli: aynı kişi
        // reddedildikten 10 saniye sonra tekrar arayabilir. Oda id'si aynı, arama id'si
        // yeni. Defterde odayı tutsaydık ikinci aramanın bildirimi de susturulurdu.
        val islenmis = meetingId != null &&
            synchronized(islenmisAramalar) { meetingId in islenmisAramalar }
        if (islenmis) return false
        // Uygulama açık ve çalan ekran ZATEN bu aramayı gösteriyor → bildirim gereksiz
        // (üstelik ikinci bir zil kaynağı olurdu: hem kanal sesi hem bizim zilimiz).
        val suanki = gelenArama ?: return true
        return suanki.meetingId != meetingId && suanki.roomId != roomId
    }

    private fun islendiIsaretle(meetingId: String?) = synchronized(islenmisAramalar) {
        meetingId?.let { islenmisAramalar.add(it) }
        // Yalnız son birkaç arama önemli; defter sonsuza kadar büyümesin.
        while (islenmisAramalar.size > 20) {
            islenmisAramalar.iterator().let { it.next(); it.remove() }
        }
    }

    /** Her "bu arama bizim için bitti" yolunun ortak sonu: defteri işaretle + zil/bildirim sustur. */
    private fun aramayiKapat(meetingId: String?, roomId: String?) {
        islendiIsaretle(meetingId)
        gelenArama = null
        zil.dur()
        PushNotifications.cancelIncomingCall(appContext, roomId)
    }

    private var baslatildi = false

    /** `UniversityNetApp.onCreate`'ten. Soket bağlanmadan ÖNCE kurulmalı: `callStarted`
     *  bir SharedFlow ve replay'i YOK — geç kurulan toplayıcı olayı kaçırır. */
    fun baslat() {
        if (baslatildi) return
        baslatildi = true

        scope.launch {
            socket.callStarted.collect { olay ->
                if (mesgul) {
                    // Hiç çalma, arayan "meşgul" görsün. Defteri işaretlemek ŞART:
                    // yoksa arkadan gelen push bildirimi yine de çizerdi.
                    aramayiKapat(olay.meetingId, olay.roomId)
                    repo.rejectCall(olay.meetingId)
                    return@collect
                }
                calmayaBasla(
                    GelenArama(
                        meetingId = olay.meetingId,
                        roomId = olay.roomId,
                        odaTipi = olay.roomType,
                        video = olay.video,
                        // İlk çizim BEKLEMEDEN: olayın taşıdığı başlıkla göster, zili çal.
                        // Ad/avatar ağdan gelince aşağıda güncellenir. Zil ASLA ağ
                        // çağrısına bağlanmamalı — kötü ağda telefon hiç çalmazdı.
                        kimlik = AramaKimligi(
                            baslik = olay.title?.takeIf { it.isNotBlank() } ?: "Gelen arama",
                            altMetin = if (olay.video) "Görüntülü arama" else "Sesli arama",
                        ),
                    ),
                )
                val kimlik = cozucu.coz(olay.roomId, olay.callerId, olay.roomType, olay.video)
                // Bu arada reddedilmiş/bitmiş olabilir → hâlâ aynı arama mı diye bak.
                gelenArama?.takeIf { it.meetingId == olay.meetingId }
                    ?.let { gelenArama = it.copy(kimlik = kimlik) }
            }
        }

        // Arayan vazgeçti / arama düştü → zil sussun. Bildirimi de BURADA iptal ediyoruz
        // (eskiden AppSocketManager yapıyordu): zilin açılması, susması ve iptali tek
        // sınıfta olmalı, yoksa biri değişince diğeri unutulur.
        scope.launch {
            socket.callEnded.collect { olay -> kapat(olay.meetingId, olay.roomId) }
        }
        // Kendi BAŞKA cihazımdan reddettim → bu cihazdaki zil de sussun.
        scope.launch {
            socket.callRejected.collect { olay -> kapat(olay.meetingId, olay.roomId) }
        }
    }

    private fun calmayaBasla(arama: GelenArama) {
        gelenArama = arama
        // Presence yarışı: uygulama yeni ön plana geldiyse sunucu hâlâ "çevrimdışı"
        // sanıp push atmış olabilir → hem bildirim hem bu ekran. Kimlik türetimi ortak
        // olduğu için iptal bedava.
        PushNotifications.cancelIncomingCall(appContext, arama.roomId)
        zil.basla()
    }

    /** Kullanıcı kabul etti → zil sussun, ekran ve BİLDİRİM kapansın; bağlanmayı katman yapar. */
    fun kabulEdildi() {
        val arama = gelenArama
        aramayiKapat(arama?.meetingId, arama?.roomId)
    }

    /** Kırmızı düğme. Sunucu ikili aramada aramayı bitirir, grupta yalnız bizi eler. */
    fun reddet() {
        val arama = gelenArama ?: return
        aramayiKapat(arama.meetingId, arama.roomId)
        scope.launch { repo.rejectCall(arama.meetingId) }
    }

    /**
     * Bildirimin "Reddet" düğmesinden geldi — YALNIZ zili ve çalan ekranı kapat.
     * Ağ isteğini alıcı kendisi atıyor (`goAsync` ile), burada tekrarlamıyoruz.
     * `cikistaTemizle` kullanmıyoruz: o `mesgul`u da sıfırlar ve sürmekte olan
     * BAŞKA bir çağrı varken yanlış olurdu.
     */
    fun bildirimdenReddedildi(meetingId: String?, roomId: String?) {
        aramayiKapat(meetingId, roomId)
    }

    /** Bildirimden gelen kabul isteğini kaydet (uygulama yeni doğmuş olabilir). */
    fun bildirimdenKabul(meetingId: String?, roomId: String?) {
        aramayiKapat(meetingId, roomId)
        bekleyenKabul = KabulIstegi(meetingId, roomId)
    }

    /** Katman isteği işledi — tek seferlik tüket, yoksa her recomposition'da yeniden katılır. */
    fun kabulIstegiTuketildi() { bekleyenKabul = null }

    /** Çıkışta: çalan bir şey kalmasın (Activity kapsamlı VM gibi bu da uzun yaşıyor). */
    fun cikistaTemizle() {
        gelenArama?.let { islendiIsaretle(it.meetingId) }
        gelenArama = null
        bekleyenKabul = null
        mesgul = false
        zil.dur()
        PushNotifications.cancelAllIncomingCalls(appContext)
    }

    private fun kapat(meetingId: String, roomId: String) {
        // Çalan ekran BAŞKA bir aramayı gösteriyor olsa bile bu aramanın bildirimi
        // kaldırılmalı — defter de işaretlensin ki geciken push onu geri çizmesin.
        islendiIsaretle(meetingId)
        PushNotifications.cancelIncomingCall(appContext, roomId)
        if (gelenArama?.meetingId != meetingId) return
        gelenArama = null
        zil.dur()
    }
}
