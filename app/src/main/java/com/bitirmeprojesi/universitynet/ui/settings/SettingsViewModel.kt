package com.bitirmeprojesi.universitynet.ui.settings

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.data.repository.MediaScope
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.data.repository.MediaRepository
import com.bitirmeprojesi.universitynet.data.socket.AppSocketManager
import com.bitirmeprojesi.universitynet.util.downsizeImageToJpeg
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

/**
 * Ayarlar (öğrenci + öğretmen paylaşır): kimlik (ad/rol/avatar) + profil fotoğrafı değiştir + çıkış.
 * Avatar: foto seç → media-service'e yükle → identity'ye avatarMediaId bildir → yereli tazele.
 *
 * Öğretmende ayrıca "Hakkımda ve ofis bilgisi" bölümü var (F7): ünvan, kısa özgeçmiş, ofis saati,
 * oda. Bunları öğretmen KENDİSİ girer (academic /teachers/me/profile) ve herkes profil kartında görür.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val media: MediaRepository,
    private val academic: AcademicRepository,   // öğretmen profili (ofis saati / özgeçmiş)
    private val socket: AppSocketManager,       // çıkışta soketi açıkça kapatmak için
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    var name by mutableStateOf(auth.currentName().orEmpty())     // yerelden anında; me() ile tazelenir
        private set
    var role by mutableStateOf(auth.currentRole().orEmpty())
        private set
    var avatarMediaId by mutableStateOf<String?>(null)           // null → baş-harf rozeti
        private set
    var uploading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    // ── Öğretmen profili (yalnız role == "teacher" iken gösterilir) ─────────
    var title by mutableStateOf("")
        private set
    var bio by mutableStateOf("")
        private set
    var officeHours by mutableStateOf("")
        private set
    var officeRoom by mutableStateOf("")
        private set
    var teacherDepartment by mutableStateOf<String?>(null)   // salt gösterim — bölümü admin atar
        private set
    var savingProfile by mutableStateOf(false)
        private set
    var profileSaved by mutableStateOf(false)                // "Kaydedildi" geri bildirimi
        private set

    init { refresh() }

    /** /me çek → ad/rol/avatar tazele (avatar yerelde tutulmuyor, ağdan gelir). */
    fun refresh() {
        viewModelScope.launch {
            auth.me().onSuccess { u ->
                name = u.fullName
                role = u.role
                avatarMediaId = u.avatarMediaId
                if (u.role == "teacher") loadTeacherProfile(u.id)
            }
        }
    }

    // Alan düzenlenince "Kaydedildi" rozeti düşsün (yoksa eski bilgi taze görünür).
    fun onTitleChange(v: String) { title = v; profileSaved = false }
    fun onBioChange(v: String) { bio = v; profileSaved = false }
    fun onOfficeHoursChange(v: String) { officeHours = v; profileSaved = false }
    fun onOfficeRoomChange(v: String) { officeRoom = v; profileSaved = false }

    private fun loadTeacherProfile(userId: String) {
        viewModelScope.launch {
            // Profil henüz yoksa 404 gelir — hata DEĞİL, alanlar boş kalır (ilk kez dolduracak).
            academic.getTeacherProfile(userId).onSuccess { p ->
                title = p.title.orEmpty()
                bio = p.bio.orEmpty()
                officeHours = p.officeHours.orEmpty()
                officeRoom = p.officeRoom.orEmpty()
                teacherDepartment = p.departmentName
            }
        }
    }

    /** Ünvan/özgeçmiş/ofis bilgisini kaydet. Boş bırakılan alan backend'de TEMİZLENİR:
     *  boş string gönderiyoruz, çünkü null "bu alana dokunma" anlamına geliyor. */
    fun saveTeacherProfile() {
        if (savingProfile) return
        savingProfile = true; errorMessage = null; profileSaved = false
        viewModelScope.launch {
            academic.upsertMyTeacherProfile(
                title = title.trim(), bio = bio.trim(),
                officeHours = officeHours.trim(), officeRoom = officeRoom.trim(),
            )
                .onSuccess { profileSaved = true }
                .onFailure { errorMessage = it.toMessage() }
            savingProfile = false
        }
    }

    /** Seçilen fotoğrafı avatar yap: küçült (IO) → media'ya yükle → identity'ye bildir → state tazele. */
    fun changeAvatar(uri: Uri) {
        if (uploading) return
        uploading = true; errorMessage = null
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { downsizeImageToJpeg(appContext, uri, maxDim = 512) }
            if (bytes == null) {
                errorMessage = "Görsel okunamadı."
                uploading = false
                return@launch
            }
            media.upload(bytes, "avatar.jpg", "image/jpeg", MediaScope.PUBLIC)   // avatarı herkes görür
                .onSuccess { m ->
                    auth.setAvatar(m.id)
                        .onSuccess { u -> avatarMediaId = u.avatarMediaId }
                        .onFailure { errorMessage = it.toMessage() }
                }
                .onFailure { errorMessage = it.toMessage() }
            uploading = false
        }
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            socket.disconnect()   // token silinmeden ÖNCE kapat: açık kalırsa sunucu bizi
                                  // çevrimiçi sanmaya devam eder ve push'lar bastırılır
            auth.logout()
            onDone()
        }
    }
}

private fun Throwable.toMessage(): String = when (this) {
    is HttpException -> if (code() == 401) "Oturum süresi doldu. Tekrar giriş yap." else "Sunucu hatası (${code()})."
    is IOException -> "Sunucuya ulaşılamadı. Bağlantını kontrol et."
    else -> "Kaydedilemedi."
}
