package com.bitirmeprojesi.universitynet.ui.courses

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.AssignmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.MaterialDto
import com.bitirmeprojesi.universitynet.data.network.dto.SubmissionRowDto
import com.bitirmeprojesi.universitynet.data.repository.MediaScope
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.data.repository.CoursewareRepository
import com.bitirmeprojesi.universitynet.data.repository.DirectoryRepository
import com.bitirmeprojesi.universitynet.data.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import javax.inject.Inject

/**
 * Ders detayı: materyal + ödev + teslim. Rol token'dan (öğretmen yönetir, öğrenci teslim eder).
 * Dosya seç→media'ya yükle→courseware'e media_id; aç→media'dan indir→FileProvider ile harici uygulama.
 * Öğretmen teslim listesinde öğrenci adı rehberden (identity) çözülür (bounded context).
 */
@HiltViewModel
class CoursewareViewModel @Inject constructor(
    private val courseware: CoursewareRepository,
    private val media: MediaRepository,
    private val directory: DirectoryRepository,
    private val auth: AuthRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val role: String = auth.currentRole().orEmpty()
    val canManage: Boolean = role == "teacher" || role == "admin"

    private var courseId: String = ""

    var materials by mutableStateOf<List<MaterialDto>>(emptyList())
        private set
    var assignments by mutableStateOf<List<AssignmentDto>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var isWorking by mutableStateOf(false)   // yükleme/oluşturma/teslim sürüyor
        private set

    // Yoklama kartı özeti (hub): öğrenci → "8/10 katıldın", öğretmen → "3 yoklama".
    var attendanceSummary by mutableStateOf<String?>(null)
        private set

    // Dosya açma (indir→FileProvider→ACTION_VIEW ekranda)
    var fileToOpen by mutableStateOf<Uri?>(null)
        private set
    var fileToOpenMime by mutableStateOf<String?>(null)
        private set
    var downloadingMediaId by mutableStateOf<String?>(null)   // önizleme (göz) için indiriliyor
        private set
    var savingMediaId by mutableStateOf<String?>(null)        // cihaza indirme için indiriliyor
        private set
    var savedMessage by mutableStateOf<String?>(null)         // "İndirildi: ..." (ekran Toast gösterir)
        private set

    // Öğretmen teslim takip paneli
    var submissionsFor by mutableStateOf<AssignmentDto?>(null)
        private set
    var submissions by mutableStateOf<List<SubmissionRowDto>>(emptyList())
        private set
    var submissionsLoading by mutableStateOf(false)
        private set
    var namesById by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    fun start(courseId: String) {
        if (this.courseId == courseId && (materials.isNotEmpty() || assignments.isNotEmpty())) return
        this.courseId = courseId
        load()
    }

    fun load() {
        if (courseId.isBlank()) return
        isLoading = true; error = null
        viewModelScope.launch {
            courseware.listMaterials(courseId).onSuccess { materials = it }.onFailure { error = it.toMessage() }
            courseware.listAssignments(courseId).onSuccess { assignments = it }.onFailure { error = it.toMessage() }
            loadAttendanceSummary()
            isLoading = false
        }
    }

    /** Hub'daki Yoklama kartı için özet metni (rol'e göre). Hata olursa kart yine çalışır (özet null). */
    private suspend fun loadAttendanceSummary() {
        if (role == "student") {
            courseware.myAttendance(courseId).onSuccess { rows ->
                val attended = rows.count { it.attended }
                attendanceSummary = if (rows.isEmpty()) "Henüz yoklama yok" else "$attended/${rows.size} katıldın"
            }
        } else {
            courseware.listAttendanceSessions(courseId).onSuccess { list ->
                attendanceSummary = if (list.isEmpty()) "Yoklama başlat" else "${list.size} yoklama"
            }
        }
    }

    // ── Materyal (öğretmen) ─────────────────────────────────────────────────
    fun createMaterial(uri: Uri, title: String, description: String?) {
        if (isWorking) return
        isWorking = true; error = null
        viewModelScope.launch {
            val mediaId = uploadFile(uri)
            if (mediaId == null) { isWorking = false; return@launch }
            courseware.createMaterial(courseId, title.trim(), description?.trim()?.ifBlank { null }, mediaId)
                .onSuccess { materials = listOf(it) + materials }
                .onFailure { error = it.toMessage() }
            isWorking = false
        }
    }

    fun deleteMaterial(id: String) {
        viewModelScope.launch {
            courseware.deleteMaterial(id).onSuccess { materials = materials.filter { m -> m.id != id } }
                .onFailure { error = it.toMessage() }
        }
    }

    // ── Ödev (öğretmen) ─────────────────────────────────────────────────────
    fun createAssignment(title: String, description: String?, dueIso: String, uri: Uri?) {
        if (isWorking) return
        isWorking = true; error = null
        viewModelScope.launch {
            var mediaId: String? = null
            if (uri != null) {
                mediaId = uploadFile(uri)
                if (mediaId == null) { isWorking = false; return@launch }
            }
            courseware.createAssignment(courseId, title.trim(), description?.trim()?.ifBlank { null }, dueIso, mediaId)
                .onSuccess { assignments = listOf(it) + assignments }
                .onFailure { error = it.toMessage() }
            isWorking = false
        }
    }

    fun deleteAssignment(id: String) {
        viewModelScope.launch {
            courseware.deleteAssignment(id).onSuccess { assignments = assignments.filter { a -> a.id != id } }
                .onFailure { error = it.toMessage() }
        }
    }

    // ── Teslim (öğrenci) ────────────────────────────────────────────────────
    fun submit(assignmentId: String, uri: Uri, onDone: () -> Unit = {}) {
        if (isWorking) return
        isWorking = true; error = null
        viewModelScope.launch {
            val mediaId = uploadFile(uri)
            if (mediaId == null) { isWorking = false; return@launch }
            courseware.submit(assignmentId, mediaId)
                .onSuccess { row ->
                    // Kendi durumumu güncelle (my_media_id + gecikme).
                    assignments = assignments.map {
                        if (it.id == assignmentId) it.copy(myMediaId = row.mediaId, myIsLate = row.isLate, mySubmittedAt = row.submittedAt) else it
                    }
                    onDone()
                }
                .onFailure { error = it.toMessage() }
            isWorking = false
        }
    }

    /** Öğrencinin SEÇTİĞİ (henüz göndermediği) yerel dosyanın adı (önizleme paneli için). */
    fun localFileName(uri: Uri): String = fileName(uri)

    // ── Öğretmen teslim takip paneli ─────────────────────────────────────────
    fun openSubmissions(assignment: AssignmentDto) {
        submissionsFor = assignment
        submissions = emptyList()
        submissionsLoading = true
        viewModelScope.launch {
            courseware.listSubmissions(assignment.id).onSuccess { submissions = it }.onFailure { error = it.toMessage() }
            if (namesById.isEmpty()) {
                directory.directory().onSuccess { users -> namesById = users.associate { it.id to it.fullName } }
            }
            submissionsLoading = false
        }
    }

    fun closeSubmissions() { submissionsFor = null; submissions = emptyList() }
    fun nameFor(userId: String): String = namesById[userId] ?: "Öğrenci ${userId.take(6)}"

    // ── Dosya aç (materyal / ödev eki / teslim) ──────────────────────────────
    fun openFile(mediaId: String) {
        if (downloadingMediaId != null) return
        downloadingMediaId = mediaId; error = null
        viewModelScope.launch {
            val meta = media.metadata(mediaId).getOrElse { error = it.toMessage(); downloadingMediaId = null; return@launch }
            val data = media.download(mediaId).getOrElse { error = it.toMessage(); downloadingMediaId = null; return@launch }
            val uri = withContext(Dispatchers.IO) { writeCacheFile(meta.originalName ?: "dosya", data) }
            if (uri == null) error = "Dosya açılamadı." else { fileToOpenMime = meta.contentType; fileToOpen = uri }
            downloadingMediaId = null
        }
    }

    fun consumedFileToOpen() { fileToOpen = null; fileToOpenMime = null }
    fun clearError() { error = null }
    fun consumeSavedMessage() { savedMessage = null }

    /** Dosyayı cihazın "İndirilenler" klasörüne kaydet (göz=önizleme, bu=indir). minSdk 30 → izinsiz. */
    fun saveFile(mediaId: String) {
        if (savingMediaId != null) return
        savingMediaId = mediaId; error = null
        viewModelScope.launch {
            val meta = media.metadata(mediaId).getOrElse { error = it.toMessage(); savingMediaId = null; return@launch }
            val data = media.download(mediaId).getOrElse { error = it.toMessage(); savingMediaId = null; return@launch }
            val name = meta.originalName ?: "dosya"
            val ok = withContext(Dispatchers.IO) { saveToDownloads(name, meta.contentType, data) }
            savedMessage = if (ok) "İndirildi: $name" else "İndirme başarısız."
            savingMediaId = null
        }
    }

    private fun saveToDownloads(name: String, mime: String, bytes: ByteArray): Boolean = try {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        if (uri == null) false else {
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
            values.clear(); values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        }
    } catch (e: Exception) {
        false
    }

    // ── Yardımcılar ──────────────────────────────────────────────────────────
    /** Uri → baytları oku → media'ya yükle → media_id. Hata olursa error set + null. */
    private suspend fun uploadFile(uri: Uri): String? {
        val bytes = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        }
        if (bytes == null) { error = "Dosya okunamadı."; return null }
        val name = fileName(uri)
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        return media.upload(bytes, name, mime, MediaScope.course(courseId))   // yalnız dersin üyeleri
            .getOrElse { error = "Dosya yüklenemedi."; null }?.id
    }

    private fun fileName(uri: Uri): String {
        var name = "dosya"
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (i >= 0) c.getString(i)?.let { name = it }
                }
            }
        }
        return name
    }

    private fun writeCacheFile(name: String, bytes: ByteArray): Uri? = try {
        val dir = File(context.cacheDir, "downloads").apply { mkdirs() }
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "dosya" }
        val file = File(dir, safe).apply { writeBytes(bytes) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (e: Exception) {
        null
    }
}

private fun Throwable.toMessage(): String = when (this) {
    is HttpException -> when (code()) {
        401 -> "Oturum süresi doldu. Tekrar giriş yap."
        403 -> "Bunun için yetkin yok."
        404 -> "Bulunamadı."
        else -> "Sunucu hatası (${code()})."
    }
    is IOException -> "Sunucuya ulaşılamadı. Bağlantını kontrol et."
    else -> "Bir hata oluştu."
}
