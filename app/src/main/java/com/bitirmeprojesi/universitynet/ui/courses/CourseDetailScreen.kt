package com.bitirmeprojesi.universitynet.ui.courses

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.ui.meeting.LiveLectureScreen
import com.bitirmeprojesi.universitynet.ui.courses.attendance.AttendanceScreen
import com.bitirmeprojesi.universitynet.data.network.dto.AssignmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.MaterialDto
import com.bitirmeprojesi.universitynet.data.network.dto.MyCourseDto
import com.bitirmeprojesi.universitynet.data.network.dto.SubmissionRowDto
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Ders detayı — Materyaller + Ödevler sekmeleri. Öğretmen/admin yönetir (ekle/sil/teslim listesi),
 * öğrenci görür/indir + ödev teslim eder. Dosya media-service'te (aç = indir→harici uygulama).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailScreen(course: MyCourseDto, onBack: () -> Unit, viewModel: CoursewareViewModel = hiltViewModel()) {
    LaunchedEffect(course.id) {
        viewModel.start(course.id)
        viewModel.degerlendirmeDurumunuYukle()
        // Blok 9: hub kartındaki "Ortalaman: %85" rozeti için. Öğretmende bu çağrı
        // yapılmıyor (kart sayı göstermiyor) — gereksiz istek atmıyoruz.
        if (!viewModel.canManage) viewModel.notlariYukle()
    }
    val context = LocalContext.current
    // null = hub (4 kart); "materials"/"assignments"/"attendance"/"schedule" = ilgili bölüm tam ekran.
    var section by remember { mutableStateOf<String?>(null) }

    // F27 — materyal soru-cevap (RAG). Dolu ise o materyalin sohbet ekranı tam ekran açılır.
    // `section`'a yeni bir string değer olarak konmadı: hangi MATERYALİN sorulduğunu da
    // taşıması gerekiyor, bir bölüm adı bunu ifade edemezdi.
    var soruMateryali by remember { mutableStateOf<MaterialDto?>(null) }
    // F28 — ders arşivi: dersin TÜM materyalleri + hocanın onayladığı canlı ders kayıtları.
    var dersArsiviAcik by remember { mutableStateOf(false) }

    soruMateryali?.let { m ->
        MateryalSoruCevapScreen(
            baslik = m.title,
            materialId = m.id,
            onGeri = { soruMateryali = null },
        )
        return
    }

    if (dersArsiviAcik) {
        MateryalSoruCevapScreen(
            baslik = course.name,
            courseId = course.id,
            onGeri = { dersArsiviAcik = false },
        )
        return
    }

    // Canlı ders kendi tam ekranı (toplantı listesi + çağrı ekranı).
    // Ayrı ekran olmasının sebebi çağrının tam ekranı kaplaması: sekme/hub çerçevesi
    // içinde açılsaydı video alanı küçülür, geri tuşu çağrıyı yanlışlıkla kapatırdı.
    if (section == "live") {
        LiveLectureScreen(course = course, onBack = { section = null })
        return
    }

    // Çalışma odası kendi tam ekranı (Blok 8): video alanı sekme çerçevesine sığmaz ve
    // geri tuşu önce ODADAN çıkarmalı — CallScreen'in ayrı ekran olma gerekçesinin aynısı.
    if (section == "study") {
        CalismaOdasiScreen(
            courseId = course.id,
            dersAdi = "${course.code} · ${course.name}",
            onGeri = { section = null; viewModel.calismaOdasiDurumunuYukle() },
        )
        return
    }

    // Yoklama kendi tam ekranı (QR üret/oku). Geri dönünce kart özeti tazelensin.
    if (section == "attendance") {
        AttendanceScreen(course = course, onBack = { section = null; viewModel.load() })
        return
    }

    // İndirilen dosyayı harici uygulamada aç (ACTION_VIEW).
    LaunchedEffect(viewModel.fileToOpen) {
        val uri = viewModel.fileToOpen ?: return@LaunchedEffect
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, viewModel.fileToOpenMime ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Aç")) }
        viewModel.consumedFileToOpen()
    }

    // "İndirildi: ..." geri bildirimi
    LaunchedEffect(viewModel.savedMessage) {
        val msg = viewModel.savedMessage ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        viewModel.consumeSavedMessage()
    }

    // Dosya seçiciler (amaç başına).
    var pendingMaterialUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var showCreateAssignment by remember { mutableStateOf(false) }
    var assignmentAttachUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var submitTargetId by remember { mutableStateOf<String?>(null) }

    val materialPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingMaterialUri = uri
    }
    val assignmentAttachPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) assignmentAttachUri = uri
    }
    // Öğrencinin SEÇTİĞİ ama henüz göndermediği dosyalar (ödev başına). "Teslim et" deyince gider.
    val pendingSubmissions = remember { mutableStateMapOf<String, android.net.Uri>() }
    val submitPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = submitTargetId
        if (uri != null && id != null) pendingSubmissions[id] = uri
        submitTargetId = null
    }
    // Seçilen YEREL dosyayı (henüz yüklenmemiş) önizle — ACTION_VIEW ile.
    val previewLocal: (android.net.Uri) -> Unit = { uri ->
        val mime = context.contentResolver.getType(uri) ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Önizle")) }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            // Üst bar
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { if (section == null) onBack() else section = null }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                }
                Column(Modifier.weight(1f)) {
                    Text("${course.code} · ${course.name}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        when (section) {
                            "materials" -> "Materyaller"
                            "assignments" -> "Ödevler"
                            "schedule" -> "Ders saatleri"
                            "live" -> "Canlı ders"
                            "review" -> "Ders değerlendirme"
                            "grades" -> if (viewModel.canManage) "Not defteri" else "Notlarım"
                            "study" -> "Çalışma odası"
                            "quiz" -> "Çalışma soruları"
                            else -> "${course.facultyName} · ${course.departmentName}"
                        },
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            viewModel.error?.let { msg ->
                Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::clearError) { Text("Kapat") }
                    }
                }
            }

            Box(Modifier.fillMaxSize()) {
                when {
                    viewModel.isLoading && section != null && viewModel.materials.isEmpty() && viewModel.assignments.isEmpty() ->
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.Center))
                    section == null -> CourseHub(viewModel, course.schedule.orEmpty().size) {
                        // "arsiv" bir BÖLÜM değil ayrı bir tam ekran (kendi kapsamı var),
                        // o yüzden `section`'a yazılmıyor.
                        if (it == "arsiv") dersArsiviAcik = true else section = it
                    }
                    section == "review" -> DegerlendirmeSection(viewModel)
                    section == "quiz" -> QuizSection(course.id)
                    section == "grades" -> {
                        LaunchedEffect(section) { viewModel.notlariYukle() }
                        NotDefteriSection(viewModel)
                    }
                    section == "materials" -> MaterialsTab(viewModel) { soruMateryali = it }
                    section == "schedule" -> CourseScheduleSection(course.id)
                    else -> AssignmentsTab(
                        viewModel,
                        pendingSubmissions = pendingSubmissions,
                        onPickFile = { id -> submitTargetId = id; submitPicker.launch(arrayOf("*/*")) },
                        onPreviewLocal = previewLocal,
                        onRemovePending = { id -> pendingSubmissions.remove(id) },
                    )
                }
            }
        }

        // Öğretmen/admin: ekleme FAB'ı (yalnız materyal/ödev bölümünde)
        if (viewModel.canManage && (section == "materials" || section == "assignments")) {
            ExtendedFloatingActionButton(
                onClick = {
                    if (section == "materials") materialPicker.launch(arrayOf("*/*")) else showCreateAssignment = true
                },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(if (section == "materials") "Materyal" else "Ödev") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            )
        }
    }

    // Materyal ekle (dosya seçildikten sonra başlık/açıklama)
    pendingMaterialUri?.let { uri ->
        MaterialCreateDialog(
            isWorking = viewModel.isWorking,
            onConfirm = { title, desc -> viewModel.createMaterial(uri, title, desc); pendingMaterialUri = null },
            onDismiss = { pendingMaterialUri = null },
        )
    }

    // Ödev ekle
    if (showCreateAssignment) {
        AssignmentCreateDialog(
            isWorking = viewModel.isWorking,
            attachName = assignmentAttachUri?.let { "Dosya seçildi" },
            onPickAttach = { assignmentAttachPicker.launch(arrayOf("*/*")) },
            onConfirm = { title, desc, dueIso, tavan, agirlik ->
                viewModel.createAssignment(title, desc, dueIso, assignmentAttachUri, tavan, agirlik)
                showCreateAssignment = false; assignmentAttachUri = null
            },
            onDismiss = { showCreateAssignment = false; assignmentAttachUri = null },
        )
    }

    // Öğretmen teslim takip paneli
    viewModel.submissionsFor?.let { asg ->
        SubmissionsDialog(viewModel, asg, onDismiss = viewModel::closeSubmissions)
    }
}

