package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.CoursewareApi
import com.bitirmeprojesi.universitynet.data.network.dto.AssignmentCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.GradeSummaryDto
import com.bitirmeprojesi.universitynet.data.network.dto.GradeUpdateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.MyGradeSummaryDto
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
import com.bitirmeprojesi.universitynet.data.network.dto.MaterialCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ReviewCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ReviewDurumDto
import com.bitirmeprojesi.universitynet.data.network.dto.ReviewOzetDto
import com.bitirmeprojesi.universitynet.data.network.dto.MaterialDto
import com.bitirmeprojesi.universitynet.data.network.dto.SubmissionCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.SubmissionRowDto
import retrofit2.HttpException
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

/** courseware-service ile ViewModel arası katman. Taze token AuthRepository.freshBearer() ile (tek yer). */
@Singleton
class CoursewareRepository @Inject constructor(
    private val api: CoursewareApi,
    private val authRepository: AuthRepository,
) {
    suspend fun listMaterials(courseId: String): Result<List<MaterialDto>> = call { api.listMaterials(it, courseId) }
    suspend fun createMaterial(courseId: String, title: String, description: String?, mediaId: String): Result<MaterialDto> =
        call { api.createMaterial(it, courseId, MaterialCreateRequest(title, description, mediaId)) }
    suspend fun deleteMaterial(id: String): Result<Unit> = call { api.deleteMaterial(it, id).unit() }

    suspend fun listAssignments(courseId: String): Result<List<AssignmentDto>> = call { api.listAssignments(it, courseId) }
    suspend fun createAssignment(courseId: String, title: String, description: String?, dueAt: String,
                                 mediaId: String?, maxPoints: Double = 100.0, weight: Double = 1.0): Result<AssignmentDto> =
        call { api.createAssignment(it, courseId,
                                    AssignmentCreateRequest(title, description, dueAt, mediaId, maxPoints, weight)) }

    // ── Not defteri (Blok 9) ────────────────────────────────────────────────
    suspend fun notVer(assignmentId: String, studentId: String, grade: Double,
                       feedback: String?): Result<SubmissionRowDto> =
        call { api.notVer(it, assignmentId, studentId, GradeUpdateRequest(grade, feedback)) }

    suspend fun notOzeti(courseId: String): Result<GradeSummaryDto> = call { api.notOzeti(it, courseId) }

    suspend fun kendiNotlarim(courseId: String): Result<MyGradeSummaryDto> =
        call { api.kendiNotlarim(it, courseId) }
    suspend fun deleteAssignment(id: String): Result<Unit> = call { api.deleteAssignment(it, id).unit() }

    suspend fun submit(assignmentId: String, mediaId: String): Result<SubmissionRowDto> =
        call { api.submit(it, assignmentId, SubmissionCreateRequest(mediaId)) }
    suspend fun listSubmissions(assignmentId: String): Result<List<SubmissionRowDto>> = call { api.listSubmissions(it, assignmentId) }

    // ── QR Yoklama ────────────────────────────────────────────────────────────
    suspend fun listAttendanceSessions(courseId: String): Result<List<AttendanceSessionDto>> =
        call { api.listAttendanceSessions(it, courseId) }
    suspend fun openAttendanceSession(courseId: String, title: String?): Result<AttendanceSessionDto> =
        call { api.openAttendanceSession(it, courseId, AttendanceSessionOpenRequest(title)) }
    suspend fun closeAttendanceSession(sessionId: String): Result<AttendanceSessionDto> =
        call { api.closeAttendanceSession(it, sessionId) }
    suspend fun attendanceQr(sessionId: String): Result<AttendanceQrDto> = call { api.attendanceQr(it, sessionId) }
    suspend fun attendanceRecords(sessionId: String): Result<List<AttendanceRecordDto>> =
        call { api.attendanceRecords(it, sessionId) }
    suspend fun sessionRoster(sessionId: String): Result<List<AttendanceRosterDto>> =
        call { api.sessionRoster(it, sessionId) }
    suspend fun scanAttendance(sessionId: String, code: String): Result<AttendanceScanResultDto> =
        call { api.scanAttendance(it, AttendanceScanRequest(sessionId, code)) }
    suspend fun myAttendance(courseId: String): Result<List<MyAttendanceDto>> = call { api.myAttendance(it, courseId) }

    // ── Devamsızlık paneli ────────────────────────────────────────────────────
    suspend fun attendanceSummary(courseId: String): Result<AttendanceSummaryDto> =
        call { api.attendanceSummary(it, courseId) }
    suspend fun myAttendanceSummary(courseId: String): Result<MyAttendanceSummaryDto> =
        call { api.myAttendanceSummary(it, courseId) }
    suspend fun attendanceSettings(courseId: String): Result<AttendanceSettingsDto> =
        call { api.attendanceSettings(it, courseId) }
    suspend fun setAttendanceLimit(courseId: String, limit: Int): Result<AttendanceSettingsDto> =
        call { api.setAttendanceLimit(it, courseId, AttendanceLimitRequest(limit)) }

    // ── Anonim ders değerlendirme (Blok 7) ────────────────────────────────
    suspend fun degerlendir(courseId: String, ogretim: Int, icerik: Int, iletisim: Int,
                            yorum: String?): Result<Unit> =
        call { api.degerlendir(it, courseId, ReviewCreateRequest(ogretim, icerik, iletisim, yorum)).unit() }

    suspend fun degerlendirmeDurumu(courseId: String): Result<ReviewDurumDto> =
        call { api.degerlendirmeDurumu(it, courseId) }

    suspend fun degerlendirmeOzeti(courseId: String): Result<ReviewOzetDto> =
        call { api.degerlendirmeOzeti(it, courseId) }

    private suspend fun <T> call(block: suspend (bearer: String) -> T): Result<T> = runCatching {
        block(authRepository.freshBearer())
    }

    private fun Response<Unit>.unit(): Unit = if (isSuccessful) Unit else throw HttpException(this)
}
