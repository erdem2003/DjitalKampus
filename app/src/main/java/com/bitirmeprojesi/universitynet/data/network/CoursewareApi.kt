package com.bitirmeprojesi.universitynet.data.network

import com.bitirmeprojesi.universitynet.data.network.dto.AssignmentCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.AssignmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceQrDto
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceRecordDto
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceRosterDto
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceLimitRequest
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceScanRequest
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceScanResultDto
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceSessionDto
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceSessionOpenRequest
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceSettingsDto
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceSummaryDto
import com.bitirmeprojesi.universitynet.data.network.dto.MyAttendanceDto
import com.bitirmeprojesi.universitynet.data.network.dto.MyAttendanceSummaryDto
import com.bitirmeprojesi.universitynet.data.network.dto.GradeSummaryDto
import com.bitirmeprojesi.universitynet.data.network.dto.GradeUpdateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.MyGradeSummaryDto
import com.bitirmeprojesi.universitynet.data.network.dto.MaterialCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ReviewCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ReviewDurumDto
import com.bitirmeprojesi.universitynet.data.network.dto.ReviewOzetDto
import com.bitirmeprojesi.universitynet.data.network.dto.MaterialDto
import com.bitirmeprojesi.universitynet.data.network.dto.SubmissionCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.SubmissionRowDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * courseware-service Retrofit arayüzü (gateway → "courseware/..."). Auth @Header ile elle (freshBearer).
 * Yetki backend'de projeksiyondan: öğretmen kendi dersinde yönetir, kayıtlı öğrenci görür + teslim eder.
 */
interface CoursewareApi {

    // Materyal
    @GET("courseware/courses/{courseId}/materials")
    suspend fun listMaterials(@Header("Authorization") bearer: String, @Path("courseId") courseId: String): List<MaterialDto>

    @POST("courseware/courses/{courseId}/materials")
    suspend fun createMaterial(@Header("Authorization") bearer: String, @Path("courseId") courseId: String, @Body body: MaterialCreateRequest): MaterialDto

    @DELETE("courseware/materials/{id}")
    suspend fun deleteMaterial(@Header("Authorization") bearer: String, @Path("id") id: String): Response<Unit>

    // Ödev
    @GET("courseware/courses/{courseId}/assignments")
    suspend fun listAssignments(@Header("Authorization") bearer: String, @Path("courseId") courseId: String): List<AssignmentDto>

    @POST("courseware/courses/{courseId}/assignments")
    suspend fun createAssignment(@Header("Authorization") bearer: String, @Path("courseId") courseId: String, @Body body: AssignmentCreateRequest): AssignmentDto

    @DELETE("courseware/assignments/{id}")
    suspend fun deleteAssignment(@Header("Authorization") bearer: String, @Path("id") id: String): Response<Unit>

    // Teslim
    @POST("courseware/assignments/{id}/submit")
    suspend fun submit(@Header("Authorization") bearer: String, @Path("id") id: String, @Body body: SubmissionCreateRequest): SubmissionRowDto

    @GET("courseware/assignments/{id}/submissions")
    suspend fun listSubmissions(@Header("Authorization") bearer: String, @Path("id") id: String): List<SubmissionRowDto>

    // Not defteri (Blok 9) — not yazma yalnız dersin öğretmeni; öğrenci YALNIZ kendi
    // kartını çekebiliyor (`/grades/my` uçunda kimlik parametresi HİÇ YOK).
    @PUT("courseware/assignments/{assignmentId}/submissions/{studentId}/grade")
    suspend fun notVer(
        @Header("Authorization") bearer: String,
        @Path("assignmentId") assignmentId: String,
        @Path("studentId") studentId: String,
        @Body body: GradeUpdateRequest,
    ): SubmissionRowDto

    @GET("courseware/courses/{courseId}/grades/summary")
    suspend fun notOzeti(@Header("Authorization") bearer: String,
                         @Path("courseId") courseId: String): GradeSummaryDto

    @GET("courseware/courses/{courseId}/grades/my")
    suspend fun kendiNotlarim(@Header("Authorization") bearer: String,
                              @Path("courseId") courseId: String): MyGradeSummaryDto

    // QR Yoklama — öğretmen açar/yönetir, öğrenci tarar
    @GET("courseware/courses/{courseId}/attendance/sessions")
    suspend fun listAttendanceSessions(@Header("Authorization") bearer: String, @Path("courseId") courseId: String): List<AttendanceSessionDto>

    @POST("courseware/courses/{courseId}/attendance/sessions")
    suspend fun openAttendanceSession(@Header("Authorization") bearer: String, @Path("courseId") courseId: String, @Body body: AttendanceSessionOpenRequest): AttendanceSessionDto

    @POST("courseware/attendance/sessions/{id}/close")
    suspend fun closeAttendanceSession(@Header("Authorization") bearer: String, @Path("id") id: String): AttendanceSessionDto

    @GET("courseware/attendance/sessions/{id}/qr")
    suspend fun attendanceQr(@Header("Authorization") bearer: String, @Path("id") id: String): AttendanceQrDto

    @GET("courseware/attendance/sessions/{id}/records")
    suspend fun attendanceRecords(@Header("Authorization") bearer: String, @Path("id") id: String): List<AttendanceRecordDto>

    @GET("courseware/attendance/sessions/{id}/roster")
    suspend fun sessionRoster(@Header("Authorization") bearer: String, @Path("id") id: String): List<AttendanceRosterDto>

    @POST("courseware/attendance/scan")
    suspend fun scanAttendance(@Header("Authorization") bearer: String, @Body body: AttendanceScanRequest): AttendanceScanResultDto

    @GET("courseware/courses/{courseId}/attendance/my")
    suspend fun myAttendance(@Header("Authorization") bearer: String, @Path("courseId") courseId: String): List<MyAttendanceDto>

    // Devamsızlık paneli — öğretmen ders tablosunu, öğrenci kendi özetini görür.
    @GET("courseware/courses/{courseId}/attendance/summary")
    suspend fun attendanceSummary(@Header("Authorization") bearer: String, @Path("courseId") courseId: String): AttendanceSummaryDto

    @GET("courseware/courses/{courseId}/attendance/my/summary")
    suspend fun myAttendanceSummary(@Header("Authorization") bearer: String, @Path("courseId") courseId: String): MyAttendanceSummaryDto

    @GET("courseware/courses/{courseId}/attendance/settings")
    suspend fun attendanceSettings(@Header("Authorization") bearer: String, @Path("courseId") courseId: String): AttendanceSettingsDto

    @PUT("courseware/courses/{courseId}/attendance/settings")
    suspend fun setAttendanceLimit(@Header("Authorization") bearer: String, @Path("courseId") courseId: String, @Body body: AttendanceLimitRequest): AttendanceSettingsDto

    // Anonim ders değerlendirme (Blok 7)
    @POST("courseware/courses/{courseId}/reviews")
    suspend fun degerlendir(
        @Header("Authorization") bearer: String,
        @Path("courseId") courseId: String,
        @Body body: ReviewCreateRequest,
    ): Response<Unit>

    @GET("courseware/courses/{courseId}/reviews/me")
    suspend fun degerlendirmeDurumu(@Header("Authorization") bearer: String,
                                    @Path("courseId") courseId: String): ReviewDurumDto

    @GET("courseware/courses/{courseId}/reviews/summary")
    suspend fun degerlendirmeOzeti(@Header("Authorization") bearer: String,
                                   @Path("courseId") courseId: String): ReviewOzetDto
}
