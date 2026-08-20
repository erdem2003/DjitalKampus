package com.bitirmeprojesi.universitynet.ui.home.admin.sistem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.AdminUsageDto
import com.bitirmeprojesi.universitynet.data.network.dto.IndexJobsDto
import com.bitirmeprojesi.universitynet.data.network.dto.StorageDto
import com.bitirmeprojesi.universitynet.data.repository.AssistantRepository
import com.bitirmeprojesi.universitynet.data.repository.DirectoryRepository
import com.bitirmeprojesi.universitynet.data.repository.MediaRepository
import com.bitirmeprojesi.universitynet.ui.home.admin.common.apiErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Admin "Sistem" panosu — beş ölü veri kaynağını tek ekranda toplar.
 *
 * TASARIM: veri TEK yerden gelmiyor ve gelmemeli. Asistan kullanımı/maliyeti ve indeksleme
 * kuyruğu assistant-service'in, depolama media-service'in verisi. Ortak bir "istatistik
 * servisi" açmak mikroservis sınırını bozardı (her servis kendi verisinin sahibi) — panel
 * TOPLAYICI, sahip değil. Bu yüzden üç çağrı PARALEL yapılıyor (async/await): sıralı
 * yapılsaydı ekran üç ağ turu boyunca boş kalırdı.
 *
 * Kısmi başarı normaldir: assistant kapalıyken depolama yine görünür. Tek bir hata tüm
 * panoyu karartmıyor, her kart kendi durumunu taşıyor.
 */
@HiltViewModel
class SistemViewModel @Inject constructor(
    private val assistant: AssistantRepository,
    private val media: MediaRepository,
    private val directory: DirectoryRepository,
) : ViewModel() {

    var usage by mutableStateOf<AdminUsageDto?>(null)
        private set
    var jobs by mutableStateOf<IndexJobsDto?>(null)
        private set
    var storage by mutableStateOf<StorageDto?>(null)
        private set

    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)          // yalnız HEPSİ başarısızsa dolar

    // user_id → ad. Üç servis de kişi başına döküm veriyor ama AD vermiyor (ad identity'nin
    // verisi, bounded context) → rehberden bir kez çözülüp iki listede de kullanılıyor.
    var namesById by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    init { load() }

    fun load() {
        loading = true; error = null
        viewModelScope.launch {
            val u = async { assistant.adminUsage() }
            val j = async { assistant.adminIndexJobs() }
            val s = async { media.adminStorage() }

            val usageR = u.await(); val jobsR = j.await(); val storageR = s.await()
            usageR.onSuccess { usage = it }
            jobsR.onSuccess { jobs = it }
            storageR.onSuccess { storage = it }

            if (usageR.isFailure && jobsR.isFailure && storageR.isFailure) {
                error = apiErrorMessage(usageR.exceptionOrNull()!!)
            }
            ensureNames()
            loading = false
        }
    }

    private suspend fun ensureNames() {
        if (namesById.isNotEmpty()) return
        directory.directory().onSuccess { list -> namesById = list.associate { it.id to it.fullName } }
    }

    fun nameFor(userId: String): String = namesById[userId] ?: "Kullanıcı ${userId.take(6)}"

    /** Başarısız indeksleme işi sayısı — panonun tek "aksiyon gerektirir" sinyali. */
    val failedJobs: Int get() = jobs?.sayaclar?.get("failed") ?: 0
}
