package com.bitirmeprojesi.universitynet.data.network

import com.bitirmeprojesi.universitynet.data.network.dto.BlockRequest
import com.bitirmeprojesi.universitynet.data.network.dto.AvatarUpdateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.LoginRequest
import com.bitirmeprojesi.universitynet.data.network.dto.RefreshRequest
import com.bitirmeprojesi.universitynet.data.network.dto.RegisterRequest
import com.bitirmeprojesi.universitynet.data.network.dto.TokenPair
import com.bitirmeprojesi.universitynet.data.network.dto.PublicProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.UserDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.PUT
import retrofit2.http.Query

/**
 * identity-service'in Retrofit arayüzü. GÖVDE YAZMAYIZ — Retrofit imzalardan üretir.
 * Anotasyonlar HTTP'ye eşlenir: @POST/@GET = metod, @Body = istek gövdesi, dönüş tipi = beklenen yanıt.
 * suspend = coroutine (ağ çağrısı arka planda, ana thread bloklanmaz).
 * Yollar GATEWAY üzerinden: base (http://.../:8000/) + "identity/auth/..." → gateway identity'ye iletir.
 *
 * Auth: Interceptor KULLANMIYORUZ. Token gerektiren uca (/me) Authorization başlığını
 * @Header ile ELLE veriyoruz (Repository "Bearer <access>" geçer). login/refresh/logout public.
 */
interface IdentityApi {

    // Başarılıysa TokenPair döner; 4xx'te HttpException fırlatır → repository yakalar.
    @POST("identity/auth/login")
    suspend fun login(@Body body: LoginRequest): TokenPair

    @POST("identity/auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): TokenPair

    // 204 No Content döner (gövdesiz) → Response<Unit> ile durumu kontrol ederiz (best-effort).
    @POST("identity/auth/logout")
    suspend fun logout(@Body body: RefreshRequest): Response<Unit>

    // Token gerektirir → çağıran "Bearer <access>" verir (elle, interceptor yok).
    @GET("identity/auth/me")
    suspend fun me(@Header("Authorization") bearer: String): UserDto

    // Kullanıcı KENDİ avatarını değiştirir (media_id media-service'ten). Güncel UserDto döner.
    @PUT("identity/users/me/avatar")
    suspend fun updateAvatar(
        @Header("Authorization") bearer: String,
        @Body body: AvatarUpdateRequest,
    ): UserDto

    // Admin yeni kullanıcı oluşturur (require_admin). 201 → UserDto. 409 e-posta çakışması.
    @POST("identity/auth/register")
    suspend fun register(
        @Header("Authorization") bearer: String,
        @Body body: RegisterRequest,
    ): UserDto

    // Kullanıcı listesi (require_admin). ?role=teacher|student|admin ile filtrelenir.
    // Admin panelde derse öğretmen/öğrenci atarken seçim listesi.
    @GET("identity/users")
    suspend fun listUsers(
        @Header("Authorization") bearer: String,
        @Query("role") role: String? = null,
    ): List<UserDto>

    // Kullanıcı rehberi (GİRİŞLİ HERKESE açık, admin şartı YOK). DM açmak için kişi seçimi.
    // Kendini + blokluları hariç tutar. ?q ada göre arama, ?role role filtresi.
    @GET("identity/users/directory")
    suspend fun directory(
        @Header("Authorization") bearer: String,
        @Query("q") q: String? = null,
        @Query("role") role: String? = null,
    ): List<UserDto>

    // Tek kullanıcının herkese açık profili (kişi kartı). Rehberden farkı: tek kişi + yalın alanlar.
    @GET("identity/users/{id}")
    suspend fun userProfile(
        @Header("Authorization") bearer: String,
        @Path("id") userId: String,
    ): PublicProfileDto

    /**
     * Hesabı engelle / aç (yalnız admin). Engel ANINDA etkili değil: erişim kararı access
     * token'ıyla veriliyor ve token DB'ye sormuyor → engellenen kullanıcı en geç token ömrü
     * (15 dk) kadar sonra dışarıda kalır; /auth/refresh taze `is_blocked` okuyor.
     */
    @PATCH("identity/users/{id}/block")
    suspend fun setBlocked(
        @Header("Authorization") bearer: String,
        @Path("id") userId: String,
        @Body body: BlockRequest,
    ): UserDto
}
