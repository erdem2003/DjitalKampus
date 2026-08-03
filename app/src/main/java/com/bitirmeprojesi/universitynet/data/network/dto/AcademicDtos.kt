package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * academic-service uçlarının istek/yanıt gövdeleri (backend'in birebir karşılığı).
 * @SerializedName: backend snake_case ↔ Kotlin camelCase (hem yanıt hem istek gövdelerinde).
 * İstek DTO'larında null alanlar Gson tarafından JSON'a YAZILMAZ → kısmi güncelleme (PATCH) doğal çalışır.
 */

// ── İstatistik (Pano) ────────────────────────────────────────────────────────
data class StatsDto(
    val faculties: Int,
    val departments: Int,
    val courses: Int,
    val enrollments: Int,
    @SerializedName("teacher_assignments") val teacherAssignments: Int,
    @SerializedName("registered_students") val registeredStudents: Int,
    @SerializedName("registered_teachers") val registeredTeachers: Int,
)

// ── Fakülte ──────────────────────────────────────────────────────────────────
data class FacultyDto(
    val id: String,
    val name: String,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("updated_at") val updatedAt: String,
)

data class FacultyCreate(val name: String)     // POST /faculties
data class FacultyUpdate(val name: String)     // PATCH /faculties/{id}

// ── Bölüm ────────────────────────────────────────────────────────────────────
data class DepartmentDto(
    val id: String,
    @SerializedName("faculty_id") val facultyId: String,
    val name: String,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("updated_at") val updatedAt: String,
)

data class DepartmentCreate(                    // POST /departments
    @SerializedName("faculty_id") val facultyId: String,
    val name: String,
)
data class DepartmentUpdate(val name: String)   // PATCH /departments/{id}

// ── Ders ─────────────────────────────────────────────────────────────────────
data class CourseDto(
    val id: String,
    @SerializedName("department_id") val departmentId: String,
    val code: String,
    val name: String,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("updated_at") val updatedAt: String,
)

data class CourseCreate(                        // POST /courses
    @SerializedName("department_id") val departmentId: String,
    val code: String,
    val name: String,
)

// PATCH /courses/{id} — kısmi: null alan JSON'a yazılmaz → backend COALESCE ile eskiyi korur.
data class CourseUpdate(
    val code: String? = null,
    val name: String? = null,
)

// ── Derse öğretmen atama (N:M) ───────────────────────────────────────────────
data class CourseTeacherDto(
    @SerializedName("teacher_id") val teacherId: String,
    @SerializedName("created_at") val createdAt: String,
)
data class CourseTeacherCreate(                 // POST /courses/{id}/teachers
    @SerializedName("teacher_id") val teacherId: String,
)

// ── Derse öğrenci kaydı (N:M) ────────────────────────────────────────────────
data class EnrollmentDto(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("created_at") val createdAt: String,
)
data class EnrollmentCreate(                    // POST /courses/{id}/students
    @SerializedName("student_id") val studentId: String,
)

// ── Öğrenci profili (öğrenci no / bölüm / kayıt yılı) ─────────────────────────
data class StudentProfileUpsert(                // PUT /students/{id}/profile
    @SerializedName("student_number") val studentNumber: String,
    @SerializedName("department_id") val departmentId: String? = null,
    @SerializedName("entry_year") val entryYear: Int? = null,
    @SerializedName("class_year") val classYear: Int? = null,     // 1..8 sınıf (feed hedeflemesi)
)
data class StudentProfileDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("student_number") val studentNumber: String,
    @SerializedName("department_id") val departmentId: String? = null,
    @SerializedName("entry_year") val entryYear: Int? = null,
    @SerializedName("class_year") val classYear: Int? = null,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("updated_at") val updatedAt: String,
)

// GET /academic/courses/my — token'daki kullanıcının dersleri (öğrenci=kayıtlı, öğretmen=atalı).
// Ders + bölüm + fakülte adıyla zengin (mobil "Derslerim" / "Verdiğim Dersler").
data class MyCourseDto(
    val id: String,
    val code: String,
    val name: String,
    @SerializedName("department_id") val departmentId: String,
    @SerializedName("department_name") val departmentName: String,
    @SerializedName("faculty_id") val facultyId: String,
    @SerializedName("faculty_name") val facultyName: String,
)

// GET /academic/directory — kim hangi bölümde (Keşfet ekranı, identity rehberiyle user_id'den birleşir).
data class DirectoryProfileDto(
    @SerializedName("user_id") val userId: String,
    val role: String,
    @SerializedName("department_id") val departmentId: String?,
    @SerializedName("department_name") val departmentName: String?,
    @SerializedName("faculty_name") val facultyName: String?,
)
