package com.bitirmeprojesi.universitynet

import android.Manifest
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
import com.bitirmeprojesi.universitynet.navigation.AppNavHost
import com.bitirmeprojesi.universitynet.ui.theme.UniversityNetTheme
import dagger.hilt.android.AndroidEntryPoint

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermission()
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

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return   // 13 altında izin gerekmez
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
