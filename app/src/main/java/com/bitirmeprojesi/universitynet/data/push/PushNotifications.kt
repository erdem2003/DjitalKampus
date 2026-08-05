package com.bitirmeprojesi.universitynet.data.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.bitirmeprojesi.universitynet.MainActivity
import com.bitirmeprojesi.universitynet.R

/** Yerel bildirim kanalı + gösterimi (FCM data-only mesajı geldiğinde). */
object PushNotifications {

    const val CHANNEL_ID = "general"

    /** Kanalı bir kez oluştur (API 26+ zorunlu; minSdk 30). UniversityNetApp.onCreate çağırır. */
    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID, "Genel", NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = "Duyuru, anket, etkinlik ve diğer bildirimler" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /**
     * Yerel bildirim göster. KVKK: metin GENEL (kişisel veri yok); dokununca uygulama açılır,
     * içeriği kullanıcı zil listesinde görür. POST_NOTIFICATIONS yoksa sessizce gösterilmez.
     */
    fun show(context: Context, title: String, body: String) {
        // Android 13+ POST_NOTIFICATIONS izni yoksa gösterme. Bu erken-çıkış aynı zamanda
        // lint "MissingPermission" uyarısını da giderir (notify @RequiresPermission ile işaretli).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        // notify() izin yoksa (API 33+ POST_NOTIFICATIONS reddedildi) sessizce yok sayar.
        NotificationManagerCompat.from(context).notify(System.currentTimeMillis().toInt(), notification)
    }
}
