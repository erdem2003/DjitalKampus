package com.bitirmeprojesi.universitynet.data.network

import com.bitirmeprojesi.universitynet.data.network.dto.BulkResultDto
import com.bitirmeprojesi.universitynet.data.network.dto.BulkUserIdsRequest
import com.bitirmeprojesi.universitynet.data.network.dto.CourseCreate
import com.bitirmeprojesi.universitynet.data.network.dto.CourseDto
import com.bitirmeprojesi.universitynet.data.network.dto.CourseTeacherCreate
import com.bitirmeprojesi.universitynet.data.network.dto.CourseTeacherDto
import com.bitirmeprojesi.universitynet.data.network.dto.CourseUpdate
import com.bitirmeprojesi.universitynet.data.network.dto.DepartmentCreate
import com.bitirmeprojesi.universitynet.data.network.dto.DepartmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.DepartmentUpdate
import com.bitirmeprojesi.universitynet.data.network.dto.AdminStudentDto
import com.bitirmeprojesi.universitynet.data.network.dto.OrtakBoslukDto
import com.bitirmeprojesi.universitynet.data.network.dto.OrtakBoslukRequest
import com.bitirmeprojesi.universitynet.data.network.dto.CourseRosterDto
import com.bitirmeprojesi.universitynet.data.network.dto.DirectoryProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.EnrollmentCreate
import com.bitirmeprojesi.universitynet.data.network.dto.EnrollmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.FacultyCreate
import com.bitirmeprojesi.universitynet.data.network.dto.FacultyDto
import com.bitirmeprojesi.universitynet.data.network.dto.FacultyUpdate
import com.bitirmeprojesi.universitynet.data.network.dto.MyCourseDto
import com.bitirmeprojesi.universitynet.data.network.dto.MyScheduleDto
import com.bitirmeprojesi.universitynet.data.network.dto.ScheduleSlotCreate
import com.bitirmeprojesi.universitynet.data.network.dto.ScheduleSlotDto
import com.bitirmeprojesi.universitynet.data.network.dto.ScheduleSlotUpdate
import com.bitirmeprojesi.universitynet.data.network.dto.StatsDto
import com.bitirmeprojesi.universitynet.data.network.dto.StudentProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.StudentProfileUpsert
import com.bitirmeprojesi.universitynet.data.network.dto.TeacherProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.TeacherProfileUpsert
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

/**
 * academic-service'in Retrofit arayüzü. Yollar GATEWAY üzerinden ("academic/..." → gateway academic'e iletir).
 * Auth: Interceptor YOK — token'ı @Header ile ELLE veriyoruz (Repository freshBearer() ile geçer).
 * Yazma uçları backend'de require_admin; okuma uçları girişli kullanıcı. 204 dönenler → Response<Unit>.
 */
interface AcademicApi {

    // ── İstatistik ────────────────────────────────────────────────────────────
    @GET("academic/stats")
    suspend fun stats(@Header("Authorization") bearer: String): StatsDto

    // Token'daki kullanıcının dersleri (öğrenci=kayıtlı, öğretmen=atalı; admin=boş).
    @GET("academic/courses/my")
    suspend fun myCourses(@Header("Authorization") bearer: String): List<MyCourseDto>

    // Kim hangi bölümde (Keşfet ekranı). identity /users/directory ile user_id'den birleşir.
    @GET("academic/directory")
    suspend fun directory(@Header("Authorization") bearer: String): List<DirectoryProfileDto>

    // ── Ders programı ─────────────────────────────────────────────────────────
    // Kullanıcının haftalık programı (öğrenci=kayıtlı dersleri, öğretmen=verdiği dersler).
    @GET("academic/schedule/my")
    suspend fun mySchedule(@Header("Authorization") bearer: String): List<MyScheduleDto>

    @GET("academic/courses/{id}/schedule")
    suspend fun listSchedule(
        @Header("Authorization") bearer: String,
        @Path("id") courseId: String,
    ): List<ScheduleSlotDto>

    // Yazma: admin YA DA bu dersin öğretmeni (backend karar verir; değilse 403).
    @POST("academic/courses/{id}/schedule")
    suspend fun createSlot(
        @Header("Authorization") bearer: String,
        @Path("id") courseId: String,
        @Body body: ScheduleSlotCreate,
    ): ScheduleSlotDto

    @PATCH("academic/courses/{id}/schedule/{slotId}")
    suspend fun updateSlot(
        @Header("Authorization") bearer: String,
        @Path("id") courseId: String,
        @Path("slotId") slotId: String,
        @Body body: ScheduleSlotUpdate,
    ): ScheduleSlotDto

    @DELETE("academic/courses/{id}/schedule/{slotId}")
    suspend fun deleteSlot(
        @Header("Authorization") bearer: String,
        @Path("id") courseId: String,
        @Path("slotId") slotId: String,
    ): Response<Unit>

    // ── Fakülte ─────────────────────────────────────────────────────────────
    @GET("academic/faculties")
    suspend fun listFaculties(@Header("Authorization") bearer: String): List<FacultyDto>

    @POST("academic/faculties")
    suspend fun createFaculty(
        @Header("Authorization") bearer: String,
        @Body body: FacultyCreate,
    ): FacultyDto

    @PATCH("academic/faculties/{id}")
    suspend fun updateFaculty(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
        @Body body: FacultyUpdate,
    ): FacultyDto

    @DELETE("academic/faculties/{id}")
    suspend fun deleteFaculty(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): Response<Unit>

    // ── Bölüm ──────────────────────────────────────────────────────────────
    // ?faculty_id= verilirse yalnız o fakültenin bölümleri.
    @GET("academic/departments")
    suspend fun listDepartments(
        @Header("Authorization") bearer: String,
        @Query("faculty_id") facultyId: String? = null,
    ): List<DepartmentDto>

