package com.bitirmeprojesi.universitynet.data.network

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
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * messaging-service'in Retrofit arayüzü. Yollar GATEWAY üzerinden ("messaging/..." → gateway messaging'e).
 * Auth: @Header ile elle (Repository freshBearer). Üye değilse backend 403 → repo Result.failure.
 * Gönderme yalnız REST (WebSocket'ten mesaj GÖNDERİLMEZ; WS sadece canlı ALMA — sonraki adım).
 */
interface MessagingApi {

    @GET("messaging/rooms/my")
    suspend fun myRooms(@Header("Authorization") bearer: String): List<RoomDto>

    // Bir kullanıcıyla DM odası aç-veya-getir (çift başına tek oda). Zaten varsa mevcut oda döner.
    @POST("messaging/rooms/dm")
    suspend fun openDm(
        @Header("Authorization") bearer: String,
        @Body body: DmRequest,
    ): RoomDto

    // Grup kur: ad + ilk üyeler. Kurucu sunucuda otomatik "admin" üye olur.
    @POST("messaging/rooms/group")
    suspend fun createGroup(
        @Header("Authorization") bearer: String,
        @Body body: GroupRequest,
    ): RoomDto

    // Odanın üyeleri (ad + avatar + rol). Yalnız üyeler görebilir.
    @GET("messaging/rooms/{id}/members")
    suspend fun members(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
    ): List<RoomMemberDto>

    // Gruba üye ekle (yalnız grup yöneticisi) → güncel üye listesi döner.
    @POST("messaging/rooms/{id}/members")
    suspend fun addMembers(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
        @Body body: AddMembersRequest,
    ): List<RoomMemberDto>

    // Üyeyi gruptan çıkar (yalnız grup yöneticisi).
    @DELETE("messaging/rooms/{id}/members/{userId}")
    suspend fun removeMember(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
        @Path("userId") userId: String,
    ): retrofit2.Response<Unit>

    // Gruptan ayrıl (son yönetici ayrılırsa en eski üye yönetici olur; son üye ayrılırsa oda silinir).
    @POST("messaging/rooms/{id}/leave")
    suspend fun leaveRoom(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
    ): retrofit2.Response<Unit>

    // Odayı okundu işaretle (oda açılınca) → sunucudaki unread_count sıfırlanır.
    @POST("messaging/rooms/{id}/read")
    suspend fun markRead(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
    ): retrofit2.Response<Unit>

    // onlyMedia=true → yalnız medyalı mesajlar ("sohbette paylaşılan medya" galerisi, F18).
    // Ayrı uç değil aynı listenin süzülmüş hâli → yetki ve gizleme kuralları birebir aynı kalır.
    @GET("messaging/rooms/{id}/messages")
    suspend fun messages(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
        @Query("only_media") onlyMedia: Boolean? = null,
    ): List<MessageDto>

    @POST("messaging/rooms/{id}/messages")
    suspend fun send(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
        @Body body: SendMessageRequest,
    ): MessageDto

    // ── Mesaj silme (F14) ────────────────────────────────────────────────────
    // scope="me" → yalnız benim listemden düşer; scope="everyone" → herkes için silinir
    // (yalnız gönderen ya da oda yetkilisi). Sunucu varsayılanı "me" ama burada AÇIKÇA
    // gönderiliyor: kapsamın ne olduğu çağrı yerinde okunabilsin.
    @DELETE("messaging/messages/{id}")
    suspend fun deleteMessage(
        @Header("Authorization") bearer: String,
        @Path("id") messageId: String,
        @Query("scope") scope: String,
    ): retrofit2.Response<Unit>

    // ── Emoji tepkisi (F11) ──────────────────────────────────────────────────
    // Kişi başına TEK tepki: aynı uç hem koyar hem değiştirir. Dönüş = güncel özet.
    @PUT("messaging/messages/{id}/reaction")
    suspend fun setReaction(
        @Header("Authorization") bearer: String,
        @Path("id") messageId: String,
        @Body body: ReactionRequest,
    ): List<ReactionDto>

    @DELETE("messaging/messages/{id}/reaction")
    suspend fun removeReaction(
        @Header("Authorization") bearer: String,
        @Path("id") messageId: String,
    ): List<ReactionDto>

    // ── Grup adı / fotoğrafı (F13) ───────────────────────────────────────────
    // Gövde ham JSON: "gönderilmedi" ile "null gönderildi" ayrımını Gson ifade edemiyor
    // (bkz. MessagingDtos'taki not) → Repository JsonObject ile kuruyor.
    @PATCH("messaging/rooms/{id}")
    suspend fun updateRoom(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
        @Body body: okhttp3.RequestBody,
    ): RoomDto

    // ── Sessize alma (F16) ───────────────────────────────────────────────────
    @POST("messaging/rooms/{id}/mute")
    suspend fun mute(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
        @Body body: MuteRequest,
    ): RoomDto

    @DELETE("messaging/rooms/{id}/mute")
    suspend fun unmute(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
    ): RoomDto

    // ── Sabitleme (F17) ──────────────────────────────────────────────────────
    @PUT("messaging/rooms/{id}/pin")
    suspend fun pin(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
        @Body body: PinRequest,
    ): RoomDto

    @DELETE("messaging/rooms/{id}/pin")
    suspend fun unpin(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
    ): RoomDto

    // ── Arama (F12) ──────────────────────────────────────────────────────────
    // En az 2 karakter (sunucu 422 döner). Silinmiş/gizlenmiş mesajlar sonuçlara girmez.
    @GET("messaging/rooms/{id}/messages/search")
    suspend fun searchInRoom(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
        @Query("q") query: String,
    ): List<MessageSearchDto>

    // Tüm sohbetlerimde ara — yetki sunucuda JOIN ile uygulanır (yalnız üyesi olduğun odalar).
    // Bana bahsedilen mesajlar (Blok 4.1) — yanıt şekli arama sonucuyla AYNI, mobil de
    // aynı satır bileşenini kullanıyor.
    @GET("messaging/messages/mentions")
    suspend fun mentions(
        @Header("Authorization") bearer: String,
        @Query("limit") limit: Int = 50,
    ): List<MessageSearchDto>

    @GET("messaging/messages/search")
    suspend fun searchAll(
        @Header("Authorization") bearer: String,
        @Query("q") query: String,
    ): List<MessageSearchDto>
}
