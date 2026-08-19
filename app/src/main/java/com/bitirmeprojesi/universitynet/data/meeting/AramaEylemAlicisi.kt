package com.bitirmeprojesi.universitynet.data.meeting

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bitirmeprojesi.universitynet.data.repository.MeetingRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Arama bildirimiyle ilgili intent adları ve ekstraları — TEK yerde. */
object AramaIntent {
    const val EYLEM_REDDET = "com.bitirmeprojesi.universitynet.ARAMAYI_REDDET"
    const val EYLEM_KABUL = "com.bitirmeprojesi.universitynet.ARAMAYI_KABUL"
    const val EK_MEETING_ID = "arama_meeting_id"
    const val EK_ROOM_ID = "arama_room_id"
}

/**
 * NEDEN `@AndroidEntryPoint` + alan enjeksiyonu DEĞİL (derleme hatası yaşandı):
 *
 * Hilt, receiver'a alan enjeksiyonunu ürettiği `super.onReceive()` içinde yapıyor; yani
 * o yolu seçersen `super.onReceive(context, intent)` çağırmak ZORUNDASIN. Ama Kotlin'de
 * bu derlenmiyor: kaynak kodda üst sınıf hâlâ `BroadcastReceiver` ve oradaki `onReceive`
 * **soyut** → "Abstract member cannot be accessed directly". (Hilt'in üst sınıfı
 * değiştiren dönüşümü Kotlin derlemesinden SONRA çalışıyor, derleyici onu görmüyor.)
 *
 * Çözüm, Hilt'in bu tam durum için önerdiği yol: **`EntryPointAccessors`** ile bağımlılığı
 * kendimiz istiyoruz. Enjeksiyon bir üst sınıf çağrısına bağlı kalmıyor, sınıf sade bir
 * `BroadcastReceiver` olarak kalıyor. Her ikisi de `@Singleton` olduğu için uygulama
 * bileşeninden (SingletonComponent) alınıyorlar — yani buradan alınan `GelenAramaMerkezi`,
 * uygulamanın geri kalanının kullandığı AYNI örnek. (Farklı bir örnek olsaydı zil susmazdı.)
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AramaEylemGirisi {
    fun meetingRepository(): MeetingRepository
    fun gelenAramaMerkezi(): GelenAramaMerkezi
}

/**
 * NEDEN VAR: bildirimdeki "Reddet" düğmesi.
 *
 * Projedeki İLK BroadcastReceiver — gerekçesi somut: reddetmek ARAYÜZ AÇMAMALI.
 * Kullanıcı kilitli telefonda "Reddet"e bastığında uygulamanın açılması saçma olurdu
 * (üstelik kilit ekranını da geçmesi gerekirdi). Receiver görünmez çalışır.
 *
 * "KABUL ET" NEDEN BURADA DEĞİL: Android 12'den (API 31) beri **bildirim trambolini
 * yasak** — bir receiver ya da servis, bildirim eyleminden uyanıp `startActivity`
 * çağıramaz; sistem bunu sessizce engeller. Kabul etmek ekran açmak demek olduğu için
 * o PendingIntent doğrudan `MainActivity`'ye gider (bkz. `PushNotifications`).
 *
 * `goAsync()` KULLANIYORUZ ÇÜNKÜ: reddetmek bir ağ çağrısı yapıyor (`/calls/{id}/reject`)
 * ve `onReceive` normalde dönünce süreç öldürülebilir. Bütçe pratikte ~10 saniye; kötü
 * ağda istek kaçarsa dünya durmaz — üç emniyet kemeri var: arayanın kendi "kapat"
 * mantığı ikili aramayı zaten kapatıyor, boş LiveKit odası zaman aşımıyla düşüyor ve
 * bildirimin kendi `setTimeoutAfter`'ı onu kaldırıyor. Yani en kötü sonuç "zil biraz
 * daha çalar", "arama asılı kalır" değil.
 *
 * REDDEDİLEN ALTERNATİF: kısa ömürlü bir ön plan servisi (Android 14'te
 * `FOREGROUND_SERVICE_TYPE_SHORT_SERVICE` ek izin istemiyor). Yukarıdaki emniyet
 * kemerleri varken bir servisin karmaşıklığını taşımaya değmez; gerekirse yol açık.
 */
class AramaEylemAlicisi : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AramaIntent.EYLEM_REDDET) return
        val meetingId = intent.getStringExtra(AramaIntent.EK_MEETING_ID)
        val roomId = intent.getStringExtra(AramaIntent.EK_ROOM_ID)

        val giris = EntryPointAccessors.fromApplication(
            context.applicationContext, AramaEylemGirisi::class.java,
        )

        // ÖNCE YEREL, SONRA AĞ: zil ve bildirim anında sussun. Ağ cevabını beklemek
        // kullanıcıya "düğme çalışmadı" hissi verirdi.
        giris.gelenAramaMerkezi().bildirimdenReddedildi(meetingId, roomId)

        if (meetingId.isNullOrBlank()) return
        val sonuc = goAsync()
        scope.launch {
            try {
                giris.meetingRepository().rejectCall(meetingId)
            } finally {
                // HER YOLDA çağrılmalı; unutulursa süreç askıda kalır.
                sonuc.finish()
            }
        }
    }
}
