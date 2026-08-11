package com.bitirmeprojesi.universitynet.ui.settings

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.repository.MediaScope
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.data.repository.MediaRepository
import com.bitirmeprojesi.universitynet.util.downsizeImageToJpeg
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

/**
 * Ayarlar (öğrenci + öğretmen paylaşır): kimlik (ad/rol/avatar) + profil fotoğrafı değiştir + çıkış.
 * Avatar: foto seç → media-service'e yükle → identity'ye avatarMediaId bildir → yereli tazele.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val media: MediaRepository,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    var name by mutableStateOf(auth.currentName().orEmpty())     // yerelden anında; me() ile tazelenir
        private set
    var role by mutableStateOf(auth.currentRole().orEmpty())
        private set
    var avatarMediaId by mutableStateOf<String?>(null)           // null → baş-harf rozeti
        private set
    var uploading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    init { refresh() }

    /** /me çek → ad/rol/avatar tazele (avatar yerelde tutulmuyor, ağdan gelir). */
    fun refresh() {
        viewModelScope.launch {
            auth.me().onSuccess { u ->
                name = u.fullName
                role = u.role
                avatarMediaId = u.avatarMediaId
            }
        }
    }

    /** Seçilen fotoğrafı avatar yap: küçült (IO) → media'ya yükle → identity'ye bildir → state tazele. */
    fun changeAvatar(uri: Uri) {
        if (uploading) return
        uploading = true; errorMessage = null
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { downsizeImageToJpeg(appContext, uri, maxDim = 512) }
            if (bytes == null) {
                errorMessage = "Görsel okunamadı."
                uploading = false
                return@launch
            }
            media.upload(bytes, "avatar.jpg", "image/jpeg", MediaScope.PUBLIC)   // avatarı herkes görür
                .onSuccess { m ->
                    auth.setAvatar(m.id)
                        .onSuccess { u -> avatarMediaId = u.avatarMediaId }
                        .onFailure { errorMessage = it.toMessage() }
                }
                .onFailure { errorMessage = it.toMessage() }
            uploading = false
        }
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            auth.logout()
            onDone()
        }
    }
}

private fun Throwable.toMessage(): String = when (this) {
    is HttpException -> if (code() == 401) "Oturum süresi doldu. Tekrar giriş yap." else "Sunucu hatası (${code()})."
    is IOException -> "Sunucuya ulaşılamadı. Bağlantını kontrol et."
    else -> "Fotoğraf güncellenemedi."
}
