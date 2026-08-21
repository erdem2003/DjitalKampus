package com.bitirmeprojesi.universitynet.data.network

import com.bitirmeprojesi.universitynet.data.network.dto.CreateFeedItemRequest
import com.bitirmeprojesi.universitynet.data.network.dto.FeedItemDto
import com.bitirmeprojesi.universitynet.data.network.dto.VoteRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * feed-service Retrofit arayüzü (gateway → "feed/items..."). Auth @Header ile elle (freshBearer).
 * Listeleme: rol token'dan (backend); öğrenci kendi class_year + department_id'sini query ile geçer.
 */
interface FeedApi {

    @GET("feed/items")
    suspend fun list(
        @Header("Authorization") bearer: String,
        @Query("class_year") classYear: Int? = null,
        @Query("department_id") departmentId: String? = null,
        @Query("faculty_id") facultyId: String? = null,
    ): List<FeedItemDto>

    @POST("feed/items")
    suspend fun create(
        @Header("Authorization") bearer: String,
        @Body body: CreateFeedItemRequest,
    ): FeedItemDto

    @POST("feed/items/{id}/vote")
    suspend fun vote(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
        @Body body: VoteRequest,
    ): FeedItemDto

    @DELETE("feed/items/{id}")
    suspend fun delete(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): Response<Unit>

    // Süresi geçmiş içerikler — YALNIZ admin. Arşiv: akıştan düşmüş ama silinmemiş öğeler.
    @GET("feed/items/expired")
    suspend fun listExpired(@Header("Authorization") bearer: String): List<FeedItemDto>
}
