package com.bitirmeprojesi.universitynet.data.network

import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceRowDto
import com.bitirmeprojesi.universitynet.data.network.dto.JoinResponseDto
import com.bitirmeprojesi.universitynet.data.network.dto.KickRequest
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.CallCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingDto
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingStatsDto
import com.bitirmeprojesi.universitynet.data.network.dto.SummaryDto
import com.bitirmeprojesi.universitynet.data.network.dto.SummaryUpdateRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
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

    /**
     * DM/grup aramasını başlatır.
     *
     * İDEMPOTENT ve bu, grup aramasına KATILMANIN da yolu: odada süren arama varsa
     * sunucu yeni oda açmaz, mevcut aramayı döndürür. İkinci kişi "ara"ya bastığında
     * aynı odaya girer — WhatsApp'ta grup araması böyle çalışır.
     *
     * Yol `meeting/calls` (ders için olan `meeting/meetings` DEĞİL): arama bir ders
     * toplantısının altı değil, kardeş bir kavram.
     */
    @POST("meeting/calls")
    suspend fun createCall(
        @Header("Authorization") bearer: String,
        @Body body: CallCreateRequest,
    ): MeetingDto

    /**
     * Gelen aramayı REDDET — çalan ekrandaki kırmızı düğme.
     *
     * `end` DEĞİL, ayrı bir uç: `end` aramayı HERKES için kapatıyor. Reddetme ikili
     * aramada aynı sonucu verir ama GRUPTA yalnız reddedenin zilini susturur, arama
     * diğerleri için sürer. Kararı sunucu veriyor (oda tipini o biliyor), istemci
     * yalnız "reddettim" diyor.
     *
     * Gövde yok, yanıt 204. İdempotent: bildirimden ve ekrandan iki kez reddetmek hata değil.
     */
    @POST("meeting/calls/{id}/reject")
    suspend fun rejectCall(
        @Header("Authorization") bearer: String,
        @Path("id") meetingId: String,
    ): Response<Unit>

    /**
     * Bu odada arama sürüyor mu? Sohbet başlığındaki "Aramaya katıl" şeridi için.
     * Arama yoksa gövde `null` gelir (404 DEĞİL) — "arama yok" normal bir durum.
     */
    @GET("meeting/calls/active")
    suspend fun activeCall(
        @Header("Authorization") bearer: String,
        @Query("room_id") roomId: String,
    ): Response<MeetingDto>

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

    /**
     * Ders özeti. AYNI UÇ, role göre farklı davranır: öğretmen taslağı da görür,
     * öğrenci yalnız onaylanmışı. Süzgeç sunucuda (SQL'in içinde) — istemci
     * "ben öğrenciyim, taslak istemem" demek zorunda değil, diyemez de.
     *
     * Özet yoksa ya da öğrenci için henüz onaylanmamışsa 404 döner; repository bunu
     * hataya değil `null`'a çeviriyor.
     */
    @GET("meeting/meetings/{id}/summary")
    suspend fun summary(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): SummaryDto

    /**
     * Öğretmenin düzeltmesi. Onay kapısının asıl anlamı burada: öğretmen yalnız
     * "evet/hayır" demiyor, metni düzeltiyor da (transkripsiyon hataları özete
     * sadakatle taşınıyor — "Whisper" yerine "WeSpray" gibi).
     *
     * YAYINLANMIŞ özet düzenlenemez → 400. Öğrenci onu çoktan okumuş olabilir.
     */
    @PATCH("meeting/meetings/{id}/summary")
    suspend fun updateSummary(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
        @Body body: SummaryUpdateRequest,
    ): SummaryDto

    /**
     * Özeti öğrencilere açar ve bildirim zincirini tetikler.
     * İki kez basılırsa 400 döner ve İKİNCİ BİLDİRİM GİTMEZ (sunucuda koşullu UPDATE).
     */
    @POST("meeting/meetings/{id}/summary/approve")
    suspend fun approveSummary(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): SummaryDto

    /** Otomatik yoklama listesi — yalnız öğretmen/admin görebilir (öğrenci 403 alır). */
    @GET("meeting/meetings/{id}/attendance")
    suspend fun attendance(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): List<AttendanceRowDto>

    // Canlı ders altyapısının sağlığı (Blok 3+): webhook · transkript · özet · kayıt.
    @GET("meeting/admin/stats")
    suspend fun adminStats(@Header("Authorization") bearer: String): MeetingStatsDto
}
