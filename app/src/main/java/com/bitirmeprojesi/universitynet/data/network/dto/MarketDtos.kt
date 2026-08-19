package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * market-service DTO'ları. Alan adları backend `schemas.py` ile birebir.
 * Nullable olanlar bilerek öyle: Gson eksik alanı sessizce null bırakır.
 */

data class CategoryDto(
    val id: Int,
    val slug: String,
    val name: String,
)

data class ListingDto(
    val id: String,
    @SerializedName("seller_id") val sellerId: String,
    @SerializedName("category_id") val categoryId: Int,
    @SerializedName("category_name") val categoryName: String? = null,
    /** Ders etiketi OPSİYONEL — kalem/silgi gibi ilanlarda null. */
    @SerializedName("course_id") val courseId: String? = null,
    @SerializedName("course_name") val courseName: String? = null,
    val title: String,
    val description: String? = null,
    /** Kuruş. 0 = ücretsiz/devren. */
    @SerializedName("price_kurus") val priceKurus: Long = 0,
    val status: String = "active",
    @SerializedName("media_ids") val mediaIds: List<String> = emptyList(),
    @SerializedName("favorite_count") val favoriteCount: Int = 0,
    @SerializedName("is_favorite") val isFavorite: Boolean = false,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("expires_at") val expiresAt: String? = null,
) {
    val ucretsizMi: Boolean get() = priceKurus == 0L
    val aktifMi: Boolean get() = status == "active"

    /** "1.250,50 ₺" · kuruş yoksa "1.250 ₺" · 0 ise "Ücretsiz". */
    val fiyatMetni: String
        get() {
            if (ucretsizMi) return "Ücretsiz"
            val lira = priceKurus / 100
            val kurus = priceKurus % 100
            // Locale.US + replace: cihaz diline göre ayırıcı değişmesin, hep TR biçimi olsun.
            val binlik = String.format(java.util.Locale.US, "%,d", lira).replace(',', '.')
            return if (kurus == 0L) "$binlik ₺" else "$binlik,%02d ₺".format(kurus)
        }
}

/** Keyset sayfası. `nextCursor` null ise liste bitti. */
data class ListingPageDto(
    val items: List<ListingDto> = emptyList(),
    @SerializedName("next_cursor") val nextCursor: String? = null,
)

data class CreateListingRequest(
    @SerializedName("category_id") val categoryId: Int,
    val title: String,
    val description: String? = null,
    @SerializedName("price_kurus") val priceKurus: Long = 0,
    @SerializedName("course_id") val courseId: String? = null,
    @SerializedName("media_ids") val mediaIds: List<String> = emptyList(),
)

data class UpdateListingRequest(
    @SerializedName("category_id") val categoryId: Int? = null,
    val title: String? = null,
    val description: String? = null,
    @SerializedName("price_kurus") val priceKurus: Long? = null,
    @SerializedName("course_id") val courseId: String? = null,
    @SerializedName("media_ids") val mediaIds: List<String>? = null,
)

data class StatusUpdateRequest(val status: String)

data class ReportRequest(val reason: String)

data class ReportDto(
    @SerializedName("listing_id") val listingId: String,
    @SerializedName("listing_title") val listingTitle: String? = null,
    @SerializedName("reporter_id") val reporterId: String,
    val reason: String,
    @SerializedName("created_at") val createdAt: String? = null,
)
