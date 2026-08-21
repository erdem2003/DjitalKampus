package com.bitirmeprojesi.universitynet.data.network

import com.bitirmeprojesi.universitynet.data.network.dto.AdminUsageDto
import com.bitirmeprojesi.universitynet.data.network.dto.AssistantMessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.IndexJobsDto
import com.bitirmeprojesi.universitynet.data.network.dto.ChatRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ChatResponse
import com.bitirmeprojesi.universitynet.data.network.dto.RagChatRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ReindexRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ReindexResponse
import com.bitirmeprojesi.universitynet.data.network.dto.RagChatResponse
import com.bitirmeprojesi.universitynet.data.network.dto.ConversationDto
import com.bitirmeprojesi.universitynet.data.network.dto.VoiceResponse
import com.bitirmeprojesi.universitynet.data.network.dto.QuizCevapKaydiDto
import com.bitirmeprojesi.universitynet.data.network.dto.QuizCevapRequest
import com.bitirmeprojesi.universitynet.data.network.dto.QuizDenemeDto
import com.bitirmeprojesi.universitynet.data.network.dto.QuizDto
import com.bitirmeprojesi.universitynet.data.network.dto.QuizIsteRequest
import com.bitirmeprojesi.universitynet.data.network.dto.QuizSoruDto
import com.bitirmeprojesi.universitynet.data.network.dto.QuizSoruGuncelleRequest
import com.bitirmeprojesi.universitynet.data.network.dto.VoiceSessionDto
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PATCH
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/** assistant-service Retrofit arayüzü (gateway → "assistant/..."). Auth @Header ile elle. */
interface AssistantApi {

    /**
     * Asistana soru sor.
     *
     * DİKKAT: bu çağrı diğerlerinden UZUN sürüyor (model + araç turları, 3-15 sn).
     * OkHttp'nin varsayılan 10 sn okuma zaman aşımı buna yetmez — `NetworkModule`
     * bu yüzden `readTimeout`'u 90 sn'ye çekti.
     */
    @POST("assistant/chat")
    suspend fun chat(
        @Header("Authorization") bearer: String,
        @Body body: ChatRequest,
    ): ChatResponse

    /**
     * Sesli soru → sesli cevap. Ses `multipart` ile gider, cevabın sesi `media_id`
     * olarak döner (mobil onu mevcut auth'lu oynatıcıyla çalar).
     *
     * `chat` ile aynı uzun zaman aşımı geçerli: STT + ajan + TTS arka arkaya.
     */
    @Multipart
    @POST("assistant/voice")
    suspend fun voice(
        @Header("Authorization") bearer: String,
        @Part file: MultipartBody.Part,
        @Query("conversation_id") conversationId: String? = null,
    ): VoiceResponse

    /** Faz 2: gerçek zamanlı sesli oturum için LiveKit odası + token. */
    @POST("assistant/voice/session")
    suspend fun voiceSession(@Header("Authorization") bearer: String): VoiceSessionDto

    @GET("assistant/conversations")
    suspend fun conversations(
        @Header("Authorization") bearer: String,
        @Query("limit") limit: Int = 30,
    ): List<ConversationDto>

    @GET("assistant/conversations/{id}/messages")
    suspend fun messages(
        @Header("Authorization") bearer: String,
        @Path("id") conversationId: String,
        @Query("limit") limit: Int = 100,
    ): List<AssistantMessageDto>

    @DELETE("assistant/conversations/{id}")
    suspend fun deleteConversation(
        @Header("Authorization") bearer: String,
        @Path("id") conversationId: String,
    ): Response<Unit>

    /** KVKK "unutulma hakkı": tüm asistan geçmişini siler. */
    @DELETE("assistant/conversations")
    suspend fun deleteAll(@Header("Authorization") bearer: String): Response<Unit>

