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
    // Son mesaj "herkesten silin"diyse içeriği boş gelir → önizlemede "Bu mesaj silindi" yazılır.
    // Metni İSTEMCİ üretir (sunucu yalnız durumu bildirir — dil/emoji sunucuya sızmaz).
    @SerializedName("last_message_is_deleted") val lastMessageIsDeleted: Boolean = false,
    @SerializedName("unread_count") val unreadCount: Int = 0,
    // F13: grubun kendi fotoğrafı (yalnız type="group"). DM'de peerAvatarMediaId kullanılır,
    // ders odasında ikon kalır → istemci sırayla bakar (bkz. MessagesViewModel.roomAvatarMediaId).
    @SerializedName("avatar_media_id") val avatarMediaId: String? = null,
    // F17: odanın sabitlenmiş mesajı (herkes aynısını görür) + şerit için ilk 120 karakter.
    @SerializedName("pinned_message_id") val pinnedMessageId: String? = null,
    @SerializedName("pinned_content") val pinnedContent: String? = null,
    // F16: KİŞİSEL sessize alma. Dolu ve GELECEKTEYSE sessiz (sunucu geçmiş tarihi temizlemez,
    // süresi dolmuş kaydı olduğu gibi bırakır) → istemci zamanı karşılaştırmalı.
    @SerializedName("muted_until") val mutedUntil: String? = null,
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
    // F15: bu üyenin odayı en son okuduğu an (null = hiç açmamış). Çift tik BUNDAN türetilir:
    // mesajın created_at'i karşının last_read_at'inden küçükse okunmuş sayılır. Mesaj başına
    // okundu satırı tutulmaz (mesaj×üye kadar satır olurdu) — tek kolon yetiyor.
    @SerializedName("last_read_at") val lastReadAt: String? = null,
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
    // F14: "herkesten silin"miş mesaj listede KALIR (alıntı zinciri kopmasın) ama content/media
    // boş gelir. Baloncuğa yazılacak metni istemci üretir.
    @SerializedName("is_deleted") val isDeleted: Boolean = false,
    // F10 alıntı önizlemesi — sunucu bunları yanıtlanan mesajın GÜNCEL hâlinden okur, kopya değil.
    // replyToId null → bu mesaj bir yanıt değil. replyToIsDeleted true → alıntı "silindi" gösterilir.
    @SerializedName("reply_to_id") val replyToId: String? = null,
    @SerializedName("reply_to_content") val replyToContent: String? = null,
    @SerializedName("reply_to_media_kind") val replyToMediaKind: String? = null,
    @SerializedName("reply_to_is_deleted") val replyToIsDeleted: Boolean? = null,
    @SerializedName("reply_to_sender_name") val replyToSenderName: String? = null,
    // F11 / F20 — LİSTE alanları NULLABLE ([[android]] Gson tuzağı): Gson, zorunlu alanı olan
    // data class'ta Unsafe ile nesne üretir ve Kotlin varsayılanlarını ÇALIŞTIRMAZ → alan
    // yanıtta yoksa `emptyList()` değil NULL gelir. Kullanım yerinde .orEmpty() ile okunur.
    val reactions: List<ReactionDto>? = null,
    @SerializedName("mention_ids") val mentionIds: List<String>? = null,
)

// Baloncuğun altındaki tepki çipi: emoji + kaç kişi + benimki mi (F11).
// KİM tepki verdi taşınmaz — çipte gösterilmiyor, gereksiz kişi verisi olurdu.
data class ReactionDto(
    val emoji: String,
    val count: Int = 0,
    val mine: Boolean = false,
)

// POST /rooms/{id}/messages gövdesi. Metin ve/veya medya (Gson null alanları göndermez → backend sorunsuz).
data class SendMessageRequest(
    val content: String? = null,
    @SerializedName("media_id") val mediaId: String? = null,
    @SerializedName("media_kind") val mediaKind: String? = null,
    // F10: yanıtlanan mesaj (aynı odada olmalı — sunucu doğrular, değilse 400).
    @SerializedName("reply_to_id") val replyToId: String? = null,
    // F20: metinde @ ile anılanlar. Sunucu metni AYRIŞTIRMAZ; kimin anıldığını istemci bilir
    // (üye listesinden seçtirdiği için id elinde). null → Gson alanı hiç göndermez.
    @SerializedName("mention_ids") val mentionIds: List<String>? = null,
)

// PUT /messages/{id}/reaction gövdesi (F11).
data class ReactionRequest(val emoji: String)

// NOT — PATCH /rooms/{id} (F13) için burada DTO YOK, bilerek:
// Sunucu "alan gönderilmedi" ile "alan null gönderildi"yi AYIRIYOR (null = fotoğrafı kaldır).
// Gson bu ayrımı ifade EDEMEZ: `serializeNulls` kapalıyken null alanı tamamen atlar, hatta
// JsonNull koysak bile atlar → "kaldır" isteği sunucuya hiç ulaşmaz, fotoğraf inatla kalırdı.
// Bu yüzden gövde MessagingRepository.updateRoom içinde JsonObject ile elle kuruluyor
// (JsonElement.toString() null'ları YAZAR) ve ham RequestBody olarak gönderiliyor.

// POST /rooms/{id}/mute gövdesi (F16). until yoksa SÜRESİZ (sunucu uzak tarih yazar).
data class MuteRequest(val until: String? = null)

// PUT /rooms/{id}/pin gövdesi (F17).
data class PinRequest(@SerializedName("message_id") val messageId: String)

// Arama sonucu satırı (F12). Tam mesaj değil: "hangi sohbette, ne zaman, hangi satır".
// roomName/roomType/peerName yalnız "tüm sohbetlerde ara" sonucunda dolar.
data class MessageSearchDto(
    val id: String,
    @SerializedName("room_id") val roomId: String,
    @SerializedName("sender_id") val senderId: String,
    val content: String? = null,
    @SerializedName("media_kind") val mediaKind: String? = null,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("sender_name") val senderName: String? = null,
    @SerializedName("room_type") val roomType: String? = null,
    @SerializedName("room_name") val roomName: String? = null,
    @SerializedName("peer_name") val peerName: String? = null,
)
