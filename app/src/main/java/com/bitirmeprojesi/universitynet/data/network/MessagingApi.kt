package com.bitirmeprojesi.universitynet.data.network

import com.bitirmeprojesi.universitynet.data.network.dto.DmRequest
import com.bitirmeprojesi.universitynet.data.network.dto.MessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.RoomDto
import com.bitirmeprojesi.universitynet.data.network.dto.SendMessageRequest
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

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

    // Odayı okundu işaretle (oda açılınca) → sunucudaki unread_count sıfırlanır.
    @POST("messaging/rooms/{id}/read")
    suspend fun markRead(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
    ): retrofit2.Response<Unit>

    @GET("messaging/rooms/{id}/messages")
    suspend fun messages(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
    ): List<MessageDto>

    @POST("messaging/rooms/{id}/messages")
    suspend fun send(
        @Header("Authorization") bearer: String,
        @Path("id") roomId: String,
        @Body body: SendMessageRequest,
    ): MessageDto
}
