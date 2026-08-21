package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * Materyalden çalışma sorusu / quiz (Blok 10) — assistant-service.
 *
 * ONAY KAPISI ŞEMADA GÖRÜNÜYOR: `status` akışı generating → draft → published (ya da
 * failed). Öğrenciye YALNIZ `published` olanlar geliyor ve o yanıtlarda `dogruIndex`,
 * `aciklama`, `kaynak` alanları BOŞ — sunucu o kolonları öğrenci sorgusunda hiç
 * seçmiyor, mobil bir şey gizlemiyor.
 */
data class QuizDto(
    val id: String,
    @SerializedName("material_id") val materialId: String,
    @SerializedName("course_id") val courseId: String,
    val baslik: String? = null,
    val olusturan: String,
    val status: String,
    val hata: String? = null,                         // yalnız failed'da dolu
    @SerializedName("published_at") val publishedAt: String? = null,
    @SerializedName("published_by") val publishedBy: String? = null,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("soru_sayisi") val soruSayisi: Int = 0,
    // Öğretmenin istediği sayı. Üretim sürerken yazılmış soru 0'dır ama ekranda
    // "4 soru hazırlanıyor" yazabilmek için bu gerekiyor.
    @SerializedName("istenen_soru") val istenenSoru: Int? = null,
    // Deneme başlatıldığında dolu döner (tek istekte hem deneme hem sorular).
    @SerializedName("attempt_id") val attemptId: String? = null,
    val sorular: List<QuizSoruDto> = emptyList(),
)

data class QuizSoruDto(
    val id: String,
    val sira: Int,
    val soru: String,
    val secenekler: List<String> = emptyList(),
    @SerializedName("dogru_index") val dogruIndex: Int? = null,   // öğrencide null
    val aciklama: String? = null,
    val kaynak: Map<String, Any?>? = null,                        // {parca_no, sayfa, alinti}
)

data class QuizIsteRequest(
    @SerializedName("material_id") val materialId: String,
    @SerializedName("soru_sayisi") val soruSayisi: Int = 10,
)

data class QuizSoruGuncelleRequest(
    val soru: String? = null,
    val secenekler: List<String>? = null,
    @SerializedName("dogru_index") val dogruIndex: Int? = null,
    val aciklama: String? = null,
)

data class QuizCevapRequest(
    @SerializedName("question_id") val questionId: String,
    @SerializedName("secilen_index") val secilenIndex: Int,
)

/** Cevap yanıtı DOĞRU/YANLIŞ TAŞIMAZ — sonuç ancak deneme bitince açılıyor. */
data class QuizCevapKaydiDto(
    @SerializedName("question_id") val questionId: String,
    val kaydedildi: Boolean = true,
)

data class QuizDenemeDto(
    val id: String,
    @SerializedName("quiz_id") val quizId: String,
    @SerializedName("user_id") val userId: String,
    @SerializedName("started_at") val startedAt: String,
    @SerializedName("submitted_at") val submittedAt: String? = null,
    @SerializedName("dogru_sayisi") val dogruSayisi: Int? = null,
    @SerializedName("soru_sayisi") val soruSayisi: Int? = null,
    // SÜREN denemede BOŞ: cevap anahtarı deneme bitmeden hiçbir uçtan çıkmıyor.
    val sorular: List<QuizSonucSatiriDto> = emptyList(),
)

data class QuizSonucSatiriDto(
    @SerializedName("question_id") val questionId: String,
    val sira: Int,
    val soru: String,
    val secenekler: List<String> = emptyList(),
    @SerializedName("dogru_index") val dogruIndex: Int? = null,
    val aciklama: String? = null,
    val kaynak: Map<String, Any?>? = null,
    @SerializedName("secilen_index") val secilenIndex: Int? = null,
    @SerializedName("dogru_mu") val dogruMu: Boolean? = null,
)
