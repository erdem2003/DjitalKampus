package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * assistant-service DTO'ları.
 *
 * Gson tuzağı (projede birden çok kez yaşandı): sunucu bir alanı hiç göndermezse Gson onu
 * `null` bırakır — `List` alanları bile. O yüzden koleksiyonlar nullable tanımlanıp
 * kullanım yerinde `orEmpty()` ile okunuyor.
 */

/** `POST /assistant/chat` isteği. `conversationId` null → sunucu yeni konuşma açar. */
data class ChatRequest(
    @SerializedName("conversation_id") val conversationId: String? = null,
    val message: String,
)

data class ChatResponse(
    @SerializedName("conversation_id") val conversationId: String,
    val answer: String,
    /** Ajanın hangi araçlara baktığı — baloncuğun altındaki rozetler bundan çiziliyor. */
    @SerializedName("used_tools") val usedTools: List<String>? = null,
    /** Bugün kaç soru hakkı kaldı (günlük kota). */
    @SerializedName("remaining_today") val remainingToday: Int = 0,
)

data class ConversationDto(
    val id: String,
    val title: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("last_message_at") val lastMessageAt: String? = null,
)

data class AssistantMessageDto(
    val id: String,
    /** "user" | "assistant" */
    val role: String,
    val content: String,
    @SerializedName("used_tools") val usedTools: List<String>? = null,
    @SerializedName("created_at") val createdAt: String? = null,
)
