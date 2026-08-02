package com.bitirmeprojesi.universitynet.ui.home.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Admin ana ekranının ViewModel'i. Her rol AYRI VM (paylaşım yok) → admin paneli
 * (fakülte/bölüm/ders yönetimi + istatistik) buraya, öğrenci/öğretmen'inkinden bağımsız eklenir.
 * Şimdilik tek işi çıkış; academic bağlanınca stats/CRUD çağrıları burada büyüyecek.
 */
@HiltViewModel
class AdminHomeViewModel @Inject constructor(
    private val repo: AuthRepository,
) : ViewModel() {

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            repo.logout()   // best-effort sunucu iptali + kesin yerel temizlik
            onDone()
        }
    }
}
