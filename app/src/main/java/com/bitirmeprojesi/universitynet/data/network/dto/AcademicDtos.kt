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

// ── Öğretmen profili (ünvan / özgeçmiş / ofis saati / oda) ───────────────────
// PUT /teachers/me/profile — öğretmen KENDİ girer. Kısmi: null alan JSON'a yazılmaz
// (backend eskisini korur); alanı SİLMEK için boş string gönderilir.
data class TeacherProfileUpsert(
    @SerializedName("department_id") val departmentId: String? = null,
    val title: String? = null,
    val bio: String? = null,
    @SerializedName("office_hours") val officeHours: String? = null,
    @SerializedName("office_room") val officeRoom: String? = null,
)

data class TeacherProfileDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("department_id") val departmentId: String? = null,
    val title: String? = null,
    val bio: String? = null,
    @SerializedName("office_hours") val officeHours: String? = null,
    @SerializedName("office_room") val officeRoom: String? = null,
    // Yalnız okuma ucunda dolar (profil kartı tek çağrıda dolsun).
    @SerializedName("department_name") val departmentName: String? = null,
    @SerializedName("faculty_name") val facultyName: String? = null,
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
    // Yalnız okuma ucunda dolar (profil kartı: "hangi fakülte, kaçıncı sınıf").
    @SerializedName("department_name") val departmentName: String? = null,
    @SerializedName("faculty_name") val facultyName: String? = null,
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
    // Dersin haftalık oturumları. Gson eksik alanı null bırakır → orEmpty() ile güvenli liste.
    val schedule: List<ScheduleSlotDto>? = null,
)

// ── Ders programı (haftalık saatler) ─────────────────────────────────────────
// day_of_week: 0=Pazartesi ... 6=Pazar. Saatler backend'den "09:00:00" biçiminde gelir.
data class ScheduleSlotDto(
    val id: String,
    @SerializedName("course_id") val courseId: String,
    @SerializedName("day_of_week") val dayOfWeek: Int,
    @SerializedName("start_time") val startTime: String,
    @SerializedName("end_time") val endTime: String,
    val classroom: String? = null,
)

// POST /courses/{id}/schedule — saat "09:00" olarak gönderilir (backend time'a çevirir).
data class ScheduleSlotCreate(
    @SerializedName("day_of_week") val dayOfWeek: Int,
    @SerializedName("start_time") val startTime: String,
    @SerializedName("end_time") val endTime: String,
    val classroom: String? = null,
)

// PATCH /courses/{id}/schedule/{slotId} — kısmi; null alan JSON'a yazılmaz → backend eskisini korur.
// classroom'u SİLMEK için boş string gönderilir (null "dokunma" demek).
data class ScheduleSlotUpdate(
    @SerializedName("day_of_week") val dayOfWeek: Int? = null,
    @SerializedName("start_time") val startTime: String? = null,
    @SerializedName("end_time") val endTime: String? = null,
    val classroom: String? = null,
)

// GET /schedule/my — kullanıcının haftalık programı (oturum + ders adı), gün+saat sıralı.
data class MyScheduleDto(
    val id: String,
    @SerializedName("course_id") val courseId: String,
    val code: String,
    val name: String,
    @SerializedName("day_of_week") val dayOfWeek: Int,
    @SerializedName("start_time") val startTime: String,
    @SerializedName("end_time") val endTime: String,
    val classroom: String? = null,
)

// GET /academic/directory — kim hangi bölümde (Keşfet ekranı, identity rehberiyle user_id'den birleşir).
// faculty_id + class_year: admin'in derse toplu ekleme süzgeci (öğretmende class_year null).
data class DirectoryProfileDto(
    @SerializedName("user_id") val userId: String,
    val role: String,
    @SerializedName("department_id") val departmentId: String?,
    @SerializedName("department_name") val departmentName: String?,
    @SerializedName("faculty_id") val facultyId: String? = null,
    @SerializedName("faculty_name") val facultyName: String?,
    @SerializedName("class_year") val classYear: Int? = null,
)

// Yoklama listesi satırı — AD YOK (ad identity'de, rehberden çözülür), yalnız numara + sınıf.
// Numara /academic/directory'ye konulamazdı: orası girişli herkese açık (KVKK).
data class CourseRosterDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("student_number") val studentNumber: String? = null,   // profili yoksa null
    @SerializedName("class_year") val classYear: Int? = null,
)

// ── Ortak boş saat (Blok 5) ─────────────────────────────────────────────────
// İstek yalnız KİMLERİN kesişimi sorulduğunu söyler; yanıt kimsenin programını taşımaz.
data class OrtakBoslukRequest(
    @SerializedName("user_ids") val userIds: List<String>,
    @SerializedName("gun_basi") val gunBasi: String = "08:00",
    @SerializedName("gun_sonu") val gunSonu: String = "22:00",
    @SerializedName("en_az_dakika") val enAzDakika: Int = 30,
)

data class OrtakBoslukDto(
    @SerializedName("kisi_sayisi") val kisiSayisi: Int = 0,
    // Programı olmayan kişiler: "her saat boş" sayılıp kesişimi genişletiyorlar.
    // Kullanıcı bunu görmeden buluşma ayarlamamalı.
    val programsiz: List<String> = emptyList(),
    val araliklar: List<BoslukDto> = emptyList(),
)

data class BoslukDto(
    @SerializedName("day_of_week") val dayOfWeek: Int = 0,   // 0 = Pazartesi
    @SerializedName("start_time") val startTime: String = "",
    @SerializedName("end_time") val endTime: String = "",
    val dakika: Int = 0,
)

// ── Toplu atama (derse çoklu öğrenci/öğretmen) ───────────────────────────────
data class BulkUserIdsRequest(@SerializedName("user_ids") val userIds: List<String>)

// Zaten kayıtlı olanlar hata değil "skipped" sayılır → "tümünü seç" güvenli.
data class BulkResultDto(val added: List<String>, val skipped: Int)
