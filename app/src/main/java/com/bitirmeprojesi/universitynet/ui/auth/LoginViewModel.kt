package com.bitirmeprojesi.universitynet.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val repo: AuthRepository,
) : ViewModel() {

    // Form alanları — ekran doğrudan yazar: onValueChange = { viewModel.email = it }
    var email by mutableStateOf("")
    var password by mutableStateOf("")

    // Durum alanları — yalnız ViewModel değiştirir (private set), ekran okur
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)   // null = hata yok
        private set
    var successRole by mutableStateOf<String?>(null)    // dolunca ekran yönlendirir
        private set

    fun login() {
        errorMessage = null
        if (email.isBlank() || password.isBlank()) {
            errorMessage = "E-posta ve şifre boş olamaz."
            return
        }
        isLoading = true
        viewModelScope.launch {
            val result = repo.login(email.trim(), password)
            isLoading = false
            result
                .onSuccess { successRole = it.role }      // role dolunca ekran Home'a gider
                .onFailure { errorMessage = it.toMessage() }
        }
    }
}

// Throwable → kullanıcıya gösterilecek Türkçe mesaj.
private fun Throwable.toMessage(): String = when (this) {
    is HttpException -> when (code()) {
        401 -> "E-posta veya şifre hatalı."
        403 -> "Hesabınız engellenmiş."
        422 -> "Geçerli bir e-posta adresi girin."   // backend EmailStr formatı reddetti (kimlik kontrolünden ÖNCE)
        else -> "Sunucu hatası (${code()})."
    }
    is IOException -> "Sunucuya ulaşılamadı. Backend açık mı kontrol et."
    else -> "Bir hata oluştu."
}
