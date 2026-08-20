package com.bitirmeprojesi.universitynet.ui.courses.attendance

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceRecordDto
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceRosterDto
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceSessionDto
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceSummaryRowDto
import com.bitirmeprojesi.universitynet.data.network.dto.MyAttendanceDto
import com.bitirmeprojesi.universitynet.data.network.dto.MyCourseDto
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter

/**
 * QR yoklama ekranı (ders detayından açılır). Rol'e göre dallanır:
 * öğretmen → oturum aç + dönen QR + canlı katılanlar; öğrenci → kamera + tarama.
 */
@Composable
fun AttendanceScreen(
    course: MyCourseDto,
    onBack: () -> Unit,
    viewModel: AttendanceViewModel = hiltViewModel(),
) {
    LaunchedEffect(course.id) { viewModel.start(course.id) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri") }
            Column(Modifier.weight(1f)) {
                Text("Yoklama", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Text("${course.code} · ${course.name}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

        if (viewModel.canManage) TeacherAttendance(viewModel) else StudentAttendance(viewModel)
    }
}

// ── Öğretmen ─────────────────────────────────────────────────────────────────
@Composable
private fun TeacherAttendance(viewModel: AttendanceViewModel) {
    val active = viewModel.activeSession
    val roster = viewModel.rosterSession
    when {
        active != null -> TeacherLiveQr(viewModel, active)   // canlı yürüyen oturum
        roster != null -> TeacherRoster(viewModel, roster)   // bir oturumun detayı (kim geldi/gelmedi)
        else -> Column(Modifier.fillMaxSize()) {
            // İki sekme İKİ AYRI soruya bakıyor: "bu hafta kim geldi" (oturumlar) ve
            // "dönem boyunca kim riskte" (devamsızlık). Tek listede toplanamazdı.
            TabRow(selectedTabIndex = if (viewModel.showSummary) 1 else 0) {
                Tab(selected = !viewModel.showSummary, onClick = { viewModel.selectTab(false) },
                    text = { Text("Yoklamalar") })
                Tab(selected = viewModel.showSummary, onClick = { viewModel.selectTab(true) },
                    text = {
                        val riskli = viewModel.riskliSayisi
                        Text(if (riskli > 0) "Devamsızlık ($riskli)" else "Devamsızlık")
                    })
            }
            if (viewModel.showSummary) TeacherSummary(viewModel) else TeacherSessionList(viewModel)
        }
    }
}

/** Devamsızlık paneli: dersi alan herkes, en çok kaçırandan sıralı; sınırı aşan kırmızı. */
@Composable
private fun TeacherSummary(viewModel: AttendanceViewModel) {
    val ozet = viewModel.summary
    var limitDialog by remember { mutableStateOf(false) }

    if (ozet == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (viewModel.loadingSummary) CircularProgressIndicator()
            else Text("Devamsızlık bilgisi yüklenemedi.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface).padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Rule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${ozet.toplamOturum} yoklama sayıldı", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text("Devamsızlık sınırı: %${ozet.limitYuzde}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { limitDialog = true }, enabled = !viewModel.working) { Text("Sınırı değiştir") }
                }
                // Kapatılmamış oturum SAYILMAZ — öğretmen "sayı neden artmadı" demesin diye söylüyoruz.
                if (ozet.acikOturum > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${ozet.acikOturum} açık yoklama sayılmadı — kapatınca hesaba katılır.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        if (ozet.ogrenciler.isEmpty()) {
            item {
                Text("Bu derse kayıtlı öğrenci yok.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(ozet.ogrenciler, key = { it.studentId }) { satir ->
                SummaryRow(satir, ozet.limitYuzde, viewModel)
            }
        }
    }

    if (limitDialog) {
        var deger by remember { mutableStateOf(ozet.limitYuzde.toString()) }
        AlertDialog(
            onDismissRequest = { limitDialog = false },
            title = { Text("Devamsızlık sınırı") },
            text = {
                Column {
                    Text("Öğrencinin kaçırabileceği en yüksek oran (%).",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = deger,
                        onValueChange = { girdi -> deger = girdi.filter { ch -> ch.isDigit() }.take(3) },
                        singleLine = true, suffix = { Text("%") }, modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                val sayi = deger.toIntOrNull()
                TextButton(
                    enabled = sayi != null && sayi in 1..100,
                    onClick = { sayi?.let { viewModel.setLimit(it) }; limitDialog = false },
                ) { Text("Kaydet") }
            },
            dismissButton = { TextButton(onClick = { limitDialog = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun SummaryRow(satir: AttendanceSummaryRowDto, limit: Int, viewModel: AttendanceViewModel) {
    val riskli = satir.devamsizlikYuzde > limit
    val renk = if (riskli) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(viewModel.nameFor(satir.studentId), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
            // Numara yoksa alt satır HİÇ çizilmez (profili atanmamış öğrencide satır bozulmasın).
            viewModel.numberFor(satir.studentId)?.let { no ->
                Text(no, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (satir.devamsizlikYuzde / 100f).coerceIn(0f, 1f) },
                color = renk,
                modifier = Modifier.fillMaxWidth().height(4.dp),
            )
        }
        Spacer(Modifier.size(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text("%${satir.devamsizlikYuzde}", fontWeight = FontWeight.Bold, color = renk)
            Text("${satir.kacirdi}/${satir.toplam} kaçırdı", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TeacherSessionList(viewModel: AttendanceViewModel) {
    var showTitleDialog by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        if (viewModel.sessions.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Filled.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
                Spacer(Modifier.height(10.dp))
                Text("Henüz yoklama açılmadı.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(viewModel.sessions, key = { it.id }) { s -> SessionRow(s, viewModel) }
            }
        }

        Button(
            onClick = { showTitleDialog = true },
            enabled = !viewModel.working,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
        ) {
            Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Yoklama Başlat")
        }
    }

    if (showTitleDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTitleDialog = false },
            title = { Text("Yoklama başlat") },
            text = {
                Column {
                    Text("Başlık (opsiyonel):", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = title, onValueChange = { title = it },
                        placeholder = { Text("örn. Hafta 1") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.openSession(title); showTitleDialog = false }) { Text("Başlat") } },
            dismissButton = { TextButton(onClick = { showTitleDialog = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun SessionRow(s: AttendanceSessionDto, viewModel: AttendanceViewModel) {
    // Satıra dokun → oturum detayı (kim katıldı / kim gelmedi). Açık oturumda ayrıca "Sürdür".
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface)
            .clickable { viewModel.openRoster(s) }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(s.title ?: "Yoklama", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(prettyDate(s.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (s.isOpen) {
            TextButton(onClick = { viewModel.resumeSession(s) }) { Text("Sürdür") }
        } else {
            Text("Kapalı", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = "Detay", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

/** Oturum detayı: dersin tüm öğrencileri + katıldı (✓) / gelmedi (✗). Katılanlar önce. */
@Composable
private fun TeacherRoster(viewModel: AttendanceViewModel, session: AttendanceSessionDto) {
    val roster = viewModel.roster
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = viewModel::closeRoster) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri") }
                Column(Modifier.weight(1f)) {
                    Text(session.title ?: "Yoklama", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        prettyDate(session.createdAt) + (if (session.isOpen) " · Açık" else " · Kapalı"),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        // Özet: kaç kişi katıldı / toplam, kaç kişi gelmedi.
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                Spacer(Modifier.size(12.dp))
                if (roster.isEmpty()) {
                    Text(
                        if (viewModel.loadingRoster) "Yükleniyor…" else "Bu derse kayıtlı öğrenci yok.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    val attended = viewModel.rosterAttended
                    val missed = roster.size - attended
                    Column {
                        Text("$attended / ${roster.size} katıldı", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            if (missed == 0) "Herkes katıldı 👏" else "$missed öğrenci gelmedi",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (viewModel.loadingRoster && roster.isEmpty()) {
            item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        } else {
            items(roster, key = { it.studentId }) { r -> RosterRow(r, viewModel) }
        }
    }
}

@Composable
private fun RosterRow(r: AttendanceRosterDto, viewModel: AttendanceViewModel) {
    val present = r.attended
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (present) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
            contentDescription = null,
            tint = if (present) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.size(10.dp))
        // Türkiye'de sınıf listeleri numarayla tutulur; aynı adlı iki öğrenci olduğunda ad yetmiyor.
        // Numara YOKSA (profili atanmamış öğrenci) alt satır hiç çizilmez → satır bozulmaz.
        Column(Modifier.weight(1f)) {
            Text(viewModel.nameFor(r.studentId), color = MaterialTheme.colorScheme.onSurface)
            viewModel.numberFor(r.studentId)?.let { no ->
                Text(no, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (present) {
            Text(r.markedAt?.takeLast(8)?.take(5).orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text("Gelmedi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun TeacherLiveQr(viewModel: AttendanceViewModel, session: AttendanceSessionDto) {
    val qr = viewModel.currentQr
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Text(session.title ?: "Yoklama açık", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
        }
        item {
            Box(
                Modifier.fillMaxWidth(0.8f).aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = remember(qr?.qrText) { qr?.qrText?.let { qrBitmap(it) } }
                if (bmp != null) {
                    Image(bitmap = bmp.asImageBitmap(), contentDescription = "Yoklama QR", modifier = Modifier.fillMaxSize().padding(12.dp))
                } else {
                    CircularProgressIndicator()
                }
            }
        }
        item {
            Text(
                "QR ~10 sn'de bir otomatik yenilenir. Öğrencilere gösterin; ekran görüntüsü çalışmaz.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Katılanlar (${viewModel.records.size})", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                Button(onClick = viewModel::closeSession, shape = RoundedCornerShape(12.dp), enabled = !viewModel.working) { Text("Bitir") }
            }
        }
        if (viewModel.records.isEmpty()) {
            item { Text("Henüz kimse taramadı.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(viewModel.records, key = { it.studentId }) { r -> RecordRow(r, viewModel) }
        }
    }
}

@Composable
private fun RecordRow(r: AttendanceRecordDto, viewModel: AttendanceViewModel) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF2E7D32), modifier = Modifier.size(20.dp))
        Spacer(Modifier.size(10.dp))
        Column(Modifier.weight(1f)) {
            Text(viewModel.nameFor(r.studentId), color = MaterialTheme.colorScheme.onSurface)
            viewModel.numberFor(r.studentId)?.let { no ->
                Text(no, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(r.markedAt.takeLast(8).take(5).ifBlank { "" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ── Öğrenci ──────────────────────────────────────────────────────────────────
@Composable
private fun StudentAttendance(viewModel: AttendanceViewModel) {
    if (viewModel.scanMode) StudentScanCamera(viewModel) else StudentHistory(viewModel)
}

/** Öğrenci devamsızlık geçmişi: özet + hafta hafta katıldı/gelmedi + "QR Tara" butonu. */
@Composable
private fun StudentHistory(viewModel: AttendanceViewModel) {
    val rows = viewModel.myAttendance
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
                Column(Modifier.padding(18.dp)) {
                    val ozet = viewModel.mySummary
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (ozet?.risk == true) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (ozet?.risk == true) MaterialTheme.colorScheme.error else Color(0xFF2E7D32),
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(Modifier.size(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (rows.isEmpty()) "Henüz yoklama yok" else "${viewModel.attendedCount}/${rows.size} yoklamaya katıldın",
                                fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (rows.isNotEmpty()) {
                                val missed = rows.size - viewModel.attendedCount
                                Text(
                                    if (missed == 0) "Hiç kaçırmadın 👏" else "$missed hafta gelmedin",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        // Yüzde SUNUCUDAN gelir: yalnız KAPANMIŞ oturumlar sayılıyor, üstteki
                        // "katıldın" sayacı ise açık oturumu da içeriyor → ikisi farklı olabilir.
                        if (ozet != null && ozet.toplam > 0) {
                            Text(
                                "%${ozet.devamsizlikYuzde}",
                                fontWeight = FontWeight.Bold, fontSize = 20.sp,
                                color = if (ozet.risk) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (ozet != null && ozet.toplam > 0) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { (ozet.devamsizlikYuzde / 100f).coerceIn(0f, 1f) },
                            color = if (ozet.risk) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth().height(5.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            // Öğrencinin asıl sorusu "daha kaç ders kaçırabilirim".
                            if (ozet.risk) "Devamsızlık sınırını (%${ozet.limitYuzde}) aştın."
                            else if (ozet.kalanHak == 0) "Sınır %${ozet.limitYuzde} — bir ders daha kaçıramazsın."
                            else "Sınır %${ozet.limitYuzde} — ${ozet.kalanHak} ders daha kaçırabilirsin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ozet.risk) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (ozet.acikOturum > 0) {
                            Text(
                                "${ozet.acikOturum} açık yoklama henüz sayılmadı.",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            when {
                viewModel.loadingMine && rows.isEmpty() ->
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                rows.isEmpty() ->
                    Text("Öğretmen yoklama açtığında burada görünecek.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(rows, key = { it.sessionId }) { r -> MyAttendanceItem(r) }
                }
            }
        }

        Button(
            onClick = viewModel::startScan, shape = RoundedCornerShape(14.dp),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
        ) {
            Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(if (viewModel.hasOpenSession) "Açık yoklamaya katıl · QR tara" else "QR Tara")
        }
    }
}

@Composable
private fun MyAttendanceItem(r: MyAttendanceDto) {
    val present = r.attended
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (present) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
            contentDescription = null,
            tint = if (present) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(r.title ?: "Yoklama", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(prettyDate(r.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (r.isOpen && !present) {
            Text("AÇIK", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        } else {
            Text(
                if (present) "Katıldı" else "Gelmedi",
                style = MaterialTheme.typography.labelMedium,
                color = if (present) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** Kamera tarama modu: izin → QR yakala → sonuç. "Tamam"/"Vazgeç" listeye döner. */
@Composable
private fun StudentScanCamera(viewModel: AttendanceViewModel) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
    }
    LaunchedEffect(Unit) { if (!hasPermission) permLauncher.launch(Manifest.permission.CAMERA) }

    when {
        !hasPermission -> {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text("Yoklamaya katılmak için kamera izni gerekli.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { permLauncher.launch(Manifest.permission.CAMERA) }) { Text("Kamerayı aç") }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = viewModel::finishScan) { Text("Vazgeç") }
            }
        }

        viewModel.scanResult != null -> {
            val success = viewModel.scanSuccess
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(
                    if (success) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = if (success) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(64.dp),
                )
                Spacer(Modifier.height(16.dp))
                Text(viewModel.scanResult!!, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                Spacer(Modifier.height(16.dp))
                if (success) {
                    Button(onClick = viewModel::finishScan) { Text("Tamam") }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = viewModel::rescan) { Text("Tekrar dene") }
                        TextButton(onClick = viewModel::finishScan) { Text("Vazgeç") }
                    }
                }
            }
        }

        else -> {
            Box(Modifier.fillMaxSize()) {
                QrCameraView(onQr = viewModel::onQrDetected, modifier = Modifier.fillMaxSize())
                TextButton(onClick = viewModel::finishScan, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    Text("Vazgeç", color = Color.White)
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                ) {
                    Text(
                        "Öğretmenin ekranındaki QR'ı çerçeveye alın",
                        color = Color.White, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                if (viewModel.working) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
                }
            }
        }
    }
}

/** CameraX önizleme + ML Kit QR analizör. Her karede QR bulursa onQr(rawValue) çağırır. */
@Composable
private fun QrCameraView(onQr: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        )
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener({
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                analysis.setAnalyzer(ContextCompat.getMainExecutor(ctx)) { proxy ->
                    val mediaImage = proxy.image
                    if (mediaImage != null) {
                        val input = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                        scanner.process(input)
                            .addOnSuccessListener { codes -> codes.firstOrNull()?.rawValue?.let(onQr) }
                            .addOnCompleteListener { proxy.close() }
                    } else {
                        proxy.close()
                    }
                }
                runCatching {
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
    )

    DisposableEffect(Unit) {
        onDispose { runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() } }
    }
}

// ── Yardımcılar ──────────────────────────────────────────────────────────────
/** ZXing ile metinden QR bitmap üret (öğretmen ekranı). */
private fun qrBitmap(text: String, size: Int = 640): Bitmap? = try {
    val matrix = MultiFormatWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
    Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565).apply {
        for (x in 0 until size) for (y in 0 until size) {
            setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
        }
    }
} catch (e: Exception) {
    null
}

private val TR_MONTHS = arrayOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")

/** ISO "yyyy-MM-ddTHH:mm..." → "1 Oca 14:00". */
private fun prettyDate(iso: String): String {
    if (iso.length < 16 || iso[10] != 'T') return iso.take(10)
    val d = iso.substring(8, 10).trimStart('0')
    val m = iso.substring(5, 7).toIntOrNull()?.let { TR_MONTHS.getOrNull(it - 1) } ?: ""
    return "$d $m ${iso.substring(11, 16)}"
}
