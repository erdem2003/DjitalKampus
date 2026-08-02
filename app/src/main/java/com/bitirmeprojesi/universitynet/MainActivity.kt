package com.bitirmeprojesi.universitynet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
}
