package com.bitirmeprojesi.universitynet.data.push

import com.bitirmeprojesi.universitynet.data.repository.MessagingRepository
import com.bitirmeprojesi.universitynet.data.repository.NotificationRepository
import javax.inject.Inject
import javax.inject.Singleton

/** Bildirimde gösterilecek başlık + gövde. */
data class PushIcerik(val title: String, val body: String)

/**
 * FCM'den gelen KİMLİK sinyalini okunabilir bildirim metnine çevirir.
 *
 * NEDEN BÖYLE: backend FCM'e içerik göndermiyor (KVKK — mesaj metni ve kişi adı Google
 * sunucularından geçmesin). Gelen data yalnız `{type, room_id/item_id}`. Zengin bildirimi
 * ("Ahmet: yarın sınav var mı?") çizebilmek için içeriği KENDİ gateway'imizden çekiyoruz.
 *
 * Çekemezsek (ağ yok, token bayat) genel metne düşülür — bildirim yine görünür, sadece sade olur.
 */
@Singleton
class PushContentFetcher @Inject constructor(
    private val messaging: MessagingRepository,
    private val notifications: NotificationRepository,
) {

    suspend fun coz(data: Map<String, String>): PushIcerik {
        val tur = data["type"]
        return when (tur) {
            "message.sent" -> mesajIcerigi(data["room_id"]) ?: genel(tur)
            // Aramanın zil listesinde SATIRI YOK (push-only) → `bildirimIcerigi` denemeye
            // bile gerek yok; ad `rooms/my`'den geliyor.
            "call.started" -> aramaIcerigi(data["room_id"]) ?: genel(tur)
            else -> bildirimIcerigi(tur) ?: genel(tur)
        }
    }

    /**
     * Mesaj: oda listesinden ilgili odayı bul → başlık = oda/kişi adı, gövde = "Gönderen: metin".
     * `rooms/my` son mesajı ve gönderen adını zaten taşıyor (F1) → ek uç gerekmedi.
     */
    private suspend fun mesajIcerigi(roomId: String?): PushIcerik? {
        if (roomId.isNullOrBlank()) return null
        val oda = messaging.myRooms().getOrNull()?.firstOrNull { it.id == roomId } ?: return null

        val baslik = when {
            oda.type == "dm" -> oda.peerName ?: "Yeni mesaj"
            oda.name.isNotBlank() -> oda.name
            else -> "Yeni mesaj"
        }
        // Yalnız medya gönderilmişse metin yok → türüne göre etiket (emoji İSTEMCİDE üretilir).
        val metin = oda.lastMessageContent?.takeIf { it.isNotBlank() }
            ?: when (oda.lastMessageMediaKind) {
                "image" -> "📷 Fotoğraf"
                "video" -> "🎬 Video"
                "audio" -> "🎤 Sesli mesaj"
                "file" -> "📎 Dosya"
                else -> return null
            }
        // DM'de gönderen zaten karşı taraf → adı tekrarlamaya gerek yok (WhatsApp da öyle yapar).
        val gonderen = oda.lastMessageSenderName?.takeIf { oda.type != "dm" && it.isNotBlank() }
        return PushIcerik(baslik, if (gonderen != null) "$gonderen: $metin" else metin)
    }

    /**
     * Gelen arama: kim/hangi grup arıyor.
     *
     * Arayanın adı ve oda adı FCM'e GİTMİYOR (KVKK) — gelen tek şey `room_id`. Adı
     * `rooms/my`'den çözüyoruz; DM'de karşı tarafın adı zaten oda satırında var.
     *
     * DM'de "kim aradığı" belli, grupta değil: grup aramasında arayanın kim olduğunu
     * yazmıyoruz çünkü `rooms/my` bunu taşımıyor ve yalnız bir isim uğruna ikinci bir
     * çağrı yapmak zil çalarken en kötü zamanda gecikme demek olurdu.
     */
    private suspend fun aramaIcerigi(roomId: String?): PushIcerik? {
        if (roomId.isNullOrBlank()) return null
        val oda = messaging.myRooms().getOrNull()?.firstOrNull { it.id == roomId } ?: return null
        return when {
            oda.type == "dm" -> PushIcerik(oda.peerName ?: "Gelen arama", "Sizi arıyor")
            oda.name.isNotBlank() -> PushIcerik(oda.name, "Grup araması")
            else -> PushIcerik("Gelen arama", "Grup araması")
        }
    }

    /**
     * Ödev / materyal / feed: bunların kalıcı bir bildirim satırı VAR (zil listesi) →
     * en yeni okunmamışı çekip başlığını gösteririz. Satır yoksa (yarış) genel metne düşeriz.
     */
    private suspend fun bildirimIcerigi(tur: String?): PushIcerik? {
        val liste = notifications.list(limit = 10).getOrNull() ?: return null
        val n = liste.firstOrNull { !it.isRead && (tur == null || it.type == tur) } ?: return null
        return PushIcerik(n.title, n.body?.takeIf { it.isNotBlank() } ?: "Görüntülemek için dokunun")
    }

    /** İçerik çekilemedi → tür kategoriktir, kişisel veri değil; göstermek güvenli. */
    private fun genel(tur: String?) = PushIcerik(
        when (tur) {
            "feed.published" -> "Yeni içerik paylaşıldı"
            "message.sent" -> "Yeni mesaj"
            "assignment.created" -> "Yeni ödev"
            "material.created" -> "Yeni ders materyali"
            "attendance.opened" -> "Yoklama başladı"
            // Faz 7: canlı ders. Normalde buraya düşmeyiz — sunucu zil listesine
            // "Canlı ders başladı: <konu>" satırını yazıyor ve bildirimIcerigi() onu
            // çekiyor. Bu yalnız o çekim başarısız olursa görünen yedek metin.
            "meeting.started" -> "Canlı ders başladı"
            "meeting.summarized" -> "Ders özeti hazır"
            "call.started" -> "Gelen arama"
            else -> "Yeni bildirim"
        },
        "Görüntülemek için dokunun",
    )
}
