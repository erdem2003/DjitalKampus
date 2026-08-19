package com.bitirmeprojesi.universitynet.data.meeting

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * NEDEN AYRI BİR ZİL VAR — bildirim kanalı yetmiyor:
 *
 * Android'de bildirim kanalının sesi **BİR KEZ** çalar, döngü YAPMAZ. Uygulama arka
 * plandayken bu sorun değil (bildirim + zil çalar, kullanıcı bakar), ama uygulama
 * AÇIKKEN bildirim hiç basılmıyor — sunucu kullanıcıyı çevrimiçi görüp push'u bilerek
 * bastırıyor (bkz. AppSocketManager KDoc). O durumda ses tamamen bize kalıyor ve tek
 * "dıt" WhatsApp paritesi değil: telefon çalmalı, kullanıcı duyana kadar.
 *
 * NE ÇALIYOR: sistemin KENDİ zil sesi (`TYPE_RINGTONE`) — bildirim sesi değil.
 * `USAGE_NOTIFICATION_RINGTONE` ile zil ses akışına gidiyor, yani kullanıcının zil
 * seviyesine uyuyor ve medya sesinden bağımsız.
 *
 * SESSİZ MODA SAYGI (kullanıcı ayarı, tercih değil):
 *   SILENT  → ne ses ne titreşim
 *   VIBRATE → yalnız titreşim
 *   NORMAL  → ses + titreşim
 * Aksi hâlde toplantıdaki telefon bağırırdı — sistemin zil ayarını ezmek bizim işimiz değil.
 */
@Singleton
class AramaZili @Inject constructor(@ApplicationContext private val context: Context) {

    private var ringtone: Ringtone? = null

    fun basla() {
        if (ringtone != null) return               // idempotent: iki kez çalmasın
        val ses = context.getSystemService(AudioManager::class.java)?.ringerMode
            ?: AudioManager.RINGER_MODE_NORMAL
        if (ses == AudioManager.RINGER_MODE_SILENT) return

        if (ses == AudioManager.RINGER_MODE_NORMAL) {
            ringtone = runCatching {
                RingtoneManager.getRingtone(
                    context,
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                )?.apply {
                    audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    // minSdk 30 → `isLooping` mevcut (API 28+). Döngü olmadan tek "dıt" çalardı.
                    isLooping = true
                    play()
                }
            }.getOrNull()
        }
        titret()
    }

    fun dur() {
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { titresim()?.cancel() }
    }

    private fun titret() {
        val v = titresim() ?: return
        // 0 = baştan tekrarla → zil sussa bile (sessiz modda) titreşim sürer.
        val desen = longArrayOf(0, 700, 900)
        runCatching {
            v.vibrate(
                VibrationEffect.createWaveform(desen, 0),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .build(),
            )
        }
    }

    /**
     * TUZAK: `VibratorManager` API 31+. Sürüm kontrolü OLMADAN sınıfa referans vermek
     * API 30'da `NoClassDefFoundError` demek — ve `runCatching` bunu yakalasa bile
     * elvis'in sağ tarafı hiç çalışmaz, yani titreşim sessizce ölür. Kontrol şart.
     */
    private fun titresim(): Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
    }.getOrNull()
}
