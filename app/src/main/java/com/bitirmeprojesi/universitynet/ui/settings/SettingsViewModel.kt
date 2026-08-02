package com.bitirmeprojesi.universitynet.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Ayarlar sekmesi (öğrenci + öğretmen paylaşır): yereldeki kimlik (ad/rol) + çıkış. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    val name: String = auth.currentName().orEmpty()
    val role: String = auth.currentRole().orEmpty()

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            auth.logout()
            onDone()
        }
    }
}
