package com.bitirmeprojesi.universitynet.ui.home.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

/**
 * Admin ana ekranı — şimdilik YER TUTUCU (rol adı + Çıkış).
 * onLoggedOut: çıkış tamamlanınca navigasyon login'e döner (route'u ekran bilmez).
 * Sıradaki: admin paneli (fakülte/bölüm/ders yönetimi + istatistik, academic-service).
 */
@Composable
fun AdminHomeScreen(
    onLoggedOut: () -> Unit,
    viewModel: AdminHomeViewModel = hiltViewModel(),
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Admin Home",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = { viewModel.logout(onLoggedOut) }) {
            Text("Çıkış Yap")
        }
    }
}
