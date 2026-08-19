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
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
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

    // Sekmeye her girişte taze: derslere yeni kaydolduysan ya da hoca ders saati girdiyse görünsün.
    LaunchedEffect(Unit) { viewModel.load() }

    // Canlı ders şeridine dokunulunca o dersin canlı sayfası açılır. Ders listede yoksa
    // (kaydı yeni yapıldıysa) liste bir kez tazelenir; yine yoksa şerit kapatılır.
    val canli = viewModel.canliDers
    var canliyaGit by remember { mutableStateOf(false) }
    LaunchedEffect(canliyaGit, canli, viewModel.courses) {
        if (!canliyaGit || canli == null) return@LaunchedEffect
        val ders = viewModel.courses.firstOrNull { it.id == canli.courseId }
        if (ders != null) {
            selected = ders
            viewModel.canliDersiKapat()
            canliyaGit = false
        }
    }

    // BİLDİRİMDEN GELİŞ: "canlı ders başladı" bildirimine dokunulmuş → doğrudan o dersi aç.
    // Kabuk sekmeyi zaten "Derslerim"e çevirdi (bkz. StudentShell); burada dersi buluyoruz.
    // Ders listede yoksa (yeni kayıt) liste tazelenir; hedef, ders bulunana kadar kutuda
    // BEKLER — tüketilmeden temizlenirse kullanıcı boş listeye bakakalır.
    val hedef = viewModel.bekleyenHedef
    LaunchedEffect(hedef, viewModel.courses) {
        val h = hedef ?: return@LaunchedEffect
        val ders = viewModel.courses.firstOrNull { it.id == h.courseId }
        if (ders != null) {
            selected = ders
            viewModel.hedefTuketildi()
        } else if (!viewModel.isLoading) {
            viewModel.load()
        }
    }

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
        }

        // Canlı ders şeridi — başlığın hemen altında, listenin üstünde.
        canli?.let { c ->
            CanliDersSeridi(
                // Ders ADI önce: öğrenci birden çok ders alıyor, "hangi ders" sorusunun
                // cevabı şeridin ilk kelimesi olmalı. Ad yoksa toplantı başlığına düşülür.
                baslik = c.courseName?.let { ad -> c.title?.let { "$ad · $it" } ?: ad }
                    ?: c.title ?: "Canlı ders başladı",
                onKatil = { canliyaGit = true },
                onKapat = { viewModel.canliDersiKapat() },
            )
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

/**
 * "Canlı ders başladı" şeridi.
 *
 * Bu ŞERİT bildirim DEĞİL: uygulama açıkken WebSocket'ten gelen anlık sinyalle belirir.
 * Uygulama kapalıyken aynı olay telefon bildirimi olarak gelir (iki ayrı yol, sunucuda
 * da bilerek ayrı tutuluyor). Kaçarsa veri kaybı yok — bu yüzden kalıcılığı yok,
 * kullanıcı kapatınca gider.
 */
@Composable
private fun CanliDersSeridi(baslik: String, onKatil: () -> Unit, onKapat: () -> Unit) {
    Surface(
        color = Color(0xFF1B7A4B),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.VideoCall, contentDescription = null, tint = Color(0xFF7CFFB2))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text("Canlı ders başladı", color = Color(0xFF7CFFB2), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(baslik, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            TextButton(onClick = onKatil) {
                Text("KATIL", color = Color.White, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onKapat) {
                Icon(Icons.Filled.Close, contentDescription = "Kapat", tint = Color(0xFFBFE6CE))
            }
        }
    }
}
