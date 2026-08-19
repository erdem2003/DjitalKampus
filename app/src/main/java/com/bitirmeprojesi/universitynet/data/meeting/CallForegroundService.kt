package com.bitirmeprojesi.universitynet.data.meeting

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.bitirmeprojesi.universitynet.MainActivity
import com.bitirmeprojesi.universitynet.R

/**
 * NEDEN VAR: Android, ön plan servisi olmayan bir uygulamanın arka planda mikrofona
 * erişmesine izin vermez. Kullanıcı çağrı sırasında ana ekrana çıkarsa ya da başka bir
 * uygulamaya geçerse — ki derste bu sürekli olur (not almak, mesaja bakmak) — servis
 * olmadan mikrofon susar ve bağlantı kopar.
 *
 * NE YAPIYOR: tek işi görünür bir bildirim tutmak. Ne WebRTC'ye ne LiveKit'e dokunur;
 * odayı `MeetingViewModel` yönetir. Yani bu servis "çağrıyı çalıştıran" değil,
 * "sistemin çağrıyı öldürmesini engelleyen" parça.
 *
 * ANDROID 14 (API 34) TUZAĞI: `foregroundServiceType` manifest'te bildirilmek ZORUNDA
 * ve `FOREGROUND_SERVICE_MICROPHONE` izni ayrıca istenmeli. Eksikse `startForeground`
 * çalışma anında SecurityException atar — derleme sırasında değil, tam çağrı başlarken.
 */
class CallForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val baslik = intent?.getStringExtra(EXTRA_BASLIK) ?: "Canlı ders"
        // Alt metin çağıranda belirleniyor: aynı servis hem canlı dersi hem
        // kişisel aramayı taşıyor, "Canlı ders sürüyor" ikincisinde yanlış olurdu.
        val alt = intent?.getStringExtra(EXTRA_ALT) ?: "Canlı ders sürüyor — dönmek için dokun"
        kanalKur()

        val dokun = android.app.PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val bildirim: Notification = NotificationCompat.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_uninet_logo)
            .setContentTitle(baslik)
            .setContentText(alt)
            .setOngoing(true)                                   // kullanıcı kaydırıp atamasın
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_LOW)       // ses/titreşim yok, sadece görünür
            .setContentIntent(dokun)
            .build()

        // Android 10+ tür bildirimi zorunlu. Kamera iznimiz yoksa yalnız mikrofon türüyle
        // başlıyoruz: bildirilen türlerden birinin izni eksikse sistem servisi HİÇ başlatmaz.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var tur = ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
            ) {
                tur = tur or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            }
            startForeground(BILDIRIM_ID, bildirim, tur)
        } else {
            startForeground(BILDIRIM_ID, bildirim)
        }
        return START_NOT_STICKY   // süreç ölürse çağrı zaten bitmiştir; kendiliğinden dirilme
    }

    private fun kanalKur() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(KANAL) != null) return
        nm.createNotificationChannel(
            NotificationChannel(KANAL, "Canlı ders", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Canlı ders sürerken görünen kalıcı bildirim"
                setShowBadge(false)
            },
        )
    }

    companion object {
        private const val KANAL = "call"
        private const val BILDIRIM_ID = 4201
        private const val EXTRA_BASLIK = "baslik"
        private const val EXTRA_ALT = "alt"

        /** Çağrı başlarken çağrılır. İzin eksikse sessizce geçer — çağrı yine çalışır,
         *  yalnız arka plana geçince kopabilir; kullanıcıyı hata ekranıyla durdurmayız. */
        fun baslat(
            context: Context,
            baslik: String,
            alt: String = "Canlı ders sürüyor — dönmek için dokun",
        ) {
            runCatching {
                val i = Intent(context, CallForegroundService::class.java)
                    .putExtra(EXTRA_BASLIK, baslik)
                    .putExtra(EXTRA_ALT, alt)
                ContextCompat.startForegroundService(context, i)
            }
        }

        fun durdur(context: Context) {
            runCatching { context.stopService(Intent(context, CallForegroundService::class.java)) }
        }
    }
}
