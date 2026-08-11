package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.MessagingApi
import com.bitirmeprojesi.universitynet.data.network.RealtimeApi
import com.bitirmeprojesi.universitynet.data.network.dto.AddMembersRequest
import com.bitirmeprojesi.universitynet.data.network.dto.DmRequest
import com.bitirmeprojesi.universitynet.data.network.dto.GroupRequest
import com.bitirmeprojesi.universitynet.data.network.dto.MessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.RoomDto
import com.bitirmeprojesi.universitynet.data.network.dto.RoomMemberDto
import com.bitirmeprojesi.universitynet.data.network.dto.SendMessageRequest
import javax.inject.Inject
import javax.inject.Singleton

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

    /** Oda geçmişi (eskiden yeniye). Üye değilse 403 → Result.failure. */
    suspend fun messages(roomId: String): Result<List<MessageDto>> = call { api.messages(it, roomId) }

    /** Mesaj gönder (metin ve/veya medya). Kalıcı DB + backend canlı pub/sub yayınlar. Üye değilse 403. */
    suspend fun send(
        roomId: String,
        content: String? = null,
        mediaId: String? = null,
        mediaKind: String? = null,
    ): Result<MessageDto> =
        call { api.send(it, roomId, SendMessageRequest(content, mediaId, mediaKind)) }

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
}
