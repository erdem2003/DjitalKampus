package com.bitirmeprojesi.universitynet.data.network

import com.bitirmeprojesi.universitynet.data.network.dto.AssistantMessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.ChatRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ChatResponse
import com.bitirmeprojesi.universitynet.data.network.dto.ConversationDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** assistant-service Retrofit arayüzü (gateway → "assistant/..."). Auth @Header ile elle. */
interface AssistantApi {

    /**
     * Asistana soru sor.
     *
     * DİKKAT: bu çağrı diğerlerinden UZUN sürüyor (model + araç turları, 3-15 sn).
     * OkHttp'nin varsayılan 10 sn okuma zaman aşımı buna yetmez — `NetworkModule`
     * bu yüzden `readTimeout`'u 90 sn'ye çekti.
     */
    @POST("assistant/chat")
    suspend fun chat(
        @Header("Authorization") bearer: String,
        @Body body: ChatRequest,
    ): ChatResponse

    @GET("assistant/conversations")
    suspend fun conversations(
        @Header("Authorization") bearer: String,
        @Query("limit") limit: Int = 30,
    ): List<ConversationDto>

    @GET("assistant/conversations/{id}/messages")
    suspend fun messages(
        @Header("Authorization") bearer: String,
        @Path("id") conversationId: String,
        @Query("limit") limit: Int = 100,
    ): List<AssistantMessageDto>

    @DELETE("assistant/conversations/{id}")
    suspend fun deleteConversation(
        @Header("Authorization") bearer: String,
        @Path("id") conversationId: String,
    ): Response<Unit>

    /** KVKK "unutulma hakkı": tüm asistan geçmişini siler. */
    @DELETE("assistant/conversations")
    suspend fun deleteAll(@Header("Authorization") bearer: String): Response<Unit>
}
