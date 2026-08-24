package com.bitirmeprojesi.universitynet.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.PreferenceDto
import com.bitirmeprojesi.universitynet.data.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

/**
 * Bildirim tercihleri (Blok 4.4). Liste ve etiketler SUNUCUDAN geliyor — mobil tür adlarını
 * bilmiyor, yeni bir tür eklendiğinde ekran kendiliğinden büyüyor.
 *
 * Anahtar çevrildiğinde ÖNCE yerel durum güncelleniyor (iyimser), sonra sunucu yanıtı asıl
 * kaynak olarak yerine geçiyor. Anahtar tıklandığı anda tepki vermezse kullanıcı ikinci kez
 * dokunur ve tercihi farkında olmadan geri açar.
 */
@HiltViewModel
class NotificationPreferencesViewModel @Inject constructor(
    private val notifications: NotificationRepository,
) : ViewModel() {

    var tercihler by mutableStateOf<List<PreferenceDto>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var working by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init { load() }

    fun load() {
        loading = true; error = null
        viewModelScope.launch {
            notifications.preferences()
                .onSuccess { tercihler = it.tercihler }
                .onFailure { error = it.toMessage() }
            loading = false
        }
    }

    fun toggle(tur: String, acik: Boolean) {
        if (working) return
        val onceki = tercihler
        tercihler = tercihler.map { if (it.tur == tur) it.copy(acik = acik) else it }  // iyimser
        working = true; error = null
        viewModelScope.launch {
            notifications.setPreference(tur, acik)
                .onSuccess { tercihler = it.tercihler }
                .onFailure { e ->
                    tercihler = onceki                     // sunucu reddetti → geri al
                    error = e.toMessage()
                }
            working = false
        }
    }
}

private fun Throwable.toMessage(): String = when (this) {
    is HttpException -> when (code()) {
        401 -> "Oturum süresi doldu. Tekrar giriş yap."
        400 -> "Bu bildirim türü kapatılamıyor."
        else -> "Sunucu hatası (${code()})."
    }
    is IOException -> "Sunucuya ulaşılamadı."
    else -> "Bir hata oluştu."
}
