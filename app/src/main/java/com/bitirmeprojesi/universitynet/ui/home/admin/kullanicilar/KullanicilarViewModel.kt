package com.bitirmeprojesi.universitynet.ui.home.admin.kullanicilar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.DepartmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.UserDto
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.data.repository.AdminUserRepository
import com.bitirmeprojesi.universitynet.ui.home.admin.common.apiErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Oluşturulan kullanıcının admin'e gösterilecek kimlik bilgisi (şifre görünürlüğü). */
data class CreatedCredentials(val fullName: String, val email: String, val password: String, val role: String)

/**
 * Kullanıcılar sekmesi: liste (rol filtreli) + öğrenci/öğretmen oluşturma + öğrenci no profili.
 * İki repo: AdminUserRepository (identity register/list) + AcademicRepository (öğrenci profili).
 */
@HiltViewModel
class KullanicilarViewModel @Inject constructor(
    private val users_: AdminUserRepository,
    private val academic: AcademicRepository,
) : ViewModel() {

    var users by mutableStateOf<List<UserDto>>(emptyList())
        private set
    var roleFilter by mutableStateOf<String?>(null)   // null = hepsi
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    // Kullanıcı oluşturulduğunda dolar → ekran bir kart açıp e-posta + şifreyi gösterir.
    var createdCredentials by mutableStateOf<CreatedCredentials?>(null)
        private set

    // Öğrenci oluştururken bölüm seçimi için (Fakülteler'de eklenen bölümler).
    var departments by mutableStateOf<List<DepartmentDto>>(emptyList())
        private set

    init {
        loadUsers()
        loadDepartments()
    }

    // public: kullanıcı oluştur diyaloğu açılırken çağrılır → yeni bölümler taze gelsin.
    fun loadDepartments() {
        viewModelScope.launch {
            academic.listDepartments().onSuccess { departments = it }
        }
    }

    fun setFilter(role: String?) {
        roleFilter = role
        loadUsers()
    }

    fun loadUsers() {
        isLoading = true; errorMessage = null
        viewModelScope.launch {
            users_.listUsers(roleFilter)
                .onSuccess { users = it }
                .onFailure { errorMessage = apiErrorMessage(it) }
            isLoading = false
        }
    }

    /**
     * Öğrenci/öğretmen oluştur. Öğrenciyse aynı akışta öğrenci no + bölüm profili de yazılır
     * (öğrenci bunları değiştiremez — student_profiles yalnız admin, öğrenci tarafında düzenleme yok).
     * Başarıda kimlik bilgisi kartı açılır (şifre admin'in girdiği düz metin).
     */
    fun createUser(
        fullName: String, email: String, role: String, password: String,
        studentNumber: String?, departmentId: String?, classYear: Int?,
    ) {
        errorMessage = null
        viewModelScope.launch {
            users_.createUser(email = email, password = password, role = role, fullName = fullName)
                .onSuccess { created ->
                    if (role == "student" && !studentNumber.isNullOrBlank()) {
                        academic.upsertStudentProfile(created.id, studentNumber, departmentId, entryYear = null, classYear = classYear)
                            .onFailure { errorMessage = "Kullanıcı oluştu ama öğrenci no/bölüm/sınıf kaydedilemedi: ${apiErrorMessage(it)}" }
                    }
                    createdCredentials = CreatedCredentials(fullName, email, password, role)
                    loadUsers()
                }
                .onFailure { errorMessage = apiErrorMessage(it) }
        }
    }

    fun dismissCredentials() { createdCredentials = null }

    /** Öğrenciye öğrenci no (+ bölüm/yıl opsiyonel) ata — academic student_profiles UPSERT. */
    fun setStudentNumber(studentId: String, studentNumber: String, onDone: () -> Unit) {
        errorMessage = null
        viewModelScope.launch {
            academic.upsertStudentProfile(studentId, studentNumber, departmentId = null, entryYear = null, classYear = null)
                .onSuccess { onDone(); loadUsers() }
                .onFailure { errorMessage = apiErrorMessage(it) }
        }
    }
}
