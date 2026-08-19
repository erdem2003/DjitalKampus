package com.bitirmeprojesi.universitynet.ui.market

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.CategoryDto
import com.bitirmeprojesi.universitynet.data.network.dto.CreateListingRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ListingDto
import com.bitirmeprojesi.universitynet.data.network.dto.MyCourseDto
import com.bitirmeprojesi.universitynet.data.network.dto.PublicProfileDto
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.data.repository.DirectoryRepository
import com.bitirmeprojesi.universitynet.data.repository.MarketRepository
import com.bitirmeprojesi.universitynet.data.repository.MediaRepository
import com.bitirmeprojesi.universitynet.data.repository.MediaScope
import com.bitirmeprojesi.universitynet.util.downsizeImageToJpeg
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Liste ekranının hangi kaynağı gösterdiği. */
enum class MarketSekmesi { HEPSI, DERSLERIM, FAVORILER, ILANLARIM }

@HiltViewModel
class MarketViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val repo: MarketRepository,
    private val media: MediaRepository,
    private val academic: AcademicRepository,
    private val directory: DirectoryRepository,
    private val auth: AuthRepository,
) : ViewModel() {

    val myUserId: String? = auth.currentUserId()
    val role: String = auth.currentRole().orEmpty()

    /** Admin ilan veremez; şikâyetleri görür ve kaldırır. */
    val ilanVerebilir: Boolean = role == "student" || role == "teacher"

    var kategoriler by mutableStateOf<List<CategoryDto>>(emptyList()); private set
    var derslerim by mutableStateOf<List<MyCourseDto>>(emptyList()); private set

    var sekme by mutableStateOf(MarketSekmesi.HEPSI); private set
    var ilanlar by mutableStateOf<List<ListingDto>>(emptyList()); private set
    var yukleniyor by mutableStateOf(false); private set
    var dahaYukleniyor by mutableStateOf(false); private set
    var hata by mutableStateOf<String?>(null); private set

    var arama by mutableStateOf(""); private set
    var kategoriFiltre by mutableStateOf<Int?>(null); private set
    private var cursor: String? = null

    /** Açık ilan detayı; null ise liste görünür. */
    var secili by mutableStateOf<ListingDto?>(null); private set
    var olusturmaAcik by mutableStateOf(false); private set
    var gonderiliyor by mutableStateOf(false); private set

    /** Seçilen ama henüz yüklenmemiş fotoğraflar (oluşturma ekranı). */
    var bekleyenFotolar by mutableStateOf<List<Uri>>(emptyList()); private set

    init {
        viewModelScope.launch {
            repo.categories().onSuccess { kategoriler = it }
            academic.myCourses().onSuccess { derslerim = it }
        }
        yenile()
    }

    // ── Liste ───────────────────────────────────────────────────────────────
    fun sekmeSec(yeni: MarketSekmesi) {
        if (sekme == yeni) return
        sekme = yeni
        yenile()
    }

    fun aramaDegis(yeni: String) { arama = yeni }

    fun aramaUygula() = yenile()

    fun kategoriSec(id: Int?) {
        kategoriFiltre = id
        yenile()
    }

    fun yenile() {
        cursor = null
        yukleniyor = true
        hata = null
        viewModelScope.launch {
            sayfaGetir(ilkSayfa = true)
            yukleniyor = false
        }
    }

    /** Listenin sonuna gelindi — sonraki sayfayı ekle. */
    fun dahaYukle() {
        if (dahaYukleniyor || cursor == null) return
        dahaYukleniyor = true
        viewModelScope.launch {
            sayfaGetir(ilkSayfa = false)
            dahaYukleniyor = false
        }
    }

    private suspend fun sayfaGetir(ilkSayfa: Boolean) {
        val sonuc = when (sekme) {
            MarketSekmesi.ILANLARIM -> repo.myListings(cursor = cursor)
            MarketSekmesi.FAVORILER -> repo.listings(cursor = cursor, favorites = true)
            MarketSekmesi.DERSLERIM -> repo.listings(
                cursor = cursor, courseIds = derslerim.map { it.id },
                categoryId = kategoriFiltre, q = arama)
            MarketSekmesi.HEPSI -> repo.listings(
                cursor = cursor, categoryId = kategoriFiltre, q = arama)
        }
        sonuc
            .onSuccess { sayfa ->
                ilanlar = if (ilkSayfa) sayfa.items else ilanlar + sayfa.items
                cursor = sayfa.nextCursor
            }
            .onFailure { hata = hataMetni(it) }
    }

    // ── Detay ───────────────────────────────────────────────────────────────
    fun ilaniAc(id: String) {
        viewModelScope.launch {
            repo.listing(id).onSuccess { secili = it }.onFailure { hata = hataMetni(it) }
        }
    }

    fun detayiKapat() { secili = null }

    fun favoriDegistir(ilan: ListingDto) {
        val yeni = !ilan.isFavorite
        // İyimser güncelleme: dokunma anında tepki versin, sunucu arkadan yetişsin.
        guncelle(ilan.id) {
            it.copy(isFavorite = yeni,
                    favoriteCount = (it.favoriteCount + if (yeni) 1 else -1).coerceAtLeast(0))
        }
        viewModelScope.launch {
            repo.setFavorite(ilan.id, yeni).onFailure {
                guncelle(ilan.id) { e ->
                    e.copy(isFavorite = !yeni,
                           favoriteCount = (e.favoriteCount + if (yeni) -1 else 1).coerceAtLeast(0))
                }
                hata = hataMetni(it)
            }
        }
    }

    fun durumDegistir(ilan: ListingDto, durum: String) {
        viewModelScope.launch {
            repo.setStatus(ilan.id, durum)
                .onSuccess { guncelle(ilan.id) { it.copy(status = durum) }; yenile() }
                .onFailure { hata = hataMetni(it) }
        }
    }

    fun yenidenYayinla(ilan: ListingDto) {
        viewModelScope.launch {
            repo.republish(ilan.id)
                .onSuccess { guncelle(ilan.id) { it.copy(status = "active") }; yenile() }
                .onFailure { hata = hataMetni(it) }
        }
    }

    fun sikayetEt(ilan: ListingDto, sebep: String) {
        viewModelScope.launch {
            repo.report(ilan.id, sebep).onFailure { hata = hataMetni(it) }
        }
    }

    fun adminKaldir(ilan: ListingDto) {
        viewModelScope.launch {
            repo.adminRemove(ilan.id).onSuccess { secili = null; yenile() }
                .onFailure { hata = hataMetni(it) }
        }
    }

    /** Satıcının adı/avatarı market'te TUTULMUYOR (bounded context) — identity'den çözülüyor. */
    suspend fun saticiProfili(userId: String): PublicProfileDto? =
        directory.profile(userId).getOrNull()

    // ── Oluşturma ───────────────────────────────────────────────────────────
    fun olusturmayiAc() { olusturmaAcik = true; bekleyenFotolar = emptyList() }
    fun olusturmayiKapat() { olusturmaAcik = false; bekleyenFotolar = emptyList() }

    fun fotoEkle(uri: Uri) {
        if (bekleyenFotolar.size >= 5) return
        bekleyenFotolar = bekleyenFotolar + uri
    }

    fun fotoCikar(uri: Uri) { bekleyenFotolar = bekleyenFotolar - uri }

    fun ilanOlustur(categoryId: Int, baslik: String, aciklama: String,
                    fiyatTl: String, courseId: String?, onTamam: () -> Unit) {
        if (gonderiliyor) return
        gonderiliyor = true
        hata = null
        viewModelScope.launch {
            val mediaIds = mutableListOf<String>()
            for (uri in bekleyenFotolar) {
                val bayt = downsizeImageToJpeg(appContext, uri, maxDim = 1280, quality = 85)
                if (bayt != null) {
                    media.upload(bayt, "listing.jpg", "image/jpeg", scope = MediaScope.PUBLIC)
                        .onSuccess { mediaIds += it.id }
                }
            }
            repo.create(CreateListingRequest(
                categoryId = categoryId,
                title = baslik.trim(),
                description = aciklama.trim().ifBlank { null },
                priceKurus = fiyatKurusa(fiyatTl),
                courseId = courseId,
                mediaIds = mediaIds,
            )).onSuccess {
                olusturmayiKapat()
                yenile()
                onTamam()
            }.onFailure { hata = hataMetni(it) }
            gonderiliyor = false
        }
    }

    fun hatayiTemizle() { hata = null }

    // ── Yardımcılar ─────────────────────────────────────────────────────────
    private fun guncelle(id: String, donustur: (ListingDto) -> ListingDto) {
        ilanlar = ilanlar.map { if (it.id == id) donustur(it) else it }
        secili?.takeIf { it.id == id }?.let { secili = donustur(it) }
    }

    /** "125,50" ya da "125.50" → 12550 kuruş. Boş/bozuk → 0 (ücretsiz). */
    private fun fiyatKurusa(metin: String): Long {
        val temiz = metin.trim().replace(" ", "").replace(',', '.')
        if (temiz.isEmpty()) return 0
        val d = temiz.toDoubleOrNull() ?: return 0
        return Math.round(d * 100)
    }

    private fun hataMetni(t: Throwable): String = when ((t as? retrofit2.HttpException)?.code()) {
        400 -> "İşlem yapılamadı — ilan sınırına ulaşmış ya da durumu değişmiş olabilir."
        403 -> "Bu işlem için yetkiniz yok."
        404 -> "İlan bulunamadı."
        422 -> "Girdiğiniz bilgileri kontrol edin."
        else -> "Bağlantı hatası. İnternetinizi kontrol edin."
    }
}
