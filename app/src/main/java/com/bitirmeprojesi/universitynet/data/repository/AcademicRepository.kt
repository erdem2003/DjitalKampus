package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.AcademicApi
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
import com.bitirmeprojesi.universitynet.domain.model.AdminStats
import retrofit2.HttpException
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * academic-service ile ViewModel arasındaki katman. Result döner (başarı/hata).
 * Taze token için AuthRepository.freshBearer() → refresh mantığı tek yerde (kopya yok).
 *
 * NOT: Admin CRUD listeleri DTO'yu DOĞRUDAN döndürür (her varlık için ayrı domain modeli =
 * saf boilerplate olurdu, [[prefers-minimal-abstraction]]). Yalnız Pano istatistiği AdminStats'a maplenir.
 */
@Singleton
class AcademicRepository @Inject constructor(
    private val api: AcademicApi,
    private val authRepository: AuthRepository,   // yalnız taze "Bearer <access>" için
) {

    // ── İstatistik ─────────────────────────────────────────────────────────
    suspend fun stats(): Result<AdminStats> = call { api.stats(it).toDomain() }

    // Token'daki kullanıcının dersleri (Derslerim / Verdiğim Dersler).
    suspend fun myCourses(): Result<List<MyCourseDto>> = call { api.myCourses(it) }

    // Kim hangi bölümde (Keşfet ekranı — identity rehberiyle user_id'den birleşir).
    suspend fun directory(): Result<List<DirectoryProfileDto>> = call { api.directory(it) }

    /** Ortak boş saat (grup buluşması). Çağıran sunucuda otomatik listeye ekleniyor. */
    suspend fun ortakBosluk(userIds: List<String>, enAzDakika: Int = 30): Result<OrtakBoslukDto> =
        call { api.ortakBosluk(it, OrtakBoslukRequest(userIds, enAzDakika = enAzDakika)) }

    /** Admin panosu: tüm öğrenci profilleri (numara dahil). Yalnız admin. */
    suspend fun adminStudents(): Result<List<AdminStudentDto>> = call { api.adminStudents(it) }

    /** Yoklama listesi için öğrenci numaraları (yalnız dersin öğretmeni/admin görebilir). */
    suspend fun courseRoster(courseId: String): Result<List<CourseRosterDto>> = call { api.courseRoster(it, courseId) }

    // ── Ders programı (haftalık saatler) ───────────────────────────────────
    suspend fun mySchedule(): Result<List<MyScheduleDto>> = call { api.mySchedule(it) }
    suspend fun listSchedule(courseId: String): Result<List<ScheduleSlotDto>> = call { api.listSchedule(it, courseId) }
    suspend fun createSlot(courseId: String, dayOfWeek: Int, startTime: String, endTime: String, classroom: String?): Result<ScheduleSlotDto> =
        call { api.createSlot(it, courseId, ScheduleSlotCreate(dayOfWeek, startTime, endTime, classroom)) }
    suspend fun updateSlot(courseId: String, slotId: String, dayOfWeek: Int?, startTime: String?, endTime: String?, classroom: String?): Result<ScheduleSlotDto> =
        call { api.updateSlot(it, courseId, slotId, ScheduleSlotUpdate(dayOfWeek, startTime, endTime, classroom)) }
    suspend fun deleteSlot(courseId: String, slotId: String): Result<Unit> = call { api.deleteSlot(it, courseId, slotId).unit() }

    // ── Fakülte ───────────────────────────────────────────────────────────
    suspend fun listFaculties(): Result<List<FacultyDto>> = call { api.listFaculties(it) }
    suspend fun createFaculty(name: String): Result<FacultyDto> = call { api.createFaculty(it, FacultyCreate(name)) }
    suspend fun updateFaculty(id: String, name: String): Result<FacultyDto> = call { api.updateFaculty(it, id, FacultyUpdate(name)) }
    suspend fun deleteFaculty(id: String): Result<Unit> = call { api.deleteFaculty(it, id).unit() }

    // ── Bölüm ─────────────────────────────────────────────────────────────
    suspend fun listDepartments(facultyId: String? = null): Result<List<DepartmentDto>> = call { api.listDepartments(it, facultyId) }
    suspend fun createDepartment(facultyId: String, name: String): Result<DepartmentDto> = call { api.createDepartment(it, DepartmentCreate(facultyId, name)) }
    suspend fun updateDepartment(id: String, name: String): Result<DepartmentDto> = call { api.updateDepartment(it, id, DepartmentUpdate(name)) }
    suspend fun deleteDepartment(id: String): Result<Unit> = call { api.deleteDepartment(it, id).unit() }

    // ── Ders ──────────────────────────────────────────────────────────────
    suspend fun listCourses(departmentId: String? = null): Result<List<CourseDto>> = call { api.listCourses(it, departmentId) }
    suspend fun createCourse(departmentId: String, code: String, name: String): Result<CourseDto> = call { api.createCourse(it, CourseCreate(departmentId, code, name)) }
    suspend fun updateCourse(id: String, code: String?, name: String?): Result<CourseDto> = call { api.updateCourse(it, id, CourseUpdate(code, name)) }
    suspend fun deleteCourse(id: String): Result<Unit> = call { api.deleteCourse(it, id).unit() }

    // ── Derse öğretmen atama ────────────────────────────────────────────────
    suspend fun listCourseTeachers(courseId: String): Result<List<CourseTeacherDto>> = call { api.listCourseTeachers(it, courseId) }
    suspend fun assignTeacher(courseId: String, teacherId: String): Result<CourseTeacherDto> = call { api.assignTeacher(it, courseId, CourseTeacherCreate(teacherId)) }
    suspend fun assignTeachersBulk(courseId: String, teacherIds: List<String>): Result<BulkResultDto> =
        call { api.assignTeachersBulk(it, courseId, BulkUserIdsRequest(teacherIds)) }
    suspend fun unassignTeacher(courseId: String, teacherId: String): Result<Unit> = call { api.unassignTeacher(it, courseId, teacherId).unit() }

    // ── Derse öğrenci kaydı ─────────────────────────────────────────────────
    suspend fun listCourseStudents(courseId: String): Result<List<EnrollmentDto>> = call { api.listCourseStudents(it, courseId) }
    suspend fun enrollStudent(courseId: String, studentId: String): Result<EnrollmentDto> = call { api.enrollStudent(it, courseId, EnrollmentCreate(studentId)) }
    suspend fun enrollStudentsBulk(courseId: String, studentIds: List<String>): Result<BulkResultDto> =
        call { api.enrollStudentsBulk(it, courseId, BulkUserIdsRequest(studentIds)) }
    suspend fun unenrollStudent(courseId: String, studentId: String): Result<Unit> = call { api.unenrollStudent(it, courseId, studentId).unit() }

    // ── Öğrenci profili ─────────────────────────────────────────────────────
    suspend fun upsertStudentProfile(studentId: String, studentNumber: String, departmentId: String?, entryYear: Int?, classYear: Int?): Result<StudentProfileDto> =
        call { api.upsertStudentProfile(it, studentId, StudentProfileUpsert(studentNumber, departmentId, entryYear, classYear)) }
    suspend fun getStudentProfile(studentId: String): Result<StudentProfileDto> = call { api.getStudentProfile(it, studentId) }

    // ── Öğretmen profili (ünvan / özgeçmiş / ofis saati / oda) ──────────────
    // Boş string GÖNDERİLİRSE backend o alanı temizler; null → dokunma.
    suspend fun upsertMyTeacherProfile(departmentId: String? = null, title: String? = null, bio: String? = null,
                                       officeHours: String? = null, officeRoom: String? = null): Result<TeacherProfileDto> =
        call { api.upsertMyTeacherProfile(it, TeacherProfileUpsert(departmentId, title, bio, officeHours, officeRoom)) }

    suspend fun getTeacherProfile(userId: String): Result<TeacherProfileDto> = call { api.getTeacherProfile(it, userId) }

    /** Ortak sarmalayıcı: taze token al → çağrıyı çalıştır → Result. Refresh geçersizse failure. */
    private suspend fun <T> call(block: suspend (bearer: String) -> T): Result<T> = runCatching {
        block(authRepository.freshBearer())
    }
}

// 204/boş yanıtı Unit'e indir; başarısızsa HttpException fırlat (call → Result.failure).
private fun Response<Unit>.unit() {
    if (!isSuccessful) throw HttpException(this)
}

// DTO → domain (yalnız Pano istatistiği).
private fun StatsDto.toDomain(): AdminStats = AdminStats(
    faculties = faculties,
    departments = departments,
    courses = courses,
    enrollments = enrollments,
    teacherAssignments = teacherAssignments,
    registeredStudents = registeredStudents,
    registeredTeachers = registeredTeachers,
)
