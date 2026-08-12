package com.bitirmeprojesi.universitynet.ui.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.data.network.dto.MyCourseDto

private val Brand = Color(0xFF6A5AE0)

/**
 * "Derslerim" (öğrenci) / "Verdiğim Dersler" (öğretmen) — aynı ekran, başlık farklı.
 * /courses/my rolü token'dan çözer. Şimdilik salt liste (ileride ders→oda/sohbet bağlanabilir).
 */
@Composable
fun MyCoursesScreen(title: String, viewModel: MyCoursesViewModel = hiltViewModel()) {
    var selected by remember { mutableStateOf<MyCourseDto?>(null) }
    var showWeekly by remember { mutableStateOf(false) }

    // Ders seçiliyse detay (materyal/ödev); geri ile listeye dön.
    selected?.let { course ->
        BackHandler { selected = null }
        CourseDetailScreen(course = course, onBack = { selected = null })
        return
    }

    // Haftalık program listenin yerine geçer; kapanınca saatler değişmiş olabilir → tazele.
    if (showWeekly) {
        BackHandler { showWeekly = false }
        WeeklyScheduleScreen(onBack = { showWeekly = false; viewModel.load() })
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
            IconButton(onClick = { showWeekly = true }) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = "Haftalık program", tint = Brand)
            }
            IconButton(onClick = viewModel::load) {
                Icon(Icons.Filled.Refresh, contentDescription = "Yenile", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Box(Modifier.fillMaxSize()) {
            when {
                viewModel.isLoading && viewModel.courses.isEmpty() ->
                    CircularProgressIndicator(color = Brand, modifier = Modifier.align(Alignment.Center))

                viewModel.errorMessage != null && viewModel.courses.isEmpty() ->
                    CenterText(viewModel.errorMessage!!, MaterialTheme.colorScheme.error)

                viewModel.courses.isEmpty() ->
                    CenterIconText("Henüz ders yok.\nBir derse eklendiğinde burada görünür.")

                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(viewModel.courses, key = { it.id }) { c -> CourseCard(c) { selected = c } }
                }
            }
        }
    }
}

@Composable
private fun CourseCard(course: MyCourseDto, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).background(Brand.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, tint = Brand, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text("${course.code} · ${course.name}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text("${course.facultyName} · ${course.departmentName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            // Ders saatleri /courses/my ile birlikte geliyor → ayrı istek yok.
            val program = course.schedule.orEmpty()
            if (program.isNotEmpty()) {
                Spacer(Modifier.size(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = Brand, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(
                        program.joinToString("  ·  ") { oturumMetni(it.dayOfWeek, it.startTime, it.endTime, it.classroom) },
                        style = MaterialTheme.typography.labelSmall, color = Brand,
                    )
                }
            }
        }
    }
}

@Composable
private fun CenterText(text: String, color: Color) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = color, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CenterIconText(text: String) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Outlined.Inbox, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
        Spacer(Modifier.size(12.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
    }
}
