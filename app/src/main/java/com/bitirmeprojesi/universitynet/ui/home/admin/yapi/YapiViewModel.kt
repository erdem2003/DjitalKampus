package com.bitirmeprojesi.universitynet.ui.home.admin.yapi

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.DepartmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.FacultyDto
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.ui.home.admin.common.apiErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Yapı sekmesi: iki seviye. selectedFaculty == null → fakülte listesi; doluysa → o fakültenin bölümleri.
 * Drill-down navigasyon yerine basit state (BackHandler ekranda geri sarar).
 */
@HiltViewModel
class YapiViewModel @Inject constructor(
    private val repo: AcademicRepository,
) : ViewModel() {

    var faculties by mutableStateOf<List<FacultyDto>>(emptyList())
        private set
    var departments by mutableStateOf<List<DepartmentDto>>(emptyList())
        private set
    var selectedFaculty by mutableStateOf<FacultyDto?>(null)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    init { loadFaculties() }

    fun loadFaculties() {
        isLoading = true; errorMessage = null
        viewModelScope.launch {
            repo.listFaculties()
                .onSuccess { faculties = it }
                .onFailure { errorMessage = apiErrorMessage(it) }
            isLoading = false
        }
    }

    fun openFaculty(f: FacultyDto) {
        selectedFaculty = f
        loadDepartments(f.id)
    }

    fun backToFaculties() {
        selectedFaculty = null
        departments = emptyList()
        errorMessage = null
    }

    private fun loadDepartments(facultyId: String) {
        isLoading = true; errorMessage = null
        viewModelScope.launch {
            repo.listDepartments(facultyId)
                .onSuccess { departments = it }
                .onFailure { errorMessage = apiErrorMessage(it) }
            isLoading = false
        }
    }

    fun createFaculty(name: String) = mutate {
        repo.createFaculty(name).onSuccess { loadFaculties() }
    }

    fun deleteFaculty(id: String) = mutate {
        repo.deleteFaculty(id).onSuccess { loadFaculties() }
    }

    fun createDepartment(name: String) = mutate {
        val fid = selectedFaculty?.id ?: return@mutate Result.success(Unit)
        repo.createDepartment(fid, name).onSuccess { loadDepartments(fid) }
    }

    fun deleteDepartment(id: String) = mutate {
        val fid = selectedFaculty?.id ?: return@mutate Result.success(Unit)
        repo.deleteDepartment(id).onSuccess { loadDepartments(fid) }
    }

    // Ortak yazma sarmalayıcı: hata olursa mesajı bas (başarıda ilgili liste zaten yeniden yüklenir).
    private fun mutate(block: suspend () -> Result<*>) {
        errorMessage = null
        viewModelScope.launch {
            block().onFailure { errorMessage = apiErrorMessage(it) }
        }
    }
}
