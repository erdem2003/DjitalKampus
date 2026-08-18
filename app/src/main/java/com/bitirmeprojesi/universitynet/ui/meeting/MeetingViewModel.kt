package com.bitirmeprojesi.universitynet.ui.meeting

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.meeting.CallForegroundService
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceRowDto
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingDto
import com.bitirmeprojesi.universitynet.data.network.dto.SummaryContentDto
import com.bitirmeprojesi.universitynet.data.network.dto.SummaryDto
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.data.repository.DirectoryRepository
import com.bitirmeprojesi.universitynet.data.repository.MeetingRepository
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.livekit.android.LiveKit
import io.livekit.android.RoomOptions
import io.livekit.android.events.RoomEvent
// `collect` bir UZANTI fonksiyonu (EventListenable<T>.collect), sınıf değil →
// ayrıca import edilmesi gerekiyor; RoomEvent import'u onu getirmez.
import io.livekit.android.events.collect
import io.livekit.android.room.Room
import io.livekit.android.room.participant.Participant
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * NEDEN VAR: canlı dersin bütün durum yönetimi burada. Ekran (CallScreen) yalnız çizer;
 * odaya bağlanmak, mikrofon/kamera açmak, katılımcı listesini güncel tutmak, token'ı
 * süresi dolmadan yenilemek ve çıkarken her şeyi düzgün kapatmak bu sınıfın işi.
 *
 * NE YAPIYOR — üç ayrı yaşam döngüsü aynı anda yürüyor:
 *   1. SUNUCU  → toplantı listesi, başlat/bitir, yoklama (MeetingRepository)
 *   2. LIVEKIT → odaya bağlan, ses/görüntü yayınla, katılımcıları dinle
 *   3. SİSTEM  → ön plan servisi (arka planda çağrı ölmesin)
 *
 * ÜÇ KRİTİK KARAR:
 *
 * • `adaptiveStream` + `dynacast` AÇIK. 60 kişilik bir sınıfta tek gerçek ölçekleme
 *   kaldıracı bunlar: adaptiveStream ekranda görünmeyen katılımcının videosunu indirmez,
 *   dynacast kimsenin izlemediği çözünürlüğü sunucudan hiç istemez. Kapalı olsaydı
 *   telefon 60 video akışını birden çekmeye çalışıp ısınır ve bağlantı düşerdi.
 *
 * • TOKEN YENİLEME. Sunucu token'ı 15 dakikalık veriyor (yetki bayat projeksiyondan
 *   okunuyor, uzun token iptal edilemez olurdu). Ders 50 dakika sürdüğü için istemci
 *   süre dolmadan `/join`'e yeniden gider. Burada yenilenen şey BAĞLANTI DEĞİL yetki:
 *   çağrı kesintiye uğramaz, yalnız "hâlâ bu derse girebiliyor musun" sorusu tekrar
 *   sorulur. Dersten çıkarılmışsan bir sonraki yenilemede 403 alır ve ekran kapanır.
 *
 * • KATILIMCI LİSTESİ HER OLAYDA YENİDEN HESAPLANIR. Olay türü başına ayrı ayrı
 *   ekleme/çıkarma yapmak yerine (kaçan bir olay listeyi kalıcı olarak bozardı)
 *   `room`'un o anki hâlinden liste baştan kurulur. Aynı fikir backend'deki yoklama
 *   özetinde de var: artımlı sayaç yerine yeniden hesaplama.
 */
