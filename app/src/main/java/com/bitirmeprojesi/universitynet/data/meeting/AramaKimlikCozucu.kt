package com.bitirmeprojesi.universitynet.data.meeting

import com.bitirmeprojesi.universitynet.data.repository.DirectoryRepository
import com.bitirmeprojesi.universitynet.data.repository.MessagingRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Çalan ekranda / bildirimde gösterilecek "kim arıyor" bilgisi.
 *
 * `avatarMediaId` doğrudan çizilebilir: `Avatar()` bunu `NetworkModule.mediaRawUrl` ile
 * app-genel auth'lu Coil yükleyicisine veriyor, ek kurulum gerekmiyor.
 */
data class AramaKimligi(
    val baslik: String,             // DM'de arayanın adı, grupta grubun adı
    val altMetin: String,           // "Görüntülü arama" / "Ahmet arıyor" …
    val avatarMediaId: String? = null,
)

/**
 * NEDEN VAR: "kim arıyor" sorusunu İKİ ayrı yol soruyor — uygulama açıkken soketten gelen
 * `call.started`, kapalıyken FCM bildirimi. İkisi ayrı ayrı çözseydi, aynı arama iki
 * farklı isimle görünürdü (özellikle grup aramasında) ve biri düzeltilirken diğeri
 * unutulurdu. Tek çözücü, tek doğru.
 *
 * NEDEN İSTEMCİDE ÇÖZÜLÜYOR: sunucu arayanın ADINI göndermiyor ve göndermeyecek —
 * FCM verisi yalnız opak kimlik + bayrak taşıyor (KVKK: içerik Google'ın sunucusundan
 * geçmesin). Ad ve avatar bizim kendi gateway'imizden geliyor. Bu, aynı zamanda
 * meeting-service'in kullanıcı adı tutmaması demek (bounded context).
 *
 * HER ADIM BEST-EFFORT: ağ yoksa "Gelen arama" yazar. Zil ASLA kimlik çözümüne
 * bağlanmamalı — çözüm başarısız diye telefonun çalmaması çok daha kötü.
 */
@Singleton
class AramaKimlikCozucu @Inject constructor(
    private val messaging: MessagingRepository,
    private val directory: DirectoryRepository,
) {

    /**
     * @param odaTipi sunucudan gelen 'dm' | 'group' (bilinmiyorsa null → oda listesinden bakılır)
     * @param callerId grup aramasında "kim arıyor"u yazabilmek için; DM'de gereksiz
     *                 (karşı taraf zaten arayan).
     */
    suspend fun coz(
        roomId: String?,
        callerId: String? = null,
        odaTipi: String? = null,
        video: Boolean = false,
    ): AramaKimligi {
        val aramaTuru = if (video) "Görüntülü arama" else "Sesli arama"
        if (roomId.isNullOrBlank()) return AramaKimligi("Gelen arama", aramaTuru)

        // Tek çağrı iki iş görüyor: ad VE avatar. `rooms/my` ikisini de taşıyor
        // (`peerAvatarMediaId` cevapta zaten vardı, yalnız okunmuyordu) → arayanı
        // çizmek için ayrı bir kullanıcı sorgusu gerekmiyor.
        val oda = messaging.myRooms().getOrNull()?.firstOrNull { it.id == roomId }
            ?: return AramaKimligi("Gelen arama", aramaTuru)

        val dm = (odaTipi ?: oda.type) == "dm"
        if (dm) {
            return AramaKimligi(
                baslik = oda.peerName?.takeIf { it.isNotBlank() } ?: "Gelen arama",
                altMetin = aramaTuru,
                avatarMediaId = oda.peerAvatarMediaId,
            )
        }

        // GRUP: başlık grubun adı, ama kullanıcı asıl "kim aradı"yı merak ediyor →
        // alt metinde arayanın adı. Bu İKİNCİ bir ağ çağrısı; başarısız olursa yalnız
        // alt metin sadeleşir, ekran/zil etkilenmez.
        val arayanAdi = callerId
            ?.let { directory.profile(it).getOrNull()?.fullName }
            ?.takeIf { it.isNotBlank() }
        return AramaKimligi(
            baslik = oda.name.takeIf { it.isNotBlank() } ?: "Grup araması",
            altMetin = if (arayanAdi != null) "$arayanAdi arıyor" else "Grup araması",
            avatarMediaId = oda.avatarMediaId,
        )
    }
}
