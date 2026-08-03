package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.CoursewareApi
import com.bitirmeprojesi.universitynet.data.network.dto.AssignmentCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.AssignmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.MaterialCreateRequest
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
    suspend fun createAssignment(courseId: String, title: String, description: String?, dueAt: String, mediaId: String?): Result<AssignmentDto> =
        call { api.createAssignment(it, courseId, AssignmentCreateRequest(title, description, dueAt, mediaId)) }
    suspend fun deleteAssignment(id: String): Result<Unit> = call { api.deleteAssignment(it, id).unit() }

    suspend fun submit(assignmentId: String, mediaId: String): Result<SubmissionRowDto> =
        call { api.submit(it, assignmentId, SubmissionCreateRequest(mediaId)) }
    suspend fun listSubmissions(assignmentId: String): Result<List<SubmissionRowDto>> = call { api.listSubmissions(it, assignmentId) }

    private suspend fun <T> call(block: suspend (bearer: String) -> T): Result<T> = runCatching {
        block(authRepository.freshBearer())
    }

    private fun Response<Unit>.unit(): Unit = if (isSuccessful) Unit else throw HttpException(this)
}
