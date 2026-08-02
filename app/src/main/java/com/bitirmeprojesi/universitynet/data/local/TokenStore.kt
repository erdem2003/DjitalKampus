package com.bitirmeprojesi.universitynet.data.local

import android.content.Context
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton


interface TokenStore {

    fun saveSession(access: String, refresh: String)   // login başarılı olunca
    fun updateTokens(access: String, refresh: String)  // 401 sonrası refresh yenileyince
    fun accessToken(): String?
    fun refreshToken(): String?

    // me için
    fun saveUser(userId: String, role: String, fullName: String)
    fun userId(): String?
    fun role(): String?
    fun fullName(): String?


    fun isLoggedIn(): Boolean            // token var mı (yönlendirme için)
    fun isAccessTokenExpired(): Boolean  // access'in süresi doldu mu payloaddan kontrol ettiricem
    fun clear()                          // logout: her şeyi sil
}





/**
 * @Singleton + Hilt: tüm uygulamada tek örnek Context'i Hilt @ApplicationContext ile verir.
 */
@Singleton
class SharedPrefsTokenStore @Inject constructor(
    @ApplicationContext context: Context,
) : TokenStore {

    // Uygulamaya özel, diğer uygulamaların göremeyeceği özel bir tercih dosyası
    private val prefs = context.getSharedPreferences("uninet_prefs", Context.MODE_PRIVATE)

    // --- Oturum ---
    // Login sonrası iki token'ı da yazar
    override fun saveSession(access: String, refresh: String) {
        prefs.edit()
            .putString(KEY_ACCESS, access)
            .putString(KEY_REFRESH, refresh)
            .apply()
    }

    // Refresh yenileyince yine iki token'ı günceller (kimliğe dokunmaz)
    override fun updateTokens(access: String, refresh: String) = saveSession(access, refresh)

    override fun accessToken(): String? = prefs.getString(KEY_ACCESS, null)
    override fun refreshToken(): String? = prefs.getString(KEY_REFRESH, null)

    // --- Kimlik ---
    // /me çağrısından gelen id + rol + ad; token'dan AYRI yazılır (rol yönlendirme + sohbet hizalaması)
    override fun saveUser(userId: String, role: String, fullName: String) {
        prefs.edit()
            .putString(KEY_USER_ID, userId)
            .putString(KEY_ROLE, role)
            .putString(KEY_FULL_NAME, fullName)
            .apply()
    }

    override fun userId(): String? = prefs.getString(KEY_USER_ID, null)
    override fun role(): String? = prefs.getString(KEY_ROLE, null)
    override fun fullName(): String? = prefs.getString(KEY_FULL_NAME, null)

    // --- Yardımcılar ---
    // Açılışta "giriş yapılmış mı?" — access token varsa evet say (geçerliliğe expired bakar)
    override fun isLoggedIn(): Boolean = accessToken() != null

    /**
     * Access token'ın süresi dolmuş mu (ya da 30 sn içinde dolacak mı)?
     * JWT = header.payload.signature; payload Base64-URL kodlu JSON'dur ve içinde exp (Unix sn) var.
     * İmzayı DOĞRULAMADAN, sadece exp'i yerelde okuyoruz (imza doğrulaması backend'in işi).
     */
    override fun isAccessTokenExpired(): Boolean {
        val token = accessToken() ?: return true   // token yoksa "dolmuş" say
        return try {
            val payload = token.split(".")[1]       // ortadaki parça = payload
            val json = String(
                Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
            )
            val exp = Regex("\"exp\"\\s*:\\s*(\\d+)").find(json)
                ?.groupValues?.get(1)?.toLong() ?: return true
            // 30 sn güvenlik payı: "tam bağlanırken doldu" sınır durumunu önler
            System.currentTimeMillis() / 1000 >= exp - 30
        } catch (e: Exception) {
            true   // çözemediysek bozuk say → refresh denenir, zararı yok
        }
    }

    // Logout: tüm anahtarları temizler
    override fun clear() {
        prefs.edit().clear().apply()
    }

    // javadaki static yapısının aynısı obje oluşturmadan kullanmak istediğin yapıları yazıyorsun.
    private companion object {
        const val KEY_ACCESS = "access_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_USER_ID = "user_id"
        const val KEY_ROLE = "user_role"
        const val KEY_FULL_NAME = "full_name"
    }
}
