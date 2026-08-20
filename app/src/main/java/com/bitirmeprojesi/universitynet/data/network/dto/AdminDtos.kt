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
    // "Hangi araç kaç kez çağrıldı" — asistanın ne YAPTIĞINI gösteren tek veri.
    // Hiç çağrılmayan araç ürün sinyali: ya ihtiyaç yok ya da model onu seçemiyor.
    val araclar: List<ToolUsageDto> = emptyList(),
)

data class ToolUsageDto(
    val arac: String = "",
    val adet: Int = 0,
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
    // Kuyruk "ne bekliyor", indeks "ne birikti" — panoda yan yana duruyorlar.
    val indeks: IndexHealthDto? = null,
)

data class IndexHealthDto(
    val materyal: Int = 0,
    @SerializedName("ders_ozeti") val dersOzeti: Int = 0,
    val parca: Int = 0,
    // BAYAT: başka bir gömme modeliyle indekslenmiş. Hata VERMEZ, sessizce yanlış sonuç
    // verir — bu yüzden sayının görünür olması ve tek düğmeyle düzeltilebilmesi gerekiyor.
    val bayat: Int = 0,
    @SerializedName("guncel_model") val guncelModel: String = "",
    @SerializedName("son_indeks") val sonIndeks: String? = null,
    val modeller: List<IndexModelDto> = emptyList(),
)

data class IndexModelDto(
    @SerializedName("model_adi") val modelAdi: String = "",
    val adet: Int = 0,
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
    // Bekleyen/çalışan işte asıl merak edilen iki şey: ne zaman denenecek, kim kilitledi.
    @SerializedName("next_attempt_at") val nextAttemptAt: String? = null,
    @SerializedName("locked_by") val lockedBy: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String = "",
)

// ── media: depolama ─────────────────────────────────────────────────────────
data class StorageDto(
    val dosya: Int = 0,
    val bayt: Long = 0,
    @SerializedName("turlere_gore") val turlereGore: List<StorageRowDto> = emptyList(),
    @SerializedName("kapsama_gore") val kapsamaGore: List<StorageRowDto> = emptyList(),
    @SerializedName("en_cok_yukleyenler") val enCokYukleyenler: List<StorageOwnerDto> = emptyList(),
    // Toplamlar "disk doldu"yu söyler, ne yapılacağını söylemez → tek tek en büyükler.
    @SerializedName("en_buyuk") val enBuyuk: List<BigFileDto> = emptyList(),
    @SerializedName("gunluk_buyume") val gunlukBuyume: List<StorageGrowthDto> = emptyList(),
)

data class BigFileDto(
    val id: String = "",
    @SerializedName("original_name") val originalName: String? = null,
    val kind: String = "",
    @SerializedName("content_type") val contentType: String? = null,
    @SerializedName("size_bytes") val sizeBytes: Long = 0,
    @SerializedName("owner_id") val ownerId: String = "",
    @SerializedName("scope_type") val scopeType: String? = null,
    @SerializedName("created_at") val createdAt: String = "",
)

data class StorageGrowthDto(
    val gun: String = "",
    val dosya: Int = 0,
    val bayt: Long = 0,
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
