package com.bitirmeprojesi.universitynet.ui.home.admin.sistem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.AdminUsageDto
import com.bitirmeprojesi.universitynet.data.network.dto.IndexJobsDto
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingStatsDto
import com.bitirmeprojesi.universitynet.data.network.dto.NotificationStatsDto
import com.bitirmeprojesi.universitynet.data.network.dto.ServisDurumu
import com.bitirmeprojesi.universitynet.data.network.dto.StorageDto
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.data.repository.AssistantRepository
import com.bitirmeprojesi.universitynet.data.repository.DirectoryRepository
import com.bitirmeprojesi.universitynet.data.repository.MediaRepository
import com.bitirmeprojesi.universitynet.data.repository.MeetingRepository
import com.bitirmeprojesi.universitynet.data.repository.NotificationRepository
import com.bitirmeprojesi.universitynet.data.repository.SystemRepository
import com.bitirmeprojesi.universitynet.ui.home.admin.common.apiErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Sistem panosunun sekmeleri. Sıra ekrandaki sırayla aynı. */
enum class SistemSekmesi { SERVISLER, ASISTAN, INDEKS, VERI }

/**
 * Admin "Sistem" panosu — altı ayrı servisin işletim verisini toplar.
 *
 * TASARIM: veri tek yerden gelmiyor ve gelmemeli. Maliyet/indeks assistant'ın, depolama
 * media'nın, bildirim notification'ın, canlı ders meeting'in verisi; sağlık ve olay akışı
 * her servisin kendi ucundan. Ortak bir "istatistik servisi" açmak mikroservis sınırını
 * bozardı — panel TOPLAYICI, sahip değil.
 *
 * TEMBEL YÜKLEME: her sekme kendi verisini İLK açılışında çeker. Hepsini birden çekmek
 * 15+ istek demekti ve panonun açılışı en yavaş servise bağlanırdı.
 *
 * KISMİ BAŞARI NORMAL: assistant kapalıyken depolama kartı görünmeye devam eder; tek hata
 * tüm panoyu karartmaz (zaten "kim düştü" sorusunun cevabı da bu panoda).
 */
@HiltViewModel
class SistemViewModel @Inject constructor(
    private val assistant: AssistantRepository,
    private val media: MediaRepository,
    private val notifications: NotificationRepository,
    private val meetings: MeetingRepository,
    private val system: SystemRepository,
    private val academic: AcademicRepository,
    private val directory: DirectoryRepository,
) : ViewModel() {

    var sekme by mutableStateOf(SistemSekmesi.SERVISLER)
        private set

    // ── Sekme verileri ───────────────────────────────────────────────────────
    var servisler by mutableStateOf<List<ServisDurumu>>(emptyList())
        private set
    var usage by mutableStateOf<AdminUsageDto?>(null)
        private set
    var jobs by mutableStateOf<IndexJobsDto?>(null)
        private set
    var storage by mutableStateOf<StorageDto?>(null)
        private set
    var notifStats by mutableStateOf<NotificationStatsDto?>(null)
        private set
    var meetingStats by mutableStateOf<MeetingStatsDto?>(null)
        private set

    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var mesaj by mutableStateOf<String?>(null)      // aksiyon geri bildirimi ("3 materyal kuyruğa alındı")
        private set

    // user_id → ad ve course_id → "KOD · Ad". Üç servis de kişi/ders başına döküm veriyor
    // ama AD vermiyor (ad identity'nin, ders adı academic'in verisi) → burada çözülüyor.
    var namesById by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var coursesById by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    private val yuklendi = mutableSetOf<SistemSekmesi>()

    init { selectTab(SistemSekmesi.SERVISLER) }

    fun clearMessage() { mesaj = null; error = null }

    fun selectTab(yeni: SistemSekmesi) {
        sekme = yeni
        if (yuklendi.add(yeni)) load(yeni)          // ilk açılış → çek; sonrakiler saklıdan
    }

    /** Yenile düğmesi: AÇIK sekmeyi zorla tazeler (diğerleri saklı kalır). */
    fun refresh() = load(sekme)

    private fun load(hedef: SistemSekmesi) {
        loading = true; error = null
        viewModelScope.launch {
            when (hedef) {
                SistemSekmesi.SERVISLER -> servisler = system.durumlar()

                SistemSekmesi.ASISTAN -> {
                    assistant.adminUsage()
                        .onSuccess { usage = it }
                        .onFailure { error = apiErrorMessage(it) }
                    ensureNames()
                }

                SistemSekmesi.INDEKS -> {
                    assistant.adminIndexJobs()
                        .onSuccess { jobs = it }
                        .onFailure { error = apiErrorMessage(it) }
                    ensureCourses()
                }

                SistemSekmesi.VERI -> {
                    // Üç bağımsız servis → PARALEL. Sırayla yapılsaydı ekran üç ağ turu
                    // boyunca boş kalırdı ve biri yavaşsa diğerleri de beklerdi.
                    val d = async { media.adminStorage() }
                    val n = async { notifications.adminStats() }
                    val m = async { meetings.adminStats() }
                    d.await().onSuccess { storage = it }
                    n.await().onSuccess { notifStats = it }
                    m.await().onSuccess { meetingStats = it }
                    ensureNames()
                }
            }
            loading = false
        }
    }

    private suspend fun ensureNames() {
        if (namesById.isNotEmpty()) return
        directory.directory().onSuccess { liste -> namesById = liste.associate { it.id to it.fullName } }
    }

    /** Ders adları: kuyruk satırında "hangi dersin materyali" görünsün diye (assistant ders
     *  adını bilmiyor ve bilmemeli — bounded context). */
    private suspend fun ensureCourses() {
        if (coursesById.isNotEmpty()) return
        academic.listCourses().onSuccess { liste ->
            coursesById = liste.associate { it.id to "${it.code} · ${it.name}" }
        }
    }

    fun nameFor(userId: String): String = namesById[userId] ?: "Kullanıcı ${userId.take(6)}"
    fun courseFor(courseId: String): String = coursesById[courseId] ?: "Ders ${courseId.take(6)}"

    /** Sınırı aşan/başarısız iş sayısı — sekme başlığındaki uyarı rozeti. */
    val failedJobs: Int get() = jobs?.sayaclar?.get("failed") ?: 0
    val bekleyenJobs: Int
        get() = (jobs?.sayaclar?.get("pending") ?: 0) + (jobs?.sayaclar?.get("running") ?: 0)

    /** Ayakta olmayan servis sayısı — "Servisler" sekmesinin rozeti. */
    val dusukServis: Int get() = servisler.count { !it.ayakta }

    // ── Aksiyonlar ───────────────────────────────────────────────────────────
    /**
     * Yeniden indeksle. [materialId] null → BAYAT olanların hepsi (gömme modeli değişimi).
     * İş kuyruğa yazılır, indexer worker'ı sırası gelince alır → hemen `done` beklenmemeli.
     */
    fun reindex(materialId: String? = null) {
        if (loading) return
        loading = true; error = null; mesaj = null
        viewModelScope.launch {
            assistant.reindex(materialId)
                .onSuccess {
                    mesaj = if (it.kuyrugaAlindi > 0) "${it.kuyrugaAlindi} kayıt kuyruğa alındı."
                            else "Kuyruğa alınacak kayıt bulunamadı."
                    assistant.adminIndexJobs().onSuccess { yeni -> jobs = yeni }
                }
                .onFailure { error = apiErrorMessage(it) }
            loading = false
        }
    }
}