// ── Hub: kartlar (Canlı ders / Saatler / Materyaller / Ödevler / Yoklama / Arşiv) ──
@Composable
private fun CourseHub(viewModel: CoursewareViewModel, slotCount: Int, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Saat sayısı /courses/my yanıtından geliyor (ekstra istek yok); bölüm açılınca taze çekilir.
        HubCard(
            Icons.Filled.VideoCall, "Canlı ders",
            if (viewModel.canManage) "Başlat · yoklama" else "Devam eden dersi gör",
            Color(0xFF1B7A4B),
        ) { onOpen("live") }
        HubCard(Icons.Filled.Schedule, "Ders saatleri", if (slotCount > 0) "$slotCount oturum" else "Girilmemiş", Color(0xFF6A5AE0)) { onOpen("schedule") }
        HubCard(Icons.Filled.Description, "Materyaller", "${viewModel.materials.size} materyal", Color(0xFF3949AB)) { onOpen("materials") }
        HubCard(Icons.Filled.Assignment, "Ödevler", "${viewModel.assignments.size} ödev", Color(0xFF00897B)) { onOpen("assignments") }
        HubCard(Icons.Filled.QrCode2, "Yoklama", viewModel.attendanceSummary ?: "Yoklama", Color(0xFFE65100)) { onOpen("attendance") }
        // Blok 8 — kalıcı çalışma odası. Rozet LiveKit'in katılımcı listesinden geliyor
        // (presence DEĞİL: "uygulaması açık" ile "şu an odada oturuyor" farklı şeyler).
        HubCard(
            Icons.Filled.Groups, "Çalışma odası",
            when (val n = viewModel.calisanSayisi) {
                null -> "Birlikte çalış · kayıt yok"
                0 -> "Şu an boş · ilk giren sen ol"
                else -> "$n kişi çalışıyor"
            },
            Color(0xFF00838F),
        ) { onOpen("study") }
        // Blok 9 — not defteri. Öğrencide ORTALAMA, öğretmende "kaç ödev okundu" değil
        // ders ortalaması gösterilmiyor: sınıf ortalaması tek bir sayıya indirgenince
        // öğretmen için yanıltıcı oluyor (bir kişi 0 alınca tablo yalan söylüyor).
        HubCard(
            Icons.Filled.Grade, "Not defteri",
            if (viewModel.canManage) "Ödev notları · ortalamalar"
            else viewModel.kendiNotlarim?.ortalama?.let { "Ortalaman: %${fmtNot(it)}" }
                ?: "Notlarını gör",
            Color(0xFF00695C),
        ) { onOpen("grades") }
        // F28 — ders arşivi: materyaller + hocanın onayladığı canlı ders kayıtları.
        // "Kaçırdığın dersi sor" ifadesi bilinçli: özelliğin ne işe yaradığını
        // "arşiv" kelimesinden çok daha iyi anlatıyor.
        // Blok 10 — materyalden çalışma sorusu. Öğretmende onay kapısı, öğrencide çözme.
        HubCard(
            Icons.Filled.Quiz, "Çalışma soruları",
            if (viewModel.canManage) "Materyalden hazırlat · onayla" else "Kendini sına",
            Color(0xFF5E35B1),
        ) { onOpen("quiz") }
        HubCard(
            Icons.Filled.AutoAwesome, "Ders arşivi",
            "Kaçırdığın dersi sor", Color(0xFF8E24AA),
        ) { onOpen("arsiv") }
        // Blok 7 — anonim değerlendirme. Öğrencide "değerlendirdim mi", öğretmende
        // katılım sayısı; eşik altındaysa sonuç GÖSTERİLMEZ (bkz. DegerlendirmeSection).
        HubCard(
            Icons.Filled.StarRate, "Ders değerlendirme",
            if (viewModel.canManage) {
                viewModel.degerlendirmeOzeti?.let { "${it.adet} değerlendirme" } ?: "Sonuçları gör"
            } else if (viewModel.degerlendirdim) "Değerlendirdin ✓" else "Anonim, 1 dakika",
            Color(0xFFF9A825),
        ) { onOpen("review") }
    }
}

