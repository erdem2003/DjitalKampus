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
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.bitirmeprojesi.universitynet.MainActivity
import com.bitirmeprojesi.universitynet.data.meeting.AramaEylemAlicisi
import com.bitirmeprojesi.universitynet.data.meeting.AramaIntent
import com.bitirmeprojesi.universitynet.data.meeting.DersIntent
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
     * Gelen arama bildirimi — WhatsApp gibi: arayanın adı, Kabul et / Reddet düğmeleri ve
     * telefon kilitliyken bile açılan tam ekran.
     *
     * `show`'dan farkları, hepsi aramaya özgü:
     *   • **CallStyle** → sistemin KENDİ arama görünümü: iki büyük düğme, kişi adı, kilit
     *     ekranında öne çıkan yerleşim. Elle iki `addAction` koymakla aynı şey değil.
     *   • **fullScreenIntent** → kilitli/kapalı ekranda arama ekranını doğrudan açar.
     *     Ayrıca API 31+'ta CallStyle'ın özel görünümü ancak bildirim ya bir ön plan
     *     servisine ait ya da fullScreenIntent taşıyorsa etkinleşir — yani bu satır
     *     görünüm için de gerekli.
     *   • `setOngoing(true)` → kullanıcı kaydırıp atamaz; arama ya kabul edilir ya reddedilir.
     *   • `setTimeoutAfter` → cevapsız arama çekmecede SONSUZA KADAR durmasın. Aynı zamanda
     *     emniyet kemeri: uygulama arka plandayken soket kapalı olduğu için "arama bitti"
     *     olayı gelmez, bildirimi ancak bu zaman aşımı düşürür.
     *   • Zil çalan kanal → bkz. [CALL_CHANNEL_ID].
     *
     * ÖNCEKİ KARARIN DEĞİŞTİRİLMESİ: burada "tam ekran BİLEREK kullanılmıyor" yazıyordu;
     * gerekçesi "izin reddedilirse bildirim hiç görünmez" idi ve bu YANLIŞTI — izin yoksa
     * bildirim yine görünür, yalnız tam ekran açılmaz (aşağıdaki `canUseFullScreenIntent`
     * kontrolü de bunu kullanıyor). Kullanıcı WhatsApp paritesi istedi, karar değişti.
     *
     * KVKK: `setVisibility(PRIVATE)` + `publicVersion` → kilit ekranında ad görünmesin
     * ayarını açmış kullanıcıya saygı; o durumda yalnız "Gelen arama" yazar.
     */
    fun showIncomingCall(
        context: Context,
        title: String,
        body: String,
        roomId: String?,
        meetingId: String? = null,
    ) {
        if (!izinVar(context)) return
        val kisi = Person.Builder().setName(title).setImportant(true).build()

        val kabul = PendingIntent.getActivity(
            context, ("k" + roomId).hashCode(),
            Intent(context, MainActivity::class.java).apply {
                action = AramaIntent.EYLEM_KABUL
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(AramaIntent.EK_MEETING_ID, meetingId)
                putExtra(AramaIntent.EK_ROOM_ID, roomId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Reddet ARAYÜZ AÇMAMALI → Activity değil receiver. (Kabul'ün tersine: Android 12'den
        // beri receiver'dan startActivity yasak, o yüzden kabul Activity'ye gitmek zorunda.)
        val reddet = PendingIntent.getBroadcast(
            context, ("r" + roomId).hashCode(),
            Intent(context, AramaEylemAlicisi::class.java).apply {
                action = AramaIntent.EYLEM_REDDET
                putExtra(AramaIntent.EK_MEETING_ID, meetingId)
                putExtra(AramaIntent.EK_ROOM_ID, roomId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val kilitEkraniOzeti = NotificationCompat.Builder(context, CALL_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Gelen arama")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .build()

        val notification = NotificationCompat.Builder(context, CALL_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.CallStyle.forIncomingCall(kisi, reddet, kabul))
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(kabul)
            .setFullScreenIntent(kabul, true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(kilitEkraniOzeti)
            .setTimeoutAfter(60_000L)   // Long: Kotlin Int→Long örtük çevirmez
            .build()

        if (!tamEkranIzniVar(context)) {
            // İşlev kaybı YOK: bildirim heads-up olarak, Kabul/Reddet düğmeleriyle görünür.
            // Yalnız ekran kendiliğinden açılmaz. Sessizce devam ediyoruz.
            Log.i("PushNotifications", "tam ekran izni yok → heads-up bildirime düşülüyor")
        }
        NotificationManagerCompat.from(context)
            .notify(aramaBildirimId(roomId), notification)
    }

    /**
     * Android 14+ (API 34) `USE_FULL_SCREEN_INTENT`'i arama/alarm dışındaki uygulamalara
     * kurulumda otomatik VERMİYOR; kullanıcı ayarlardan açabiliyor. Bildirimi yine
     * basıyoruz — sistem izni yoksa tam ekranı atlayıp heads-up gösterir.
     */
    private fun tamEkranIzniVar(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            context.getSystemService(NotificationManager::class.java)
                ?.canUseFullScreenIntent() == true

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
        // Kimlik odadan türetiliyor; `roomId` bir yerde null ya da farklı gelirse yukarıdaki
        // iptal SESSİZCE ıskalar ve zil çalan bildirim ekranda kalır. Kanaldaki her şeyi
        // süpürmek bu riski tamamen kapatıyor — aynı anda birden fazla gelen arama
        // bildirimi zaten olmuyor (odada tek açık arama kuralı).
        cancelAllIncomingCalls(context)
    }

    /**
     * `incoming_call` kanalındaki TÜM bildirimleri kaldırır.
     *
     * NEDEN GEREKLİ: aramanın "cevaplandı" anı ile bildirimin "gösterildi" anı FARKLI
     * yollardan geliyor ve yarışabiliyorlar — soket anında, FCM bir iki saniye sonra.
     * Kullanıcı uygulama içinden kabul/reddet edip işini bitirdikten SONRA push düşerse
     * ortada cevaplanmış bir aramanın bildirimi 60 saniye durur. Kimliğe bakmadan
     * süpürmek, o pencerede de doğru davranışı garanti ediyor.
     */
    fun cancelAllIncomingCalls(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching {
            nm.activeNotifications
                .filter { it.notification?.channelId == CALL_CHANNEL_ID }
                .forEach { nm.cancel(it.id) }
        }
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

    /**
     * "Canlı ders başladı" bildirimine dokununca doğrudan dersin sayfasına götürür.
     *
     * İstek kodu ders id'sinden türüyor: iki farklı dersin bildirimi aynı `PendingIntent`i
     * paylaşırsa `FLAG_UPDATE_CURRENT` ikincisinin ekleriyle birincisini de ezer ve
     * kullanıcı yanlış derse düşer (aynı tuzak arama bildiriminde de vardı).
     */
    private fun derseGit(context: Context, courseId: String, meetingId: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = DersIntent.EYLEM_DERSE_GIT
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(DersIntent.EK_COURSE_ID, courseId)
            putExtra(DersIntent.EK_MEETING_ID, meetingId)
        }
        return PendingIntent.getActivity(
            context, ("ders" + courseId).hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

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
    fun show(
        context: Context,
        title: String,
        body: String,
        grupAnahtari: String? = null,
        /** Doluysa bildirime dokunmak doğrudan O DERSİN sayfasını açar (canlı ders). */
        courseId: String? = null,
        meetingId: String? = null,
    ) {
        if (!izinVar(context)) return

        val pending = if (!courseId.isNullOrBlank()) derseGit(context, courseId, meetingId)
                      else uygulamayiAc(context)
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
