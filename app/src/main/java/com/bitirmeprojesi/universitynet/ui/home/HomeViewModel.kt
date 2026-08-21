package com.bitirmeprojesi.universitynet.ui.home

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.CreateFeedItemRequest
import com.bitirmeprojesi.universitynet.data.network.dto.DepartmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.FacultyDto
import com.bitirmeprojesi.universitynet.data.network.dto.FeedItemDto
import com.bitirmeprojesi.universitynet.data.repository.MediaScope
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.data.repository.FeedRepository
import com.bitirmeprojesi.universitynet.data.repository.MediaRepository
import com.bitirmeprojesi.universitynet.data.socket.AppSocketManager
import com.bitirmeprojesi.universitynet.util.downsizeImageToJpeg
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

/**
 * Ana Sayfa (feed): duyuru/anket/etkinlik akışı. Öğrenci kendi class_year+department_id'sini academic
 * profilinden alıp feed'e hedefli çeker; öğretmen/admin ayrıca içerik oluşturabilir + kendi/tümünü siler.
 * Öğrenci ve öğretmen kabuğu AYRI örnek kullanır (rol yerelden).
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val feed: FeedRepository,
    private val academic: AcademicRepository,
    private val auth: AuthRepository,
    private val media: MediaRepository,
    private val socket: AppSocketManager,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val role: String = auth.currentRole().orEmpty()
    val myUserId: String = auth.currentUserId().orEmpty()
    val userName: String = auth.currentName().orEmpty()
    val canPost: Boolean = role == "teacher" || role == "admin"

    var items by mutableStateOf<List<FeedItemDto>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var isPosting by mutableStateOf(false)
        private set

    // İçerik oluşturma hedeflemesi için (öğretmen/admin): fakülte + bölüm listeleri.
    var faculties by mutableStateOf<List<FacultyDto>>(emptyList())
        private set
    var departments by mutableStateOf<List<DepartmentDto>>(emptyList())
        private set

    // İçeriğe eklenecek görsel (opsiyonel) — oluşturma ekranında seçilir, submit'te yüklenir.
    var pendingImage by mutableStateOf<Uri?>(null)
        private set

    private var myClassYear: Int? = null
    private var myDepartmentId: String? = null
    private var myFacultyId: String? = null

    init {
        load()
        observeLiveFeed()
    }

    /** Canlı feed: gateway yalnız hedeflemeye uyan öğeyi gönderir → geleni başa ekle (dedup). */
    private fun observeLiveFeed() {
        viewModelScope.launch {
            socket.feedIncoming.collect { incoming ->
                if (items.none { it.id == incoming.id }) items = listOf(incoming) + items
            }
        }
    }

    fun selectImage(uri: Uri) { pendingImage = uri }
    fun clearImage() { pendingImage = null }

    fun load() {
        isLoading = true; error = null
        viewModelScope.launch {
            if (role == "student") {
                // Kendi sınıf+bölümünü al (yoksa/hata → hedefsiz; sorun değil).
                academic.getStudentProfile(myUserId).onSuccess { p ->
                    myClassYear = p.classYear
                    myDepartmentId = p.departmentId
                }
                // Fakülteyi bölümünden çöz → fakülte-hedefli içerikleri de görebilsin.
                if (myFacultyId == null && myDepartmentId != null) {
                    academic.listDepartments().onSuccess { deps ->
                        myFacultyId = deps.firstOrNull { it.id == myDepartmentId }?.facultyId
                    }
                }
            }
            feed.list(myClassYear, myDepartmentId, myFacultyId)
                .onSuccess { items = it }
                .onFailure { error = it.toMessage() }
            isLoading = false
        }
    }

    /** İçerik oluşturma ekranı açılırken çağrılır → fakülte/bölüm seçicileri için taze veri. */
    fun loadTargetingData() {
        if (!canPost) return
        viewModelScope.launch {
            academic.listFaculties().onSuccess { faculties = it }
            academic.listDepartments().onSuccess { departments = it }
        }
    }

    fun vote(itemId: String, optionId: String) {
        viewModelScope.launch {
            feed.vote(itemId, optionId)
                .onSuccess { updated -> items = items.map { if (it.id == updated.id) updated else it } }
                .onFailure { error = it.toMessage() }
        }
    }

    fun create(request: CreateFeedItemRequest, onDone: () -> Unit) {
        if (isPosting) return
        isPosting = true; error = null
        viewModelScope.launch {
            // Görsel varsa önce küçült + media-service'e yükle → media_id'yi isteğe iliştir.
            var mediaId: String? = null
            val uri = pendingImage
            if (uri != null) {
                val bytes = downsizeImageToJpeg(context, uri)
                if (bytes == null) { error = "Görsel okunamadı."; isPosting = false; return@launch }
                val up = media.upload(bytes, "feed.jpg", "image/jpeg", MediaScope.PUBLIC)   // feed görseli akışta herkese açık
                if (up.isFailure) { error = "Görsel yüklenemedi."; isPosting = false; return@launch }
                mediaId = up.getOrNull()?.id
            }
            feed.create(request.copy(mediaId = mediaId))
                .onSuccess { newItem ->
                    // Canlı push yazana da gelebilir → çift eklemeyi önle.
                    if (items.none { it.id == newItem.id }) items = listOf(newItem) + items
                    pendingImage = null
                    onDone()
                }
                .onFailure { error = it.toMessage() }
            isPosting = false
        }
    }

    // ── Süresi geçenler (yalnız admin) ───────────────────────────────────────
    // Süresi dolan içerik akıştan DÜŞÜYOR ama silinmiyor; bu ekran onun tek görünür yeri.
    // "Çöp kutusu" değil arşiv: 'geçen dönem ne duyurmuştuk' sorusunun cevabı burada.
    var arsivAcik by mutableStateOf(false)
        private set
    var arsiv by mutableStateOf<List<FeedItemDto>>(emptyList())
        private set
    var arsivYukleniyor by mutableStateOf(false)
        private set

    val canSeeArchive: Boolean get() = role == "admin"

    fun openArchive() {
        if (!canSeeArchive) return
        arsivAcik = true; arsivYukleniyor = true; error = null
        viewModelScope.launch {
            feed.listExpired()
                .onSuccess { arsiv = it }
                .onFailure { error = it.toMessage() }
            arsivYukleniyor = false
        }
    }

    fun closeArchive() { arsivAcik = false }

    /** Arşivden kalıcı silme — otomatik silme işaretlenmemiş eski içerikler için. */
    fun deleteFromArchive(itemId: String) {
        viewModelScope.launch {
            feed.delete(itemId)
                .onSuccess { arsiv = arsiv.filter { it.id != itemId } }
                .onFailure { error = it.toMessage() }
        }
    }

    fun canDelete(item: FeedItemDto): Boolean = role == "admin" || item.authorId == myUserId

    fun delete(itemId: String) {
        viewModelScope.launch {
            feed.delete(itemId)
                .onSuccess { items = items.filter { it.id != itemId } }
                .onFailure { error = it.toMessage() }
        }
    }
}

private fun Throwable.toMessage(): String = when (this) {
    is HttpException -> when (code()) {
        401 -> "Oturum süresi doldu. Tekrar giriş yap."
        403 -> "Bunun için yetkin yok."
        else -> "Sunucu hatası (${code()})."
    }
    is IOException -> "Sunucuya ulaşılamadı. Bağlantını kontrol et."
    else -> "Bir hata oluştu."
}
