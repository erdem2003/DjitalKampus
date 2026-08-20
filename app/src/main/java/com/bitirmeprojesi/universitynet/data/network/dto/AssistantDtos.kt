package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * assistant-service DTO'ları.
 *
 * Gson tuzağı (projede birden çok kez yaşandı): sunucu bir alanı hiç göndermezse Gson onu
 * `null` bırakır — `List` alanları bile. O yüzden koleksiyonlar nullable tanımlanıp
 * kullanım yerinde `orEmpty()` ile okunuyor.
 */

/** `POST /assistant/chat` isteği. `conversationId` null → sunucu yeni konuşma açar. */
data class ChatRequest(
    @SerializedName("conversation_id") val conversationId: String? = null,
    val message: String,
)

data class ChatResponse(
    @SerializedName("conversation_id") val conversationId: String,
    val answer: String,
    /** Ajanın hangi araçlara baktığı — baloncuğun altındaki rozetler bundan çiziliyor. */
    @SerializedName("used_tools") val usedTools: List<String>? = null,
    /** Bugün kaç soru hakkı kaldı (günlük kota). */
    @SerializedName("remaining_today") val remainingToday: Int = 0,
)

data class ConversationDto(
    val id: String,
    val title: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("last_message_at") val lastMessageAt: String? = null,
)

data class AssistantMessageDto(
    val id: String,
    /** "user" | "assistant" */
    val role: String,
    val content: String,
    @SerializedName("used_tools") val usedTools: List<String>? = null,
    @SerializedName("created_at") val createdAt: String? = null,
)

/**
 * `POST /assistant/voice` yanıtı.
 *
 * `question` = sunucunun sesimizden ÇIKARDIĞI metin. Ekranda göstermek şart: kullanıcı
 * ne anlaşıldığını görmeden yanlış cevabın sebebini anlayamaz.
 * `audioMediaId` null olabilir — ses üretilemediyse cevap yalnız yazıyla gelir.
 */
data class VoiceResponse(
    @SerializedName("conversation_id") val conversationId: String,
    val question: String,
    val answer: String,
    @SerializedName("used_tools") val usedTools: List<String>? = null,
    @SerializedName("audio_media_id") val audioMediaId: String? = null,
    @SerializedName("remaining_today") val remainingToday: Int = 0,
)

/**
 * `POST /assistant/voice/session` yanıtı — Faz 2, gerçek zamanlı sesli oturum.
 *
 * Mobil bu `url` + `token` ile LiveKit odasına giriyor; ses ajanı worker'ı da
 * sunucu tarafından aynı odaya çağrılıyor. Ses artık istek/yanıt değil, iki yönlü
 * sürekli akış — söz kesme (barge-in) bu yüzden mümkün.
 */
data class VoiceSessionDto(
    @SerializedName("session_id") val sessionId: String,
    val room: String,
    val url: String,
    val token: String,
    @SerializedName("expires_in") val expiresIn: Int = 0,
)

// ── F27 · Materyal RAG (doküman soru-cevap) ─────────────────────────────────

/**
 * Bir ders materyali hakkında soru.
 *
 * `materialId` ZORUNLU: kapsamsız bir RAG sorgusu tüm okulun materyallerinde arardı.
 * Sunucu ayrıca yetkiyi courseware'e KULLANICININ KENDİ token'ıyla soruyor — yani
 * öğrenci yalnızca kayıtlı olduğu dersin materyaline soru sorabiliyor.
 */
data class RagChatRequest(
    /** İKİSİNDEN BİRİ dolu olmalı: tek dokümanda ara ya da dersin tamamında. */
    @SerializedName("material_id") val materialId: String? = null,
    /** Ders kapsamı: materyaller + onaylanmış canlı ders arşivi (F28). */
    @SerializedName("course_id") val courseId: String? = null,
    @SerializedName("conversation_id") val conversationId: String? = null,
    val message: String,
)

/** Cevabın dayandığı doküman parçası — baloncuğun altında tıklanabilir rozet olur. */
data class KaynakDto(
    /** Cevabın içindeki [K1] etiketi. */
    val etiket: String,
    /** "materyal" → sayfa dolu · "ders_ozeti" → dersTarihi dolu. Rozet buna göre çiziliyor. */
    val tur: String = "materyal",
    /** PDF sayfası / slayt numarası. DOCX'te ve ders kaydında sayfa kavramı yok → null. */
    val sayfa: Int? = null,
    /** Canlı dersin yapıldığı an (ISO). Yalnız tur == "ders_ozeti" iken dolu. */
    @SerializedName("ders_tarihi") val dersTarihi: String? = null,
    @SerializedName("parca_no") val parcaNo: Int? = null,
    /** Parçanın ilk 280 karakteri — rozete dokununca gösterilecek önizleme. */
    val alinti: String = "",
)

data class RagChatResponse(
    @SerializedName("conversation_id") val conversationId: String,
    val answer: String,
    /** Boş liste = cevap dokümana dayanmıyor (ör. "bu soru dokümanda geçmiyor"). */
    val kaynaklar: List<KaynakDto>? = null,
    @SerializedName("remaining_today") val remainingToday: Int = 0,
)