@HiltViewModel
class MeetingViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val repo: MeetingRepository,
    private val auth: AuthRepository,
    private val directory: DirectoryRepository,
) : ViewModel() {

    // ── Sunucu tarafı durum ──────────────────────────────────────────────────
    var meetings by mutableStateOf<List<MeetingDto>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var attendance by mutableStateOf<List<AttendanceRowDto>>(emptyList()); private set

    /** Dersin şu an açık toplantısı (varsa). Arayüz "Katıl" mı "Başlat" mı göstereceğine buna bakar. */
    val acikToplanti: MeetingDto? get() = meetings.firstOrNull { it.acikMi }

    val role: String = auth.currentRole().orEmpty()
    val canManage: Boolean = role == "teacher" || role == "admin"

    // ── Çağrı durumu ─────────────────────────────────────────────────────────
    /** null = çağrı yok. Doluysa CallScreen açılır. */
    var aktifToplanti by mutableStateOf<MeetingDto?>(null); private set
    var room by mutableStateOf<Room?>(null); private set
    var baglaniyor by mutableStateOf(false); private set
    var baglandi by mutableStateOf(false); private set
    var cagriHatasi by mutableStateOf<String?>(null); private set

    var mikrofonAcik by mutableStateOf(true); private set
    var kameraAcik by mutableStateOf(false); private set
    /** Öğrenci kamera açamaz — sunucu token'ı zaten yalnız mikrofona izinli üretiyor.
     *  Arayüz düğmeyi gizlesin diye burada tutuluyor (tek doğruluk kaynağı yine sunucu). */
    var kameraYayinlayabilir by mutableStateOf(false); private set

    /** Ekranda çizilecek katılımcılar (ben dahil). Her olayda yeniden hesaplanır. */
    var katilimcilar by mutableStateOf<List<KatilimciUi>>(emptyList()); private set

    /**
     * user_id → görünen ad. Rehberden (identity `/users/directory`) BİR KEZ çekilir.
     *
     * NEDEN İSTEMCİDE ÇÖZÜLÜYOR: LiveKit'in katılımcı `identity`'si bizim `user_id`'miz —
     * ama meeting-service kullanıcı ADLARINI TUTMAZ ve tutmamalı (o identity-service'in
     * verisi, servis sınırı). Sunucu ada erişebilmek için ya identity'ye her çağrıda
     * sorardı ya da bir projeksiyon daha beslerdi; ikisi de bu ekran için fazla.
     * Uygulama rehberi zaten başka ekranlar için çekiyor — aynı desen (DM'de peer adı
     * da böyle çözülüyor).
     */
    private var adlar by mutableStateOf<Map<String, String>>(emptyMap())

    private var olayIsi: Job? = null
    private var yenilemeIsi: Job? = null

    /** Ekranda bir katılımcı kutusu için gereken her şey. */
    data class KatilimciUi(
        val kimlik: String,          // = identity = bizim user_id'miz (sunucu böyle üretiyor)
        val ad: String,
        val benMiyim: Boolean,
        val konusuyor: Boolean,
        val video: VideoTrack?,      // null → baş harf rozeti çizilir
    )

    // ── Sunucu: liste / başlat / bitir ───────────────────────────────────────
    fun load(courseId: String) {
        viewModelScope.launch {
            // Eski listeyi HEMEN temizle. Sebep: bu ViewModel Activity kapsamlı (ekranlar
            // arasında yaşıyor) → başka bir dersin toplantısı bir an için ekranda kalır ve
            // kullanıcı yanlış derse "Katıl" diyebilirdi.
            meetings = emptyList()
            loading = true; error = null
            repo.listMeetings(courseId)
                .onSuccess { meetings = it }
                .onFailure { error = hataMetni(it) }
            loading = false
        }
    }

    /** Öğretmen dersi başlatır ve HEMEN katılır (ayrı düğmeye basmasına gerek yok). */
    fun baslatVeKatil(courseId: String, baslik: String) {
        viewModelScope.launch {
            loading = true; error = null
            repo.createMeeting(courseId, baslik.ifBlank { "Canlı ders" })
                .onSuccess { m ->
                    meetings = listOf(m) + meetings.filterNot { it.id == m.id }
                    katil(m)
                }
                .onFailure { error = hataMetni(it) }
            loading = false
        }
    }

    fun bitir(meetingId: String, courseId: String) {
        viewModelScope.launch {
            repo.endMeeting(meetingId)
                .onSuccess { load(courseId) }
                .onFailure { error = hataMetni(it) }
        }
    }

    fun yoklamaYukle(meetingId: String) {
        viewModelScope.launch {
            // Rehber BURADA da lazım: yoklama listesi çağrıya girmeden de açılabiliyor
            // (öğretmen geçmiş bir oturuma bakar). Yalnız katil() içinde çekseydik
            // liste kullanıcı adları yerine kısa kimlikler gösterirdi.
            adlariYukle()
            repo.attendance(meetingId)
                .onSuccess { attendance = it }
                .onFailure { error = hataMetni(it) }
        }
    }

    /**
     * user_id → görünen ad. Yoklama listesi ve çağrı ekranı aynı kaynağı kullanır.
     *
     * KENDİ KİMLİĞİN AYRI ELE ALINIYOR: identity'nin `/users/directory` ucu isteyeni
     * listeden ÇIKARIR (kendine DM açmanın anlamı yok). Bu yüzden öğretmen kendi yoklama
     * satırında adını göremezdi — yereldeki adla dolduruyoruz.
     */
    fun ad(userId: String): String {
        if (userId == auth.currentUserId()) {
            auth.currentName()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return adlar[userId]?.takeIf { it.isNotBlank() } ?: kisaAd(userId)
    }

    fun cikar(meetingId: String, userId: String) {
        viewModelScope.launch { repo.kick(meetingId, userId) }
    }

    fun hatayiTemizle() { error = null }

    // ── Ders özeti (Faz 10) ──────────────────────────────────────────────────
    //
    // Özet YAPAY ZEKÂ üretir ve yanılır: Faz 9'un transkripti "Whisper"ı "WeSpray"
    // diye yazdı, özet de onu sadakatle taşıdı. Bu yüzden akış "üret → göster" değil,
    // "üret → ÖĞRETMEN DÜZELTİR → onaylar → öğrenci görür". Buradaki düzenleme tamponu
    // (`taslakIcerik`) o kapının istemci tarafı.

    /** Özeti açık olan geçmiş oturum; null ise özet ekranı kapalı. */
    var ozetToplantisi by mutableStateOf<MeetingDto?>(null); private set
    var ozet by mutableStateOf<SummaryDto?>(null); private set
    var ozetYukleniyor by mutableStateOf(false); private set
    var ozetHatasi by mutableStateOf<String?>(null); private set

    /** Düzenleme kipi + tamponu. Tampon AYRI tutuluyor: öğretmen vazgeçerse
     *  sunucudan gelen asıl özet bozulmadan geri dönülebilsin. */
    var duzenliyor by mutableStateOf(false); private set
    var tampon by mutableStateOf(SummaryContentDto()); private set

    /** Kaydet/onayla sürüyor — düğmeler kilitlenir, çift gönderim olmaz. */
    var ozetIsleniyor by mutableStateOf(false); private set

    enum class Bolum { GOREVLER, SORULAR, NOKTALAR, KONULAR }

    fun ozetiAc(toplanti: MeetingDto) {
        ozetToplantisi = toplanti
        ozet = null
        duzenliyor = false
        ozetHatasi = null
        ozetiYukle(toplanti.id)
    }

    fun ozetiKapat() {
        ozetToplantisi = null
        ozet = null
        duzenliyor = false
        ozetHatasi = null
    }

    private fun ozetiYukle(meetingId: String) {
        ozetYukleniyor = true
        viewModelScope.launch {
            repo.summary(meetingId)
                // null = "henüz yok" (sunucu 404). Hata DEĞİL → kırmızı uyarı çıkmaz,
                // ekran "özet henüz hazır değil" der.
                .onSuccess { ozet = it; ozetHatasi = null }
                .onFailure { ozetHatasi = hataMetni(it) }
            ozetYukleniyor = false
        }
    }

    fun duzenlemeyeGec() {
        val mevcut = ozet ?: return
        tampon = mevcut.content
        duzenliyor = true
    }

    fun duzenlemeyiIptal() {
        duzenliyor = false
        ozetHatasi = null
    }

    fun ozetMetniDegis(yeni: String) { tampon = tampon.copy(ozet = yeni) }

    fun maddeDegis(bolum: Bolum, sira: Int, yeni: String) =
        tamponuGuncelle(bolum) { it.toMutableList().also { l -> l[sira] = yeni } }

    fun maddeEkle(bolum: Bolum) = tamponuGuncelle(bolum) { it + "" }

    fun maddeSil(bolum: Bolum, sira: Int) =
        tamponuGuncelle(bolum) { it.filterIndexed { i, _ -> i != sira } }

    private fun tamponuGuncelle(bolum: Bolum, islem: (List<String>) -> List<String>) {
        tampon = when (bolum) {
            Bolum.GOREVLER -> tampon.copy(gorevler = islem(tampon.gorevler))
            Bolum.SORULAR -> tampon.copy(sorular = islem(tampon.sorular))
            Bolum.NOKTALAR -> tampon.copy(onemliNoktalar = islem(tampon.onemliNoktalar))
            Bolum.KONULAR -> tampon.copy(konular = islem(tampon.konular))
        }
    }

    fun ozetiKaydet() {
        val id = ozetToplantisi?.id ?: return
        // Boş maddeler gönderilmez: kullanıcı "madde ekle"ye basıp doldurmadan
        // kaydedebilir, o boşluklar öğrenciye boş satır olarak görünürdü.
        val temiz = SummaryContentDto(
            ozet = tampon.ozet.trim(),
            gorevler = tampon.gorevler.map { it.trim() }.filter { it.isNotEmpty() },
            sorular = tampon.sorular.map { it.trim() }.filter { it.isNotEmpty() },
            onemliNoktalar = tampon.onemliNoktalar.map { it.trim() }.filter { it.isNotEmpty() },
            konular = tampon.konular.map { it.trim() }.filter { it.isNotEmpty() },
        )
        ozetIsleniyor = true
        viewModelScope.launch {
            repo.updateSummary(id, temiz)
                .onSuccess { ozet = it; duzenliyor = false; ozetHatasi = null }
                .onFailure { ozetHatasi = ozetHataMetni(it) }
            ozetIsleniyor = false
        }
    }

    fun ozetiOnayla() {
        val id = ozetToplantisi?.id ?: return
        ozetIsleniyor = true
        viewModelScope.launch {
            repo.approveSummary(id)
                .onSuccess { ozet = it; ozetHatasi = null }
                .onFailure { ozetHatasi = ozetHataMetni(it) }
            ozetIsleniyor = false
        }
    }

    private fun ozetHataMetni(t: Throwable): String = when ((t as? retrofit2.HttpException)?.code()) {
        400 -> "Bu özet zaten yayınlanmış; artık düzenlenemez."
        403 -> "Özeti düzenleme/onaylama yetkiniz yok."
        404 -> "Özet bulunamadı."
        else -> "Bağlantı hatası. İnternetinizi kontrol edin."
    }

    // ── LiveKit: odaya bağlan ────────────────────────────────────────────────
    fun katil(meeting: MeetingDto) {
        if (baglaniyor || baglandi) return
        aktifToplanti = meeting
        baglaniyor = true
        cagriHatasi = null

        viewModelScope.launch {
            val paket = repo.join(meeting.id).getOrElse {
                cagriHatasi = hataMetni(it); baglaniyor = false; aktifToplanti = null
                return@launch
            }
            kameraYayinlayabilir = paket.canPublishVideo
            adlariYukle()

            val r = LiveKit.create(
                appContext = appContext,
                options = RoomOptions(adaptiveStream = true, dynacast = true),
            )
            room = r
            olaylariDinle(r)

            try {
                r.connect(paket.url, paket.token)
                r.localParticipant.setMicrophoneEnabled(mikrofonAcik)
                baglandi = true
                CallForegroundService.baslat(appContext, meeting.title)
                tokenYenilemeDongusu(meeting.id, paket.expiresIn)
                katilimcilariTazele(r)
            } catch (t: Throwable) {
                cagriHatasi = "Derse bağlanılamadı: ${t.message ?: "bilinmeyen hata"}"
                temizle()
            } finally {
                baglaniyor = false
            }
        }
    }

    fun mikrofonuDegistir() {
        val r = room ?: return
        viewModelScope.launch {
            mikrofonAcik = !mikrofonAcik
            runCatching { r.localParticipant.setMicrophoneEnabled(mikrofonAcik) }
                .onFailure { mikrofonAcik = !mikrofonAcik }   // olmadıysa düğme geri dönsün
        }
    }

    fun kamerayiDegistir() {
        val r = room ?: return
        if (!kameraYayinlayabilir) return
        viewModelScope.launch {
            kameraAcik = !kameraAcik
            runCatching { r.localParticipant.setCameraEnabled(kameraAcik) }
                .onFailure { kameraAcik = !kameraAcik }
        }
    }

    /** Çağrıdan çık. Dersi BİTİRMEZ — ders öğretmen `/end` diyene kadar sürer. */
    fun ayril() {
        temizle()
    }

    private fun olaylariDinle(r: Room) {
        olayIsi?.cancel()
        olayIsi = viewModelScope.launch {
            r.events.collect { olay ->
                when (olay) {
                    is RoomEvent.Disconnected -> {
                        // Sunucu odayı kapattıysa (öğretmen dersi bitirdi) ya da bağlantı
                        // koptuysa ekran kendiliğinden kapanmalı; kullanıcı boş bir odada kalmasın.
                        baglandi = false
                        temizle()
                    }
                    else -> katilimcilariTazele(r)
                }
            }
        }
    }

    /**
     * Katılımcı listesini odanın O ANKİ hâlinden yeniden kurar.
     *
     * `videoTrackPublications` bir (yayın, iz) çifti listesi: iz henüz abone olunmadıysa
     * null olur — o durumda kutu baş harf rozetiyle çizilir, boş siyah kare görünmez.
     */
    private fun katilimcilariTazele(r: Room) {
        val yerel = r.localParticipant
        val liste = mutableListOf(
            KatilimciUi(
                kimlik = yerel.identity?.value.orEmpty(),
                ad = auth.currentName()?.takeIf { it.isNotBlank() } ?: "Sen",
                benMiyim = true,
                konusuyor = yerel.isSpeaking,
                video = acikVideo(yerel),
            ),
        )
        r.remoteParticipants.values.forEach { p ->
            liste += KatilimciUi(
                kimlik = p.identity?.value.orEmpty(),
                ad = adlandir(p.identity?.value, p.name),
                benMiyim = false,
                konusuyor = p.isSpeaking,
                video = acikVideo(p),
            )
        }
        katilimcilar = liste
    }

    /**
     * Katılımcının GERÇEKTEN yayında olan video izi; kamera kapalıysa null.
     *
     * NEDEN `muted` KONTROLÜ ŞART: LiveKit kamera kapatılınca izi yayından KALDIRMAZ,
     * yalnızca `muted = true` yapar. Yayın nesnesi durduğu için "iz var mı" diye bakmak
     * yetmez — iz hâlâ oradadır, sadece yeni kare göndermez. O durumda renderer son kareyi
     * ekranda DONDURUR ve kullanıcı kamerasını kapattığını sanırken görüntüsü ekranda kalır.
     * (Cihazda yaşandı: öğretmen kamerayı kapattı, son karesi ekranda kaldı.)
     */
    private fun acikVideo(p: Participant): VideoTrack? =
        p.videoTrackPublications
            .firstOrNull { !it.first.muted && it.second is VideoTrack }
            ?.second as? VideoTrack

    /**
     * Token süresi dolmadan yetkiyi yeniden doğrular.
     *
     * Yeni token'ı LiveKit'e VERMİYORUZ ve vermemize gerek yok: LiveKit token'ı yalnız
     * bağlanma anında doğrular, bağlantı kurulduktan sonra süresinin dolması kişiyi
     * odadan atmaz. Buradaki çağrının amacı farklı — "bu kişi HÂLÂ bu derse girebiliyor
     * mu?" sorusunu sunucuya sordurmak. 403 dönerse ekranı kapatıyoruz.
     */
    private fun tokenYenilemeDongusu(meetingId: String, ilkOmurSn: Int) {
        yenilemeIsi?.cancel()
        yenilemeIsi = viewModelScope.launch {
            var omur = ilkOmurSn
            while (true) {
                // Süre dolmadan 60 sn önce; çok kısa ömürlerde en az 30 sn bekle.
                val bekle = maxOf(omur - 60, 30)
                delay(bekle * 1000L)
                val sonuc = repo.join(meetingId)
                sonuc.onSuccess { omur = it.expiresIn }
                sonuc.onFailure {
                    cagriHatasi = "Bu derse erişiminiz sona erdi."
                    temizle()
                    return@launch
                }
            }
        }
    }

    private fun temizle() {
        yenilemeIsi?.cancel(); yenilemeIsi = null
        olayIsi?.cancel(); olayIsi = null
        runCatching { room?.disconnect() }
        room = null
        baglandi = false
        baglaniyor = false
        katilimcilar = emptyList()
        aktifToplanti = null
        kameraAcik = false
        CallForegroundService.durdur(appContext)
    }

    override fun onCleared() {
        super.onCleared()
        temizle()   // ekran ölürse mikrofon açık kalmasın
    }

    /** Rehberi bir kez çeker. Hata KRİTİK DEĞİL: ad çözülemezse çağrı yine çalışır,
     *  yalnız kutularda kısa kimlik görünür (MessagesViewModel'deki academic rehberi deseni). */
    private suspend fun adlariYukle() {
        if (adlar.isNotEmpty()) return
        directory.directory().onSuccess { liste ->
            adlar = liste.associate { it.id to it.fullName }
            // Rehber çağrısı ağ işi; bu arada katılımcı listesi çoktan hesaplanmış olabilir.
            // Yeniden hesaplamazsak adlar bir sonraki LiveKit olayına kadar kısa kimlik
            // olarak kalır — kimse girip çıkmazsa hiç düzelmez.
            room?.let { katilimcilariTazele(it) }
        }
    }

    /**
     * Görünen ad seçimi, sırayla:
     *   1. Rehberdeki gerçek ad  (istediğimiz)
     *   2. LiveKit token'ındaki `name` — şu an user_id yazıyor, UUID'yi ad diye göstermeyelim
     *   3. Kısa kimlik ("Katılımcı 8f9c")
     */
    private fun adlandir(kimlik: String?, livekitAdi: String?): String {
        kimlik?.let { k -> adlar[k]?.takeIf { it.isNotBlank() }?.let { return it } }
        // LiveKit adı kimliğin aynısıysa bilgi taşımıyor demektir → atla.
        if (!livekitAdi.isNullOrBlank() && livekitAdi != kimlik) return livekitAdi
        return kisaAd(kimlik)
    }

    private fun kisaAd(id: String?): String =
        if (id.isNullOrBlank()) "Katılımcı" else "Katılımcı " + id.take(4)

    private fun hataMetni(t: Throwable): String {
        val kod = (t as? retrofit2.HttpException)?.code()
        return when (kod) {
            403 -> "Bu dersin canlı oturumu için yetkiniz yok."
            404 -> "Ders bulunamadı."
            400 -> "Bu ders sonlanmış."
            else -> "Bağlantı hatası. İnternetinizi kontrol edin."
        }
    }
}
