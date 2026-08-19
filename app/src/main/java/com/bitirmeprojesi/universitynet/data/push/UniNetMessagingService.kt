package com.bitirmeprojesi.universitynet.data.push

import com.bitirmeprojesi.universitynet.data.meeting.GelenAramaMerkezi
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * FCM giriş noktası. @AndroidEntryPoint → Hilt Service'e inject eder.
 *
 * onNewToken: token yenilenince (kurulum/rotation) → girişliyse backend'e kaydet.
 * onMessageReceived: backend DATA-ONLY gönderir (KVKK: içerik yok, yalnız `{type, room_id/item_id}`).
 *   İçeriği KENDİ gateway'imizden çekip zengin bildirim çiziyoruz ("Ahmet: yarın sınav var mı?").
 *   Böylece kullanıcı WhatsApp'taki deneyimi alır ama mesaj metni Google'a hiç uğramaz.
 *   Çekilemezse (ağ yok / oturum bayat) genel metne düşülür → bildirim yine görünür.
 */
@AndroidEntryPoint
class UniNetMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var pushRegistrar: PushRegistrar

    @Inject
    lateinit var contentFetcher: PushContentFetcher

    /** "Bu aramanın bildirimi hâlâ gerekli mi?" sorusunun tek muhatabı. */
    @Inject
    lateinit var gelenAramaMerkezi: GelenAramaMerkezi

    // Service'in kendi ömrü kısa; SupervisorJob → bir çekim hata verse diğerini düşürmesin.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        pushRegistrar.register()   // girişliyse backend'e kaydeder; değilse no-op
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        scope.launch {
            val icerik = runCatching { contentFetcher.coz(data) }.getOrNull()
                ?: PushIcerik("Yeni bildirim", "Görüntülemek için dokunun")
            // Aynı sohbetten gelen art arda mesajlar tek bildirimde toplansın (yığılmasın).
            // Mesaj dışındaki türlerde gruplama türe göre: 3 duyuru = 3 ayrı satır olmasın.
            val grup = data["room_id"] ?: data["type"]
            // Arama AYRI yol: zil çalan kanal, CATEGORY_CALL ve zaman aşımı. Bildirimin
            // kimliğini artık PushNotifications oda id'sinden türetiyor ("arama-<oda>") —
            // aynı odadan ikinci arama yeni satır açmaz, sohbetin MESAJ bildirimiyle de
            // çakışmaz, ve arayan kapattığında AYNI kimlikle iptal edilebilir.
            if (data["type"] == "call.started") {
                // ARAMA CEVAPLANMIŞ OLABİLİR — bu kontrol olmadan cihazda şu yaşandı:
                // "kabul/reddet'e basıyorum, bildirim yukarıda kalıyor". Sebep yarış:
                // soket olayı ANINDA geliyor (çalan ekran hemen çiziliyor), push bir iki
                // saniye sonra düşüyor. Kullanıcı düğmeye bastıktan SONRA gelen push,
                // cevaplanmış aramanın bildirimini çiziyor ve `setOngoing` yüzünden 60 sn
                // duruyordu. Sunucu aramaları presence bastırmasından MUAF tuttuğu için
                // (kaçırılmış arama yanlış negatifi kabul edilemez) bu push çevrimiçiyken
                // de geliyor → yarış istisna değil, normal durum.
                //
                // Kontrol `coz()` ÇAĞRISINDAN SONRA: o çağrı ağ işi ve saniyeler sürebilir,
                // kullanıcı tam o sırada cevaplamış olabilir.
                if (!gelenAramaMerkezi.pushGosterilsinMi(data["item_id"], data["room_id"])) {
                    PushNotifications.cancelIncomingCall(
                        this@UniNetMessagingService, data["room_id"],
                    )
                    return@launch
                }
                PushNotifications.showIncomingCall(
                    this@UniNetMessagingService, icerik.title, icerik.body,
                    roomId = data["room_id"],
                    // `item_id` = meeting_id (sunucu sözleşmesi). Kabul ve Reddet
                    // düğmelerinin ikisi de bu id'ye ihtiyaç duyuyor; olmadan reddetme
                    // için önce `/calls/active` sorulması gerekirdi.
                    meetingId = data["item_id"],
                )
            } else {
                // CANLI DERS: bildirime dokunmak doğrudan o dersin sayfasını açsın —
                // kullanıcı "Derslerim → dersi bul → aç" yolunu tekrar yürümesin.
                // Diğer türlerde (duyuru/ödev/materyal) hedef ekran henüz yok, uygulama
                // normal açılır. `item_id` = meeting_id (sunucu sözleşmesi).
                val ders = if (data["type"] == "meeting.started") data["course_id"] else null
                PushNotifications.show(
                    this@UniNetMessagingService, icerik.title, icerik.body, grup,
                    courseId = ders,
                    meetingId = data["item_id"],
                )
            }
        }
    }
}
