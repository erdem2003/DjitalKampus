package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.IdentityApi
import com.bitirmeprojesi.universitynet.data.network.dto.BlockRequest
import com.bitirmeprojesi.universitynet.data.network.dto.RegisterRequest
import com.bitirmeprojesi.universitynet.data.network.dto.UserDto
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Admin'in KULLANICI yönetimi (identity): oluşturma + listeleme. Oturum işleri AuthRepository'de;
 * bu repo admin-panel amaçlı (require_admin uçları). Taze token için AuthRepository.freshBearer().
 */
@Singleton
class AdminUserRepository @Inject constructor(
    private val api: IdentityApi,
    private val authRepository: AuthRepository,
) {

    /**
     * Yeni kullanıcı (öğrenci/öğretmen) oluştur. avatar_media_id gönderilmez → backend null.
     * Şifre görünürlüğü: bu metod başarıda UserDto döner (şifre İÇERMEZ); çağıran ViewModel
     * admin'in az önce girdiği düz şifreyi kendisi ekranda gösterir (backend şifreyi geri vermez).
     */
    suspend fun createUser(email: String, password: String, role: String, fullName: String): Result<UserDto> =
        call { api.register(it, RegisterRequest(email, password, role, fullName)) }

    /** Kullanıcıları listele. role=null → hepsi; "teacher"/"student"/"admin" → filtreli. */
    suspend fun listUsers(role: String? = null): Result<List<UserDto>> = call { api.listUsers(it, role) }

    /** Hesabı engelle/aç. Admin kendini engellerse backend 400 döner (kilitlenme koruması). */
    suspend fun setBlocked(userId: String, blocked: Boolean): Result<UserDto> =
        call { api.setBlocked(it, userId, BlockRequest(blocked)) }

    private suspend fun <T> call(block: suspend (bearer: String) -> T): Result<T> = runCatching {
        block(authRepository.freshBearer())
    }
}
