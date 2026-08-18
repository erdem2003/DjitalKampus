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
