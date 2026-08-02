package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * messaging-service uçlarının istek/yanıt gövdeleri (backend'in birebir karşılığı).
 * Oda/üyelik academic olaylarından worker'la oluşuyor; burada yalnız sohbet (liste + mesaj).
 */

// GET /messaging/rooms/my — kullanıcının üye olduğu odalar ("sohbetlerim").
data class RoomDto(
    val id: String,
    val type: String,                                 // course | dm | group
    @SerializedName("course_id") val courseId: String?,   // DM/grup'ta null
    val name: String,
    @SerializedName("created_at") val createdAt: String,
)

// GET /rooms/{id}/messages — mesaj. sender_id = identity user_id (isim mobilde çözülür/hizalanır).
data class MessageDto(
    val id: String,
    @SerializedName("room_id") val roomId: String,
    @SerializedName("sender_id") val senderId: String,
    val content: String,
    @SerializedName("created_at") val createdAt: String,
)

// POST /rooms/{id}/messages gövdesi.
data class SendMessageRequest(val content: String)
