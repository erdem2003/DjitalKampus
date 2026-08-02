package com.bitirmeprojesi.universitynet.ui.home.teacher

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Öğretmen ana ekranının ViewModel'i. Rol'e özgü (admin/öğrenci'den bağımsız).
 * Şimdilik tek işi çıkış; academic bağlanınca "Derslerim" (atalı dersler) + profil burada büyüyecek.
 */
@HiltViewModel
class TeacherHomeViewModel @Inject constructor(
    private val repo: AuthRepository,
) : ViewModel() {

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            repo.logout()   // best-effort sunucu iptali + kesin yerel temizlik
            onDone()
        }
    }
}
