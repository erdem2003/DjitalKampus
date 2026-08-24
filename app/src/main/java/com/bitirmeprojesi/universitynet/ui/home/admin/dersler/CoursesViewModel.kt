package com.bitirmeprojesi.universitynet.ui.home.admin.dersler

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.BulkResultDto
import com.bitirmeprojesi.universitynet.data.network.dto.CourseDto
import com.bitirmeprojesi.universitynet.data.network.dto.CourseTeacherDto
import com.bitirmeprojesi.universitynet.data.network.dto.DepartmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.DirectoryProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.EnrollmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.FacultyDto
import com.bitirmeprojesi.universitynet.data.network.dto.UserDto
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.data.repository.AdminUserRepository
import com.bitirmeprojesi.universitynet.ui.home.admin.common.apiErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Dersler sekmesi — iki seviye: ders listesi ↔ seçili ders detayı (öğretmen/öğrenci atama).
 * academic (ders + atama) + AdminUserRepository (atanacak kullanıcı listeleri).
 */
@HiltViewModel
class CoursesViewModel @Inject constructor(
    private val academic: AcademicRepository,
    private val usersRepo: AdminUserRepository,
) : ViewModel() {

    // Liste seviyesi
    var courses by mutableStateOf<List<CourseDto>>(emptyList())
        private set
    var departments by mutableStateOf<List<DepartmentDto>>(emptyList())   // oluşturma seçici + ad gösterimi
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    // Detay seviyesi
    var selectedCourse by mutableStateOf<CourseDto?>(null)
        private set
    var courseTeachers by mutableStateOf<List<CourseTeacherDto>>(emptyList())
        private set
    var courseStudents by mutableStateOf<List<EnrollmentDto>>(emptyList())
        private set
    var allTeachers by mutableStateOf<List<UserDto>>(emptyList())
        private set
    var allStudents by mutableStateOf<List<UserDto>>(emptyList())
        private set

    // Toplu ekleme süzgeci için: kim hangi fakülte/bölüm/sınıfta.
    // Bilgi academic'te (student_profiles/teacher_profiles), ad-soyad identity'de → user_id ile
    // MOBİLDE birleştirilir (Keşfet ekranındaki desen; servisler arası JOIN yok).
    var faculties by mutableStateOf<List<FacultyDto>>(emptyList())
        private set
    var profileByUserId by mutableStateOf<Map<String, DirectoryProfileDto>>(emptyMap())
        private set
    var isBulkWorking by mutableStateOf(false)
        private set
    var bulkResultMessage by mutableStateOf<String?>(null)
        private set

    init {
        loadCourses()
        loadDepartments()
        loadFaculties()
    }

    fun loadFaculties() {
        viewModelScope.launch {
            academic.listFaculties().onSuccess { faculties = it }
        }
    }

    fun loadCourses() {
        isLoading = true; errorMessage = null
        viewModelScope.launch {
            academic.listCourses()
                .onSuccess { courses = it }
                .onFailure { errorMessage = apiErrorMessage(it) }
            isLoading = false
        }
    }

    // public: ders oluşturma diyaloğu açılırken çağrılır → başka sekmede eklenen bölümler taze gelsin.
    fun loadDepartments() {
        viewModelScope.launch {
            academic.listDepartments().onSuccess { departments = it }
        }
    }

    fun departmentLabel(departmentId: String): String =
        departments.firstOrNull { it.id == departmentId }?.name ?: "Bölüm"

    fun createCourse(departmentId: String, code: String, name: String) = mutate {
        academic.createCourse(departmentId, code, name).onSuccess { loadCourses() }
    }

    fun deleteCourse(id: String) = mutate {
        academic.deleteCourse(id).onSuccess { loadCourses() }
    }

    // ── Detay ────────────────────────────────────────────────────────────────
    fun openCourse(c: CourseDto) {
        selectedCourse = c
        errorMessage = null
        loadMembers(c.id)
        loadAssignableUsers()
    }

    fun backToCourses() {
        selectedCourse = null
        courseTeachers = emptyList()
        courseStudents = emptyList()
        errorMessage = null
    }

    private fun loadMembers(courseId: String) {
        viewModelScope.launch {
            academic.listCourseTeachers(courseId).onSuccess { courseTeachers = it }.onFailure { errorMessage = apiErrorMessage(it) }
            academic.listCourseStudents(courseId).onSuccess { courseStudents = it }.onFailure { errorMessage = apiErrorMessage(it) }
        }
    }

    private fun loadAssignableUsers() {
        viewModelScope.launch {
            usersRepo.listUsers("teacher").onSuccess { allTeachers = it }
            usersRepo.listUsers("student").onSuccess { allStudents = it }
            // Süzgeç verisi kritik değil: gelmezse liste yine çalışır, sadece fakülte/bölüm/sınıf
            // filtreleri boş görünür (kullanıcı isimden arayabilir).
            academic.directory().onSuccess { liste -> profileByUserId = liste.associateBy { it.userId } }
            loadDepartments()
            loadFaculties()
        }
    }

    // ── Toplu ekleme (süzgeçle seçilenleri tek istekte) ─────────────────────
    fun bulkAssignTeachers(ids: List<String>, onDone: () -> Unit) =
        bulk(onDone) { cid -> academic.assignTeachersBulk(cid, ids) }

    fun bulkEnrollStudents(ids: List<String>, onDone: () -> Unit) =
        bulk(onDone) { cid -> academic.enrollStudentsBulk(cid, ids) }

    /** Ortak toplu akış: çağır → sonucu ("3 eklendi, 1 zaten kayıtlı") mesajla → listeyi tazele. */
    private fun bulk(onDone: () -> Unit, block: suspend (String) -> Result<BulkResultDto>) {
        val cid = selectedCourse?.id ?: return
        isBulkWorking = true; errorMessage = null; bulkResultMessage = null
        viewModelScope.launch {
            block(cid)
                .onSuccess { sonuc ->
                    bulkResultMessage = when {
                        sonuc.added.isEmpty() -> "Hepsi zaten ekliydi."
                        sonuc.skipped > 0 -> "${sonuc.added.size} eklendi, ${sonuc.skipped} zaten ekliydi."
                        else -> "${sonuc.added.size} kişi eklendi."
                    }
                    loadMembers(cid)
                    onDone()
                }
                .onFailure { errorMessage = apiErrorMessage(it) }
            isBulkWorking = false
        }
    }

    fun consumeBulkResult() { bulkResultMessage = null }

    fun assignTeacher(teacherId: String) = mutate {
        val cid = selectedCourse?.id ?: return@mutate ok()
        academic.assignTeacher(cid, teacherId).onSuccess { loadMembers(cid) }
    }

    fun unassignTeacher(teacherId: String) = mutate {
        val cid = selectedCourse?.id ?: return@mutate ok()
        academic.unassignTeacher(cid, teacherId).onSuccess { loadMembers(cid) }
    }

    fun enrollStudent(studentId: String) = mutate {
        val cid = selectedCourse?.id ?: return@mutate ok()
        academic.enrollStudent(cid, studentId).onSuccess { loadMembers(cid) }
    }

    fun unenrollStudent(studentId: String) = mutate {
        val cid = selectedCourse?.id ?: return@mutate ok()
        academic.unenrollStudent(cid, studentId).onSuccess { loadMembers(cid) }
    }

    private fun ok(): Result<Unit> = Result.success(Unit)

    private fun mutate(block: suspend () -> Result<*>) {
        errorMessage = null
        viewModelScope.launch { block().onFailure { errorMessage = apiErrorMessage(it) } }
    }
}
