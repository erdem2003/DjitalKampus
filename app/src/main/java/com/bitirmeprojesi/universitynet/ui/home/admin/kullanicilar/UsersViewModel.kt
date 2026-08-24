package com.bitirmeprojesi.universitynet.ui.home.admin.kullanicilar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.AdminStudentDto
import com.bitirmeprojesi.universitynet.data.network.dto.DepartmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.StudentProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.TeacherProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.UserDto
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.data.repository.AdminUserRepository
import com.bitirmeprojesi.universitynet.ui.home.admin.common.apiErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Oluşturulan kullanıcının admin'e gösterilecek kimlik bilgisi (şifre görünürlüğü). */
data class CreatedCredentials(val fullName: String, val email: String, val password: String, val role: String)

/**
 * Seçilen kullanıcının detay kartı. İki rol İKİ AYRI kaynaktan besleniyor:
 * öğrenci → `student_profiles`, öğretmen → `teacher_profiles` (ikisi de academic'te).
 * Ad/e-posta identity'den gelen liste satırında zaten var → tekrar çekilmiyor.
 */
data class KullaniciDetay(
    val user: UserDto,
    val yukleniyor: Boolean = false,
    val ogrenci: StudentProfileDto? = null,
    val ogretmen: TeacherProfileDto? = null,
    val profilYok: Boolean = false,        // 404 → akademik profili hiç oluşturulmamış
)

/**
 * Kullanıcılar sekmesi: liste (rol filtresi + ARAMA) + oluşturma + detay kartı + engelleme.
 * İki repo: AdminUserRepository (identity register/list/block) + AcademicRepository (profiller).
 */
