package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * meeting-service (canlı ders) DTO'ları.
 *
 * Alan adları backend'in `schemas.py`'siyle BİREBİR. Nullable olanlar bilerek öyle:
 * Gson eksik alanı sessizce null bırakır, non-null yazarsak çalışma anında patlarız.
 */

// ── Toplantı ─────────────────────────────────────────────────────────────────

/**
 * Bir canlı ders oturumu.
 *
 * `status` üç değer alır ve ikisi "açık" sayılır:
 *   starting → kayıt açıldı, LiveKit odası henüz doğrulanmadı (sunucu tamamlıyor)
 *   live     → oda hazır, girilebilir
 *   ended    → bitti
 * Arayüz `starting` ile `live`'ı ayırmaz — kullanıcı için ikisi de "devam ediyor";
 * ayrım sunucunun kendi iç işi (bkz. reconciler).
 */
data class MeetingDto(
    val id: String,
    /**
     * KAPSAM — aynı sunucu tablosu hem dersi hem kişisel aramayı taşıyor:
     *   "course" → courseId dolu, roomId null   (canlı ders)
     *   "room"   → roomId dolu, courseId null   (DM/grup araması)
     *
     * Alan gelmezse "course" varsayılıyor: eski sunucu sürümüne karşı geriye uyum.
     */
    @SerializedName("scope_type") val scopeType: String = "course",
    /** messaging odası (DM ya da grup). Ders toplantısında null. */
    @SerializedName("room_id") val roomId: String? = null,
    /**
     * Aramanın türü: 'dm' | 'group'. Ders toplantısında null.
     * Reddetmenin ne yapacağını bu belirliyor (ikili → aramayı bitirir, grup → yalnız
     * kendi zilini susturur); kararı sunucu veriyor, istemci yalnız doğru metni yazıyor.
     */
    @SerializedName("room_type") val roomType: String? = null,
    /**
     * Arayan kamerayla mı başlattı.
     *
     * YETKİ DEĞİL: token her iki durumda da kamera yayınına izin veriyor (arama sırasında
     * açıp kapatmak mümkün olsun). Bu alan yalnız "Görüntülü arama" / "Sesli arama"
     * metnini ve kameranın açık mı başlayacağını söylüyor.
     *
     * Eski sunucu sürümünde alan gelmezse Gson `false` bırakır → sesli arama gibi başlar,
     * kullanıcı kamerayı içeriden açabilir. Yanlış tarafa düşmek istersek bu taraf doğru.
     */
    val video: Boolean = false,
    // ARAMADA NULL — nullable olmasaydı Gson null'ı sessizce geçirir, ilk okuyan
    // satır NullPointerException ile patlardı (Kotlin non-null sözü tutulmaz).
    @SerializedName("course_id") val courseId: String? = null,
    val title: String,
    @SerializedName("room_name") val roomName: String,
    @SerializedName("created_by") val createdBy: String,
    val status: String,
    @SerializedName("started_at") val startedAt: String,
    @SerializedName("ended_at") val endedAt: String? = null,
    @SerializedName("ended_reason") val endedReason: String? = null,
    // KVKK: kişi kaydedildiğini BİLMELİ. Sunucu metni değil bayrağı gönderir,
    // uyarı metnini istemci üretir (last_message_media_kind kararının aynısı).
    // Eski sunucu sürümünde alan gelmezse Gson false bırakır → gösterge çıkmaz,
    // yanlışlıkla "kaydediliyor" yazmaktansa hiç yazmamak doğru taraf.
    @SerializedName("recording_enabled") val recordingEnabled: Boolean = false,
) {
    val acikMi: Boolean get() = status == "live" || status == "starting"

    /** Kişisel arama mı (DM/grup) — ders mi. Arayüz metinleri buna göre değişiyor. */
    val aramaMi: Boolean get() = scopeType == "room"
}

/**
 * DM/grup araması başlatma isteği.
 *
 * `courseId` YOK ve bu kapsam farkının ta kendisi: aramanın yetkisi derse değil
 * messaging'deki ODA ÜYELİĞİNE dayanıyor — sunucu odayı messaging'e sorup doğruluyor.
 *
 * `video`: kamera AÇIK mı başlasın. Token her iki durumda da kamera yayınına izin
 * veriyor (arama sırasında açıp kapatmak mümkün olsun); bu alan yalnız başlangıç
 * durumunu söylüyor.
 */
