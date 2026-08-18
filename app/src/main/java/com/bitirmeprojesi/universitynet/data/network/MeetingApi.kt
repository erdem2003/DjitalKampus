package com.bitirmeprojesi.universitynet.data.network

import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceRowDto
import com.bitirmeprojesi.universitynet.data.network.dto.JoinResponseDto
import com.bitirmeprojesi.universitynet.data.network.dto.KickRequest
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * meeting-service Retrofit arayüzü (gateway → "meeting/...").
 *
 * Yol iki kez "meeting" içeriyor ve bu DOĞRU: gateway ilk segmenti (servis adı) atar,
 * geriye servisin kendi `/meetings` yolu kalır. `meeting/meetings/...` → `/meetings/...`.
 *
 * Yetki tamamen backend'de, kendi projeksiyonundan: dersi yalnız O DERSİN öğretmeni
 * başlatabilir, yalnız kayıtlı öğrenci katılabilir. İstemci hiçbir şey varsaymaz —
 * düğmeyi gizlese bile sunucu 403 döner.
 */
interface MeetingApi {

    /**
     * Dersi başlat. İDEMPOTENT: derste zaten açık bir toplantı varsa sunucu hata değil
     * MEVCUT toplantıyı döndürür → öğretmen düğmeye iki kez basınca kırmızı hata görmez.
     */
    @POST("meeting/meetings")
    suspend fun createMeeting(
        @Header("Authorization") bearer: String,
        @Body body: MeetingCreateRequest,
    ): MeetingDto

    /** Dersin canlı + geçmiş oturumları (en yeni önce). */
    @GET("meeting/meetings")
    suspend fun listMeetings(
        @Header("Authorization") bearer: String,
        @Query("course_id") courseId: String,
    ): List<MeetingDto>

    @GET("meeting/meetings/{id}")
    suspend fun getMeeting(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): MeetingDto

    /**
     * Katılım token'ı al. Her çağrıda yetki YENİDEN kontrol edilir — token süresi dolmadan
     * tekrar çağrılır, o an dersten çıkarılmışsan 403 alırsın.
     */
    @POST("meeting/meetings/{id}/join")
    suspend fun join(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): JoinResponseDto

    @POST("meeting/meetings/{id}/end")
    suspend fun endMeeting(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): MeetingDto

    /** Katılımcıyı odadan çıkar (yalnız dersin öğretmeni). */
    @POST("meeting/meetings/{id}/kick")
    suspend fun kick(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
        @Body body: KickRequest,
    ): Response<Unit>

    /** Otomatik yoklama listesi — yalnız öğretmen/admin görebilir (öğrenci 403 alır). */
    @GET("meeting/meetings/{id}/attendance")
    suspend fun attendance(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): List<AttendanceRowDto>
}
