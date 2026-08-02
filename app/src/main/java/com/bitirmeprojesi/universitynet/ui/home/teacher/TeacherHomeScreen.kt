package com.bitirmeprojesi.universitynet.ui.home.teacher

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
 * Öğretmen ana ekranı — şimdilik YER TUTUCU (rol adı + Çıkış).
 * Sıradaki: "Derslerim" (atalı dersler, academic-service /courses/my) + profil (ünvan/bio).
 */
@Composable
fun TeacherHomeScreen(
    onLoggedOut: () -> Unit,
    viewModel: TeacherHomeViewModel = hiltViewModel(),
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Öğretmen Home",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = { viewModel.logout(onLoggedOut) }) {
            Text("Çıkış Yap")
        }
    }
}
