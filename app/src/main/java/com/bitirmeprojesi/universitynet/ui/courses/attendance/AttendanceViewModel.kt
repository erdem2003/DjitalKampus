package com.bitirmeprojesi.universitynet.ui.courses.attendance

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceQrDto
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceRecordDto
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceRosterDto
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceSessionDto
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceSummaryDto
import com.bitirmeprojesi.universitynet.data.network.dto.MyAttendanceDto
import com.bitirmeprojesi.universitynet.data.network.dto.MyAttendanceSummaryDto
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.data.repository.CoursewareRepository
import com.bitirmeprojesi.universitynet.data.repository.DirectoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

/**
 * QR yoklama — TEK ViewModel, iki rol.
 *
 * Öğretmen: oturum aç (Hafta 1...) → sunucudan ~refresh_in sn'de bir yeni KOD çek → QR yenilenir
 *   (kod HMAC, sunucuda üretilir; istemci secret'i görmez) + katılanları canlı listele → Bitir.
 * Öğrenci: kamerayla QR oku → "uninet-att:<session>:<code>" ayrıştır → /scan → sonuç.
 */
@HiltViewModel
class AttendanceViewModel @Inject constructor(
    private val courseware: CoursewareRepository,
    private val directory: DirectoryRepository,
    private val academic: AcademicRepository,
    auth: AuthRepository,
) : ViewModel() {

    val role: String = auth.currentRole().orEmpty()
    val canManage: Boolean = role == "teacher" || role == "admin"

    private var courseId: String = ""

    // ── Ortak ───────────────────────────────────────────────────────────────
    var error by mutableStateOf<String?>(null)
        private set
    var working by mutableStateOf(false)
        private set

    fun clearError() { error = null }

    // ── Öğretmen tarafı ───────────────────────────────────────────────────────
    var sessions by mutableStateOf<List<AttendanceSessionDto>>(emptyList())
        private set
    var activeSession by mutableStateOf<AttendanceSessionDto?>(null)   // canlı yürüyen oturum
        private set
    var currentQr by mutableStateOf<AttendanceQrDto?>(null)            // o anki QR (polling ile yenilenir)
        private set
    var records by mutableStateOf<List<AttendanceRecordDto>>(emptyList())
        private set
    var namesById by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var numbersById by mutableStateOf<Map<String, String>>(emptyMap())   // user_id → öğrenci no
        private set

    private var pollJob: Job? = null

    fun start(courseId: String) {
        if (this.courseId == courseId) return
        this.courseId = courseId
        if (canManage) {
            loadSessions()
            loadNumbers()          // öğrenci numaraları (ders listesi açılışında BİR kez)
            loadSummary()
        } else {
            loadMyAttendance()
        }
    }

    /** Öğrenci numaraları — academic'in derse özel ucundan (numara identity'de değil academic'te,
     *  ve /directory'de DEĞİL: orası girişli herkese açık olduğu için numara oraya konulamaz). */
    private fun loadNumbers() {
        viewModelScope.launch {
            academic.courseRoster(courseId).onSuccess { satirlar ->
                numbersById = satirlar.filter { it.studentNumber != null }
                    .associate { it.userId to it.studentNumber!! }
            }
            // Hata kritik DEĞİL: numara görünmez ama yoklama listesi çalışmaya devam eder.
        }
    }

    fun loadSessions() {
        viewModelScope.launch {
            courseware.listAttendanceSessions(courseId)
                .onSuccess { sessions = it }
                .onFailure { error = it.toMessage() }
        }
    }

    /** Yeni oturum aç (başlık opsiyonel) → hemen canlı QR akışını başlat. */
    fun openSession(title: String?) {
        if (working) return
        working = true; error = null
        viewModelScope.launch {
            courseware.openAttendanceSession(courseId, title?.trim()?.ifBlank { null })
                .onSuccess { s -> activeSession = s; records = emptyList(); startPolling(s.id); loadSessions() }
                .onFailure { error = it.toMessage() }
            working = false
        }
    }

    /** Zaten açık bir oturumu (listeden) yeniden yürüt — QR akışını sürdür. */
    fun resumeSession(session: AttendanceSessionDto) {
        if (!session.isOpen) return
        activeSession = session; records = emptyList(); startPolling(session.id)
    }

    /** Canlı QR döngüsü: kodu çek → katılanları çek → refresh_in kadar bekle → tekrar. */
    private fun startPolling(sessionId: String) {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                val qr = courseware.attendanceQr(sessionId).getOrNull()
                if (qr != null) currentQr = qr
                courseware.attendanceRecords(sessionId).onSuccess { records = it }
                ensureNames()
                val wait = (qr?.refreshIn ?: 10).coerceIn(1, 10)
                delay(wait * 1000L)
            }
        }
    }

    fun closeSession() {
        val s = activeSession ?: return
        pollJob?.cancel(); pollJob = null
        viewModelScope.launch {
            courseware.closeAttendanceSession(s.id)
                // Oturum kapanınca devamsızlık yüzdeleri DEĞİŞİR (yalnız kapalı oturumlar sayılır)
                // → panel bayat kalmasın diye özet de tazelenir.
                .onSuccess { activeSession = null; currentQr = null; loadSessions(); loadSummary() }
                .onFailure { error = it.toMessage() }
        }
    }

    // ── Öğretmen: oturum detayı (roster) ──────────────────────────────────────
    // Bir oturuma dokununca: dersin TÜM öğrencileri + katıldı mı (katılanlar önce, gelmeyen = ✗).
    var rosterSession by mutableStateOf<AttendanceSessionDto?>(null)   // açık roster detayı (null → liste)
        private set
    var roster by mutableStateOf<List<AttendanceRosterDto>>(emptyList())
        private set
    var loadingRoster by mutableStateOf(false)
        private set

    val rosterAttended: Int get() = roster.count { it.attended }

    /** Listeden bir oturuma dokunulunca detayını (kim katıldı / kim gelmedi) çek. */
    fun openRoster(session: AttendanceSessionDto) {
        rosterSession = session; roster = emptyList(); loadingRoster = true
        viewModelScope.launch {
            courseware.sessionRoster(session.id)
                .onSuccess { roster = it }
                .onFailure { error = it.toMessage() }
            ensureNames()
            loadingRoster = false
        }
    }

    /** Detaydan listeye dön. */
    fun closeRoster() { rosterSession = null; roster = emptyList() }

    /** Katılan öğrenci adlarını rehberden bir kez çöz (bounded context: ad messaging/courseware'de değil). */
    private suspend fun ensureNames() {
        if (namesById.isNotEmpty()) return
        directory.directory().onSuccess { users -> namesById = users.associate { it.id to it.fullName } }
    }

    fun nameFor(userId: String): String = namesById[userId] ?: "Öğrenci ${userId.take(6)}"

    /** Öğrenci numarası — profili atanmamış öğrencide null (satır bozulmasın diye alt satır çizilmez). */
    fun numberFor(userId: String): String? = numbersById[userId]

    // ── Öğretmen: devamsızlık paneli (F28 Faz 4) ─────────────────────────────
    // Ayrı sekme: oturum listesi "bu hafta kim geldi", devamsızlık "dönem boyunca kim riskte".
    // İkisi farklı soru, aynı ekrana sığmazdı.
    var showSummary by mutableStateOf(false)                  // false = Yoklamalar, true = Devamsızlık
        private set
    var summary by mutableStateOf<AttendanceSummaryDto?>(null)
        private set
    var loadingSummary by mutableStateOf(false)
        private set

    fun selectTab(devamsizlik: Boolean) {
        showSummary = devamsizlik
        if (devamsizlik) loadSummary()                        // sekmeye her girişte taze (yoklama arada kapanmış olabilir)
    }

    fun loadSummary() {
        if (!canManage) return
        loadingSummary = true
        viewModelScope.launch {
            courseware.attendanceSummary(courseId)
                .onSuccess { summary = it; ensureNames() }
                .onFailure { error = it.toMessage() }
            loadingSummary = false
        }
    }

    /** Ders bazlı devamsızlık sınırı (%). Sabit değil: üniversiteye ve derse göre değişir. */
    fun setLimit(limit: Int) {
        if (working) return
        working = true; error = null
        viewModelScope.launch {
            courseware.setAttendanceLimit(courseId, limit)
                .onSuccess { s -> summary = summary?.copy(limitYuzde = s.limitYuzde) }
                .onFailure { error = it.toMessage() }
            working = false
        }
    }

    /** Sınırı aşan öğrenci sayısı — sekme başlığındaki rozet. */
    val riskliSayisi: Int
        get() = summary?.let { o -> o.ogrenciler.count { it.devamsizlikYuzde > o.limitYuzde } } ?: 0

    // ── Öğrenci tarafı ──────────────────────────────────────────────────────
    var myAttendance by mutableStateOf<List<MyAttendanceDto>>(emptyList())   // hafta hafta devamsızlık
        private set
    var mySummary by mutableStateOf<MyAttendanceSummaryDto?>(null)           // yüzde + sınıra kalan
        private set
    var loadingMine by mutableStateOf(false)
        private set
    var scanMode by mutableStateOf(false)                   // false = devamsızlık listesi, true = kamera
        private set

    var scanning by mutableStateOf(true)                    // kamera aktif mi (scanMode içinde)
        private set
    var scanResult by mutableStateOf<String?>(null)         // sonuç mesajı (başarı/başarısızlık)
        private set
    var scanSuccess by mutableStateOf(false)
        private set
    private var lastAttempt = 0L

    val attendedCount: Int get() = myAttendance.count { it.attended }
    val hasOpenSession: Boolean get() = myAttendance.any { it.isOpen }

    fun loadMyAttendance() {
        loadingMine = true
        viewModelScope.launch {
            courseware.myAttendance(courseId).onSuccess { myAttendance = it }.onFailure { error = it.toMessage() }
            // Özet AYRI uçtan: yüzde ve sınır sunucuda hesaplanır (liste yanıtı zarfa çevrilip
            // çalışan sözleşme kırılmasın diye). Hata kritik değil — liste yine görünür.
            courseware.myAttendanceSummary(courseId).onSuccess { mySummary = it }
            loadingMine = false
        }
    }

    /** "QR Tara" → kamerayı aç. */
    fun startScan() { scanResult = null; scanSuccess = false; scanning = true; lastAttempt = 0L; scanMode = true }

    /** Sonuç ekranından "Tamam" → listeye dön + devamsızlığı tazele (yeni katılım görünsün). */
    fun finishScan() { scanMode = false; scanResult = null; scanSuccess = false; loadMyAttendance() }

    /** ML Kit her karede QR bulunca çağrılır. Aynı taramayı boğmamak için ~1.5 sn kısıtlanır. */
    fun onQrDetected(raw: String) {
        val now = System.currentTimeMillis()
        if (!scanning || working || now - lastAttempt < 1500) return
        val parts = raw.split(":")
        if (parts.size != 3 || parts[0] != "uninet-att") return   // bizim QR değil → yok say
        lastAttempt = now
        working = true
        viewModelScope.launch {
            courseware.scanAttendance(parts[1], parts[2])
                .onSuccess { r ->
                    scanning = false; scanSuccess = true
                    scanResult = if (r.already) "Yoklamanız zaten alınmıştı ✓" else "Yoklamanız alındı ✓"
                }
                .onFailure { e ->
                    // 400 = kod tazelendi/geçersiz → geçici, kamerayı AÇIK tut (bir sonraki kare denesin).
                    // Diğerleri (403 kayıtsız, 404, ağ) → dur ve hatayı göster.
                    if ((e as? HttpException)?.code() != 400) {
                        scanning = false; scanSuccess = false; scanResult = e.toMessage()
                    }
                }
            working = false
        }
    }

    /** Sonuç ekranından "tekrar dene" → kamerayı yeniden aç. */
    fun rescan() { scanResult = null; scanSuccess = false; scanning = true; lastAttempt = 0L }

    override fun onCleared() {
        pollJob?.cancel()
    }
}

private fun Throwable.toMessage(): String = when (this) {
    is HttpException -> when (code()) {
        400 -> "QR geçersiz veya süresi doldu. Tekrar okut."
        401 -> "Oturum süresi doldu. Tekrar giriş yap."
        403 -> "Bu dersin öğrencisi değilsin ya da yetkin yok."
        404 -> "Yoklama bulunamadı."
        else -> "Sunucu hatası (${code()})."
    }
    is IOException -> "Sunucuya ulaşılamadı. Bağlantını kontrol et."
    else -> "Bir hata oluştu."
}
