package com.bitirmeprojesi.universitynet

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.core.content.ContextCompat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.bitirmeprojesi.universitynet.data.meeting.AramaIntent
import com.bitirmeprojesi.universitynet.data.meeting.CanliDersMerkezi
import com.bitirmeprojesi.universitynet.data.meeting.DersIntent
import com.bitirmeprojesi.universitynet.data.meeting.GelenAramaMerkezi
import com.bitirmeprojesi.universitynet.navigation.AppNavHost
import com.bitirmeprojesi.universitynet.ui.theme.UniversityNetTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Tek Activity (Compose). @AndroidEntryPoint: Hilt buraya (ve içindeki @HiltViewModel'lere) inject edebilsin.
 * İçerik tamamen AppNavHost tarafından yönetilir (login → role göre home).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    // Android 13+ (TIRAMISU) bildirim gösterimi için çalışma-anı izni. Sonuç önemsiz (reddederse
    // push gelmez ama uygulama-içi zil listesi çalışır) → sadece bir kez isteriz.
    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    /** Bildirimin "Kabul et"i buraya düşüyor; istek merkeze yazılır, çağrı katmanı okur. */
    @Inject
    lateinit var gelenAramaMerkezi: GelenAramaMerkezi

    @Inject
    lateinit var canliDersMerkezi: CanliDersMerkezi

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermission()
        // Uygulama TAMAMEN KAPALIYKEN bildirimden kabul edilmiş olabilir: süreç bu
        // intent'le doğuyor. `onNewIntent` ile AYNI fonksiyona giriyoruz ki soğuk ve
        // sıcak başlangıç tek yoldan aksın.
        intentiIsle(intent)
        enableEdgeToEdge()
        setContent {
            UniversityNetTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AppNavHost()
                }
            }
        }
    }

    /**
     * `launchMode="singleTask"` olduğu için uygulama zaten açıkken gelen bildirim
     * intent'i buraya düşer (yeni Activity doğmaz).
     *
     * `setIntent` ŞART ve ÖNCE: yoksa `getIntent()` bayat kalır ve bir sonraki yapılandırma
     * değişiminde ESKİ intent yeniden işlenir — yani kapanmış bir aramaya tekrar katılmaya
     * çalışırız.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intentiIsle(intent)
    }

    private fun intentiIsle(intent: Intent?) {
        when (intent?.action) {
            AramaIntent.EYLEM_KABUL -> gelenAramaMerkezi.bildirimdenKabul(
                intent.getStringExtra(AramaIntent.EK_MEETING_ID),
                intent.getStringExtra(AramaIntent.EK_ROOM_ID),
            )
            // "Canlı ders başladı" bildirimine dokunuldu → hedefi kutuya koy; sekmeyi
            // değiştirip dersi açmak kabuğun işi (bkz. CanliDersMerkezi).
            DersIntent.EYLEM_DERSE_GIT -> canliDersMerkezi.derseGit(
                intent.getStringExtra(DersIntent.EK_COURSE_ID),
                intent.getStringExtra(DersIntent.EK_MEETING_ID),
            )
            else -> return
        }
        // Tüketildi: aynı intent bir daha işlenmesin (yapılandırma değişimi / yeniden yaratım).
        intent.action = null
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return   // 13 altında izin gerekmez
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
