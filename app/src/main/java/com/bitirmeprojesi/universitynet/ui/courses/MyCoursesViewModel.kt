package com.bitirmeprojesi.universitynet.ui.courses

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.MyCourseDto
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingStartedDto
import com.bitirmeprojesi.universitynet.data.meeting.CanliDersMerkezi
import com.bitirmeprojesi.universitynet.data.meeting.DersHedefi
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.data.socket.AppSocketManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

/**
 * "Derslerim" / "Verdiğim Dersler" — /courses/my. Rol backend'de token'dan çözülür
 * (öğrenci=kayıtlı, öğretmen=atalı). Aynı VM ikisini de besler.
 */
@HiltViewModel
class MyCoursesViewModel @Inject constructor(
    private val academic: AcademicRepository,
    private val socket: AppSocketManager,
    private val canliDersMerkezi: CanliDersMerkezi,
) : ViewModel() {

    /** Bildirimden gelen "şu dersi aç" hedefi (bkz. CanliDersMerkezi). */
    val bekleyenHedef: DersHedefi? get() = canliDersMerkezi.bekleyenHedef

    fun hedefTuketildi() = canliDersMerkezi.tuketildi()

    var courses by mutableStateOf<List<MyCourseDto>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    /** Canlı ders şeridi: öğretmen dersi başlattığı anda (uygulama AÇIKSA) burada belirir.
     *  Kalıcı değil — kullanıcı kapatınca gider; kaçırsa telefon bildirimi zaten var. */
    var canliDers by mutableStateOf<MeetingStartedDto?>(null)
        private set

    init {
        load()
        viewModelScope.launch {
            socket.meetingStarted.collect { canliDers = it }
        }
        // Ders bitince şerit ANINDA kalksın. Bu olmadan öğretmen dersi kapattıktan sonra
        // şerit ekranda kalıyor ve öğrenci kapanmış derse "Katıl" demeye çalışıyordu
        // (ekrandan çıkıp girmeden düzelmiyordu).
        viewModelScope.launch {
            socket.meetingEnded.collect { bitti ->
                if (canliDers?.meetingId == bitti.meetingId) canliDers = null
            }
        }
    }

    fun canliDersiKapat() { canliDers = null }

    fun load() {
        isLoading = true; errorMessage = null
        viewModelScope.launch {
            academic.myCourses()
                .onSuccess { courses = it }
                .onFailure { errorMessage = it.toMessage() }
            isLoading = false
        }
    }
}

private fun Throwable.toMessage(): String = when (this) {
    is HttpException -> when (code()) {
        401 -> "Oturum süresi doldu. Tekrar giriş yap."
        else -> "Sunucu hatası (${code()})."
    }
    is IOException -> "Sunucuya ulaşılamadı. Bağlantını kontrol et."
    else -> "Bir hata oluştu."
}
