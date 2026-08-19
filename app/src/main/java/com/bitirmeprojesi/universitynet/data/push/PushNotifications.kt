package com.bitirmeprojesi.universitynet.data.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.bitirmeprojesi.universitynet.MainActivity
import com.bitirmeprojesi.universitynet.R

/** Yerel bildirim kanalı + gösterimi (FCM data-only mesajı geldiğinde). */
object PushNotifications {

    const val CHANNEL_ID = "general"

    /**
     * Gelen arama AYRI kanal — ve bu bir tercih değil zorunluluk: Android'de ses, titreşim
     * ve önem derecesi KANALA ait, bildirime değil. Aramayı `general` kanalından çalıştırmaya
     * çalışsaydık ya her duyuru zil sesi çalardı ya da arama sessiz gelirdi. Ayrıca kullanıcı
     * "aramalar çalsın, duyurular sessiz olsun" ayrımını sistem ayarlarından ancak böyle yapabilir.
     */
    const val CALL_CHANNEL_ID = "incoming_call"

    /** Kanalları bir kez oluştur (API 26+ zorunlu; minSdk 30). UniversityNetApp.onCreate çağırır. */
    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Genel", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Duyuru, anket, etkinlik ve diğer bildirimler" },
        )
        nm.createNotificationChannel(
            NotificationChannel(CALL_CHANNEL_ID, "Gelen arama", NotificationManager.IMPORTANCE_HIGH)
                .apply {
                    description = "Sesli/görüntülü arama geldiğinde çalar"
                    // Bildirim sesi DEĞİL zil sesi: USAGE_NOTIFICATION_RINGTONE ile sistem
                    // sesi "zil" ses akışına yönlendirir ve sessiz modda bile kullanıcının
                    // zil ayarına uyar.
                    setSound(
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                            .build(),
                    )
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 500, 500, 500, 500)   // telefon zili ritmi
                },
        )
    }

    /**
     * Gelen arama bildirimi.
     *
     * `show`'dan üç farkı var ve üçü de aramaya özgü:
     *   • CATEGORY_CALL → sistem bunu Rahatsız Etmeyin ve otomatik kısma kurallarında
     *     arama gibi değerlendirir.
     *   • `setTimeoutAfter` → cevapsız arama bildirimi çekmecede SONSUZA KADAR durmasın;
     *     karşı taraf çoktan kapatmış olur, dokunulduğunda bitmiş bir aramaya götürürdü.
     *   • Zil çalan kanal → bkz. [CALL_CHANNEL_ID].
     *
     * Tam ekran (`USE_FULL_SCREEN_INTENT`) BİLEREK kullanılmıyor: kullanıcı sesli bildirim
     * istedi, ayrıca o izin Play Store'da gerekçe istiyor ve reddedilirse bildirim hiç görünmez.
     */
    fun showIncomingCall(context: Context, title: String, body: String, roomId: String?) {
        if (!izinVar(context)) return
        val notification = NotificationCompat.Builder(context, CALL_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true)
            .setContentIntent(uygulamayiAc(context))
            .setTimeoutAfter(60_000L)   // Long: Kotlin Int→Long örtük çevirmez
            .build()
        NotificationManagerCompat.from(context)
            .notify(aramaBildirimId(roomId), notification)
    }

    /**
     * Çalan aramayı SUSTUR — arayan kapattığında çağrılır (`call.ended` canlı olayı).
     *
     * Zil sesi bildirime değil KANALA ait olduğu için tek çare bildirimi kaldırmak;
     * "sessize al" diye bir ara durum yok. `setTimeoutAfter(60 sn)` yalnız EMNİYET
     * KEMERİ: uygulama arka plandayken soket kapalıdır (push bastırılmasın diye bilerek),
     * o durumda olay hiç gelmez ve bildirimi zaman aşımı düşürür.
     */
    fun cancelIncomingCall(context: Context, roomId: String?) {
        NotificationManagerCompat.from(context).cancel(aramaBildirimId(roomId))
    }

    /**
     * Arama bildiriminin kimliği. GÖSTEREN ve İPTAL EDEN aynı sayıyı üretmek ZORUNDA —
     * iki yerde ayrı ayrı hesaplansaydı bir gün biri değişir ve bildirim "iptal edilemez"
     * hâle gelirdi. `roomId` yoksa çakışmayan bir sayı: iptal edilemez ama zaman aşımıyla düşer.
     */
    private fun aramaBildirimId(roomId: String?): Int =
        roomId?.let { "arama-$it".hashCode() } ?: System.currentTimeMillis().toInt()

    /** Android 13+ POST_NOTIFICATIONS. Erken çıkış aynı zamanda lint "MissingPermission"ı da giderir. */
    private fun izinVar(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun uygulamayiAc(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Yerel bildirim göster.
     *
     * KVKK notu: metin FCM'den GELMEZ — `PushContentFetcher` içeriği kendi gateway'imizden çeker,
     * burada yalnız çizilir. Yani kişisel veri Google sunucularına hiç uğramadan ekrana gelir.
     *
     * [grupAnahtari]: aynı anahtarla gelen bildirim öncekini DEĞİŞTİRİR (yeni satır açmaz).
     * Mesajda oda id'si veriliyor → bir sohbetten 10 mesaj gelince bildirim çekmecesi 10 satırla
     * dolmaz, tek satır güncellenir (WhatsApp davranışı). null → her seferinde yeni bildirim.
     *
     * POST_NOTIFICATIONS yoksa sessizce gösterilmez.
     */
    fun show(context: Context, title: String, body: String, grupAnahtari: String? = null) {
        if (!izinVar(context)) return

        val pending = uygulamayiAc(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            // Uzun mesaj tek satırda "..." ile kesilirdi; genişletilince tamamı okunsun.
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        // Aynı sohbetin bildirimi aynı id'yi alsın → üst üste yığılmaz, yerine geçer.
        val id = grupAnahtari?.hashCode() ?: System.currentTimeMillis().toInt()
        // notify() izin yoksa (API 33+ POST_NOTIFICATIONS reddedildi) sessizce yok sayar.
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
