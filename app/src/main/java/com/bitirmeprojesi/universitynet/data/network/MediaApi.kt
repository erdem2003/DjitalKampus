package com.bitirmeprojesi.universitynet.data.network

import com.bitirmeprojesi.universitynet.data.network.dto.MediaDto
import com.bitirmeprojesi.universitynet.data.network.dto.StorageDto
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/**
 * media-service Retrofit arayüzü (gateway üzerinden). Yükleme multipart 'file'.
 * İndirme/gösterim REST DEĞİL → Coil doğrudan /media/{id}/raw URL'inden çeker (NetworkModule.mediaRawUrl).
 * Auth: @Header ile elle (Repository freshBearer).
 */
interface MediaApi {

    // Dosya yükle → MediaDto (id = "fiş"). Gateway 'media' prefix'ini soyar → media-service /upload.
    // scope = dosyayı KİM görebilir: "public" (avatar/feed) · "room:<odaId>" (mesaj eki) ·
    // "course:<dersId>" (materyal/ödev/teslim). Gönderilmezse sunucu "private" sayar (yalnız yükleyen)
    // → mesaj eki kapsamsız yüklenirse karşı taraf göremez. Sunucu indirmede bu kapsamı
    // ilgili servise sorarak doğrular (oda üyeliği / ders erişimi).
    @Multipart
    @POST("media/upload")
    suspend fun upload(
        @Header("Authorization") bearer: String,
        @Part file: MultipartBody.Part,
        @Query("scope") scope: String,
    ): MediaDto

    // Metadata (ad + MIME) — belgeyi doğru uygulamada açmak için indirmeden önce çekilir.
    @GET("media/{id}")
    suspend fun metadata(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): MediaDto

    // Belge indirme (harici uygulamada açmak için). Görsel/video/ses Coil/ExoPlayer ile çekilir;
    // bu yalnız 'file' türü içindir. @Streaming → gövdeyi belleğe komple yüklemeden ver.
    @Streaming
    @GET("media/{id}/raw")
    suspend fun download(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): ResponseBody

    // Admin depolama raporu (Blok 3): "MinIO'da ne kadar yer tutuyoruz, ne tutuyor".
    @GET("media/admin/storage")
    suspend fun adminStorage(@Header("Authorization") bearer: String): StorageDto
}
