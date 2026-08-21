package com.bitirmeprojesi.universitynet.ui.meeting

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.meeting.CallForegroundService
import com.bitirmeprojesi.universitynet.data.meeting.GelenArama
import com.bitirmeprojesi.universitynet.data.meeting.GelenAramaMerkezi
import com.bitirmeprojesi.universitynet.data.meeting.KabulIstegi
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceRowDto
import com.bitirmeprojesi.universitynet.data.network.dto.ElDto
import com.bitirmeprojesi.universitynet.data.network.dto.PulseDto
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingDto
import com.bitirmeprojesi.universitynet.data.network.dto.SummaryContentDto
import com.bitirmeprojesi.universitynet.data.network.dto.SummaryDto
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.data.repository.DirectoryRepository
import com.bitirmeprojesi.universitynet.data.repository.MeetingRepository
import com.bitirmeprojesi.universitynet.data.socket.AppSocketManager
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
import io.livekit.android.room.track.CameraPosition
import io.livekit.android.room.track.LocalVideoTrack
import io.livekit.android.room.track.Track
import io.livekit.android.room.track.VideoTrack
import com.twilio.audioswitch.AudioDevice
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
    private val socket: AppSocketManager,
    private val gelenAramaMerkezi: GelenAramaMerkezi,
) : ViewModel() {

    // ── Sunucu tarafı durum ──────────────────────────────────────────────────
    var meetings by mutableStateOf<List<MeetingDto>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var attendance by mutableStateOf<List<AttendanceRowDto>>(emptyList()); private set

    /** Dersin şu an açık toplantısı (varsa). Arayüz "Katıl" mı "Başlat" mı göstereceğine buna bakar. */
    val acikToplanti: MeetingDto? get() = meetings.firstOrNull { it.acikMi }

    /**
     * TUZAK — BUNLAR `val` OLAMAZ, `get()` OLMAK ZORUNDA.
     *
     * Bu ViewModel **Activity kapsamlı** (`aramaViewModel()`) ve `AppNavHost` onu
     * daha LOGIN EKRANINDAYKEN kuruyor (`AppNavHost.kt:50`). Constructor'da
     * dondurulursa `currentRole()` o anda henüz `null` olduğu için `role=""` ve
     * `canManage=false` olur; Activity kapsamlı olduğu için bu değer giriş yapıldıktan
     * SONRA da düzelmez ve öğretmen tüm oturum boyunca:
     *   • "Canlı dersi başlat" kartını hiç göremez (`BosDurum()` çizilir)
     *   • özet ekranını öğrenci kipinde açar → taslak 404 → özeti yayınlayamaz
     * 2026-08-19'da tam olarak bu yaşandı; sebebi çağrı katmanının uygulama köküne
     * taşınmasıydı (o güne kadar VM ekran açılınca, yani login'den SONRA kuruluyordu).
     *
     * Projedeki diğer `canManage` alanları (`AttendanceViewModel`, `CoursewareViewModel`,
     * `CourseScheduleViewModel`) `val` kalabilir: onlar ekran açılınca kuruluyor.
     */
    val role: String get() = auth.currentRole().orEmpty()

    /** Kendi kullanıcı id'm — "benim elim kalkık mı" ve kendi oyumu ayırt etmek için.
     *  `role` ile aynı gerekçe: Activity kapsamlı VM'de `get()` olmak zorunda (giriş
     *  öncesi dondurulursa boş kalırdı). */
    private val myUserId: String get() = auth.currentUserId().orEmpty()
    val canManage: Boolean get() = role == "teacher" || role == "admin"

    init {
        // DERS BİTTİ → açık ders kartı ANINDA kalksın.
        // Liste yalnız ekrana girerken yükleniyor; bu olay olmadan öğretmen dersi
        // kapattıktan sonra "Katıl" kartı kapanmış dersi göstermeye devam ediyordu
        // (katılma denemesi doğru şekilde başarısız oluyordu ama kart duruyordu).
        // Bu VM Activity kapsamlı, yani toplayıcı uygulama ömrü boyunca açık kalır.
        viewModelScope.launch {
            socket.meetingEnded.collect { bitti ->
                meetings = meetings.map {
                    if (it.id == bitti.meetingId) it.copy(status = "ended") else it
                }
            }
        }
    }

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

    /** Hoparlör mü ahize mi. Varsayılan görüntülüde hoparlör, seslide ahize (WhatsApp). */
    var hoparlorAcik by mutableStateOf(false); private set

    /** Ön kamera mı arka kamera mı. Yalnız gösterge — asıl durum LiveKit izinde. */
    var onKamera by mutableStateOf(true); private set

    /**
     * Çağrı KÜÇÜLTÜLDÜ: ekran gizli, çağrı sürüyor, altta uygulama kullanılabilir.
     *
     * NEDEN ViewModel'DE: ekran bileşimden çıkıyor, `remember` ile tutulsaydı küçültür
     * küçültmez unutulurdu. `temizle()` bunu SIFIRLAMAK zorunda — yoksa bir sonraki
     * arama küçültülmüş başlar ve kullanıcı çağrı ekranını hiç göremez.
     */
    var kucultuldu by mutableStateOf(false); private set

    /**
     * Süre sayacının ÇIPASI (`elapsedRealtime`, duvar saati DEĞİL).
     *
     * `currentTimeMillis` kullanılsaydı NTP düzeltmesi ya da saat dilimi değişimi sayacı
     * zıplatır, hatta GERİ saydırırdı. Yalnız çıpa burada; saniyeleri sayan döngü ekranda
     * ve AYRI bir composable'da — VM'de tutulsaydı saniyede bir TÜM çağrı ekranı
     * (video kutuları dâhil) yeniden çizilirdi.
     */
    var baglanmaAni by mutableStateOf<Long?>(null); private set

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

    // ── ARAMA (DM / grup) ────────────────────────────────────────────────────
    //
    // NEDEN AYRI BİR ViewModel YOK: `katil()` zaten `MeetingDto` alıyor ve derse HİÇ
    // bakmıyor — LiveKit bağlantısı, katılımcı ızgarası, mikrofon/kamera, token
    // yenileme ve ön plan servisi kapsamdan bağımsız. İkinci bir ViewModel açmak aynı
    // 190 satırı kopyalamak olurdu ve ikisi zamanla birbirinden kayardı. Kapsam farkı
    // yalnız BAŞLATMA yolunda: ders `course_id` ile, arama `room_id` ile açılıyor.

    /** Odada süren arama (varsa) — sohbet başlığındaki "Aramaya katıl" şeridi. */
    var surenArama by mutableStateOf<MeetingDto?>(null); private set

    /**
     * DM/grup aramasını başlatır ve HEMEN katılır.
     *
     * Sunucu idempotent: odada arama sürüyorsa yeni oda açmaz, mevcut olanı döndürür →
     * bu fonksiyon aynı zamanda "süren grup aramasına katıl"ın da yolu. Arayüzde iki
     * ayrı düğme yapmaya gerek yok.
     *
     * `video=true` ise kamera AÇIK başlar; token her iki durumda da kameraya izinli
     * olduğu için kullanıcı arama sırasında açıp kapatabilir.
     */
    fun aramaBaslat(roomId: String, video: Boolean) {
        if (baglaniyor || baglandi) return          // zaten bir çağrıdayız
        baglaniyor = true
        cagriHatasi = null
        viewModelScope.launch {
            repo.createCall(roomId, video)
                .onSuccess { arama ->
                    baglaniyor = false               // katil() kendi bayrağını kuracak
                    kameraAcik = video
                    katil(arama)
                }
                .onFailure {
                    cagriHatasi = hataMetni(it, arama = true)
                    baglaniyor = false
                }
        }
    }

    /**
     * Az önce KENDİM kapattığım aramanın id'si.
     *
     * NEDEN GEREKLİ: kapatınca iki istek YARIŞIYOR — biz `/end` atarken sohbet ekranı
     * yeniden kurulup `GET /calls/active` soruyor. Sunucu `/end`'i henüz işlemediyse
     * o cevap "arama sürüyor" der ve ekranda ÖLÜ bir aramaya katılma şeridi kalır
     * (kullanıcı basar, 400 "bu arama sonlanmış" alır). Kimliği hatırlayıp bayat cevabı
     * eliyoruz; id'ler benzersiz olduğu için bayrak sonsuza kadar durabilir.
     */
    private var kapattigimAramaId: String? = null

    // ── GELEN ARAMA (çalan telefon) ──────────────────────────────────────────
    //
    // Durumun SAHİBİ `GelenAramaMerkezi` (bkz. oradaki KDoc: zil ekranın bileşimde
    // olmasına bağlanamaz). Burada yalnız AYNALANIYOR — ekran tek bir muhatapla
    // (ViewModel) konuşsun, data katmanındaki singleton'a doğrudan uzanmasın.
    // Alttaki alanlar `mutableStateOf` olduğu için buradan okumak da recomposition
    // tetikler; getter araya girse de Compose asıl state okumasını görür.

    val gelenArama: GelenArama? get() = gelenAramaMerkezi.gelenArama
    val bekleyenKabul: KabulIstegi? get() = gelenAramaMerkezi.bekleyenKabul

    /** Kabul → bağlanana kadar geçen kısa an. Ekran bu sırada boş kalmasın. */
    var kabulEdiliyor by mutableStateOf(false); private set

    fun gelenAramayiReddet() = gelenAramaMerkezi.reddet()

    fun gelenAramayiKabulEt() {
        val arama = gelenAramaMerkezi.gelenArama ?: return
        gelenAramaMerkezi.kabulEdildi()
        aramayaKatil(arama.meetingId, arama.roomId)
    }

    /**
     * Kabul edilen aramaya bağlan — çalan ekrandan ya da BİLDİRİMDEN.
     *
     * NEDEN ÖNCE SUNUCUYA SORUYORUZ: elimizde yalnız id'ler var. `MeetingDto`'yu elde
     * uydurmak (`odayiIzle` KDoc'undaki aynı gerekçe) eksik alanlarla ilerlemek olurdu;
     * ayrıca arama bu arada bitmiş olabilir — bildirim ekranda dururken arayan kapatmış
     * olabilir. Sunucu "yok" derse kullanıcıya sessizlik değil net bir metin gösteriyoruz.
     */
    fun aramayaKatil(meetingId: String?, roomId: String?) {
        if (baglaniyor || baglandi || kabulEdiliyor) return
        kabulEdiliyor = true
        viewModelScope.launch {
            val dto = when {
                !meetingId.isNullOrBlank() -> repo.getMeeting(meetingId).getOrNull()
                !roomId.isNullOrBlank() -> repo.activeCall(roomId).getOrNull()
                else -> null
            }
            kabulEdiliyor = false
            if (dto == null || !dto.acikMi) {
                cagriHatasi = "Bu arama sonlandı."
                return@launch
            }
            kameraAcik = dto.video && dto.aramaMi
            katil(dto)
        }
    }

    fun kabulIstegiTuketildi() = gelenAramaMerkezi.kabulIstegiTuketildi()

    /** Sohbet açılırken "bu odada arama var mı" diye sorar. Hata KRİTİK DEĞİL:
     *  şerit görünmez, kullanıcı yine "ara"ya basabilir. */
    fun surenAramayiSor(roomId: String) {
        viewModelScope.launch {
            surenArama = repo.activeCall(roomId).getOrNull()
                ?.takeIf { it.id != kapattigimAramaId }
        }
    }

    fun surenAramayiUnut() {
        aramaIzi?.cancel(); aramaIzi = null
        surenArama = null
    }

    private var aramaIzi: Job? = null

    /**
     * Açık sohbet odasını izler: bir kez "arama var mı" diye sorar, sonra o odada arama
     * BAŞLARSA şeridi anında gösterir.
     *
     * Olayın taşıdığı `meeting_id` ile yetinip DTO'yu elde uydurmuyoruz — şeride basılan
     * `MeetingDto` aynı zamanda `katil()`'e giden nesne; eksik alanlarla kurulmuş bir kopya
     * ileride sessizce yanlış davranırdı. Tek ek HTTP çağrısı bu güvenceye değer.
     */
    fun odayiIzle(roomId: String) {
        surenAramayiSor(roomId)
        aramaIzi?.cancel()
        aramaIzi = viewModelScope.launch {
            // İki akış da AYNI işte: şeridi gerçeğe yaklaştırmak. Tek `launch` içinde art
            // arda toplasaydık ilki sonsuz olduğu için ikincisi hiç başlamazdı.
            launch {
                socket.callStarted.collect { olay ->
                    if (olay.roomId == roomId) surenAramayiSor(roomId)
                }
            }
            launch {
                // Arama bitti: şerit ANINDA kalksın. Sunucuya tekrar sormuyoruz — cevap
                // zaten "yok" olacak, bir tur beklemenin tek etkisi şeridin bir an daha
                // ekranda kalması olurdu. (Çalan bildirimi AppSocketManager susturuyor;
                // o iş ekranın bileşimde olmasına bağlı olamaz.)
                socket.callEnded.collect { olay ->
                    if (olay.roomId == roomId) surenArama = null
                }
            }
        }
    }

    // ── LiveKit: odaya bağlan ────────────────────────────────────────────────

    /**
     * Bağlanma NESLİ — "kapat"a bağlanırken basıldığında yolda olan `katil()`'i iptal eder.
     *
     * NEDEN VAR (cihazda yaşandı: "kapata basıyorum arama kapanmıyor"): `katil()` uzun bir
     * askıya alınan zincir (join → LiveKit.create → connect). Kullanıcı bu sırada kapatınca
     * `temizle()` her şeyi kapatıyor, AMA zincir kaldığı yerden devam edip `baglandi = true`
     * yazıyor, ön plan bildirimini açıyor ve token yenileme döngüsünü başlatıyordu. Sonuç:
     * ekran kapalı ama mikrofon açık, bildirim ekranda ve `baglandi` sonsuza dek true
     * kaldığı için `if (baglaniyor || baglandi) return` yüzünden bir daha HİÇ arama
     * başlatılamıyordu. `temizle()` nesli ilerletiyor; zincir her askı noktasından sonra
     * "hâlâ ben miyim" diye bakıyor.
     */
    private var nesil = 0

    // ══ Blok 6: ders içi etkileşim (el kaldırma + nabız anketi) ══════════════
    //
    // Durum SUNUCUDA (meeting_hands / meeting_pulses); burası yalnız aynası. Canlı
    // güncelleme `rt:user:<id>` zarfından geliyor — realtime-gateway'e dokunulmadı.
    var elimKalkik by mutableStateOf(false); private set
    var kalkikEller by mutableStateOf<List<ElDto>>(emptyList()); private set
    var aktifNabiz by mutableStateOf<PulseDto?>(null); private set
    var nabizAcikPanel by mutableStateOf(false); private set
    private var dersIciIzleme: Job? = null

    /** Canlı ders ekranı açılınca: mevcut durumu çek + canlı olayları dinlemeye başla. */
    fun dersIciBasla(meetingId: String) {
        dersIciTazele(meetingId)
        dersIciIzleme?.cancel()
        dersIciIzleme = viewModelScope.launch {
            launch {
                socket.handRaised.collect { olay ->
                    if (olay.meetingId != meetingId) return@collect
                    if (olay.userId == myUserId) elimKalkik = true
                    // Listeyi sunucudan tazelemek yerine yerel eklemek sırayı bozardı
                    // (raised_at sunucuda üretiliyor) → tek çağrıyla taze liste al.
                    dersIciTazele(meetingId, yalnizEller = true)
                }
            }
            launch {
                socket.handLowered.collect { olay ->
                    if (olay.meetingId != meetingId) return@collect
                    if (olay.userId == myUserId) elimKalkik = false
                    kalkikEller = kalkikEller.filterNot { it.userId == olay.userId }
                }
            }
            launch {
                socket.pulse.collect { p ->
                    if (p.meetingId != meetingId) return@collect
                    // Kapanan anket ekrandan kalkar; açık/güncel olan yerine geçer.
                    aktifNabiz = if (p.status == "open") p else null
                }
            }
        }
    }

    fun dersIciBitir() {
        dersIciIzleme?.cancel(); dersIciIzleme = null
        elimKalkik = false; kalkikEller = emptyList(); aktifNabiz = null
    }

    private fun dersIciTazele(meetingId: String, yalnizEller: Boolean = false) {
        viewModelScope.launch {
            repo.kalkikEller(meetingId).onSuccess { liste ->
                kalkikEller = liste
                elimKalkik = liste.any { it.userId == myUserId }
            }
            if (yalnizEller) return@launch
            repo.nabizlar(meetingId).onSuccess { liste ->
                aktifNabiz = liste.firstOrNull { it.status == "open" }
            }
        }
    }

    /** El kaldır/indir — aynı düğme (WhatsApp'ta olduğu gibi durum değiştiren tek buton). */
    fun eliDegistir(meetingId: String) {
        viewModelScope.launch {
            val sonuc = if (elimKalkik) repo.elIndir(meetingId) else repo.elKaldir(meetingId)
            sonuc.onSuccess { elimKalkik = !elimKalkik }
                 .onFailure { error = hataMetni(it) }
        }
    }

    /** Öğretmen söz verdi → o kişinin elini indir. */
    fun eliIndir(meetingId: String, userId: String) {
        viewModelScope.launch {
            repo.elIndir(meetingId, userId)
                .onSuccess { kalkikEller = kalkikEller.filterNot { it.userId == userId } }
                .onFailure { error = hataMetni(it) }
        }
    }

    fun nabizPaneliniAc() { nabizAcikPanel = true }
    fun nabizPaneliniKapat() { nabizAcikPanel = false }

    fun nabizAc(meetingId: String, soru: String, secenekler: List<String>) {
        viewModelScope.launch {
            repo.nabizAc(meetingId, soru.trim(), secenekler.map { it.trim() }.filter { it.isNotEmpty() })
                .onSuccess { aktifNabiz = it; nabizAcikPanel = false }
                .onFailure { error = hataMetni(it) }
        }
    }

    fun nabizOyVer(secenek: Int) {
        val p = aktifNabiz ?: return
        viewModelScope.launch {
            repo.nabizOy(p.id, secenek)
                .onSuccess { aktifNabiz = it }
                .onFailure { error = hataMetni(it) }
        }
    }

    fun nabizKapat() {
        val p = aktifNabiz ?: return
        viewModelScope.launch {
            repo.nabizKapat(p.id)
                .onSuccess { aktifNabiz = null }
                .onFailure { error = hataMetni(it) }
        }
    }

    /** Kalkık el sahibinin adı (rehberden; ad meeting-service'te yok — bounded context). */
    fun elAdi(userId: String): String = adlar[userId] ?: "Öğrenci ${userId.take(6)}"

    fun katil(meeting: MeetingDto) {
        if (baglaniyor || baglandi) return
        val benimNesil = ++nesil
        aktifToplanti = meeting
        baglaniyor = true
        kucultuldu = false          // yeni çağrı her zaman TAM EKRAN başlar
        cagriHatasi = null
        mesguluBildir()

        viewModelScope.launch {
            val paket = repo.join(meeting.id).getOrElse {
                if (benimNesil != nesil) return@launch
                cagriHatasi = hataMetni(it, meeting.aramaMi)
                baglaniyor = false; aktifToplanti = null
                // Aramaya katılırken 400/404 aldıysak şerit BAYAT demektir: arama biteli
                // en fazla bir dakika olmuş (boş oda 30 sn'de kapanıyor, uzlaştırıcı satırı
                // 'ended' yapıyor). Şeridi bırakırsak kullanıcı tekrar tekrar dener.
                if (meeting.aramaMi) surenArama = null
                return@launch
            }
            if (benimNesil != nesil) return@launch      // token alınırken kapatıldı
            kameraYayinlayabilir = paket.canPublishVideo
            adlariYukle()

            val r = LiveKit.create(
                appContext = appContext,
                options = RoomOptions(adaptiveStream = true, dynacast = true),
            )
            // Oda kurulduktan sonra kapatıldıysa BİZ serbest bırakmalıyız: `temizle()` o an
            // `room`'u null gördüğü için bu nesneden haberi yok, sızardı.
            if (benimNesil != nesil) {
                runCatching { r.release() }
                return@launch
            }
            room = r
            olaylariDinle(r)

            try {
                r.connect(paket.url, paket.token)
                // EN KRİTİK KONTROL: `connect` saniyeler sürebilir ve kullanıcı çoğunlukla
                // tam burada kapatıyor (karşı taraf açmayınca). Devam etseydik `temizle()`
                // sonrası mikrofonu yeniden açıp bildirimi geri getirirdik.
                if (benimNesil != nesil) {
                    runCatching { r.disconnect() }
                    runCatching { r.release() }
                    return@launch
                }
                r.localParticipant.setMicrophoneEnabled(mikrofonAcik)
                baglandi = true
                baglanmaAni = SystemClock.elapsedRealtime()
                mesguluBildir()
                // Ses yönlendirmesi bağlantıdan SONRA: `audioSwitchHandler` `connect()`
                // öncesi null. Görüntülüde hoparlör, seslide ahize (WhatsApp davranışı).
                // Derste hep hoparlör (öğretmeni dinliyoruz); aramada görüntülüyse hoparlör,
                // sesliyse ahize — telefonu kulağına götüren kullanıcı beklediğini duysun.
                sesYolunuUygula(r, !meeting.aramaMi || kameraAcik)
                CallForegroundService.baslat(
                    appContext,
                    meeting.title,
                    if (meeting.aramaMi) "Arama sürüyor — dönmek için dokun"
                    else "Canlı ders sürüyor — dönmek için dokun",
                )
                // Görüntülü arama isteniyorsa kamerayı bağlantıdan SONRA aç:
                // `connect`'ten önce açmak LiveKit'te yayıncı oluşmadığı için sessizce
                // yutulur ve kamera hiç açılmaz.
                if (kameraAcik && paket.canPublishVideo) {
                    runCatching { r.localParticipant.setCameraEnabled(true) }
                }
                tokenYenilemeDongusu(meeting.id, paket.expiresIn)
                katilimcilariTazele(r)
            } catch (t: Throwable) {
                if (benimNesil != nesil) return@launch
                cagriHatasi = (if (meeting.aramaMi) "Aramaya bağlanılamadı: "
                               else "Derse bağlanılamadı: ") + (t.message ?: "bilinmeyen hata")
                temizle()
            } finally {
                // Nesil değiştiyse `baglaniyor` artık BAŞKA bir çağrının durumu — dokunma.
                if (benimNesil == nesil) baglaniyor = false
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

    /**
     * Ön ↔ arka kamera.
     *
     * `setCameraEnabled(false)` + `true` ile YAPILMAZ: o yeni bir `LocalVideoTrack`
     * üretir, ekrandaki `key(video)` tetiklenir ve renderer baştan kurulur → kullanıcı
     * her geçişte siyah bir kare görür. `switchCamera` aynı iz üstünde yalnız capturer'ı
     * değiştiriyor, iz nesnesi aynı kalıyor.
     */
    fun kamerayiCevir() {
        val iz = yerelKameraIzi() ?: return
        val hedef = if (onKamera) CameraPosition.BACK else CameraPosition.FRONT
        runCatching { iz.switchCamera(position = hedef) }
            .onSuccess { onKamera = !onKamera }
    }

    private fun yerelKameraIzi(): LocalVideoTrack? =
        room?.localParticipant?.getTrackPublication(Track.Source.CAMERA)?.track as? LocalVideoTrack

    /** Hoparlör ↔ ahize. LiveKit'in kendi ses yönlendiricisi üzerinden — doğrudan
     *  `AudioManager`'a dokunmak onunla çakışır ve yönlendirme rastgele geri döner. */
    fun hoparloruDegistir() {
        val r = room ?: return
        sesYolunuUygula(r, !hoparlorAcik)
    }

    private fun sesYolunuUygula(r: Room, hoparlor: Boolean) {
        val yonlendirici = r.audioSwitchHandler ?: return
        // Cihazı ELDEN ÜRETMİYORUZ, mevcut listeden seçiyoruz: yönlendirici kendi
        // bulduğu örneklerle çalışıyor, dışarıdan kurulmuş eşdeğer bir nesne
        // eşleşmeyebilir. Ahize yoksa (tablet) sessizce hoparlörde kalır.
        val cihaz = yonlendirici.availableAudioDevices.firstOrNull {
            if (hoparlor) it is AudioDevice.Speakerphone else it is AudioDevice.Earpiece
        } ?: return
        runCatching { yonlendirici.selectDevice(cihaz) }.onSuccess { hoparlorAcik = hoparlor }
    }

    /** Çağrıyı küçült / geri büyüt. Çağrı SÜRER — yalnız ekran gizlenir. */
    fun kucult() { kucultuldu = true }
    fun buyut() { kucultuldu = false }

    /**
     * Kapat düğmesi. DERSTE yalnız ayrılır (ders, öğretmen `/end` diyene kadar sürer);
     * ARAMADA WhatsApp kuralı işler.
     *
     * KURAL — "ben çıkınca odada 2 kişiden az kalıyorsa arama BİTER":
     *   • İkili arama (2 kişi) → 1 kişi kalırdı. Karşı taraf boş odada tek başına
     *     bekleyecekti; aramayı ikimiz için de kapat.
     *   • Henüz kimse açmadıysa (odada yalnızım) → giden aramayı İPTAL et. Karşı tarafın
     *     "gelen arama" şeridi ve zili böylece anlamsız hâle gelmeden düşer.
     *   • Grup araması 3+ kişi → yalnız ben ayrılırım, kalanlar konuşmaya devam eder.
     *     Son iki kişiden biri çıkınca yukarıdaki kural yine devreye girer.
     *
     * NEDEN SUNUCUYA HABER VERİYORUZ: LiveKit odası kendiliğinden ancak `empty_timeout`
     * dolunca kapanıyor ve `meetings` satırı o zamana kadar `live` kalıyor. Yani kapattıktan
     * sonra sohbette "Aramaya katıl" şeridi durmaya devam ediyor ve karşı taraf bitmiş bir
     * aramanın içinde kalıyordu — kullanıcının gördüğü "arama kapanmıyor" davranışı buydu.
     * `/end` DB satırını kapatıp LiveKit odasını SİLİYOR → karşı taraf `RoomEvent.Disconnected`
     * alıp ekranı kendiliğinden kapatıyor.
     */
    fun ayril() {
        val toplanti = aktifToplanti
        // `katilimcilar` BENİ de sayıyor → çıkınca kalan = boyut - 1.
        // Bağlantı daha kurulmadıysa liste boştur; negatife düşmesin diye taban 0.
        val kalan = (katilimcilar.size - 1).coerceAtLeast(0)

        temizle()

        if (toplanti == null || !toplanti.aramaMi) return
        if (kalan < 2) aramayiBitir(toplanti) else toplanti.roomId?.let { surenAramayiSor(it) }
    }

    /**
     * Aramayı HERKES için bitirir.
     *
     * Şeridi beklemeden kaldırıyoruz: istek dönene kadar ekranda "Aramaya katıl" durursa
     * kullanıcı kapattığı aramaya geri basar. Başarısız olursak sunucuya yeniden soruyoruz —
     * gerçek her zaman orada, biz yalnız tahmini gösteriyoruz.
     */
    private fun aramayiBitir(toplanti: MeetingDto) {
        kapattigimAramaId = toplanti.id
        surenArama = null
        viewModelScope.launch {
            repo.endMeeting(toplanti.id).onFailure {
                kapattigimAramaId = null
                toplanti.roomId?.let { oda -> surenAramayiSor(oda) }
            }
        }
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
        // İLK İŞ: nesli ilerlet. Yolda bir `katil()` varsa (bağlanma sürerken kapatıldı)
        // bundan sonraki her adımında kendini iptal edilmiş sayacak — yoksa temizlediğimiz
        // her şeyi arkamızdan geri kuruyordu.
        nesil++
        yenilemeIsi?.cancel(); yenilemeIsi = null
        olayIsi?.cancel(); olayIsi = null
        // Önce alanı boşalt, sonra kapat: kapatma sırasında gelen bir olay yeniden
        // `room`'a uzanmasın.
        val r = room
        room = null
        runCatching { r?.disconnect() }
        // `disconnect` bağlantıyı keser ama nesneyi bırakmaz. Her çağrı YENİ bir Room
        // ürettiği için serbest bırakmazsak ses aygıtı ve EGL bağlamı sızar; birkaç
        // aramadan sonra görüntü hiç çizilmez olur.
        runCatching { r?.release() }
        baglandi = false
        baglaniyor = false
        katilimcilar = emptyList()
        aktifToplanti = null
        kameraAcik = false
        // BUNLARI SIFIRLAMAK ŞART: `kucultuldu` kalırsa sonraki arama görünmeden başlar,
        // `baglanmaAni` kalırsa süre sayacı bir önceki çağrıdan devam eder.
        kucultuldu = false
        baglanmaAni = null
        hoparlorAcik = false
        onKamera = true
        mesguluBildir()
        CallForegroundService.durdur(appContext)
    }

    /** "Zaten aramadayım" bilgisini zil merkezine ilet: ikinci arama hiç çalmasın,
     *  sessizce reddedilip arayana "meşgul" düşsün. */
    private fun mesguluBildir() {
        gelenAramaMerkezi.mesgul = baglaniyor || baglandi
    }

    /**
     * ÇIKIŞ (logout) temizliği — `AppNavHost.toLogin` çağırır.
     *
     * NEDEN AYRI BİR FONKSİYON GEREKTİ: bu ViewModel artık Activity kapsamlı (çağrı
     * katmanı NavHost'un dışında çiziliyor, bkz. `aramaViewModel()`). Eskiden çıkışta
     * back-stack girdisi ölür, `onCleared()` çalışır ve çağrı kendiliğinden kapanırdı.
     * Artık Activity yaşamaya devam ettiği için o zincir KOPTU: kullanıcı arama
     * sırasında çıkış yapsa mikrofon açık kalır, "Arama sürüyor" bildirimi ekranda durur
     * ve bir sonraki kullanıcı giriş yaptığında çağrı hâlâ oradadır — KVKK açısından
     * savunulamaz. Bu yüzden çıkış yolunda AÇIKÇA çağrılıyor.
     */
    fun cikistaTemizle() {
        temizle()
        surenAramayiUnut()
        meetings = emptyList()
        attendance = emptyList()
        ozetiKapat()
        error = null
        cagriHatasi = null
        gelenAramaMerkezi.cikistaTemizle()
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

    /**
     * Aynı HTTP kodu iki kapsamda BAŞKA şey anlatıyor: derste 403 "bu dersin üyesi
     * değilsin", aramada "bu sohbetin üyesi değilsin". Tek metin seçseydik kullanıcının
     * yarısına yanlış sebep gösterirdik — bayrak bu yüzden var.
     */
    private fun hataMetni(t: Throwable, arama: Boolean = false): String {
        return when ((t as? retrofit2.HttpException)?.code()) {
            403 -> if (arama) "Bu sohbetin üyesi değilsiniz."
                   else "Bu dersin canlı oturumu için yetkiniz yok."
            404 -> if (arama) "Arama bulunamadı." else "Ders bulunamadı."
            400 -> if (arama) "Bu arama sonlanmış." else "Bu ders sonlanmış."
            // Yalnız arama yolunda görülür: sunucu messaging'e ulaşamayınca oda üyeliğini
            // doğrulayamıyor ve aramayı REDDEDİYOR (fail closed). "Yetkiniz yok" demek
            // yanlış olurdu — sorun yetki değil, geçici erişilemezlik.
            503 -> "Sohbet servisine ulaşılamadı, birazdan tekrar deneyin."
            else -> "Bağlantı hatası. İnternetinizi kontrol edin."
        }
    }
}