    @POST("academic/departments")
    suspend fun createDepartment(
        @Header("Authorization") bearer: String,
        @Body body: DepartmentCreate,
    ): DepartmentDto

    @PATCH("academic/departments/{id}")
    suspend fun updateDepartment(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
        @Body body: DepartmentUpdate,
    ): DepartmentDto

    @DELETE("academic/departments/{id}")
    suspend fun deleteDepartment(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): Response<Unit>

    // ── Ders ───────────────────────────────────────────────────────────────
    // ?department_id= verilirse yalnız o bölümün dersleri.
    @GET("academic/courses")
    suspend fun listCourses(
        @Header("Authorization") bearer: String,
        @Query("department_id") departmentId: String? = null,
    ): List<CourseDto>

    @POST("academic/courses")
    suspend fun createCourse(
        @Header("Authorization") bearer: String,
        @Body body: CourseCreate,
    ): CourseDto

    @PATCH("academic/courses/{id}")
    suspend fun updateCourse(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
        @Body body: CourseUpdate,
    ): CourseDto

    @DELETE("academic/courses/{id}")
    suspend fun deleteCourse(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): Response<Unit>

    // ── Derse öğretmen atama (N:M) ─────────────────────────────────────────
    @GET("academic/courses/{id}/teachers")
    suspend fun listCourseTeachers(
        @Header("Authorization") bearer: String,
        @Path("id") courseId: String,
    ): List<CourseTeacherDto>

    @POST("academic/courses/{id}/teachers")
    suspend fun assignTeacher(
        @Header("Authorization") bearer: String,
        @Path("id") courseId: String,
        @Body body: CourseTeacherCreate,
    ): CourseTeacherDto

    // Toplu atama: süzgeçle seçilen herkes TEK istekte. Zaten atalı olanlar sessizce atlanır.
    @POST("academic/courses/{id}/teachers/bulk")
    suspend fun assignTeachersBulk(
        @Header("Authorization") bearer: String,
        @Path("id") courseId: String,
        @Body body: BulkUserIdsRequest,
    ): BulkResultDto

    @DELETE("academic/courses/{id}/teachers/{teacherId}")
    suspend fun unassignTeacher(
        @Header("Authorization") bearer: String,
        @Path("id") courseId: String,
        @Path("teacherId") teacherId: String,
    ): Response<Unit>

    // Ortak boş saat (Blok 5): grup buluşması için kesişen boşluklar.
    // Yanıt kimsenin ders programını taşımaz — yalnız aralıklar.
    @POST("academic/schedule/ortak-bosluk")
    suspend fun ortakBosluk(
        @Header("Authorization") bearer: String,
        @Body body: OrtakBoslukRequest,
    ): OrtakBoslukDto

    // Admin panosu: TÜM öğrenci profilleri (numara dahil). /directory'ye konulamazdı —
    // orası girişli herkese açık, numara herkese açılırdı (KVKK).
    @GET("academic/admin/students")
    suspend fun adminStudents(@Header("Authorization") bearer: String): List<AdminStudentDto>

    // Yoklama listesi: dersin öğrencileri + öğrenci numarası (yalnız dersin öğretmeni/admin)
    @GET("academic/courses/{id}/roster")
    suspend fun courseRoster(
        @Header("Authorization") bearer: String,
        @Path("id") courseId: String,
    ): List<CourseRosterDto>

    // ── Derse öğrenci kaydı (N:M) ──────────────────────────────────────────
    @GET("academic/courses/{id}/students")
    suspend fun listCourseStudents(
        @Header("Authorization") bearer: String,
        @Path("id") courseId: String,
    ): List<EnrollmentDto>

    @POST("academic/courses/{id}/students")
    suspend fun enrollStudent(
        @Header("Authorization") bearer: String,
        @Path("id") courseId: String,
        @Body body: EnrollmentCreate,
    ): EnrollmentDto

    @POST("academic/courses/{id}/students/bulk")
    suspend fun enrollStudentsBulk(
        @Header("Authorization") bearer: String,
        @Path("id") courseId: String,
        @Body body: BulkUserIdsRequest,
    ): BulkResultDto

    @DELETE("academic/courses/{id}/students/{studentId}")
    suspend fun unenrollStudent(
        @Header("Authorization") bearer: String,
        @Path("id") courseId: String,
        @Path("studentId") studentId: String,
    ): Response<Unit>

    // ── Öğrenci profili (öğrenci no / bölüm / yıl) ─────────────────────────
    // ── Öğretmen profili ──────────────────────────────────────────────────────
    // Öğretmen kendi ünvan/özgeçmiş/ofis bilgisini girer (backend require_teacher).
    @PUT("academic/teachers/me/profile")
    suspend fun upsertMyTeacherProfile(
        @Header("Authorization") bearer: String,
        @Body body: TeacherProfileUpsert,
    ): TeacherProfileDto

    // Okuma girişli herkese açık — öğrenci hocanın ofis saatini görebilsin.
    @GET("academic/teachers/{id}/profile")
    suspend fun getTeacherProfile(
        @Header("Authorization") bearer: String,
        @Path("id") userId: String,
    ): TeacherProfileDto

    @PUT("academic/students/{id}/profile")
    suspend fun upsertStudentProfile(
        @Header("Authorization") bearer: String,
        @Path("id") studentId: String,
        @Body body: StudentProfileUpsert,
    ): StudentProfileDto

    @GET("academic/students/{id}/profile")
    suspend fun getStudentProfile(
        @Header("Authorization") bearer: String,
        @Path("id") studentId: String,
    ): StudentProfileDto
}
