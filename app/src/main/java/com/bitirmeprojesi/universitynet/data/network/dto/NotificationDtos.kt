package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/** Cihaz FCM token'ı kaydı/silme gövdesi (notification-service /devices/token). */
data class DeviceTokenRequest(
    val token: String,
    val platform: String = "android",
)

/**
 * Uygulama-içi bildirim (zil listesi). data = derin link (item_id/item_type) — Gson Map'e çözer.
 * Alanlar backend snake_case → @SerializedName. [[android]] Gson tuzağı: nullable + varsayılan.
 */
data class NotificationDto(
    val id: String,
    val type: String,
    val title: String,
    val body: String? = null,
    val data: Map<String, Any?>? = null,
    @SerializedName("is_read") val isRead: Boolean = false,
    @SerializedName("created_at") val createdAt: String = "",
)

data class UnreadCountDto(val unread: Int = 0)


// ── Bildirim tercihleri (Blok 4) ────────────────────────────────────────────
// Etiket SUNUCUDAN geliyor: mobil türleri tanımak zorunda değil, sunucuya yeni bir bildirim
// türü eklendiğinde ekran kendiliğinden büyür (uygulama güncellenmeden).
data class PreferenceDto(
    val tur: String = "",
    val etiket: String = "",
    val acik: Boolean = true,
)

data class PreferencesDto(
    val tercihler: List<PreferenceDto> = emptyList(),
)

data class PreferenceUpdateRequest(
    val tur: String,
    val acik: Boolean,
)