@Composable
private fun HubCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.size(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ── Dosya eylemleri: göz (önizle/aç) + indir (cihaza kaydet) ─────────────────
@Composable
private fun FileActions(mediaId: String, viewModel: CoursewareViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (viewModel.downloadingMediaId == mediaId) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp).padding(end = 4.dp))
        } else {
            IconButton(onClick = { viewModel.openFile(mediaId) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Outlined.Visibility, contentDescription = "Görüntüle", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
        }
        if (viewModel.savingMediaId == mediaId) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        } else {
            IconButton(onClick = { viewModel.saveFile(mediaId) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Download, contentDescription = "İndir", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

// ── Materyaller sekmesi ──────────────────────────────────────────────────────
@Composable
private fun MaterialsTab(viewModel: CoursewareViewModel, onSoruSor: (MaterialDto) -> Unit) {
    if (viewModel.materials.isEmpty()) {
        EmptyHint(Icons.Filled.Description, "Henüz materyal yok.")
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(viewModel.materials, key = { it.id }) { m -> MaterialCard(m, viewModel, onSoruSor) }
    }
}

@Composable
private fun MaterialCard(m: MaterialDto, viewModel: CoursewareViewModel,
                         onSoruSor: (MaterialDto) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Outlined.InsertDriveFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(m.title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            if (!m.description.isNullOrBlank()) Text(m.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(prettyDate(m.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // F27 — "Soru sor": bu dokümanın içeriğine soru sorma ekranını açar.
        // Öğretmene de gösteriliyor: kendi materyalini sınamak isteyebilir.
        IconButton(onClick = { onSoruSor(m) }, modifier = Modifier.size(36.dp)) {
            Icon(
                Icons.Filled.AutoAwesome, contentDescription = "Bu materyale soru sor",
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp),
            )
        }
        FileActions(m.mediaId, viewModel)
        if (viewModel.canManage) {
            IconButton(onClick = { viewModel.deleteMaterial(m.id) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}

// ── Ödevler sekmesi ──────────────────────────────────────────────────────────
@Composable
private fun AssignmentsTab(
    viewModel: CoursewareViewModel,
    pendingSubmissions: Map<String, android.net.Uri>,
    onPickFile: (String) -> Unit,
    onPreviewLocal: (android.net.Uri) -> Unit,
    onRemovePending: (String) -> Unit,
) {
    if (viewModel.assignments.isEmpty()) {
        EmptyHint(Icons.Filled.Description, "Henüz ödev yok.")
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(viewModel.assignments, key = { it.id }) { a ->
            AssignmentCard(a, viewModel, pendingSubmissions[a.id], onPickFile, onPreviewLocal, onRemovePending)
        }
    }
}

@Composable
private fun AssignmentCard(
    a: AssignmentDto,
    viewModel: CoursewareViewModel,
    pendingUri: android.net.Uri?,
    onPickFile: (String) -> Unit,
    onPreviewLocal: (android.net.Uri) -> Unit,
    onRemovePending: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(a.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            if (viewModel.canManage) {
                IconButton(onClick = { viewModel.deleteAssignment(a.id) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
        if (!a.description.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(a.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("Son teslim: ${prettyDate(a.dueAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Ödev eki (yönerge dosyası) — göz + indir
        if (!a.mediaId.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.InsertDriveFile, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Ödev dosyası", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                FileActions(a.mediaId, viewModel)
            }
        }

        Spacer(Modifier.height(12.dp))
        if (viewModel.canManage) {
            // Öğretmen: teslim özeti + liste
            OutlinedButton(onClick = { viewModel.openSubmissions(a) }, shape = RoundedCornerShape(10.dp)) {
                Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                // Blok 9: ikinci sayi "kac tanesini notlandirdim". Ogretmenin ekraninda
                // asil takip edilen sey teslim degil, OKUNMAMIS teslim.
                Text("Teslimler (${a.submissionCount}/${a.studentCount})" +
                     if (a.submissionCount > 0) " · ${a.gradedCount} notlandi" else "")
            }
        } else {
            // Öğrenci: mevcut teslim durumu (varsa)
            if (a.myMediaId != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF2E7D32), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(if (a.myIsLate == true) "Geç teslim edildi" else "Teslim edildi", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    FileActions(a.myMediaId, viewModel)
                }
                // Blok 9 — kendi notum. Ayri ekrana gitmeden burada gorunuyor:
                // ogrencinin odev kartinda sordugu ilk soru "kac aldim".
                if (a.myGrade != null) {
                    Text(
                        "Notun: ${fmtNot(a.myGrade)}/${fmtNot(a.maxPoints)}" +
                            (a.myFeedback?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else if (a.myMediaId != null) {
                    Text(
                        "Henuz notlandirilmadi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            if (pendingUri == null) {
                // 1. adım: dosya seç
                OutlinedButton(onClick = { onPickFile(a.id) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(if (a.myMediaId != null) "Yeni dosya seç" else "Ödevi teslim et · Dosya yükle")
                }
            } else {
                // 2. adım: seçilen dosya görünür → önizle / kaldır / teslim et
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Outlined.InsertDriveFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(viewModel.localFileName(pendingUri), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onPreviewLocal(pendingUri) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.Visibility, contentDescription = "Önizle", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { onRemovePending(a.id) }, enabled = !viewModel.isWorking, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Kaldır", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.submit(a.id, pendingUri) { onRemovePending(a.id) } },
                        enabled = !viewModel.isWorking, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (viewModel.isWorking) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Teslim et")
                        }
                    }
                }
            }
        }
    }
}

// ── Diyaloglar ───────────────────────────────────────────────────────────────
@Composable
private fun MaterialCreateDialog(isWorking: Boolean, onConfirm: (String, String?) -> Unit, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        title = { Text("Materyal ekle") },
        text = {
            Column {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Başlık") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Açıklama (opsiyonel)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && !isWorking, onClick = { onConfirm(title, desc.ifBlank { null }) }) {
                if (isWorking) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp)) else Text("Yükle")
            }
        },
        dismissButton = { TextButton(enabled = !isWorking, onClick = onDismiss) { Text("Vazgeç") } },
    )
}

@Composable
private fun AssignmentCreateDialog(
    isWorking: Boolean, attachName: String?, onPickAttach: () -> Unit,
    onConfirm: (String, String?, String, Double, Double) -> Unit, onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var dueIso by remember { mutableStateOf<String?>(null) }
    // Blok 9: ikisi de varsayilanli — bos birakilirsa 100 puan / agirlik 1, yani eski
    // davranis. Sunucu da ayni varsayilani kullaniyor.
    var tavan by remember { mutableStateOf("100") }
    var agirlik by remember { mutableStateOf("1") }
    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        title = { Text("Ödev aç") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Başlık") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Açıklama (opsiyonel)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                DueDatePicker(dueIso) { dueIso = it }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tavan, onValueChange = { tavan = it },
                        label = { Text("Puan tavani") }, singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = agirlik, onValueChange = { agirlik = it },
                        label = { Text("Agirlik") }, singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    "Agirlik ders ortalamasinda kullanilir (0 = ortalamaya katma).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onPickAttach, shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.InsertDriveFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(attachName ?: "Ödev dosyası ekle (opsiyonel)")
                }
            }
        },
        confirmButton = {
            val tavanSayi = tavan.replace(',', '.').toDoubleOrNull()
            val agirlikSayi = agirlik.replace(',', '.').toDoubleOrNull()
            TextButton(
                enabled = title.isNotBlank() && dueIso != null && !isWorking &&
                    tavanSayi != null && tavanSayi > 0 && agirlikSayi != null && agirlikSayi >= 0,
                onClick = { onConfirm(title, desc.ifBlank { null }, dueIso!!, tavanSayi!!, agirlikSayi!!) },
            ) {
                if (isWorking) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp)) else Text("Aç")
            }
        },
        dismissButton = { TextButton(enabled = !isWorking, onClick = onDismiss) { Text("Vazgeç") } },
    )
}

@Composable
private fun SubmissionsDialog(viewModel: CoursewareViewModel, asg: AssignmentDto, onDismiss: () -> Unit) {
    // Blok 9: not girisi BURADA — ogretmen zaten dosyayi burada aciyor. Ayri bir
    // "notlandirma ekrani" acsaydik ayni listeyi ikinci kez gezmek gerekirdi.
    var notVerilecek by remember { mutableStateOf<SubmissionRowDto?>(null) }

    notVerilecek?.let { satir ->
        NotVerDialog(
            ogrenciAdi = viewModel.nameFor(satir.studentId),
            mevcut = satir,
            maxPoints = asg.maxPoints,
            isWorking = viewModel.isWorking,
            onConfirm = { puan, geri ->
                viewModel.notVer(asg.id, satir.studentId, puan, geri)
                notVerilecek = null
            },
            onDismiss = { notVerilecek = null },
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Teslimler · ${asg.title}") },
        text = {
            if (viewModel.submissionsLoading) {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp)) }
            } else if (viewModel.submissions.isEmpty()) {
                Text("Bu derste öğrenci yok.")
            } else {
                Column {
                    viewModel.notMesaji?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall,
                             color = MaterialTheme.colorScheme.primary,
                             modifier = Modifier.padding(bottom = 6.dp))
                    }
                    Text(
                        "${asg.gradedCount}/${asg.submissionCount} teslim notlandi · tavan ${fmtNot(asg.maxPoints)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    LazyColumn(Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(viewModel.submissions, key = { it.studentId }) { s ->
                            SubmissionRow(s, asg, viewModel, onNotVer = { notVerilecek = s })
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { viewModel.notMesajiniTemizle(); onDismiss() }) { Text("Kapat") } },
    )
}

@Composable
private fun SubmissionRow(s: SubmissionRowDto, asg: AssignmentDto,
                          viewModel: CoursewareViewModel, onNotVer: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(viewModel.nameFor(s.studentId), fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                when {
                    s.mediaId == null -> "Vermedi"
                    s.isLate == true -> "Geç teslim · ${prettyDate(s.submittedAt ?: "")}"
                    else -> "Teslim · ${prettyDate(s.submittedAt ?: "")}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (s.mediaId == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Not rozeti + giris. Teslim etmeyene not verilemiyor (sunucu 404 doner) →
        // dugme de gosterilmiyor: kullaniciyi calismayacak bir yola sokmuyoruz.
        if (s.mediaId != null) {
            TextButton(onClick = onNotVer) {
                Text(s.grade?.let { "${fmtNot(it)}/${fmtNot(asg.maxPoints)}" } ?: "Not ver")
            }
            FileActions(s.mediaId, viewModel)
        }
    }
}

// ── Son teslim tarihi seçici (tarih → saat → ISO) ────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueDatePicker(value: String?, onPicked: (String) -> Unit) {
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var pickedMillis by remember { mutableStateOf<Long?>(null) }
    val dateState = rememberDatePickerState()
    val timeState = rememberTimePickerState(is24Hour = true)

    OutlinedButton(onClick = { showDate = true }, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.size(6.dp))
        Text(if (value != null) "Son teslim: ${prettyDate(value)}" else "Son teslim tarihi seç")
    }
    if (showDate) {
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = { TextButton(onClick = { pickedMillis = dateState.selectedDateMillis; showDate = false; showTime = true }) { Text("İleri") } },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("İptal") } },
        ) { DatePicker(state = dateState) }
    }
    if (showTime) {
        Dialog(onDismissRequest = { showTime = false }) {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    TimePicker(state = timeState)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showTime = false }) { Text("İptal") }
                        TextButton(onClick = {
                            val millis = pickedMillis
                            if (millis != null) {
                                val date = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
                                val ldt = LocalDateTime.of(date.year, date.monthValue, date.dayOfMonth, timeState.hour, timeState.minute)
                                onPicked(ldt.toString())
                            }
                            showTime = false
                        }) { Text("Tamam") }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHint(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
        Spacer(Modifier.height(10.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

private val TR_MONTHS = arrayOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")

/** ISO "yyyy-MM-ddTHH:mm..." → "1 Oca 14:00". */
private fun prettyDate(iso: String): String {
    if (iso.length < 16 || iso[10] != 'T') return iso.take(10)
    val d = iso.substring(8, 10).trimStart('0')
    val m = iso.substring(5, 7).toIntOrNull()?.let { TR_MONTHS.getOrNull(it - 1) } ?: ""
    return "$d $m ${iso.substring(11, 16)}"
}


// ── Anonim ders değerlendirme (Blok 7) ───────────────────────────────────────
/**
 * Öğrenci: üç ayrı puan + opsiyonel yorum, ders başına BİR kez (düzenleme yok — sonuç
 * görüldükten sonra puan değiştirilebilseydi baskı kapısı açılırdı).
 * Öğretmen: toplu sonuç; katılım eşiğin altındaysa ortalamalar ve yorumlar GİZLİ.
 *
 * Kimlik hiçbir yerde yok: sunucu yalnız HMAC anahtarı tutuyor, bu ekran da kendi
 * cevabını geri okuyamıyor (okuyabilseydi sunucu kimin ne yazdığını biliyor demekti).
 */
@Composable
private fun DegerlendirmeSection(viewModel: CoursewareViewModel) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        viewModel.degerlendirmeMesaji?.let { mesaj ->
            Surface(color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(mesaj, Modifier.padding(12.dp),
                     color = MaterialTheme.colorScheme.onSecondaryContainer,
                     style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(12.dp))
        }

        if (viewModel.canManage) {
            val ozet = viewModel.degerlendirmeOzeti
            when {
                ozet == null ->
                    Text("Sonuç yüklenemedi.", color = MaterialTheme.colorScheme.onSurfaceVariant)

                !ozet.yeterli -> {
                    // Eşik anonimliğin ikinci yarısı: küçük küme kimliği ifşa eder.
                    Text("${ozet.adet} değerlendirme var.", fontWeight = FontWeight.SemiBold,
                         color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Text("Sonuçlar en az ${ozet.esik} değerlendirme toplandığında görünür. " +
                         "Az sayıda cevapta kimin ne yazdığı tahmin edilebilir olurdu.",
                         style = MaterialTheme.typography.bodySmall,
                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                else -> {
                    Text("${ozet.adet} değerlendirme", fontWeight = FontWeight.Bold, fontSize = 18.sp,
                         color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(12.dp))
                    PuanSatiri("Anlatım", ozet.ogretim)
                    PuanSatiri("İçerik", ozet.icerik)
                    PuanSatiri("Ulaşılabilirlik", ozet.iletisim)
                    if (ozet.yorumlar.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Text("Yorumlar", fontWeight = FontWeight.SemiBold,
                             color = MaterialTheme.colorScheme.onSurface)
                        Text("Karışık sırada gösteriliyor — sıra da bir ipucu olurdu.",
                             style = MaterialTheme.typography.labelSmall,
                             color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ozet.yorumlar) { y ->
                                Text(y, Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(12.dp),
                                     style = MaterialTheme.typography.bodySmall,
                                     color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
            return@Column
        }

        // ── Öğrenci tarafı ───────────────────────────────────────────────────
        if (viewModel.degerlendirdim) {
            Text("Bu dersi değerlendirdin ✓", fontWeight = FontWeight.SemiBold,
                 color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(6.dp))
            // Kendi cevabını gösteremiyoruz: sunucu kimin ne yazdığını BİLMİYOR.
            Text("Cevabın anonim kaydedildi; kim olduğun saklanmadığı için içeriği geri " +
                 "gösteremiyoruz. Öğretmen yalnız sınıf ortalamasını görüyor.",
                 style = MaterialTheme.typography.bodySmall,
                 color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }

        var ogretim by remember { mutableStateOf(0) }
        var icerik by remember { mutableStateOf(0) }
        var iletisim by remember { mutableStateOf(0) }
        var yorum by remember { mutableStateOf("") }

        Text("Bu değerlendirme anonimdir: kim olduğun kaydedilmiyor, öğretmen yalnız " +
             "sınıfın ortalamasını görüyor.",
             style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))
        YildizSatiri("Anlatım", ogretim) { ogretim = it }
        YildizSatiri("İçerik", icerik) { icerik = it }
        YildizSatiri("Ulaşılabilirlik", iletisim) { iletisim = it }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = yorum, onValueChange = { if (it.length <= 1000) yorum = it },
            label = { Text("Yorum (opsiyonel)") },
            modifier = Modifier.fillMaxWidth(), minLines = 3,
        )
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = { viewModel.degerlendir(ogretim, icerik, iletisim, yorum) },
            enabled = ogretim > 0 && icerik > 0 && iletisim > 0 && !viewModel.degerlendirmeYukleniyor,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp),
        ) { Text("Gönder") }
        Spacer(Modifier.height(8.dp))
        Text("Gönderdikten sonra değiştirilemez.", style = MaterialTheme.typography.labelSmall,
             color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun YildizSatiri(etiket: String, deger: Int, onSec: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(etiket, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
        (1..5).forEach { i ->
            IconButton(onClick = { onSec(i) }, modifier = Modifier.size(34.dp)) {
                Icon(
                    if (i <= deger) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = "$i",
                    tint = if (i <= deger) Color(0xFFF9A825) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PuanSatiri(etiket: String, puan: Double?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(etiket, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
        Text(puan?.let { "%.1f / 5".format(it) } ?: "—", fontWeight = FontWeight.SemiBold,
             color = MaterialTheme.colorScheme.onSurface)
    }
}

// ══ Not defteri (Blok 9) ═════════════════════════════════════════════════════
// İKİ AYRI EKRAN, tek bölüm: öğretmen sınıf tablosunu, öğrenci KENDİ kartını görür.
// Ayrım sunucuda da var (iki ayrı uç) — burada yalnız hangisinin çizileceği seçiliyor.
@Composable
private fun NotDefteriSection(viewModel: CoursewareViewModel) {
    if (viewModel.notYukleniyor && viewModel.notOzeti == null && viewModel.kendiNotlarim == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (viewModel.canManage) OgretmenNotTablosu(viewModel) else OgrenciNotKarti(viewModel)
}

@Composable
private fun OgretmenNotTablosu(viewModel: CoursewareViewModel) {
    val ozet = viewModel.notOzeti
    if (ozet == null || ozet.satirlar.isEmpty()) {
        EmptyHint(Icons.Filled.Grade, "Bu derste ogrenci yok.")
        return
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            // Agirlik toplami kartta duruyor: agirlikli ortalamanin sessiz tuzagi burada.
            // Agirliklar 1+1+8 ise son odev notun %80'i olur ve bunu ancak toplami gorunce
            // fark edersin.
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "${ozet.satirlar.size} ogrenci · ${ozet.odevSayisi} odev",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "Toplam agirlik: ${fmtNot(ozet.agirlikToplami)} · en dusuk ortalama ustte",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        items(ozet.satirlar, key = { it.studentId }) { satir ->
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            viewModel.nameFor(satir.studentId),
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            buildString {
                                append("${satir.notlandirilan}/${satir.odevSayisi} notlandi")
                                if (satir.notlandirilmamis > 0) append(" · ${satir.notlandirilmamis} bekliyor")
                                if (satir.teslimEtmedi > 0) append(" · ${satir.teslimEtmedi} vermedi")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // Ortalamasi olmayan ogrenci "0" DEGIL "—": ikisi bambaska seyler.
                    Text(
                        satir.ortalama?.let { "%${fmtNot(it)}" } ?: "—",
                        fontWeight = FontWeight.Bold,
                        color = when {
                            satir.ortalama == null -> MaterialTheme.colorScheme.onSurfaceVariant
                            satir.ortalama < 50 -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.primary
                        },
                    )
                }
                LinearProgressIndicator(
                    progress = { ((satir.ortalama ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
            }
        }
        item {
            Text(
                "Not girisi odevin \"Teslimler\" listesinden yapilir.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OgrenciNotKarti(viewModel: CoursewareViewModel) {
    val kart = viewModel.kendiNotlarim
    if (kart == null || kart.odevler.isEmpty()) {
        EmptyHint(Icons.Filled.Grade, "Bu derste henuz odev yok.")
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        kart.ortalama?.let { "Ortalaman: %${fmtNot(it)}" } ?: "Henuz notun yok",
                        fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    // Sayilmayanlari ACIKCA yaziyoruz: okunmamis odev ortalamayi dusurmuyor,
                    // ogrenci "neden bu kadar" diye sormadan cevabi gorsun.
                    Text(
                        buildString {
                            append("${kart.notlandirilan} odev notlandi")
                            if (kart.bekleyen > 0) append(" · ${kart.bekleyen} okunmayi bekliyor")
                            if (kart.teslimEtmedi > 0) append(" · ${kart.teslimEtmedi} teslim edilmedi")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
        items(kart.odevler, key = { it.assignmentId }) { o ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(o.title, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            when {
                                o.grade != null -> "Tavan ${fmtNot(o.maxPoints)} · agirlik ${fmtNot(o.weight)}"
                                o.teslimEtti -> "Teslim edildi · henuz okunmadi"
                                else -> "Teslim edilmedi"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        o.feedback?.let {
                            Text(
                                "Geri bildirim: $it",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        o.grade?.let { "${fmtNot(it)}/${fmtNot(o.maxPoints)}" } ?: "—",
                        fontWeight = FontWeight.Bold,
                        color = if (o.grade == null) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/** 85.0 -> "85", 87.5 -> "87,5" (gereksiz ".0" gosterilmiyor). */
private fun fmtNot(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString()
    else String.format(java.util.Locale("tr"), "%.1f", v)

/** Not girisi. Ust sinir ODEVIN `max_points` alani — sunucu da ayni siniri uyguluyor. */
@Composable
private fun NotVerDialog(
    ogrenciAdi: String,
    mevcut: SubmissionRowDto,
    maxPoints: Double,
    isWorking: Boolean,
    onConfirm: (Double, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var puan by remember { mutableStateOf(mevcut.grade?.let { fmtNot(it) } ?: "") }
    var geri by remember { mutableStateOf(mevcut.feedback.orEmpty()) }
    // Virgul de kabul ediliyor: Turkce klavyede ondalik ayraci virgul.
    val sayi = puan.replace(',', '.').toDoubleOrNull()
    val gecerli = sayi != null && sayi >= 0 && sayi <= maxPoints

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Not ver · $ogrenciAdi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = puan, onValueChange = { puan = it },
                    label = { Text("Puan (0 - ${fmtNot(maxPoints)})") },
                    singleLine = true,
                    isError = puan.isNotBlank() && !gecerli,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = geri, onValueChange = { geri = it },
                    label = { Text("Geri bildirim (opsiyonel)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (mevcut.grade != null) {
                    Text(
                        "Bu teslime daha once not verildi; kaydetmek notu DEGISTIRIR ve " +
                            "degisiklik kayda gecer.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = gecerli && !isWorking,
                onClick = { onConfirm(sayi!!, geri.ifBlank { null }) },
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}
