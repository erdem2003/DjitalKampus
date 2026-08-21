package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * courseware-service DTO'ları — materyal + ödev + teslim (backend'in birebir karşılığı).
 * Dosyalar media-service'te; burada media_id taşınır (mobil /media/{id}/raw|download ile çeker).
 */

// ── Materyal ──────────────────────────────────────────────────────────────────
data class MaterialDto(
    val id: String,
    @SerializedName("course_id") val courseId: String,
    @SerializedName("uploaded_by") val uploadedBy: String,
    val title: String,
    val description: String? = null,
    @SerializedName("media_id") val mediaId: String,
    @SerializedName("created_at") val createdAt: String,
)

data class MaterialCreateRequest(
    val title: String,
    val description: String? = null,
    @SerializedName("media_id") val mediaId: String,
)

// ── Ödev ──────────────────────────────────────────────────────────────────────
data class AssignmentDto(
    val id: String,
    @SerializedName("course_id") val courseId: String,
    @SerializedName("created_by") val createdBy: String,
    val title: String,
    val description: String? = null,
    @SerializedName("due_at") val dueAt: String,
    @SerializedName("media_id") val mediaId: String? = null,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("submission_count") val submissionCount: Int = 0,
    @SerializedName("student_count") val studentCount: Int = 0,
    @SerializedName("my_media_id") val myMediaId: String? = null,
    @SerializedName("my_is_late") val myIsLate: Boolean? = null,
    @SerializedName("my_submitted_at") val mySubmittedAt: String? = null,
    // Blok 9 — not defteri. `myGrade` YALNIZ isteği yapanın notu (sunucu başkasınınkini
    // bu uçtan hiç döndürmüyor); `gradedCount` öğretmenin "kaç tanesini okudum" sayacı.
    @SerializedName("graded_count") val gradedCount: Int = 0,
    @SerializedName("my_grade") val myGrade: Double? = null,
    @SerializedName("my_feedback") val myFeedback: String? = null,
    @SerializedName("my_graded_at") val myGradedAt: String? = null,
    @SerializedName("max_points") val maxPoints: Double = 100.0,
    val weight: Double = 1.0,
)

data class AssignmentCreateRequest(
    val title: String,
    val description: String? = null,
    @SerializedName("due_at") val dueAt: String,           // ISO "yyyy-MM-ddTHH:mm"
    @SerializedName("media_id") val mediaId: String? = null,
    // Blok 9: ikisi de varsayılanlı — form bunları sormasa da eski davranış sürüyor.
    @SerializedName("max_points") val maxPoints: Double = 100.0,
    val weight: Double = 1.0,
)

// ── Teslim ──────────────────────────────────────────────────────────────────
data class SubmissionCreateRequest(
    @SerializedName("media_id") val mediaId: String,
)

// Öğretmen teslim takip satırı (ad mobilde rehberden çözülür).
data class SubmissionRowDto(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("media_id") val mediaId: String? = null,
    @SerializedName("is_late") val isLate: Boolean? = null,
    @SerializedName("submitted_at") val submittedAt: String? = null,
    val grade: Double? = null,
    val feedback: String? = null,
    @SerializedName("graded_by") val gradedBy: String? = null,
    @SerializedName("graded_at") val gradedAt: String? = null,
)

// ── QR Yoklama ────────────────────────────────────────────────────────────────
// Öğretmen oturum açar (Hafta 1/2...), ekranı /qr'ı ~refreshIn sn'de bir çekip QR'ı
// yeniler; öğrenci QR'ı okuyup code'u /scan'e gönderir. HMAC sunucuda doğrulanır.
data class AttendanceSessionDto(
    val id: String,
    @SerializedName("course_id") val courseId: String,
    @SerializedName("opened_by") val openedBy: String,
    val title: String? = null,
    @SerializedName("is_open") val isOpen: Boolean,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("closed_at") val closedAt: String? = null,
)

data class AttendanceSessionOpenRequest(
    val title: String? = null,       // opsiyonel: "Hafta 1"
)

// Öğretmen ekranının ~10 sn'de bir çektiği anlık QR bilgisi.
data class AttendanceQrDto(
    @SerializedName("session_id") val sessionId: String,
    val code: String,
    @SerializedName("qr_text") val qrText: String,     // QR'a çizilecek metin
    @SerializedName("refresh_in") val refreshIn: Int,  // kaç sn sonra tekrar çek
)

data class AttendanceScanRequest(
    @SerializedName("session_id") val sessionId: String,
    val code: String,
)

data class AttendanceScanResultDto(
    @SerializedName("session_id") val sessionId: String,
    @SerializedName("student_id") val studentId: String,
    @SerializedName("marked_at") val markedAt: String,
    val already: Boolean = false,    // true → zaten alınmıştı
)

// Katılım listesi satırı (öğrenci adı mobilde rehberden çözülür).
data class AttendanceRecordDto(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("marked_at") val markedAt: String,
)

// Öğretmen oturum detayı satırı: bir öğrenci + katıldı mı (ad mobilde rehberden çözülür).
data class AttendanceRosterDto(
    @SerializedName("student_id") val studentId: String,
    val attended: Boolean,
    @SerializedName("marked_at") val markedAt: String? = null,
)

