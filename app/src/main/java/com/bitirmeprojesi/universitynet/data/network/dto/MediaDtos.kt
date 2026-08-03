package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * media-service uçlarının yanıtı. POST /media/upload → MediaDto (dosyanın "fişi").
 * Baytlar MinIO'da; burada yalnız metadata. Gösterim için mobil GET /media/{id}/raw kullanır.
 */
data class MediaDto(
    val id: String,
    @SerializedName("owner_id") val ownerId: String,
    val kind: String,                                 // image | audio | video | file
    @SerializedName("content_type") val contentType: String,
    @SerializedName("size_bytes") val sizeBytes: Long,
    @SerializedName("storage_key") val storageKey: String,
    @SerializedName("original_name") val originalName: String?,
    @SerializedName("created_at") val createdAt: String,
)
