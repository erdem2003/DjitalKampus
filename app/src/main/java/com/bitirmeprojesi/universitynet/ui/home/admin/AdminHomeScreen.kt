package com.bitirmeprojesi.universitynet.ui.home.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AssignmentInd
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.domain.model.AdminStats

// Bölüm vurgu renkleri (marka indigo + teal + mercan).
private val AccentStructure = Color(0xFF6A5AE0)
private val AccentRecords = Color(0xFF17A398)
private val AccentUsers = Color(0xFFEF6C4D)

/** Bir istatistik kutusu için görsel model. */
private data class StatItem(
    val value: Int,
    val label: String,
    val icon: ImageVector,
    val accent: Color,
)

/**
 * Pano sekmesi — academic /stats panosu (yeniden tasarım: ikon-rozetli kartlar, sade başlık).
 * Bottom bar dıştaki AdminShell'de; bu ekran yalnız sekme içeriğidir.
 */
@Composable
fun AdminHomeScreen(
    onLoggedOut: () -> Unit,
    viewModel: AdminHomeViewModel = hiltViewModel(),
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Header(
            userName = viewModel.userName,
            onRefresh = viewModel::loadStats,
            onLogout = { viewModel.logout(onLoggedOut) },
        )

        when {
            viewModel.isLoading && viewModel.stats == null -> LoadingState()
            viewModel.errorMessage != null && viewModel.stats == null ->
                ErrorState(message = viewModel.errorMessage!!, onRetry = viewModel::loadStats)
            viewModel.stats != null -> StatsContent(viewModel.stats!!)
        }

        Spacer(Modifier.height(16.dp))
    }
}

// ── Başlık ───────────────────────────────────────────────────────────────────
@Composable
private fun Header(userName: String, onRefresh: () -> Unit, onLogout: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Pano", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Text(
                "Merhaba, ${userName.ifBlank { "Yönetici" }} 👋",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onRefresh) {
            Icon(Icons.Filled.Refresh, contentDescription = "Yenile", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onLogout) {
            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Çıkış yap", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ── Veri panosu ────────────────────────────────────────────────────────────
@Composable
private fun StatsContent(stats: AdminStats) {
    SectionTitle("Akademik yapı")
    StatGrid(
        listOf(
            StatItem(stats.faculties, "Fakülte", Icons.Outlined.AccountBalance, AccentStructure),
            StatItem(stats.departments, "Bölüm", Icons.Outlined.AccountTree, AccentStructure),
            StatItem(stats.courses, "Ders", Icons.AutoMirrored.Outlined.MenuBook, AccentStructure),
        )
    )

    Spacer(Modifier.height(20.dp))
    SectionTitle("Kayıtlar")
    StatGrid(
        listOf(
            StatItem(stats.enrollments, "Öğrenci kaydı", Icons.Outlined.HowToReg, AccentRecords),
            StatItem(stats.teacherAssignments, "Öğretmen ataması", Icons.Outlined.AssignmentInd, AccentRecords),
        )
    )

    Spacer(Modifier.height(20.dp))
    SectionTitle("Profilli kullanıcılar")
    StatGrid(
        listOf(
            StatItem(stats.registeredStudents, "Kayıtlı öğrenci", Icons.Outlined.Groups, AccentUsers),
            StatItem(stats.registeredTeachers, "Kayıtlı öğretmen", Icons.Outlined.Person, AccentUsers),
        )
    )
}

/** İstatistik kutularını 2'li satırlar hâlinde dizer (tek kalırsa boşlukla hizalar). */
@Composable
private fun StatGrid(items: List<StatItem>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { StatCard(Modifier.weight(1f), it) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatCard(modifier: Modifier, item: StatItem) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(item.accent.copy(alpha = 0.14f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(item.icon, contentDescription = null, tint = item.accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = item.value.toString(),
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = item.label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 10.dp, start = 2.dp),
    )
}

// ── Durumlar ─────────────────────────────────────────────────────────────────
@Composable
private fun LoadingState() {
    Box(modifier = Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = AccentStructure)
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().height(240.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentStructure),
        ) { Text("Tekrar dene") }
    }
}
