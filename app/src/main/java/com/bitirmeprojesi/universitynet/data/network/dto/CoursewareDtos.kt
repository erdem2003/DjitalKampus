package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * courseware-service DTO'ları — materyal + ödev + teslim (backend'in birebir karşılığı).
 * Dosyalar media-service'te; burada media_id taşınır (mobil /media/{id}/raw|download ile çeker).
 */

// ── Materyal ──────────────────────────────────────────────────────────────────
data class MaterialDto(
    val id: String,
    @SerializedName("course_id") val courseId: String,
    @SerializedName("uploaded_by") val uploadedBy: String,
    val title: String,
    val description: String? = null,
    @SerializedName("media_id") val mediaId: String,
    @SerializedName("created_at") val createdAt: String,
)

data class MaterialCreateRequest(
    val title: String,
    val description: String? = null,
    @SerializedName("media_id") val mediaId: String,
)

// ── Ödev ──────────────────────────────────────────────────────────────────────
data class AssignmentDto(
    val id: String,
    @SerializedName("course_id") val courseId: String,
    @SerializedName("created_by") val createdBy: String,
    val title: String,
    val description: String? = null,
    @SerializedName("due_at") val dueAt: String,
    @SerializedName("media_id") val mediaId: String? = null,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("submission_count") val submissionCount: Int = 0,
    @SerializedName("student_count") val studentCount: Int = 0,
    @SerializedName("my_media_id") val myMediaId: String? = null,
    @SerializedName("my_is_late") val myIsLate: Boolean? = null,
    @SerializedName("my_submitted_at") val mySubmittedAt: String? = null,
)

data class AssignmentCreateRequest(
    val title: String,
    val description: String? = null,
    @SerializedName("due_at") val dueAt: String,           // ISO "yyyy-MM-ddTHH:mm"
    @SerializedName("media_id") val mediaId: String? = null,
)

// ── Teslim ──────────────────────────────────────────────────────────────────
data class SubmissionCreateRequest(
    @SerializedName("media_id") val mediaId: String,
)

// Öğretmen teslim takip satırı (ad mobilde rehberden çözülür).
data class SubmissionRowDto(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("media_id") val mediaId: String? = null,
    @SerializedName("is_late") val isLate: Boolean? = null,
    @SerializedName("submitted_at") val submittedAt: String? = null,
)
