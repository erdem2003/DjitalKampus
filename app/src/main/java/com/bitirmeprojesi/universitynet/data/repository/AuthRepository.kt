package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.local.TokenStore
import com.bitirmeprojesi.universitynet.data.network.IdentityApi
import com.bitirmeprojesi.universitynet.data.push.PushRegistrar
import com.bitirmeprojesi.universitynet.data.network.dto.AvatarUpdateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.LoginRequest
import com.bitirmeprojesi.universitynet.data.network.dto.RefreshRequest
import com.bitirmeprojesi.universitynet.data.network.dto.UserDto
import com.bitirmeprojesi.universitynet.domain.model.User
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ViewModel ile ağ arasındaki katman. ViewModel Retrofit/HTTP/DTO bilmez; sadece bunu çağırır.
 * Result döner: başarı → Result.success(user), hata → Result.failure(throwable).
 *
 * Interface YOK: test yazmıyoruz + impl'i değiştirmeyeceğiz → Hilt bu somut sınıfı @Inject
 * constructor sayesinde DOĞRUDAN inject eder (@Binds/RepositoryModule gerekmez). İleride
 * test/swap gerekirse interface çıkarmak 5 dk'lık iş. (TokenStore'da interface KALDI çünkü
 * orada şifreli impl'e geçiş planı var.)
 */
@Singleton
class AuthRepository @Inject constructor(
    private val api: IdentityApi,          // sadece BURAYA inject edilir (ViewModel'e değil)
    private val tokenStore: TokenStore,
    private val pushRegistrar: PushRegistrar,   // FCM token'ı login'de kaydet, logout'ta sil (döngü yok)
) {

    // Refresh'i serialize eder: Sohbetler gibi ekranlar açılınca aynı anda birçok çağrı
    // freshBearer() ister; kilit olmadan hepsi AYNI refresh token'la /refresh atar → backend
    // rotation (tek kullanımlık) birini kabul eder, kalanlara 401 verir ("Sohbetler'e basınca 401").
    private val refreshMutex = Mutex()

    // login → token'ları kaydet → taze token'la /me → kullanıcıyı kaydet → User döner.
    suspend fun login(email: String, password: String): Result<User> = runCatching {
        val tokens = api.login(LoginRequest(email, password))
        tokenStore.saveSession(tokens.accessToken, tokens.refreshToken)
        val me = api.me(bearer())                       // token'ı @Header ile ELLE veriyoruz
        tokenStore.saveUser(me.id, me.role, me.fullName)
        pushRegistrar.register()                        // FCM token'ı bu kullanıcıya bağla
        me.toDomain()
    }

    // Açılışta/gerektiğinde: önce token tazele, sonra /me çek, yerel kimliği güncelle.
    suspend fun me(): Result<User> = runCatching {
        ensureFreshToken()
        val me = api.me(bearer())
        tokenStore.saveUser(me.id, me.role, me.fullName)
        pushRegistrar.register()                        // auto-login'de de token'ı taze tut
        me.toDomain()
    }

    // Kendi avatarını değiştir (media_id önce media-service'e yüklenir → burada identity'ye bildirilir).
    // Güncel User döner (ekran avatarMediaId'yi tazeler). null → avatarı kaldırır.
    suspend fun setAvatar(mediaId: String?): Result<User> = runCatching {
        api.updateAvatar(freshBearer(), AvatarUpdateRequest(mediaId)).toDomain()
    }

    // Best-effort: cihaz push eşlemesini sil (token'ı clear'DAN ÖNCE yakalar) + sunucuda refresh'i
    // iptal et (hata olsa da yut), sonra yereli KESİN temizle.
    suspend fun logout() {
        pushRegistrar.unregister()                      // bu cihaza artık push gitmesin
        tokenStore.refreshToken()?.let { refresh ->
            runCatching { api.logout(RefreshRequest(refresh)) }
        }
        tokenStore.clear()
    }

    fun isLoggedIn(): Boolean = tokenStore.isLoggedIn()
    fun currentRole(): String? = tokenStore.role()
    fun currentName(): String? = tokenStore.fullName()   // ekran selamlaması için (yereldeki /me adı)
    fun currentUserId(): String? = tokenStore.userId()   // sohbet: kendi mesajını hizalamak için

    /**
     * Auth'lu servis çağrıları için taze "Bearer <access>". Access dolduysa önce refresh'ler.
     * Diğer repository'ler (academic vb.) bunu kullanır → refresh mantığı TEK yerde kalır (kopya yok).
     * Refresh geçersizse fırlatır → çağıran repo Result.failure alır (kullanıcı yeniden login).
     */
    suspend fun freshBearer(): String {
        ensureFreshToken()
        return bearer()
    }

    // PROAKTİF yenileme (Authenticator yerine): access dolduysa refresh'le ve sakla.
    // Mutex + kilit-içi TEKRAR kontrol (double-checked locking): eşzamanlı çağrılardan yalnız
    // İLKİ refresh atar; kilidi sonra alanlar taze token'ı görüp /refresh atmadan çıkar → stampede yok.
    private suspend fun ensureFreshToken() {
        if (!tokenStore.isAccessTokenExpired()) return           // hâlâ geçerliyse kilide hiç girme (hızlı yol)
        refreshMutex.withLock {
            if (!tokenStore.isAccessTokenExpired()) return       // ilk giren yeniledi → kalanlar burada çıkar
            val refresh = tokenStore.refreshToken() ?: return    // refresh yoksa yapacak bir şey yok
            val tokens = api.refresh(RefreshRequest(refresh))    // geçersizse fırlatır → çağıran Result.failure
            tokenStore.updateTokens(tokens.accessToken, tokens.refreshToken)
        }
    }

    private fun bearer(): String = "Bearer ${tokenStore.accessToken().orEmpty()}"
}

// DTO → domain eşlemesi (ağ şeklini UI'dan ayırır).
private fun UserDto.toDomain(): User = User(
    id = id,
    email = email,
    role = role,
    fullName = fullName,
    avatarMediaId = avatarMediaId,
    isBlocked = isBlocked,
)