    /**
     * Ders materyali hakkinda soru-cevap (F27 RAG).
     *
     * `chat`'ten farki: cevap YALNIZ o dokumandan uretiliyor ve dokumanin neresinde
     * gectigi (`kaynaklar`) donuyor. Ayni uzun zaman asimi gecerli — arama + rerank +
     * model arka arkaya calisiyor.
     */
    @POST("assistant/rag/chat")
    suspend fun ragChat(
        @Header("Authorization") bearer: String,
        @Body body: RagChatRequest,
    ): RagChatResponse

    // ── Admin panosu (Blok 3) ─────────────────────────────────────────────
    @GET("assistant/admin/usage")
    suspend fun adminUsage(@Header("Authorization") bearer: String, @Query("gun") gun: Int = 30): AdminUsageDto

    @GET("assistant/admin/index-jobs")
    suspend fun adminIndexJobs(@Header("Authorization") bearer: String, @Query("status") status: String? = null): IndexJobsDto

    /** Yeniden indeksleme kuyruğuna al (admin). material_id boş → BAYAT olanların hepsi. */
    @POST("assistant/rag/reindex")
    suspend fun reindex(
        @Header("Authorization") bearer: String,
        @Body body: ReindexRequest,
    ): ReindexResponse

    // ══ Quiz (Blok 10) ═══════════════════════════════════════════════════════
    // Üretim KUYRUĞA giriyor (202): 40 parçadan 10 soru üretmek onlarca saniye sürüyor,
    // istek yolunda beklemek nginx'in okuma zaman aşımına takılırdı.
    @POST("assistant/quizzes")
    suspend fun quizIste(
        @Header("Authorization") bearer: String,
        @Body body: QuizIsteRequest,
    ): QuizDto

    /** Öğrenci YALNIZ yayınlanmışları görür — taslak listede hiç yok (sunucu süzüyor). */
    @GET("assistant/courses/{courseId}/quizzes")
    suspend fun dersinQuizleri(
        @Header("Authorization") bearer: String,
        @Path("courseId") courseId: String,
    ): List<QuizDto>

    @GET("assistant/quizzes/{id}")
    suspend fun quizDetayi(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): QuizDto

    @PATCH("assistant/quizzes/{quizId}/questions/{questionId}")
    suspend fun soruDuzelt(
        @Header("Authorization") bearer: String,
        @Path("quizId") quizId: String,
        @Path("questionId") questionId: String,
        @Body body: QuizSoruGuncelleRequest,
    ): QuizSoruDto

    @DELETE("assistant/quizzes/{quizId}/questions/{questionId}")
    suspend fun soruSil(
        @Header("Authorization") bearer: String,
        @Path("quizId") quizId: String,
        @Path("questionId") questionId: String,
    ): Response<Unit>

    /** ONAY KAPISI: bu çağrıdan önce hiçbir öğrenci soruları göremez. */
    @POST("assistant/quizzes/{id}/publish")
    suspend fun quizYayinla(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): QuizDto

    @DELETE("assistant/quizzes/{id}")
    suspend fun quizSil(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): Response<Unit>

    /** Yeni deneme + sorular (CEVAPSIZ) tek istekte. */
    @POST("assistant/quizzes/{id}/attempts")
    suspend fun denemeBaslat(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): QuizDto

    @POST("assistant/quizzes/attempts/{attemptId}/answers")
    suspend fun cevapla(
        @Header("Authorization") bearer: String,
        @Path("attemptId") attemptId: String,
        @Body body: QuizCevapRequest,
    ): QuizCevapKaydiDto

    /** Denemeyi bitirir → puan + doğru cevaplar + KAYNAK PARÇA. */
    @POST("assistant/quizzes/attempts/{attemptId}/finish")
    suspend fun denemeyiBitir(
        @Header("Authorization") bearer: String,
        @Path("attemptId") attemptId: String,
    ): QuizDenemeDto

    @GET("assistant/quizzes/{id}/attempts")
    suspend fun denemelerim(
        @Header("Authorization") bearer: String,
        @Path("id") id: String,
    ): List<QuizDenemeDto>
}
