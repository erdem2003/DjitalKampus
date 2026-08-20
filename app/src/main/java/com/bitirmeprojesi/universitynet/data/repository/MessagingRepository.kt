package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.MessagingApi
import com.bitirmeprojesi.universitynet.data.network.RealtimeApi
import com.bitirmeprojesi.universitynet.data.network.dto.AddMembersRequest
import com.bitirmeprojesi.universitynet.data.network.dto.DmRequest
import com.bitirmeprojesi.universitynet.data.network.dto.GroupRequest
import com.bitirmeprojesi.universitynet.data.network.dto.MessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.MessageSearchDto
import com.bitirmeprojesi.universitynet.data.network.dto.MuteRequest
import com.bitirmeprojesi.universitynet.data.network.dto.PinRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ReactionDto
import com.bitirmeprojesi.universitynet.data.network.dto.ReactionRequest
import com.bitirmeprojesi.universitynet.data.network.dto.RoomDto
import com.bitirmeprojesi.universitynet.data.network.dto.RoomMemberDto
import com.bitirmeprojesi.universitynet.data.network.dto.SendMessageRequest
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

/**
 * messaging-service ile ViewModel arasındaki katman. Result döner (başarı/hata).
 * Taze token için AuthRepository.freshBearer() → refresh mantığı tek yerde (kopya yok).
 * DTO'yu doğrudan döndürür (ekstra domain modeli gereksiz — sohbet ekranı DTO'yu kullanır).
 */
