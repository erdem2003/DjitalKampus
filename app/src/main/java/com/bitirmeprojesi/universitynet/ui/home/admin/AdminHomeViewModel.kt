package com.bitirmeprojesi.universitynet.ui.home.admin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.AdminUsageDto
import com.bitirmeprojesi.universitynet.data.network.dto.IndexJobsDto
import com.bitirmeprojesi.universitynet.data.network.dto.StorageDto
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.data.repository.AdminUserRepository
import com.bitirmeprojesi.universitynet.data.repository.AssistantRepository
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.data.repository.MarketRepository
import com.bitirmeprojesi.universitynet.data.repository.MediaRepository
import com.bitirmeprojesi.universitynet.data.socket.AppSocketManager
import com.bitirmeprojesi.universitynet.domain.model.AdminStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

/**
 * Admin ana ekranının ViewModel'i (Figma "C · Admin Pano").
 *
 * FEAT-FIGMA-C — Pano artık academic `/stats`'in yanında DÖRT AYRI serviste yaşayan veriyi
 * de gösteriyor (asistan maliyeti + indeksleme kuyruğu → assistant, depolama → media, bekleyen
 * şikâyet → market, numarası atanmamış öğrenci → academic+identity). Ortak bir "istatistik
 * servisi" açmak mikroservis sınırını bozardı; panel yalnız TOPLUYOR — aynı felsefe
 * `SystemViewModel`'de de var, buradaki fark bu verinin Pano'nun İLK açılan sekmesinde
 * görünmesi (SystemViewModel'in tembel-yükleme sekmeleri burada YOK, hepsi tek ekran).
 *
 * `stats` (academic) hâlâ AYRI bir durumda: o başarısız olursa ekran mevcut tam-ekran hata
 * durumuna düşer (kritik veri — sayaçların çoğu ondan geliyor). Diğer dördü İSTEĞE BAĞLI:
 * biri düşerse yalnız o kart/satır "—" gösterir, ekranı KARARTMAZ.
 */
@HiltViewModel
class AdminHomeViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val academicRepository: AcademicRepository,
    private val assistantRepository: AssistantRepository,
    private val mediaRepository: MediaRepository,
    private val marketRepository: MarketRepository,
    private val adminUserRepository: AdminUserRepository,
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

    // ── FEAT-FIGMA-C: Pano'nun ek kartları ─────────────────────────────────────
    // Her biri null = "henüz gelmedi ya da başarısız" → ekranda "—"; hiçbiri stats gibi
    // ekranı tam karartmaz (aşağıdaki loadExtras() yorumuna bak).
    var usage by mutableStateOf<AdminUsageDto?>(null)
        private set
    var storage by mutableStateOf<StorageDto?>(null)
        private set
    var indexJobs by mutableStateOf<IndexJobsDto?>(null)
        private set
    var sikayetSayisi by mutableStateOf<Int?>(null)     // market: bekleyen ilan şikâyeti
        private set
    var numarasizOgrenci by mutableStateOf<Int?>(null)  // academic+identity: numarası atanmamış öğrenci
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
        loadExtras()
    }

    /**
     * FEAT-FIGMA-C — asistan maliyeti/indeks, depolama, şikâyet, numarasız-öğrenci sayısı
     * DÖRT bağımsız servisten PARALEL çekiliyor (`SystemViewModel.load(DATA)` deseninin aynısı):
     * sırayla yapılsaydı ekran en yavaş serviste takılı kalırdı. Her `async` kendi başına
     * başarısız olabilir; birinin hatası diğerlerini etkilemez.
     */
    private fun loadExtras() {
        viewModelScope.launch {
            val usageDef = async { assistantRepository.adminUsage() }
            val indexDef = async { assistantRepository.adminIndexJobs() }
            val storageDef = async { mediaRepository.adminStorage() }
            val reportsDef = async { marketRepository.reports() }
            // Numarası atanmamış öğrenci: UsersViewModel.numarasizOgrenciler ile
            // BİREBİR aynı iki çağrı (identity öğrenci listesi ∖ academic profil listesi).
            // Burada TEKRARLANIYOR çünkü sekmeler `saveState` ile izole (bkz. AdminShell) —
            // UsersViewModel'in state'ini paylaşmak sekmeler arası gizli bağ kurardı.
            val ogrencilerDef = async { adminUserRepository.listUsers(role = "student") }
            val profillerDef = async { academicRepository.adminStudents() }

            usageDef.await().onSuccess { usage = it }
            indexDef.await().onSuccess { indexJobs = it }
            storageDef.await().onSuccess { storage = it }
            reportsDef.await().onSuccess { sikayetSayisi = it.size }

            val ogrenciler = ogrencilerDef.await().getOrNull()
            val profiller = profillerDef.await().getOrNull()
            if (ogrenciler != null && profiller != null) {
                val profilliIdler = profiller.map { it.userId }.toSet()
                numarasizOgrenci = ogrenciler.count { it.id !in profilliIdler }
            }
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
