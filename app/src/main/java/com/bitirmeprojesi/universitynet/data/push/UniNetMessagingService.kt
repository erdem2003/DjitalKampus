package com.bitirmeprojesi.universitynet.data.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * FCM giriş noktası. @AndroidEntryPoint → Hilt Service'e inject eder (PushRegistrar).
 *
 * onNewToken: token yenilenince (kurulum/rotation) → girişliyse backend'e kaydet.
 * onMessageReceived: backend DATA-ONLY gönderir (KVKK: içerik yok, yalnız {type,item_id,sync}) →
 *   genel bir yerel bildirim göster; asıl içerik uygulama-içi zil listesinde.
 */
@AndroidEntryPoint
class UniNetMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var pushRegistrar: PushRegistrar

    override fun onNewToken(token: String) {
        pushRegistrar.register()   // girişliyse backend'e kaydeder; değilse no-op
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = titleForType(message.data["type"])
        PushNotifications.show(this, title, "Görüntülemek için dokunun")
    }

    /** Olay türü → GENEL başlık (tür kategoriktir, kişisel veri değil → gösterilebilir). */
    private fun titleForType(type: String?): String = when (type) {
        "feed.published" -> "Yeni içerik paylaşıldı"
        "message.sent" -> "Yeni mesaj"
        "assignment.created" -> "Yeni ödev"
        "attendance.opened" -> "Yoklama başladı"
        else -> "Yeni bildirim"
    }
}
