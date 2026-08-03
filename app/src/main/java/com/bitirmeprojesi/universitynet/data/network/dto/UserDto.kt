package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * GET /auth/me (ve ileride /auth/register) YANITI — kullanıcı kaynağı.
 * Backend UserResponse ile birebir. password_hash BURADA YOK (backend asla sızdırmaz).
 * avatarMediaId nullable: avatar seçilmemiş olabilir.
 */
data class UserDto(
    val id: String,
    val email: String,
    val role: String,
    @SerializedName("full_name") val fullName: String,
    @SerializedName("avatar_media_id") val avatarMediaId: String?,
    @SerializedName("is_blocked") val isBlocked: Boolean,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("updated_at") val updatedAt: String,
)

// PUT /users/me/avatar gövdesi. mediaId = media-service'e yüklenen görselin id'si (null → kaldır).
data class AvatarUpdateRequest(@SerializedName("media_id") val mediaId: String?)