data class CallCreateRequest(
    @SerializedName("room_id") val roomId: String,
    val video: Boolean = false,
)

data class MeetingCreateRequest(
    @SerializedName("course_id") val courseId: String,
    val title: String,
)

/**
 * Katılım paketi — `POST /meetings/{id}/join` yanıtı.
 *
 * `token` LiveKit'in kendi token'ıdır, BİZİM JWT'miz DEĞİL: farklı anahtarla imzalanır,
 * Authorization başlığında kullanılmaz, doğrudan LiveKit SDK'sına verilir.
 *
 * `expiresIn` 15 dakika civarındadır (sunucu access token ömrüyle aynı tutuyor). Bu kısa
 * ömür bilinçli: yetki bayat bir projeksiyondan veriliyor, uzun token dersten çıkarılan
 * öğrencinin saatlerce girebilmesi demek olurdu. İstemci süre dolmadan yeniden /join'e
 * gider ve yetkisi O AN yeniden kontrol edilir.
 */
data class JoinResponseDto(
    @SerializedName("meeting_id") val meetingId: String,
    @SerializedName("room_name") val roomName: String,
    val url: String,
    val token: String,
    @SerializedName("expires_in") val expiresIn: Int,
    @SerializedName("can_publish_video") val canPublishVideo: Boolean,
)

data class KickRequest(
    @SerializedName("user_id") val userId: String,
)

// ── Yoklama ──────────────────────────────────────────────────────────────────

/**
 * Yoklama satırı. Sunucu LiveKit webhook'larından TÜRETİR — elle girilmez, düzenlenmez.
 *
 * `totalSeconds` neden var: "katıldı/katılmadı" yanıltıcıdır, 5 saniye girip çıkan da
 * katılmış görünür. `sessionCount` kopup yeniden bağlanmaları gösterir.
 */
data class AttendanceRowDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("joined_at") val joinedAt: String,
    @SerializedName("left_at") val leftAt: String? = null,
    @SerializedName("session_count") val sessionCount: Int,
    @SerializedName("total_seconds") val totalSeconds: Int,
) {
    /** Hâlâ derste mi (çıkış zamanı yoksa bağlantısı sürüyor). */
    val halaBagli: Boolean get() = leftAt == null
}

// ── Ders özeti (Faz 10) ──────────────────────────────────────────────────────

/**
 * Özetin gövdesi — BÖLÜMLÜ, düz metin değil.
 *
 * Sunucu böyle tuttuğu için her bölüm burada kendi bileşeniyle çiziliyor (konular madde
 * listesi, görevler ayrı vurgu). Tek bir metin blobu gelseydi mobilde markdown
 * çözümleyici gerekirdi; ayrıca öğretmen madde madde düzeltemezdi.
 *
 * Hepsinin varsayılanı boş: model bir bölüm için hiç bilgi bulamazsa o diziyi boş
 * bırakıyor ve Gson eksik alanı da boş bırakıyor → iki durum aynı şekilde çiziliyor.
 */
data class SummaryContentDto(
    val ozet: String = "",
    // Alan sırası EKRANDAKİ sırayla aynı ve bu bilinçli: derse katılamayan öğrenci için
    // en değerli bilgi konu başlığı değil, "yarın sınav var" cümlesidir. Yönerge de
    // (summarizer.py v2) modelden bu öncelikle çıkarım istiyor.
    val gorevler: List<String> = emptyList(),
    /** "Sorulan soru? → Verilen cevap" biçiminde. Cevaplanmamış sorular hiç gelmez. */
    val sorular: List<String> = emptyList(),
    @SerializedName("onemli_noktalar") val onemliNoktalar: List<String> = emptyList(),
    val konular: List<String> = emptyList(),
) {
    val bosMu: Boolean
        get() = ozet.isBlank() && gorevler.isEmpty() && sorular.isEmpty() &&
            onemliNoktalar.isEmpty() && konular.isEmpty()
}

