package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.IdentityApi
import com.bitirmeprojesi.universitynet.data.network.dto.PublicProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.UserDto
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Kullanıcı rehberi (identity /users/directory) — GİRİŞLİ HERKESE açık (admin DEĞİL).
 * "Arkadaşlar/Rehber" sekmesi kişi seçip DM açmak için kullanır (tüm okul birbirine yazabilir).
 * AdminUserRepository require_admin uçları içindir; bu ayrı repo yetki karışmasın diye.
 * Taze token için AuthRepository.freshBearer() (refresh mantığı tek yerde).
 */
@Singleton
class DirectoryRepository @Inject constructor(
    private val api: IdentityApi,
    private val authRepository: AuthRepository,
) {

    /** Rehber: kendini + blokluları hariç herkes. Arama/rol filtresi opsiyonel (şimdilik hepsini çekip
     *  mobilde filtreliyoruz — kapalı üniversite ağı, veri küçük). */
    suspend fun directory(q: String? = null, role: String? = null): Result<List<UserDto>> =
        runCatching { api.directory(authRepository.freshBearer(), q, role) }

    /** Tek kişinin profili (kişi kartı). */
    suspend fun profile(userId: String): Result<PublicProfileDto> =
        runCatching { api.userProfile(authRepository.freshBearer(), userId) }
}
