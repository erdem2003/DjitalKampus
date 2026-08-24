package com.bitirmeprojesi.universitynet.ui.courses

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.MyScheduleDto
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject

/**
 * Haftalık program — /schedule/my. Rol backend'de token'dan çözülür
 * (öğrenci = kayıtlı dersleri, öğretmen = verdiği dersler).
 */
@HiltViewModel
class WeeklyScheduleViewModel @Inject constructor(
    private val academic: AcademicRepository,
) : ViewModel() {

    var slots by mutableStateOf<List<MyScheduleDto>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    /** Bugünün günü (0=Pazartesi) — listede bugünü vurgulamak için. */
    val bugun: Int = LocalDate.now().dayOfWeek.value - 1

    // FEAT-FIGMA-C — Figma "C · Haftalık Program" (28:2) her hafta içi/sonu gününü gösteriyor
    // (ders yoksa "Ders yok" satırıyla) → artık 0..6 (Pazartesi..Pazar) TÜM günler dönüyor,
    // boş gün için boş liste geliyor. Eskiden yalnız dolu günler listeleniyordu.
    /** Güne göre gruplanmış, Pazartesi'den Pazar'a TÜM günler (0..6); boş günde liste boş. */
    val gunlere: List<Pair<Int, List<MyScheduleDto>>>
        get() = (0..6).map { gun -> gun to slots.filter { it.dayOfWeek == gun }.sortedBy { it.startTime } }

    init { load() }

    fun load() {
        isLoading = true; errorMessage = null
        viewModelScope.launch {
            academic.mySchedule()
                .onSuccess { slots = it }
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
