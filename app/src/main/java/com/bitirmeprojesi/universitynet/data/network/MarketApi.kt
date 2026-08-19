package com.bitirmeprojesi.universitynet.data.network

import com.bitirmeprojesi.universitynet.data.network.dto.CategoryDto
import com.bitirmeprojesi.universitynet.data.network.dto.CreateListingRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ListingDto
import com.bitirmeprojesi.universitynet.data.network.dto.ListingPageDto
import com.bitirmeprojesi.universitynet.data.network.dto.ReportDto
import com.bitirmeprojesi.universitynet.data.network.dto.ReportRequest
import com.bitirmeprojesi.universitynet.data.network.dto.StatusUpdateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.UpdateListingRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** market-service Retrofit arayüzü (gateway → "market/..."). Auth @Header ile elle. */
interface MarketApi {

    @GET("market/categories")
    suspend fun categories(@Header("Authorization") bearer: String): List<CategoryDto>

    /**
     * İlan listesi — keyset sayfalama.
     * `courseIds` "derslerime uygun ilanlar" için: mobil kendi ders id'lerini geçiyor
     * (backend academic'e sormuyor; ilanlar zaten herkese açık).
     */
    @GET("market/listings")
    suspend fun listings(
        @Header("Authorization") bearer: String,
        @Query("limit") limit: Int = 20,
        @Query("cursor") cursor: String? = null,
        @Query("category_id") categoryId: Int? = null,
        @Query("course_id") courseId: String? = null,
        @Query("course_ids") courseIds: List<String>? = null,
        @Query("q") q: String? = null,
        @Query("min_price") minPrice: Long? = null,
        @Query("max_price") maxPrice: Long? = null,
        @Query("favorites") favorites: Boolean? = null,
    ): ListingPageDto

    @GET("market/listings/mine")
    suspend fun myListings(
        @Header("Authorization") bearer: String,
        @Query("status") status: String = "active",
        @Query("limit") limit: Int = 20,
        @Query("cursor") cursor: String? = null,
    ): ListingPageDto

    @GET("market/listings/{id}")
    suspend fun listing(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): ListingDto

    @POST("market/listings")
    suspend fun create(
        @Header("Authorization") bearer: String,
        @Body body: CreateListingRequest,
    ): ListingDto

    @PATCH("market/listings/{id}")
    suspend fun update(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
        @Body body: UpdateListingRequest,
    ): ListingDto

    @PATCH("market/listings/{id}/status")
    suspend fun setStatus(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
        @Body body: StatusUpdateRequest,
    ): Response<Unit>

    @POST("market/listings/{id}/republish")
    suspend fun republish(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): Response<Unit>

    @PUT("market/listings/{id}/favorite")
    suspend fun addFavorite(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): Response<Unit>

    @DELETE("market/listings/{id}/favorite")
    suspend fun removeFavorite(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): Response<Unit>

    @POST("market/listings/{id}/report")
    suspend fun report(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
        @Body body: ReportRequest,
    ): Response<Unit>

    @GET("market/admin/reports")
    suspend fun reports(@Header("Authorization") bearer: String): List<ReportDto>

    @DELETE("market/admin/listings/{id}")
    suspend fun adminRemove(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): Response<Unit>
}
