package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.MediaApi
import com.bitirmeprojesi.universitynet.data.network.dto.MediaDto
import com.bitirmeprojesi.universitynet.data.network.dto.StorageDto
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

/**
 * media-service ile ViewModel arası katman. Dosya baytlarını multipart 'file' olarak yükler → MediaDto.
 * Dönen MediaDto.id = "fiş"; ViewModel bunu mesaja iliştirir (messaging.send media_id ile).
 */
@Singleton
class MediaRepository @Inject constructor(
    private val api: MediaApi,
    private val authRepository: AuthRepository,
) {

    /**
     * Baytları yükle (fileName + MIME ile). freshBearer → refresh mantığı tek yerde.
     *
     * [scope] dosyayı kimin görebileceğini belirler — sunucu indirmede bunu ilgili servise
     * sorarak doğrular (bkz. [MediaScope]). Varsayılan "private": çağıran kapsam vermeyi
     * unutursa dosya sızmaz, sadece yükleyen görür.
     */
    suspend fun upload(
        bytes: ByteArray,
        fileName: String,
        mime: String,
        scope: String = MediaScope.PRIVATE,
    ): Result<MediaDto> = runCatching {
        val body = bytes.toRequestBody(mime.toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("file", fileName, body)
        api.upload(authRepository.freshBearer(), part, scope)
    }

    /** Metadata (ad + MIME) — belgeyi doğru uygulamada açmak için. */
    suspend fun metadata(mediaId: String): Result<MediaDto> = runCatching {
        api.metadata(authRepository.freshBearer(), mediaId)
    }

    /** Belge baytlarını indir (harici uygulamada açmak için). Görsel/video/ses buradan GEÇMEZ (Coil/ExoPlayer). */
    suspend fun download(mediaId: String): Result<ByteArray> = runCatching {
        api.download(authRepository.freshBearer(), mediaId).use { it.bytes() }
    }

    /** Admin depolama raporu (Blok 3). Sayım metadata'dan gelir; MinIO taranmaz. */
    suspend fun adminStorage(): Result<StorageDto> = runCatching {
        api.adminStorage(authRepository.freshBearer())
    }
}
