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
    val name: String,                                 // DM'de boş ("") — ad peer_id'den çözülür
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("peer_id") val peerId: String? = null,  // DM'de karşı kullanıcı; ders/grupta null
    // DM'de karşı tarafın adı/avatarı — sunucudan HAZIR gelir (messaging'in users_read
    // projeksiyonu, identity olaylarından beslenir). Rehberden isim eşleştirmeye gerek yok.
    // Projeksiyon henüz gelmediyse null → istemci eski yönteme (rehber) düşer.
    @SerializedName("peer_name") val peerName: String? = null,
    @SerializedName("peer_avatar_media_id") val peerAvatarMediaId: String? = null,
    // Sohbet listesi satırı: son mesaj önizlemesi + okunmamış rozeti (sunucudan gelen AÇILIŞ durumu;
    // canlı güncelleme WS'ten gelen mesajla ViewModel içinde yapılır).
    @SerializedName("last_message_content") val lastMessageContent: String? = null,
    @SerializedName("last_message_media_kind") val lastMessageMediaKind: String? = null,
    @SerializedName("last_message_sender_id") val lastMessageSenderId: String? = null,
    @SerializedName("last_message_sender_name") val lastMessageSenderName: String? = null,
    @SerializedName("last_message_at") val lastMessageAt: String? = null,
    @SerializedName("unread_count") val unreadCount: Int = 0,
)

// POST /messaging/rooms/dm gövdesi — karşı kullanıcının identity id'si.
data class DmRequest(@SerializedName("peer_id") val peerId: String)

// POST /messaging/rooms/group — grup kur (kurucu otomatik "admin" üye olur).
data class GroupRequest(
    val name: String,
    @SerializedName("member_ids") val memberIds: List<String>,
)

// POST /messaging/rooms/{id}/members — gruba üye ekle.
data class AddMembersRequest(@SerializedName("user_ids") val userIds: List<String>)

// GET /messaging/rooms/{id}/members — oda üyesi. Ad/avatar users_read projeksiyonundan gelir;
// projeksiyon henüz gelmemişse null → mobil baş harf rozeti çizer.
data class RoomMemberDto(
    @SerializedName("user_id") val userId: String,
    val role: String? = null,                    // grup: admin | member (ders odasında teacher/student)
    @SerializedName("joined_at") val joinedAt: String = "",
    @SerializedName("full_name") val fullName: String? = null,
    @SerializedName("avatar_media_id") val avatarMediaId: String? = null,
)

// GET /rooms/{id}/messages — mesaj. sender_id = identity user_id (isim mobilde çözülür/hizalanır).
// media_id doluysa mesaj medyalı → mobil /media/{id}/raw ile içeriği çeker; media_kind baloncuğu belirler.
data class MessageDto(
    val id: String,
    @SerializedName("room_id") val roomId: String,
    @SerializedName("sender_id") val senderId: String,
    val content: String?,                                  // medya-only mesajda null
    @SerializedName("media_id") val mediaId: String? = null,
    @SerializedName("media_kind") val mediaKind: String? = null,   // image | audio | video | file
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("sender_name") val senderName: String? = null,  // grup/ders odasında baloncukta
)

// POST /rooms/{id}/messages gövdesi. Metin ve/veya medya (Gson null alanları göndermez → backend sorunsuz).
data class SendMessageRequest(
    val content: String? = null,
    @SerializedName("media_id") val mediaId: String? = null,
    @SerializedName("media_kind") val mediaKind: String? = null,
)
