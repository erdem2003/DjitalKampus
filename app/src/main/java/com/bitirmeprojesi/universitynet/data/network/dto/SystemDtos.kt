package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * "Sistem" panosunun altyapı DTO'ları (Blok 3+).
 *
 * Buradaki iki uç projedeki diğer her şeyden farklı: `/health` ve `/ready` **kimlik
 * istemiyor** (gateway onları da geçiriyor). Bilerek: bir servis DB'sine bağlanamıyorken
 * "kim bu kullanıcı" sorusunu cevaplayamaz — sağlık ucu auth'a bağlı olsaydı tam da
 * arıza anında sessizleşirdi.
 *
 * `/admin/ops` ise admin token'ı ister (iş verisi sayımları). Panoda ikisi ayrı satırda
 * gösteriliyor ki hangi bilginin hangi güven seviyesinden geldiği karışmasın.
 */

// GET /{servis}/ready → {"ready": true, "db": true, "redis": true}
data class ReadyDto(
    val ready: Boolean = false,
    val db: Boolean = false,
    val redis: Boolean = false,
    val minio: Boolean? = null,      // yalnız media
    val fcm: Boolean? = null,        // yalnız notification
)

// GET /{servis}/admin/ops — olay akışı sağlığı
data class OpsDto(
    val servis: String = "",
    val outbox: OutboxDto? = null,               // null → bu servis kalıcı olay YAYINLAMIYOR
    @SerializedName("processed_events") val processedEvents: Int? = null,
)

data class OutboxDto(
    val bekleyen: Int = 0,
    val yayinlanan: Int = 0,
    // Asıl sinyal: satır SAYISI değil en eskisinin YAŞI. Kalabalıkta 100 satır birikmesi
    // normal (relay birazdan basar); 10 dakikadır bekleyen TEK satır relay öldü demek.
    @SerializedName("en_eski_bekleyen") val enEskiBekleyen: String? = null,
)

/** Ekranda çizilen birleşik satır — üç kaynaktan (health/ready/ops) toplanır. */
data class ServisDurumu(
    val servis: String,              // gateway yolu: "identity", "academic", ...
    val etiket: String,              // ekranda görünen ad
    val ayakta: Boolean,
    val ready: ReadyDto? = null,
    val ops: OpsDto? = null,
)

// ── notification: GET /admin/stats ──────────────────────────────────────────
data class NotificationStatsDto(
    @SerializedName("gun_sayisi") val gunSayisi: Int = 30,
    val toplam: Int = 0,
    val okunmamis: Int = 0,
    @SerializedName("alici_sayisi") val aliciSayisi: Int = 0,
    @SerializedName("turlere_gore") val turlereGore: List<NotifTurDto> = emptyList(),
    val cihaz: CihazDto = CihazDto(),
    @SerializedName("kapatilan_turler") val kapatilanTurler: List<KapatilanTurDto> = emptyList(),
)

data class NotifTurDto(val tur: String = "", val adet: Int = 0, val okunmamis: Int = 0)

data class CihazDto(
    val token: Int = 0,
    val kullanici: Int = 0,          // kaç AYRI kullanıcı push alabiliyor
    val platformlar: List<PlatformDto> = emptyList(),
)

data class PlatformDto(val platform: String = "", val adet: Int = 0)

data class KapatilanTurDto(val tur: String = "", val kapatan: Int = 0)

// ── meeting: GET /admin/stats ───────────────────────────────────────────────
data class MeetingStatsDto(
    val isler: List<MeetingJobCountDto> = emptyList(),
    @SerializedName("basarisiz_isler") val basarisizIsler: List<MeetingFailedJobDto> = emptyList(),
    val webhook: WebhookDto = WebhookDto(),
    val kayit: Int = 0,
    @SerializedName("kayit_bayt") val kayitBayt: Long = 0,
    @SerializedName("kayit_sure_ms") val kayitSureMs: Long = 0,
    @SerializedName("ozet_taslak") val ozetTaslak: Int = 0,
    @SerializedName("ozet_yayinlanan") val ozetYayinlanan: Int = 0,
    @SerializedName("ders_toplam") val dersToplam: Int = 0,
    @SerializedName("ders_acik") val dersAcik: Int = 0,
)

data class MeetingJobCountDto(val tur: String = "", val status: String = "", val adet: Int = 0)

data class MeetingFailedJobDto(
    val id: String = "",
    @SerializedName("meeting_id") val meetingId: String = "",
    val tur: String = "",
    val attempts: Int = 0,
    @SerializedName("max_attempts") val maxAttempts: Int = 3,
    @SerializedName("last_error") val lastError: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
)

data class WebhookDto(
    val islenmemis: Int = 0,
    val hatali: Int = 0,
    val toplam: Int = 0,
    @SerializedName("en_eski") val enEski: String? = null,
)

// ── assistant: yeniden indeksleme ───────────────────────────────────────────
data class ReindexRequest(
    @SerializedName("material_id") val materialId: String? = null,   // null → BAYAT olanların hepsi
)

data class ReindexResponse(
    @SerializedName("kuyruga_alindi") val kuyrugaAlindi: Int = 0,
)
