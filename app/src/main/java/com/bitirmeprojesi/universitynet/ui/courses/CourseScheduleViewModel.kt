package com.bitirmeprojesi.universitynet.ui.courses

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.ScheduleSlotDto
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

/**
 * Bir dersin haftalık saatleri (ders detayı → "Ders saatleri").
 * Yazma yetkisi backend'de: admin YA DA bu dersin öğretmeni. İstemci düğmeyi role göre gösterir,
 * gerçek kararı backend verir (öğretmen başka dersin saatine dokunmaya kalkarsa 403).
 */
@HiltViewModel
class CourseScheduleViewModel @Inject constructor(
    private val academic: AcademicRepository,
    auth: AuthRepository,
) : ViewModel() {

    val canManage: Boolean = auth.currentRole().let { it == "teacher" || it == "admin" }

    var slots by mutableStateOf<List<ScheduleSlotDto>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var isWorking by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var courseId: String? = null

    fun start(id: String) {
        if (courseId == id) return          // sekmeye her dönüşte yeniden yükleme
        courseId = id
        load()
    }

    fun load() {
        val id = courseId ?: return
        isLoading = true; error = null
        viewModelScope.launch {
            academic.listSchedule(id)
                .onSuccess { slots = it }
                .onFailure { error = it.toMessage() }
            isLoading = false
        }
    }

    /** Saatler "09:00" biçiminde gelir; backend time'a çevirir. onDone yalnız başarıda çağrılır. */
    fun addSlot(dayOfWeek: Int, startTime: String, endTime: String, classroom: String?, onDone: () -> Unit) {
        val id = courseId ?: return
        isWorking = true; error = null
        viewModelScope.launch {
            academic.createSlot(id, dayOfWeek, startTime, endTime, classroom?.ifBlank { null })
                .onSuccess {
                    // Listeye ekleyip yeniden sırala (backend gün+saat sıralı döner, yerelde de koru).
                    slots = (slots + it).sortedWith(compareBy({ s -> s.dayOfWeek }, { s -> s.startTime }))
                    onDone()
                }
                .onFailure { error = it.toMessage() }
            isWorking = false
        }
    }

    /** Var olan oturumu güncelle. Diyalog dört alanı da dolu gönderir (kısmi PATCH'i tam kullanmıyoruz
     *  çünkü kullanıcı hepsini görüp onaylıyor); derslik boş string ise backend temizler. */
    fun updateSlot(slotId: String, dayOfWeek: Int, startTime: String, endTime: String, classroom: String?, onDone: () -> Unit) {
        val id = courseId ?: return
        isWorking = true; error = null
        viewModelScope.launch {
            academic.updateSlot(id, slotId, dayOfWeek, startTime, endTime, classroom)
                .onSuccess { guncel ->
                    slots = slots.map { if (it.id == slotId) guncel else it }
                        .sortedWith(compareBy({ s -> s.dayOfWeek }, { s -> s.startTime }))
                    onDone()
                }
                .onFailure { error = it.toMessage() }
            isWorking = false
        }
    }

    fun deleteSlot(slotId: String) {
        val id = courseId ?: return
        error = null
        viewModelScope.launch {
            academic.deleteSlot(id, slotId)
                .onSuccess { slots = slots.filterNot { it.id == slotId } }
                .onFailure { error = it.toMessage() }
        }
    }

    fun clearError() { error = null }
}

private fun Throwable.toMessage(): String = when (this) {
    is HttpException -> when (code()) {
        400 -> "Bitiş saati başlangıçtan sonra olmalı."
        401 -> "Oturum süresi doldu. Tekrar giriş yap."
        403 -> "Bu dersin saatlerini düzenleme yetkin yok."
        409 -> "Bu dersin aynı gün çakışan bir oturumu var."
        else -> "Sunucu hatası (${code()})."
    }
    is IOException -> "Sunucuya ulaşılamadı. Bağlantını kontrol et."
    else -> "Bir hata oluştu."
}