@Singleton
class MessagingRepository @Inject constructor(
    private val api: MessagingApi,
    private val realtimeApi: RealtimeApi,
    private val authRepository: AuthRepository,
) {

    /** Kullanıcının üye olduğu odalar (sohbetlerim). */
    suspend fun myRooms(): Result<List<RoomDto>> = call { api.myRooms(it) }

    /** Bir kullanıcıyla DM odası aç-veya-getir (çift başına tek oda; idempotent). */
    suspend fun openDm(peerId: String): Result<RoomDto> = call { api.openDm(it, DmRequest(peerId)) }

    /** Grup kur (ad + ilk üyeler). Kurucu sunucuda otomatik yönetici olur. */
    suspend fun createGroup(name: String, memberIds: List<String>): Result<RoomDto> =
        call { api.createGroup(it, GroupRequest(name, memberIds)) }

    /** Odanın üyeleri (grup ekranı). Üye değilse 403 → Result.failure. */
    suspend fun members(roomId: String): Result<List<RoomMemberDto>> = call { api.members(it, roomId) }

    /** Gruba üye ekle (yalnız yönetici) → güncel üye listesi. */
    suspend fun addMembers(roomId: String, userIds: List<String>): Result<List<RoomMemberDto>> =
        call { api.addMembers(it, roomId, AddMembersRequest(userIds)) }

    /** Üyeyi gruptan çıkar (yalnız yönetici). */
    suspend fun removeMember(roomId: String, userId: String): Result<Unit> =
        call { api.removeMember(it, roomId, userId); Unit }

    /** Gruptan ayrıl (son üye ayrılırsa oda sunucuda silinir). */
    suspend fun leaveRoom(roomId: String): Result<Unit> = call { api.leaveRoom(it, roomId); Unit }

    /** Oda geçmişi (eskiden yeniye). Üye değilse 403 → Result.failure.
     *  onlyMedia=true → yalnız medyalı mesajlar (F18 galerisi). */
    suspend fun messages(roomId: String, onlyMedia: Boolean = false): Result<List<MessageDto>> =
        call { api.messages(it, roomId, if (onlyMedia) true else null) }

    /** Mesaj gönder (metin ve/veya medya). Kalıcı DB + backend canlı pub/sub yayınlar. Üye değilse 403.
     *  replyToId (F10) aynı odada olmalı; mentionIds (F20) odada olmayanları sunucu eler. */
    suspend fun send(
        roomId: String,
        content: String? = null,
        mediaId: String? = null,
        mediaKind: String? = null,
        replyToId: String? = null,
        mentionIds: List<String>? = null,
    ): Result<MessageDto> =
        call {
            api.send(it, roomId, SendMessageRequest(
                content, mediaId, mediaKind, replyToId, mentionIds?.takeIf { m -> m.isNotEmpty() },
            ))
        }

    // ── Mesaj silme (F14) ────────────────────────────────────────────────────
    /** "Benden sil": yalnız kendi listemden düşer, karşı taraf görmeye devam eder. */
    suspend fun hideMessage(messageId: String): Result<Unit> =
        call { api.deleteMessage(it, messageId, "me"); Unit }

    /** "Herkesten sil": içerik herkes için gider. Yetkin yoksa 403 → Result.failure. */
    suspend fun deleteMessageForAll(messageId: String): Result<Unit> =
        call { api.deleteMessage(it, messageId, "everyone"); Unit }

    // ── Emoji tepkisi (F11) ──────────────────────────────────────────────────
    /** Tepki koy ya da değiştir (kişi başına tek). Dönüş: mesajın güncel tepki özeti. */
    suspend fun setReaction(messageId: String, emoji: String): Result<List<ReactionDto>> =
        call { api.setReaction(it, messageId, ReactionRequest(emoji)) }

    /** Kendi tepkini kaldır (yoksa da başarılı). */
    suspend fun removeReaction(messageId: String): Result<List<ReactionDto>> =
        call { api.removeReaction(it, messageId) }

    // ── Grup adı / fotoğrafı (F13) ───────────────────────────────────────────
    /**
     * Grubu güncelle. Gövde ELLE kuruluyor çünkü sunucu iki durumu ayırıyor:
     *   alan yok            → o alana dokunma
     *   "avatar_media_id": null → fotoğrafı KALDIR
     * Gson bu ayrımı ifade edemiyor (null alanları atlar, JsonNull koysak bile atlar) →
     * JsonObject.toString() null'ları yazdığı için gövde ham JSON olarak gönderiliyor.
     * Ad kaçışları (tırnak, ters bölü) da böylece Gson tarafından doğru yapılır.
     *
     * @param clearAvatar true ise fotoğraf kaldırılır (avatarMediaId yok sayılır).
     */
    suspend fun updateRoom(
        roomId: String,
        name: String? = null,
        avatarMediaId: String? = null,
        clearAvatar: Boolean = false,
    ): Result<RoomDto> = call { bearer ->
        val govde = JsonObject().apply {
            name?.let { addProperty("name", it) }
            when {
                clearAvatar -> add("avatar_media_id", JsonNull.INSTANCE)
                avatarMediaId != null -> addProperty("avatar_media_id", avatarMediaId)
            }
        }
        api.updateRoom(bearer, roomId, govde.toString().toRequestBody(JSON_MEDIA))
    }

    // ── Sessize alma (F16) ───────────────────────────────────────────────────
    /** Sohbeti sessize al. until=null → süresiz. Sessizlik yalnız PUSH'u keser. */
    suspend fun mute(roomId: String, until: String? = null): Result<RoomDto> =
        call { api.mute(it, roomId, MuteRequest(until)) }

    suspend fun unmute(roomId: String): Result<RoomDto> = call { api.unmute(it, roomId) }

    // ── Sabitleme (F17) ──────────────────────────────────────────────────────
    /** Odaya mesaj sabitle (oda başına tek). Yetkin yoksa 403. */
    suspend fun pin(roomId: String, messageId: String): Result<RoomDto> =
        call { api.pin(it, roomId, PinRequest(messageId)) }

    suspend fun unpin(roomId: String): Result<RoomDto> = call { api.unpin(it, roomId) }

    // ── Arama (F12) ──────────────────────────────────────────────────────────
    /** Tek sohbetin içinde ara (en az 2 karakter — sunucu daha kısasını 422 ile reddeder). */
    suspend fun searchInRoom(roomId: String, query: String): Result<List<MessageSearchDto>> =
        call { api.searchInRoom(it, roomId, query) }

    /** Tüm sohbetlerimde ara. Yetki sunucuda uygulanır (üyesi olmadığın oda sonuçlara girmez). */
    /** Bana bahsedilen mesajlar (yeniden eskiye). Yetki sunucuda: yalnız üyesi olduğum odalar. */
    suspend fun mentions(): Result<List<MessageSearchDto>> = call { api.mentions(it) }

    suspend fun searchAll(query: String): Result<List<MessageSearchDto>> =
        call { api.searchAll(it, query) }

    private suspend fun <T> call(block: suspend (bearer: String) -> T): Result<T> = runCatching {
        block(authRepository.freshBearer())
    }

    /** Odayı okundu işaretle (oda açılınca). Hata kritik değil — rozet bir sonraki yenilemede düzelir. */
    suspend fun markRead(roomId: String): Result<Unit> = runCatching {
        api.markRead(authRepository.freshBearer(), roomId)
        Unit
    }

    /** Kimler çevrimiçi (açılış durumu). Hata kritik değil → boş harita (nokta görünmez). */
    suspend fun presence(userIds: List<String>): Map<String, Boolean> =
        if (userIds.isEmpty()) emptyMap()
        else runCatching {
            realtimeApi.presence(authRepository.freshBearer(), userIds.joinToString(","))
        }.getOrDefault(emptyMap())

    /** En son ne zaman çevrimiçiydi (F22) — çevrimdışı kişilerde "bugün 14:32'de görüldü" için.
     *  Presence'ın tamamlayıcısı; hata kritik değil → boş harita (satır hiç yazılmaz). */
    suspend fun lastSeen(userIds: List<String>): Map<String, String?> =
        if (userIds.isEmpty()) emptyMap()
        else runCatching {
            realtimeApi.lastSeen(authRepository.freshBearer(), userIds.joinToString(","))
        }.getOrDefault(emptyMap())
}