/**
 * Ders özeti + KÖKENİ.
 *
 * `status` iki değer alır ve aradaki fark ürünün kalbi:
 *   draft     → yapay zekâ üretti, HENÜZ KİMSE OKUMADI. Yalnız öğretmen görür.
 *   published → öğretmen okudu, gerekirse düzeltti, onayladı. Öğrenci görür.
 *
 * Öğrenci taslak isterse sunucu 404 döner (403 değil) — onaylanmamış bir metnin
 * varlığını bilmesi bile öğretmene baskı olur. İstemci de bu yüzden 404'ü hata değil
 * "henüz hazır değil" diye çiziyor.
 *
 * `model`/`promptVersion` bilerek gösteriliyor: öğretmen metnin hangi modelden geldiğini
 * görmeden onaylamamalı. "Yapay zekâ üretti" uyarısı SUNUCUDAN GELMEZ, bu ekran yazar.
 */
data class SummaryDto(
    @SerializedName("meeting_id") val meetingId: String,
    val status: String,
    val content: SummaryContentDto,
    val model: String,
    @SerializedName("prompt_version") val promptVersion: String,
    @SerializedName("source_segments") val sourceSegments: Int,
    @SerializedName("approved_by") val approvedBy: String? = null,
    @SerializedName("approved_at") val approvedAt: String? = null,
) {
    val taslakMi: Boolean get() = status == "draft"
}

/** Öğretmenin düzeltmesi — gövdenin TAMAMI gönderilir (kısmi değil, madde silinebilsin). */
data class SummaryUpdateRequest(val content: SummaryContentDto)

// ── Canlı şerit (WebSocket) ──────────────────────────────────────────────────

/**
 * `rt:user:<id>` kanalından gelen "ders başladı" zarfının `data` kısmı.
 * Bildirimden farkı: bu ANLIK ve yalnız uygulama açıkken gelir; kaçarsa sorun değil,
 * kullanıcı zaten telefon bildirimini alır.
 */
data class MeetingStartedDto(
    @SerializedName("meeting_id") val meetingId: String,
    @SerializedName("course_id") val courseId: String,
    val title: String? = null,
    /** Dersin adı ("YAPAY ZEKA"). Öğrenci 5 ders alıyor — şeritte "hangi ders"
     *  sorusunun cevabı görünmeli. academic ulaşılamadıysa null gelir. */
    @SerializedName("course_name") val courseName: String? = null,
)

/**
 * `rt:user:<id>` → "canlı ders bitti" zarfının `data` kısmı.
 *
 * NEDEN VAR: şerit `meeting.started` ile açılıyordu ama kapanma haberi HİÇ yoktu —
 * öğretmen dersi bitirdikten sonra "şu an canlı" şeridi ekranda kalıyor, öğrenci
 * "Katıl" deyince (doğru şekilde) katılamıyordu. Ekrandan çıkıp girmek gerekiyordu.
 */
data class MeetingEndedDto(
    @SerializedName("meeting_id") val meetingId: String,
    @SerializedName("course_id") val courseId: String,
    val reason: String? = null,
)

/**
 * `rt:user:<id>` → "seni arıyorlar" zarfının `data` kısmı.
 *
 * Push'la AYNI olayın efemer ikizi ve ikisi bilerek ayrı yollardan gidiyor: soket yalnız
 * uygulama ÖNPLANDAYKEN açık (arka planda bilerek kapatılıyor, yoksa sunucu kullanıcıyı
 * çevrimiçi sanıp push'u bastırırdı), push ise her zaman gidiyor. Yani "uygulama açık" ve
 * "uygulama kapalı" durumlarını iki farklı mekanizma karşılıyor, çakışmadan.
 */
data class CallStartedDto(
    @SerializedName("meeting_id") val meetingId: String,
    @SerializedName("room_id") val roomId: String,
    val title: String? = null,
    @SerializedName("caller_id") val callerId: String? = null,
    /**
     * 'dm' | 'group'. Çalan ekran buna göre davranıyor: ikili aramada "Reddet" aramayı
     * BİTİRİR (arayanın ekranı da kapanır), grupta yalnız kendi zilimizi susturur.
     * Eski sunucu sürümünde alan gelmezse null kalır → grup gibi, yani daha temkinli
     * davranırız (başkasının aramasını kapatmayız).
     */
    @SerializedName("room_type") val roomType: String? = null,
    /** Arayan kamerayla mı başlattı — "Görüntülü arama" / "Sesli arama" metni için. */
    val video: Boolean = false,
)

