package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.AssistantApi
import com.bitirmeprojesi.universitynet.data.network.dto.QuizCevapRequest
import com.bitirmeprojesi.universitynet.data.network.dto.QuizDenemeDto
import com.bitirmeprojesi.universitynet.data.network.dto.QuizDto
import com.bitirmeprojesi.universitynet.data.network.dto.QuizIsteRequest
import com.bitirmeprojesi.universitynet.data.network.dto.QuizSoruDto
import com.bitirmeprojesi.universitynet.data.network.dto.QuizSoruGuncelleRequest
import com.bitirmeprojesi.universitynet.data.network.dto.AdminUsageDto
import com.bitirmeprojesi.universitynet.data.network.dto.ReindexRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ReindexResponse
import com.bitirmeprojesi.universitynet.data.network.dto.IndexJobsDto
import com.bitirmeprojesi.universitynet.data.network.dto.AssistantMessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.ChatRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ChatResponse
import com.bitirmeprojesi.universitynet.data.network.dto.ConversationDto
import com.bitirmeprojesi.universitynet.data.network.dto.RagChatRequest
import com.bitirmeprojesi.universitynet.data.network.dto.RagChatResponse
import com.bitirmeprojesi.universitynet.data.network.dto.VoiceResponse
import com.bitirmeprojesi.universitynet.data.network.dto.VoiceSessionDto
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

/** assistant-service ile ViewModel arası katman. Taze token AuthRepository.freshBearer() ile. */
@Singleton
class AssistantRepository @Inject constructor(
    private val api: AssistantApi,
    private val authRepository: AuthRepository,
) {
    suspend fun chat(message: String, conversationId: String? = null): Result<ChatResponse> =
        call { api.chat(it, ChatRequest(conversationId = conversationId, message = message)) }

    /** Kaydedilmiş sesi gönderir. Biçim `SesKaydedici` ile aynı: m4a / audio/mp4. */
    suspend fun voice(sesBaytlari: ByteArray, conversationId: String? = null): Result<VoiceResponse> =
        call {
            val govde = sesBaytlari.toRequestBody("audio/mp4".toMediaTypeOrNull())
            val parca = MultipartBody.Part.createFormData("file", "soru.m4a", govde)
            api.voice(it, parca, conversationId)
        }

    suspend fun voiceSession(): Result<VoiceSessionDto> = call { api.voiceSession(it) }

    /**
     * Ders materyali hakkinda soru (F27 RAG).
     *
     * Sunucu yetkiyi courseware'e KULLANICININ token'iyla soruyor; kayitli olmadigi
     * bir dersin materyali icin 403 doner. Materyal henuz indekslenmediyse 404 —
     * ikisi ekranda AYRI mesajlar gosteriyor, cunku kullanicinin yapacagi sey farkli
     * ("yetkin yok" vs "birkac dakika sonra dene").
     */
    suspend fun ragChat(message: String, materialId: String? = null,
                        courseId: String? = null,
                        conversationId: String? = null): Result<RagChatResponse> =
        call { api.ragChat(it, RagChatRequest(materialId, courseId, conversationId, message)) }

    suspend fun conversations(): Result<List<ConversationDto>> = call { api.conversations(it) }

    suspend fun messages(conversationId: String): Result<List<AssistantMessageDto>> =
        call { api.messages(it, conversationId) }

    suspend fun deleteConversation(id: String): Result<Unit> =
        call { api.deleteConversation(it, id).unit() }

    suspend fun deleteAll(): Result<Unit> = call { api.deleteAll(it).unit() }

    // ── Admin panosu (Blok 3) ─────────────────────────────────────────────
    /** Asistan kullanım + maliyet raporu (yalnız admin; öğrenci/öğretmen 403 alır). */
    suspend fun adminUsage(gun: Int = 30): Result<AdminUsageDto> = call { api.adminUsage(it, gun) }

    /** İndeksleme kuyruğu / DLQ. status=null → hepsi, "failed" → indekslenemeyenler. */
    suspend fun adminIndexJobs(status: String? = null): Result<IndexJobsDto> =
        call { api.adminIndexJobs(it, status) }

    /**
     * Yeniden indeksle. [materialId] null ise BAYAT olanların hepsi kuyruğa alınır.
     * İşi YAPMAZ, yalnız kuyruğa koyar — indexer worker'ı sırası gelince alır.
     */
    suspend fun reindex(materialId: String? = null): Result<ReindexResponse> =
        call { api.reindex(it, ReindexRequest(materialId)) }

    private suspend fun <T> call(block: suspend (bearer: String) -> T): Result<T> = runCatching {
        block(authRepository.freshBearer())
    }

    private fun Response<Unit>.unit(): Unit =
        if (isSuccessful) Unit else throw HttpException(this)

    // ── Quiz (Blok 10) ──────────────────────────────────────────────────────
    suspend fun quizIste(materialId: String, soruSayisi: Int): Result<QuizDto> =
        call { api.quizIste(it, QuizIsteRequest(materialId, soruSayisi)) }

    suspend fun dersinQuizleri(courseId: String): Result<List<QuizDto>> =
        call { api.dersinQuizleri(it, courseId) }

    suspend fun quizDetayi(id: String): Result<QuizDto> = call { api.quizDetayi(it, id) }

    suspend fun soruDuzelt(quizId: String, questionId: String, soru: String?,
                           secenekler: List<String>?, dogruIndex: Int?,
                           aciklama: String?): Result<QuizSoruDto> =
        call { api.soruDuzelt(it, quizId, questionId,
                              QuizSoruGuncelleRequest(soru, secenekler, dogruIndex, aciklama)) }

    // `.unit()` şart: `map { }` yapsaydık 400 yanıtı da "başarılı" sayılırdı
    // (Retrofit `Response<Unit>` hata durumunda da normal döner).
    suspend fun soruSil(quizId: String, questionId: String): Result<Unit> =
        call { api.soruSil(it, quizId, questionId).unit() }

    suspend fun quizYayinla(id: String): Result<QuizDto> = call { api.quizYayinla(it, id) }

    suspend fun quizSil(id: String): Result<Unit> = call { api.quizSil(it, id).unit() }

    suspend fun denemeBaslat(id: String): Result<QuizDto> = call { api.denemeBaslat(it, id) }

    suspend fun cevapla(attemptId: String, questionId: String, secilen: Int): Result<Unit> =
        call { api.cevapla(it, attemptId, QuizCevapRequest(questionId, secilen)) }.map { }

    suspend fun denemeyiBitir(attemptId: String): Result<QuizDenemeDto> =
        call { api.denemeyiBitir(it, attemptId) }

    suspend fun denemelerim(quizId: String): Result<List<QuizDenemeDto>> =
        call { api.denemelerim(it, quizId) }

}