@HiltViewModel
class UsersViewModel @Inject constructor(
    private val users_: AdminUserRepository,
    private val academic: AcademicRepository,
) : ViewModel() {

    var users by mutableStateOf<List<UserDto>>(emptyList())
        private set
    var roleFilter by mutableStateOf<String?>(null)   // null = hepsi
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    // Kullanıcı oluşturulduğunda dolar → ekran bir kart açıp e-posta + şifreyi gösterir.
    var createdCredentials by mutableStateOf<CreatedCredentials?>(null)
        private set

    // Öğrenci oluştururken bölüm seçimi için (Fakülteler'de eklenen bölümler).
    var departments by mutableStateOf<List<DepartmentDto>>(emptyList())
        private set

    // user_id → öğrenci profili (numara/sınıf/bölüm). Listede numarayı göstermek ve
    // "numarası atanmamış" öğrencileri bulmak için. Numara identity'de DEĞİL academic'te.
    var studentProfiles by mutableStateOf<Map<String, AdminStudentDto>>(emptyMap())
        private set

    // ── Arama ────────────────────────────────────────────────────────────────
    // Süzme MOBİLDE: liste zaten tamamı çekiliyor (bir kampüste birkaç bin satır).
    // Sunucuya `?q=` eklemek her tuşta ağ turu demekti (sohbet aramasındaki kararın aynısı).
    var query by mutableStateOf("")
        private set

    fun onQueryChange(value: String) { query = value }

    // FEAT-FIGMA-C — Figma "Tümü/Öğrenci/Öğretmen/Admin" çipleri hepsinin sayısını AYNI ANDA
    // gösteriyor; bunun için rol filtresi artık sunucu sorgusu değil MOBİLDEKİ süzgeç
    // (aşağıdaki `filteredUsers`). Arama ile aynı fikir: liste zaten tamamı çekiliyor.
    val filteredUsers: List<UserDto>
        get() {
            val q = query.trim().lowercase()
            return users.filter { u ->
                (roleFilter == null || u.role == roleFilter) &&
                    (q.isEmpty() ||
                        u.fullName.lowercase().contains(q) ||
                        u.email.lowercase().contains(q) ||
                        // Numaraya göre de aranabilmeli: "B2101 kim" sorusunda admin'in listeyi
                        // elle taraması saçma olurdu.
                        studentProfiles[u.id]?.studentNumber?.lowercase()?.contains(q) == true)
            }
        }

    // FEAT-FIGMA-C — çip etiketlerindeki sayılar ("Öğrenci 1104" gibi) buradan. `users` rol
    // filtresi UYGULANMADAN çekildiği için tüm rollerin sayısı eş zamanlı ve doğru.
    val roleCounts: Map<String, Int>
        get() = users.groupingBy { it.role }.eachCount()

    /** Numarası atanmamış öğrenciler — numara artık zorunlu, eski kayıtlar görünür olmalı. */
    val numarasizOgrenciler: List<UserDto>
        get() = users.filter { it.role == "student" && studentProfiles[it.id] == null }

    init {
        loadUsers()
        loadDepartments()
    }

    // public: kullanıcı oluştur diyaloğu açılırken çağrılır → yeni bölümler taze gelsin.
    fun loadDepartments() {
        viewModelScope.launch {
            academic.listDepartments().onSuccess { departments = it }
        }
    }

    // FEAT-FIGMA-C — eskiden her tıklamada `loadUsers()`'ı YENİDEN çağırıp sunucuya gidiyordu;
    // hem gereksiz ağ turuydu hem de aynı anda diğer rollerin sayısı bilinemiyordu (Figma dört
    // çipi birlikte istiyor). Artık yalnız state değişiyor, süzme `filteredUsers`'da (mobilde).
    fun setFilter(role: String?) {
        roleFilter = role
    }

    fun loadUsers() {
        isLoading = true; errorMessage = null
        viewModelScope.launch {
            // FEAT-FIGMA-C — rol filtresi olmadan TÜMÜ bir kez çekiliyor (bkz. setFilter notu).
            users_.listUsers(null)
                .onSuccess { users = it }
                .onFailure { errorMessage = apiErrorMessage(it) }
            // Numara listesi AYRI serviste (academic) → ayrı çağrı. Hatası kritik değil:
            // numara görünmez ama kullanıcı listesi çalışmaya devam eder.
            academic.adminStudents().onSuccess { liste ->
                studentProfiles = liste.associateBy { it.userId }
            }
            isLoading = false
        }
    }

    fun numberFor(userId: String): String? = studentProfiles[userId]?.studentNumber

    /**
     * Öğrenci/öğretmen oluştur. Öğrencide numara ZORUNLU (ekran da boş bırakmaya izin vermez).
     *
     * Akış İKİ servise dokunuyor: identity register + academic profil. İkincisi başarısız
     * olursa kullanıcı NUMARASIZ kalır — eskiden bu sessizce geçiliyordu ve sonuç "yoklama
     * listesinde numarası olmayan öğrenci" olarak aylar sonra ortaya çıkıyordu. Artık hata
     * yüksek sesle söyleniyor, liste de "numarası yok" uyarısıyla bunu görünür tutuyor.
     */
    fun createUser(
        fullName: String, email: String, role: String, password: String,
        studentNumber: String?, departmentId: String?, classYear: Int?,
    ) {
        errorMessage = null
        if (role == "student" && studentNumber.isNullOrBlank()) {
            errorMessage = "Öğrenci numarası zorunlu."
            return
        }
        viewModelScope.launch {
            users_.createUser(email = email, password = password, role = role, fullName = fullName)
                .onSuccess { created ->
                    if (role == "student") {
                        academic.upsertStudentProfile(created.id, studentNumber!!, departmentId,
                                                      entryYear = null, classYear = classYear)
                            .onFailure {
                                errorMessage = "Hesap açıldı ama ÖĞRENCİ NUMARASI kaydedilemedi " +
                                    "(${apiErrorMessage(it)}). Listeden numarayı elle ata."
                            }
                    }
                    createdCredentials = CreatedCredentials(fullName, email, password, role)
                    loadUsers()
                }
                .onFailure { errorMessage = apiErrorMessage(it) }
        }
    }

    fun dismissCredentials() { createdCredentials = null }

    /** Öğrenciye öğrenci no ata/düzelt — academic student_profiles UPSERT (numara UNIQUE → 409). */
    fun setStudentNumber(studentId: String, studentNumber: String, onDone: () -> Unit) {
        errorMessage = null
        if (studentNumber.isBlank()) { errorMessage = "Öğrenci numarası boş olamaz."; return }
        viewModelScope.launch {
            // Mevcut bölüm/sınıf KORUNUYOR: upsert sunucuda COALESCE'li ama null göndermek
            // yerine bildiğimiz değerleri yollamak, sunucu davranışına bel bağlamamak demek.
            val mevcut = studentProfiles[studentId]
            academic.upsertStudentProfile(studentId, studentNumber.trim(), mevcut?.departmentId,
                                          mevcut?.entryYear, mevcut?.classYear)
                .onSuccess { onDone(); loadUsers() }
                .onFailure { errorMessage = apiErrorMessage(it) }
        }
    }

    // ── Detay kartı ──────────────────────────────────────────────────────────
    var detay by mutableStateOf<KullaniciDetay?>(null)
        private set

    /** Karta dokunulunca: rolüne göre academic'ten profil çek (öğrenci no / ofis saati vb.). */
    fun openDetail(user: UserDto) {
        detay = KullaniciDetay(user = user, yukleniyor = true)
        viewModelScope.launch {
            when (user.role) {
                "student" -> academic.getStudentProfile(user.id)
                    .onSuccess { detay = KullaniciDetay(user, false, ogrenci = it) }
                    .onFailure { detay = KullaniciDetay(user, false, profilYok = true) }
                "teacher" -> academic.getTeacherProfile(user.id)
                    .onSuccess { detay = KullaniciDetay(user, false, ogretmen = it) }
                    .onFailure { detay = KullaniciDetay(user, false, profilYok = true) }
                // Admin'in akademik profili yok — çağrı yapmak boşuna 404 olurdu.
                else -> detay = KullaniciDetay(user, false)
            }
        }
    }

    fun closeDetail() { detay = null }

    /**
     * Hesabı engelle/aç. Engel ANINDA etkili değil: erişim access token'ıyla veriliyor ve
     * token DB'ye sormuyor → kullanıcı en geç token ömrü (15 dk) kadar sonra dışarıda kalır
     * (`/auth/refresh` taze `is_blocked` okuyor). Admin kendini engellemeye çalışırsa backend
     * 400 döner — paneli kilitleyecek tek hamle o.
     */
    fun toggleBlock(user: UserDto) {
        errorMessage = null
        viewModelScope.launch {
            users_.setBlocked(user.id, !user.isBlocked)
                .onSuccess { guncel ->
                    users = users.map { if (it.id == guncel.id) guncel else it }
                    if (detay?.user?.id == guncel.id) detay = detay?.copy(user = guncel)
                }
                .onFailure { errorMessage = apiErrorMessage(it) }
        }
    }
}