// Öğrenci devamsızlık satırı: dersin bir oturumu + öğrencinin katıldı mı bilgisi (hafta hafta).
data class MyAttendanceDto(
    @SerializedName("session_id") val sessionId: String,
    val title: String? = null,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("is_open") val isOpen: Boolean,
    val attended: Boolean,
)

// ── Devamsızlık paneli (F28) ─────────────────────────────────────────────────
// Zarf: sayılan/sayılmayan oturum ve dersin sınırı satır başına DEĞİL ders başına bilgi.
data class AttendanceSummaryDto(
    @SerializedName("toplam_oturum") val toplamOturum: Int = 0,     // kapanmış (sayılan) oturum
    @SerializedName("acik_oturum") val acikOturum: Int = 0,         // hâlâ açık → sayılmadı
    @SerializedName("limit_yuzde") val limitYuzde: Int = 30,
    val ogrenciler: List<AttendanceSummaryRowDto> = emptyList(),
)

data class AttendanceSummaryRowDto(
    @SerializedName("student_id") val studentId: String,
    val toplam: Int = 0,
    val katildi: Int = 0,
    val kacirdi: Int = 0,
    @SerializedName("devamsizlik_yuzde") val devamsizlikYuzde: Int = 0,
)

// Öğrencinin kendi özeti: yüzde + "sınıra ne kadar kaldı".
data class MyAttendanceSummaryDto(
    val toplam: Int = 0,
    @SerializedName("acik_oturum") val acikOturum: Int = 0,
    val katildi: Int = 0,
    val kacirdi: Int = 0,
    @SerializedName("devamsizlik_yuzde") val devamsizlikYuzde: Int = 0,
    @SerializedName("limit_yuzde") val limitYuzde: Int = 30,
    @SerializedName("kalan_hak") val kalanHak: Int = 0,     // sınırı aşmadan kaçırabileceği oturum
    val risk: Boolean = false,
)

data class AttendanceSettingsDto(
    @SerializedName("course_id") val courseId: String = "",
    @SerializedName("limit_yuzde") val limitYuzde: Int = 30,
    val varsayilan: Boolean = false,                        // true → ders için ayar satırı yok
)

data class AttendanceLimitRequest(
    @SerializedName("limit_yuzde") val limitYuzde: Int,
)

// ── Anonim ders değerlendirme (Blok 7) ──────────────────────────────────────
// Sunucu KİMLİK saklamıyor (yalnız HMAC anahtarı) → "kendi değerlendirmemi getir/düzenle"
// diye bir uç yok; yalnız "değerlendirdim mi" sorusu cevaplanabiliyor.
data class ReviewCreateRequest(
    val ogretim: Int,
    val icerik: Int,
    val iletisim: Int,
    val yorum: String? = null,
)

data class ReviewDurumDto(
    val degerlendirdim: Boolean = false,
    @SerializedName("acik_mi") val acikMi: Boolean = true,
)

data class ReviewOzetDto(
    val adet: Int = 0,
    // yeterli=false → ortalamalar null: eşik altında sonuç göstermek küçük sınıfta
    // kimliği ifşa ederdi.
    val yeterli: Boolean = false,
    val esik: Int = 3,
    val ogretim: Double? = null,
    val icerik: Double? = null,
    val iletisim: Double? = null,
    val yorumlar: List<String> = emptyList(),
)

// ── Not defteri (Blok 9) ─────────────────────────────────────────────────────
// Not KİŞİSEL VERİ: `my_*` alanları YALNIZ isteği yapanın notunu taşır (sunucu
// başkasınınkini bu uçtan hiç döndürmüyor), tablo ise ayrı ve öğretmene özel bir uçta.
data class GradeUpdateRequest(
    val grade: Double,
    val feedback: String? = null,
)

data class GradeSummaryRowDto(
    @SerializedName("student_id") val studentId: String,
    val ortalama: Double? = null,          // null = henüz notlandırılmış ödevi yok (0 DEĞİL)
    val notlandirilan: Int = 0,
    val notlandirilmamis: Int = 0,
    @SerializedName("teslim_etmedi") val teslimEtmedi: Int = 0,
    @SerializedName("odev_sayisi") val odevSayisi: Int = 0,
)

data class GradeSummaryDto(
    @SerializedName("course_id") val courseId: String,
    @SerializedName("odev_sayisi") val odevSayisi: Int = 0,
    @SerializedName("agirlik_toplami") val agirlikToplami: Double = 0.0,
    val satirlar: List<GradeSummaryRowDto> = emptyList(),
)

data class MyGradeRowDto(
    @SerializedName("assignment_id") val assignmentId: String,
    val title: String,
    @SerializedName("due_at") val dueAt: String,
    @SerializedName("max_points") val maxPoints: Double = 100.0,
    val weight: Double = 1.0,
    @SerializedName("teslim_etti") val teslimEtti: Boolean = false,
    @SerializedName("is_late") val isLate: Boolean? = null,
    @SerializedName("submitted_at") val submittedAt: String? = null,
    val grade: Double? = null,
    val feedback: String? = null,
    @SerializedName("graded_at") val gradedAt: String? = null,
)

data class MyGradeSummaryDto(
    @SerializedName("course_id") val courseId: String,
    val ortalama: Double? = null,
    val notlandirilan: Int = 0,
    val bekleyen: Int = 0,                 // teslim etti, henüz okunmadı
    @SerializedName("teslim_etmedi") val teslimEtmedi: Int = 0,
    val odevler: List<MyGradeRowDto> = emptyList(),
)
