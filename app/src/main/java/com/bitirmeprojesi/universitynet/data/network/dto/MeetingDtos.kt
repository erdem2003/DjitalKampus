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
    @SerializedName("course_id") val courseId: String,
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
}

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
)
