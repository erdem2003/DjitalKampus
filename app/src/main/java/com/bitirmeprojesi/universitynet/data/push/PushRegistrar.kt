package com.bitirmeprojesi.universitynet.data.push

import com.bitirmeprojesi.universitynet.data.local.TokenStore
import com.bitirmeprojesi.universitynet.data.network.NotificationApi
import com.bitirmeprojesi.universitynet.data.network.dto.DeviceTokenRequest
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * FCM cihaz token'ını backend'e bağlar/çözer. @Singleton.
 *
 * Bağımlılık YALNIZ NotificationApi + TokenStore (AuthRepository DEĞİL) → AuthRepository bunu
 * inject edebilir (döngü yok). Kancalar (AuthRepository): login/me → register(), logout → unregister().
 * FirebaseMessagingService.onNewToken de register() çağırır (token yenilenince).
 *
 * Auth: access token'ı TokenStore'dan doğrudan alır (login'den hemen sonra taze; logout'ta clear'DAN
 * ÖNCE senkron yakalanır). Refresh gerekmez — kayıt/silme best-effort'tur.
 */
@Singleton
class PushRegistrar @Inject constructor(
    private val api: NotificationApi,
    private val tokenStore: TokenStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** FCM token'ı al → backend'e kaydet (upsert). Girişli değilse sessizce çıkar. */
    fun register() {
        val access = tokenStore.accessToken() ?: return
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (!task.isSuccessful) return@addOnCompleteListener
            val fcm = task.result ?: return@addOnCompleteListener
            scope.launch { runCatching { api.registerDevice("Bearer $access", DeviceTokenRequest(fcm)) } }
        }
    }

    /** Bu cihazın token eşlemesini backend'den sil (logout). access'i clear'dan ÖNCE yakalar. */
    fun unregister() {
        val access = tokenStore.accessToken() ?: return   // clear() çağrılmadan önce senkron yakala
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (!task.isSuccessful) return@addOnCompleteListener
            val fcm = task.result ?: return@addOnCompleteListener
            scope.launch { runCatching { api.deleteDevice("Bearer $access", DeviceTokenRequest(fcm)) } }
        }
        // NOT: FCM token'ının KENDİSİNİ silmiyoruz (cihaz kimliği kalsın); yalnız backend eşlemesini kaldırıyoruz.
    }
}
