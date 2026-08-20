package com.bitirmeprojesi.universitynet.data.network

import com.bitirmeprojesi.universitynet.data.network.dto.DeviceTokenRequest
import com.bitirmeprojesi.universitynet.data.network.dto.NotificationDto
import com.bitirmeprojesi.universitynet.data.network.dto.NotificationStatsDto
import com.bitirmeprojesi.universitynet.data.network.dto.PreferenceUpdateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.PreferencesDto
import com.bitirmeprojesi.universitynet.data.network.dto.UnreadCountDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * notification-service Retrofit arayüzü (gateway → "notification/..."). Auth @Header ile elle.
 * Cihaz token: login sonrası kaydet, logout'ta sil. Bildirim: liste/sayaç/okundu.
 */
interface NotificationApi {

    // DELETE gövdeli → @HTTP(hasBody=true) (Retrofit @DELETE gövdeye izin vermez).
    @POST("notification/devices/token")
    suspend fun registerDevice(
        @Header("Authorization") bearer: String,
        @Body body: DeviceTokenRequest,
    ): Response<Unit>

    @HTTP(method = "DELETE", path = "notification/devices/token", hasBody = true)
    suspend fun deleteDevice(
        @Header("Authorization") bearer: String,
        @Body body: DeviceTokenRequest,
    ): Response<Unit>

    @GET("notification/notifications")
    suspend fun list(
        @Header("Authorization") bearer: String,
        @Query("limit") limit: Int = 50,
    ): List<NotificationDto>

    @GET("notification/notifications/unread-count")
    suspend fun unreadCount(@Header("Authorization") bearer: String): UnreadCountDto

    @POST("notification/notifications/read-all")
    suspend fun readAll(@Header("Authorization") bearer: String): Response<Unit>

    @POST("notification/notifications/{id}/read")
    suspend fun readOne(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): Response<Unit>

    // Bildirim tercihleri (Blok 4): tür bazlı PUSH açık/kapalı. Zil listesi etkilenmez.
    @GET("notification/preferences")
    suspend fun preferences(@Header("Authorization") bearer: String): PreferencesDto

    @PUT("notification/preferences")
    suspend fun setPreference(
        @Header("Authorization") bearer: String,
        @Body body: PreferenceUpdateRequest,
    ): PreferencesDto

    // Bildirim sağlığı (Blok 3+): üretim + tür kırılımı + KAÇ KULLANICI push alabiliyor.
    @GET("notification/admin/stats")
    suspend fun adminStats(
        @Header("Authorization") bearer: String,
        @Query("gun") gun: Int = 30,
    ): NotificationStatsDto
}