/**
 * `rt:user:<id>` → "arama bitti" zarfının `data` kısmı. [CallStartedDto]'nun simetriği.
 *
 * NEDEN AYRI BİR OLAY GEREKİYOR: aramayı kapatan kişi LiveKit odasını sildiriyor, yani
 * ODADAKİLER zaten bağlantı kopması olarak öğreniyor. Ama odaya HİÇ girmemiş olan —
 * telefonu çalan, henüz açmamış kişi — LiveKit'ten hiçbir şey duymaz: zil çalmaya,
 * "Aramaya katıl" şeridi durmaya devam ederdi.
 */
data class CallEndedDto(
    @SerializedName("meeting_id") val meetingId: String,
    @SerializedName("room_id") val roomId: String,
    /**
     * 'rejected' | 'hangup' | 'empty' | 'stale'. Kullanıcı için bunlar FARKLI şeyler:
     * reddedilmek "Meşgul", karşı tarafın kapatması "Arama sonlandı", boş oda "Cevap yok".
     * `call.rejected` zarfında bu alan gelmez (orada sebep zaten bellidir).
     */
    val reason: String? = null,
    @SerializedName("ended_by") val endedBy: String? = null,
)

// ── Ders içi etkileşim (Blok 6) ─────────────────────────────────────────────
// El kaldırma: "söz istiyorum" — kalabalık derste mikrofon açmanın yerine geçiyor.
data class ElDto(
    @SerializedName("user_id") val userId: String = "",
    @SerializedName("raised_at") val raisedAt: String = "",
)

data class PulseCreateRequest(
    val question: String,
    val options: List<String>,
)

data class PulseVoteRequest(
    @SerializedName("option_index") val optionIndex: Int,
)

/** Nabız anketi + sonucu. `sayimlar` seçenek indeksi → oy sayısı; KİM ne oy verdi YOK. */
data class PulseDto(
    val id: String = "",
    @SerializedName("meeting_id") val meetingId: String = "",
    val question: String = "",
    val options: List<String> = emptyList(),
    val status: String = "open",
    @SerializedName("created_by") val createdBy: String = "",
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("closed_at") val closedAt: String? = null,
    // Gson JSON nesne anahtarlarını String yapar (sunucu int gönderse de) → Map<String,Int>.
    val sayimlar: Map<String, Int> = emptyMap(),
    @SerializedName("benim_oyum") val benimOyum: Int? = null,
    val toplam: Int = 0,
)

/** Canlı el olayı (rt:user zarfı) — realtime-gateway değişmeden yeni `type` ile geldi. */
data class ElOlayiDto(
    @SerializedName("meeting_id") val meetingId: String = "",
    @SerializedName("user_id") val userId: String = "",
)

// ── Ders çalışma odası (Blok 8) ──────────────────────────────────────────────
// Canlı dersten farkı: SATIRI YOK. Oda dersin kendisinden türüyor (`std_<course_id>`),
// kalıcı ve kayıtsız. Bu yüzden yanıtta `meeting_id` de yok.
data class StudyRoomJoinDto(
    @SerializedName("course_id") val courseId: String,
    @SerializedName("room_name") val roomName: String,
    val url: String,
    val token: String,
    @SerializedName("expires_in") val expiresIn: Int,
    @SerializedName("can_publish_video") val canPublishVideo: Boolean = true,
    @SerializedName("can_manage_room") val canManageRoom: Boolean = false,
)

data class StudyParticipantDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("joined_at") val joinedAt: String? = null,
)

data class StudyRoomStatusDto(
    @SerializedName("course_id") val courseId: String,
    @SerializedName("room_name") val roomName: String,
    val sayi: Int = 0,
    val katilimcilar: List<StudyParticipantDto> = emptyList(),
)
