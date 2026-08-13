package com.bitirmeprojesi.universitynet.ui.home.admin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.data.socket.AppSocketManager
import com.bitirmeprojesi.universitynet.domain.model.AdminStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

/**
 * Admin ana ekranının ViewModel'i. İki repo: kimlik (isim/çıkış) + academic (istatistik).
 * Durum LoginViewModel deseniyle aynı: mutableStateOf + private set (ekran yalnız okur).
 */
@HiltViewModel
class AdminHomeViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val academicRepository: AcademicRepository,
    private val socket: AppSocketManager,   // çıkışta soketi açıkça kapatmak için
) : ViewModel() {

    // Selamlama için yereldeki ad (boşsa ekran "Yönetici"ye düşer). Değişmez → val.
    val userName: String = authRepository.currentName().orEmpty()

    var stats by mutableStateOf<AdminStats?>(null)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)   // null = hata yok
        private set

    init {
        loadStats()   // ekran açılır açılmaz istatistikleri çek
    }

    // Açılış + "Yenile"/"Tekrar dene" için. Taze token repo'da hallolur (freshBearer).
    fun loadStats() {
        isLoading = true
        errorMessage = null
        viewModelScope.launch {
            academicRepository.stats()
                .onSuccess { stats = it }
                .onFailure { errorMessage = it.toMessage() }
            isLoading = false
        }
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            socket.disconnect()       // açık soket = sunucuda "çevrimiçi" = push bastırılır
            authRepository.logout()   // best-effort sunucu iptali + kesin yerel temizlik
            onDone()
        }
    }
}

// Throwable → kullanıcıya gösterilecek Türkçe mesaj (LoginViewModel deseni).
private fun Throwable.toMessage(): String = when (this) {
    is HttpException -> when (code()) {
        401 -> "Oturum süresi doldu. Lütfen tekrar giriş yapın."
        403 -> "Bu verilere erişim yetkiniz yok."
        else -> "Sunucu hatası (${code()})."
    }
    is IOException -> "Sunucuya ulaşılamadı. Bağlantını kontrol et."
    else -> "Bir hata oluştu."
}
