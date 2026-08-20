package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * Admin "Sistem" panosunun DTO'ları (Blok 3).
 *
 * Panonun verisi TEK yerden gelmiyor: asistan kullanımı assistant-service'ten, indeksleme
 * kuyruğu yine oradan, depolama media-service'ten. Panel topluyor — tek bir "istatistik
 * servisi" açmak mikroservis sınırını bozardı (her servis kendi verisinin sahibi).
 *
 * Tüm alanlar varsayılanlı: Gson eksik alanı null bırakır ve non-null Kotlin tipinde
 * çalışma anında patlar (projede daha önce yaşanmış tuzak).
 */

// ── assistant: kullanım + maliyet ───────────────────────────────────────────
data class AdminUsageDto(
    @SerializedName("gun_sayisi") val gunSayisi: Int = 30,
    val istek: Int = 0,
    @SerializedName("prompt_tokens") val promptTokens: Long = 0,
    @SerializedName("completion_tokens") val completionTokens: Long = 0,
    val kullanici: Int = 0,
    @SerializedName("maliyet_usd") val maliyetUsd: Double = 0.0,
    val model: String = "",
    // Ekran gerçek para gösteriyor: hangi fiyatla hesaplandığı ekranda DURMALI,
    // yoksa fiyat değişince rakam sessizce yanlışlanır.
    val fiyatlandirma: String = "",
    val gunler: List<AdminUsageDayDto> = emptyList(),
    @SerializedName("en_cok_kullananlar") val enCokKullananlar: List<AdminUsageUserDto> = emptyList(),
)

data class AdminUsageDayDto(
    val gun: String = "",
    val kullanici: Int = 0,
    val istek: Int = 0,
    @SerializedName("prompt_tokens") val promptTokens: Long = 0,
    @SerializedName("completion_tokens") val completionTokens: Long = 0,
    @SerializedName("maliyet_usd") val maliyetUsd: Double = 0.0,
)

data class AdminUsageUserDto(
    @SerializedName("user_id") val userId: String = "",
    val istek: Int = 0,
    @SerializedName("prompt_tokens") val promptTokens: Long = 0,
    @SerializedName("completion_tokens") val completionTokens: Long = 0,
    @SerializedName("maliyet_usd") val maliyetUsd: Double = 0.0,
)

// ── assistant: indeksleme kuyruğu / DLQ ─────────────────────────────────────
data class IndexJobsDto(
    val sayaclar: Map<String, Int> = emptyMap(),
    val isler: List<IndexJobDto> = emptyList(),
)

data class IndexJobDto(
    val id: String = "",
    val tur: String = "materyal",
    @SerializedName("material_id") val materialId: String? = null,
    @SerializedName("meeting_id") val meetingId: String? = null,
    @SerializedName("course_id") val courseId: String = "",
    val baslik: String? = null,
    val status: String = "",
    val attempts: Int = 0,
    @SerializedName("max_attempts") val maxAttempts: Int = 3,
    @SerializedName("last_error") val lastError: String? = null,
    @SerializedName("updated_at") val updatedAt: String = "",
)

// ── media: depolama ─────────────────────────────────────────────────────────
data class StorageDto(
    val dosya: Int = 0,
    val bayt: Long = 0,
    @SerializedName("turlere_gore") val turlereGore: List<StorageRowDto> = emptyList(),
    @SerializedName("kapsama_gore") val kapsamaGore: List<StorageRowDto> = emptyList(),
    @SerializedName("en_cok_yukleyenler") val enCokYukleyenler: List<StorageOwnerDto> = emptyList(),
)

data class StorageRowDto(
    val grup: String = "",
    val dosya: Int = 0,
    val bayt: Long = 0,
)

data class StorageOwnerDto(
    @SerializedName("owner_id") val ownerId: String = "",
    val dosya: Int = 0,
    val bayt: Long = 0,
)

// ── identity: hesap engelleme ───────────────────────────────────────────────
data class BlockRequest(
    @SerializedName("is_blocked") val isBlocked: Boolean,
)

// ── academic: admin öğrenci listesi (numara) ────────────────────────────────
data class AdminStudentDto(
    @SerializedName("user_id") val userId: String = "",
    @SerializedName("student_number") val studentNumber: String = "",
    @SerializedName("class_year") val classYear: Int? = null,
    @SerializedName("entry_year") val entryYear: Int? = null,
    @SerializedName("department_id") val departmentId: String? = null,
    @SerializedName("department_name") val departmentName: String? = null,
    @SerializedName("faculty_name") val facultyName: String? = null,
)
