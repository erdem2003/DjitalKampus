package com.bitirmeprojesi.universitynet.data.network

import com.bitirmeprojesi.universitynet.data.network.dto.AssignmentCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.AssignmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.MaterialCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.MaterialDto
import com.bitirmeprojesi.universitynet.data.network.dto.SubmissionCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.SubmissionRowDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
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
}
