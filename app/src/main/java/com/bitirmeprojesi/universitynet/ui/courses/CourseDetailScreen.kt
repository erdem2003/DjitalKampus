package com.bitirmeprojesi.universitynet.ui.courses

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.bitirmeprojesi.universitynet.data.network.dto.ScheduleSlotDto
import com.bitirmeprojesi.universitynet.data.network.dto.SubmissionRowDto
import com.bitirmeprojesi.universitynet.ui.theme.AmberContainer
import com.bitirmeprojesi.universitynet.ui.theme.Brand
import com.bitirmeprojesi.universitynet.ui.theme.BrandContainer
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep
import com.bitirmeprojesi.universitynet.ui.theme.Coral
import com.bitirmeprojesi.universitynet.ui.theme.CoralContainer
import com.bitirmeprojesi.universitynet.ui.theme.HandRaiseAmber
import com.bitirmeprojesi.universitynet.ui.theme.Teal
import com.bitirmeprojesi.universitynet.ui.theme.TealContainer
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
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
        MaterialQnaScreen(
            baslik = m.title,
            materialId = m.id,
            onGeri = { soruMateryali = null },
        )
        return
    }

    if (dersArsiviAcik) {
        MaterialQnaScreen(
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
        StudyRoomScreen(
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
                // FEAT-FIGMA-C — hub açıkken (section==null) bu küçük başlık kaldırıldı: aynı
                // bilgi artık CourseHub içindeki büyük Figma başlığında (kod rozeti + ders adı)
                // gösteriliyor; ikisini üst üste göstermek tekrar olurdu. Diğer bölümlerde
                // (materyal/ödev/vb.) davranış DEĞİŞMEDİ.
                if (section != null) {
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
                    section == null -> CourseHub(course, viewModel) {
                        // "arsiv" bir BÖLÜM değil ayrı bir tam ekran (kendi kapsamı var),
                        // o yüzden `section`'a yazılmıyor.
                        if (it == "arsiv") dersArsiviAcik = true else section = it
                    }
                    section == "review" -> DegerlendirmeSection(viewModel)
                    section == "quiz" -> QuizSection(course.id)
                    section == "grades" -> {
                        LaunchedEffect(section) { viewModel.notlariYukle() }
                        NotDefteriSection(course, viewModel)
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

// ── Hub: gradyan başlık bloğu + sıradaki ders + devam durumu + araç ızgarası ──
// FEAT-B-MODERN — Figma "B · Ders Detayı" (19:2), açık tema. C-alternatifin (koyu, tek
// sütun satır listesi) yerine geçti: üstte köşegen gradyanlı "hero" blok + altında beyaz
// zeminde 2 sütunlu araç ızgarası. Kart çağrılarının SIRASI ve `onOpen` callback'leri
// DEĞİŞMEDİ (görev kapsamı: yalnız görünüm); `CoursewareViewModel`'e yeni alan EKLENMEDİ.
// Bilinçli sapmalar: (1) Figma'da öğretmen adı+baş harf rozeti ve "3. sınıf/Zorunlu/5 AKTS"
// pil'leri var — `MyCourseDto` bu alanları taşımıyor, yeni bir API çağrısı bu görevin
// kapsamı dışı → hepsi atlandı, hero alt satırında yalnız kod+fakülte+bölüm gösteriliyor.
// (2) Figma'nın 6 kartlık sabit ızgarasındaki "Ders sohbeti" kartı atlandı — bu hub'da ona
// karşılık gelen bir `onOpen` hedefi (ders odası sohbeti) hiç yok, icat edilmedi.
// (3) Devamsızlık kartındaki "sınırı aşmadan N ders daha kaçırabilirsin"/"sınır %30" satırı
// atlandı — bu veri (kişi başına sınır/kalan hak) hub'a hiç taşınmıyor (ayrı bir uçtan
// AttendanceScreen'de geliyor, bkz. CURRENT_STATE Blok 2); yeni ağ çağrısı kapsam dışı.
@Composable
private fun CourseHub(course: MyCourseDto, viewModel: CoursewareViewModel, onOpen: (String) -> Unit) {
    val slotCount = course.schedule.orEmpty().size
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // Gradyan "hero" blok — yalnız alt köşeler yuvarlak, kenardan kenara (Figma: 142°,
        // #6A5AE0 → #4B39C4 = primary → BrandDeep, mevcut marka tokenlarıyla birebir).
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, BrandDeep)))
                .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 46.dp),
        ) {
            Text(
                course.name, fontSize = 27.sp, fontWeight = FontWeight.Bold,
                color = Color.White, letterSpacing = (-0.7).sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "${course.code.uppercase()} · ${course.facultyName} · ${course.departmentName}",
                fontSize = 13.sp, color = Color.White.copy(alpha = 0.85f),
            )
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            // "Sıradaki ders" hero'nun alt kenarına biniyor — `Modifier.offset` ile (negatif
            // `padding` Compose'da IllegalArgumentException fırlatır, kullanılamaz). offset
            // yalnız ÇİZİMİ kaydırdığı için Column akışı bannerin ORİJİNAL yüksekliğini
            // rezerve etmeye devam ediyor → altında ekstra bir boşluk kalıyor; bu boşluk
            // tam da kaydırma miktarı kadar olduğundan aşağıdaki Spacer BİLEREK kaldırıldı
            // (doğal boşluk zaten onun yerini tutuyor) — piksel-mükemmel değil ama kaza yok.
            sonrakiOturum(course.schedule.orEmpty())?.let { (slot, etiket) ->
                SonrakiDersBanner(etiket, slot, Modifier.offset(y = (-22).dp)) { onOpen("live") }
            }

            // "Devam durumu" — yalnız öğrenci, ve yalnız mevcut `attendanceSummary` metni
            // "N/M katıldın" biçimindeyse (öğretmende bu metin farklı bir cümle kurar, o yüzden
            // regex eşleşmezse kart hiç gösterilmez — sessizce yanlış sayı üretmemek için).
            if (!viewModel.canManage) {
                parseKatilim(viewModel.attendanceSummary)?.let { (n, t) ->
                    DevamDurumuKarti(n, t) { onOpen("attendance") }
                    Spacer(Modifier.height(14.dp))
                }
            }

            Text(
                "DERS ARAÇLARI", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
            // Figma'nın 2 sütunlu araç ızgarası — burada TÜM mevcut kartlara genellendi (spec
            // yalnız 6 kart gösteriyordu, buradaki 10 aksiyonun hiçbiri kaldırılmadı). Renkler
            // dört konteyner tokeninden (Brand/Teal/Coral/Amber) cyclik atanıyor; Materyaller/
            // Ödevler/Yoklama/Not defteri/Çalışma odası Figma'daki BİREBİR renklerini koruyor.
            val kartlar = listOf<@Composable () -> Unit>(
                {
                    HubCard(
                        Icons.Filled.VideoCall, "Canlı ders",
                        if (viewModel.canManage) "Başlat · yoklama" else "Devam eden dersi gör",
                        CoralContainer,
                    ) { onOpen("live") }
                },
                {
                    HubCard(Icons.Filled.Schedule, "Ders saatleri", if (slotCount > 0) "$slotCount oturum" else "Girilmemiş", BrandContainer) { onOpen("schedule") }
                },
                {
                    HubCard(Icons.Filled.Description, "Materyaller", "${viewModel.materials.size} materyal", BrandContainer) { onOpen("materials") }
                },
                {
                    HubCard(Icons.Filled.Assignment, "Ödevler", "${viewModel.assignments.size} ödev", CoralContainer) { onOpen("assignments") }
                },
                {
                    HubCard(Icons.Filled.QrCode2, "Yoklama", viewModel.attendanceSummary ?: "Yoklama", TealContainer) { onOpen("attendance") }
                },
                {
                    // Blok 8 — kalıcı çalışma odası. Rozet LiveKit'in katılımcı listesinden geliyor
                    // (presence DEĞİL: "uygulaması açık" ile "şu an odada oturuyor" farklı şeyler).
                    HubCard(
                        Icons.Filled.Groups, "Çalışma odası",
                        when (val n = viewModel.calisanSayisi) {
                            null -> "Birlikte çalış · kayıt yok"
                            0 -> "Şu an boş · ilk giren sen ol"
                            else -> "$n kişi çalışıyor"
                        },
                        BrandContainer,
                    ) { onOpen("study") }
                },
                {
                    // Blok 9 — not defteri. Öğrencide ORTALAMA, öğretmende "kaç ödev okundu" değil
                    // ders ortalaması gösterilmiyor: sınıf ortalaması tek bir sayıya indirgenince
                    // öğretmen için yanıltıcı oluyor (bir kişi 0 alınca tablo yalan söylüyor).
                    HubCard(
                        Icons.Filled.Grade, "Not defteri",
                        if (viewModel.canManage) "Ödev notları · ortalamalar"
                        else viewModel.kendiNotlarim?.ortalama?.let { "Ortalaman: %${fmtNot(it)}" }
                            ?: "Notlarını gör",
                        AmberContainer,
                    ) { onOpen("grades") }
                },
                {
                    // Blok 10 — materyalden çalışma sorusu. Öğretmende onay kapısı, öğrencide çözme.
                    HubCard(
                        Icons.Filled.Quiz, "Çalışma soruları",
                        if (viewModel.canManage) "Materyalden hazırlat · onayla" else "Kendini sına",
                        AmberContainer,
                    ) { onOpen("quiz") }
                },
                {
                    // F28 — ders arşivi: materyaller + hocanın onayladığı canlı ders kayıtları.
                    // "Kaçırdığın dersi sor" ifadesi bilinçli: özelliğin ne işe yaradığını
                    // "arşiv" kelimesinden çok daha iyi anlatıyor.
                    HubCard(
                        Icons.Filled.AutoAwesome, "Ders arşivi",
                        "Kaçırdığın dersi sor", BrandContainer,
                    ) { onOpen("arsiv") }
                },
                {
                    // Blok 7 — anonim değerlendirme. Öğrencide "değerlendirdim mi", öğretmende
                    // katılım sayısı; eşik altındaysa sonuç GÖSTERİLMEZ (bkz. DegerlendirmeSection).
                    HubCard(
                        Icons.Filled.StarRate, "Ders değerlendirme",
                        if (viewModel.canManage) {
                            viewModel.degerlendirmeOzeti?.let { "${it.adet} değerlendirme" } ?: "Sonuçları gör"
                        } else if (viewModel.degerlendirdim) "Değerlendirdin ✓" else "Anonim, 1 dakika",
                        TealContainer,
                    ) { onOpen("review") }
                },
            )
            kartlar.chunked(2).forEach { satir ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    satir.forEach { kart -> Box(Modifier.weight(1f)) { kart() } }
                    if (satir.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

/** FEAT-B-MODERN — beyaz "sıradaki ders" kartı, hero'nun alt kenarına biniyor. `course.schedule`'dan
 * bugünden ileriye en yakın oturumu bulur; ders programsızsa (`sonrakiOturum` null) hiç çizilmez. */
@Composable
private fun SonrakiDersBanner(etiket: String, slot: ScheduleSlotDto, modifier: Modifier = Modifier, onKatil: () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .shadow(elevation = 10.dp, shape = RoundedCornerShape(22.dp), clip = false)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(BrandContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.VideoCall, contentDescription = null, tint = Brand, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Sıradaki ders", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(
                "$etiket ${slot.startTime.take(5)}-${slot.endTime.take(5)}" +
                    (slot.classroom?.let { " · $it" } ?: ""),
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .shadow(elevation = 6.dp, shape = RoundedCornerShape(14.dp), clip = false)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, BrandDeep)))
                .clickable(onClick = onKatil)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text("Katıl", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

/** FEAT-B-MODERN — öğrenciye özel "devamsızlık durumu" kartı: yüzde rozeti + ince ilerleme
 * çubuğu. `attendanceSummary`'nin "N/M katıldın" biçimindeki metninden (bkz. `parseKatilim`)
 * türetiliyor, yeni istek yok. Önceki donut (`YuzdeHalkasi`) yerine spec'teki lineer çubuk. */
@Composable
private fun DevamDurumuKarti(katilinan: Int, toplam: Int, onClick: () -> Unit) {
    val yuzde = if (toplam > 0) katilinan * 100f / toplam else 0f
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(elevation = 8.dp, shape = RoundedCornerShape(22.dp), clip = false)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Devamsızlık durumu", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(2.dp))
                Text("$katilinan/$toplam oturuma katıldın", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(
                Modifier.clip(RoundedCornerShape(14.dp)).background(TealContainer)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text("%${yuzde.toInt()}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Teal)
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                Modifier.fillMaxWidth(fraction = (yuzde / 100f).coerceIn(0f, 1f)).fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp)).background(Teal),
            )
        }
    }
}

/** FEAT-FIGMA-C — ince halka/donut (Canvas). Not defteri ortalaması ve devam yüzdesi
 * ikisinde de kullanılıyor; proje genelinde ilk donut bileşeni, tek yerde tanımlı. */
@Composable
private fun YuzdeHalkasi(
    yuzde: Float,
    boyut: androidx.compose.ui.unit.Dp,
    kalinlik: androidx.compose.ui.unit.Dp,
    renk: Color,
    icerik: @Composable () -> Unit,
) {
    val izRengi = MaterialTheme.colorScheme.surfaceVariant
    Box(Modifier.size(boyut), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val strokePx = kalinlik.toPx()
            drawArc(
                color = izRengi, startAngle = -90f, sweepAngle = 360f, useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            drawArc(
                color = renk, startAngle = -90f, sweepAngle = 360f * yuzde.coerceIn(0f, 1f), useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
        icerik()
    }
}

/** Bugünden başlayarak (dahil) 7 gün ileriye bakar, saati henüz geçmemiş en yakın oturumu
 * döndürür. Ders programsızsa ya da saat biçimi bozuksa `null` — banner hiç gösterilmez. */
private fun sonrakiOturum(slots: List<ScheduleSlotDto>): Pair<ScheduleSlotDto, String>? {
    if (slots.isEmpty()) return null
    val simdi = LocalDateTime.now()
    val bugunGun = simdi.dayOfWeek.value - 1 // ISO: Pazartesi=1 -> 0
    val simdiSaat = simdi.toLocalTime()
    for (fark in 0..6) {
        val hedefGun = (bugunGun + fark) % 7
        val oGunkuler = slots.filter { it.dayOfWeek == hedefGun }.sortedBy { it.startTime }
        for (slot in oGunkuler) {
            val baslangic = runCatching { LocalTime.parse(slot.startTime.take(5)) }.getOrNull() ?: continue
            if (fark > 0 || baslangic.isAfter(simdiSaat)) {
                val etiket = when (fark) { 0 -> "Bugün"; 1 -> "Yarın"; else -> GUN_ADLARI[hedefGun] }
                return slot to etiket
            }
        }
    }
    return null
}

/** "3/5 katıldın" -> (3,5). Öğretmen tarafındaki farklı metinlerle (örn. "5 yoklama")
 * eşleşmez — bilerek: yanlış sayıyı yüzdeye çevirmektense kartı hiç göstermemeyi seçtik. */
private fun parseKatilim(ozet: String?): Pair<Int, Int>? {
    if (ozet == null) return null
    val m = Regex("""^(\d+)/(\d+)\s""").find(ozet) ?: return null
    val n = m.groupValues[1].toIntOrNull() ?: return null
    val t = m.groupValues[2].toIntOrNull() ?: return null
    if (t <= 0) return null
    return n to t
}

/** Bilinen 4 konteyner tokeninden (BrandContainer/TealContainer/CoralContainer/AmberContainer)
 * ikon rengi için koyu eşleniğini döndürür. `HubCard`'ın çağrıldığı yerlerdeki `accent` artık
 * ikon rengi DEĞİL konteyner (açık zemin) rengi — bilinmeyen bir renk gelirse `Brand`'e düşer. */
private fun konteynerIkonTonu(konteyner: Color): Color = when (konteyner) {
    BrandContainer -> Brand
    TealContainer -> Teal
    CoralContainer -> Coral
    AmberContainer -> HandRaiseAmber
    else -> Brand
}

@Composable
private fun HubCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    // FEAT-B-MODERN — Figma "B · Ders Detayı" (19:2) araç ızgarası: kare-imsi beyaz kart +
    // renkli-zeminli (radius 14) ikon rozeti + başlık/alt-metin, chevron YOK (ızgara kartları
    // WhatsApp/iOS uygulama-karosu gibi tüm yüzeyiyle tıklanabilir). `accent` artık ikonun
    // KENDİ rengi değil, ikon rozetinin AÇIK ZEMİN rengi (`BrandContainer` vb.) — koyu ikon
    // tonu `konteynerIkonTonu` ile eşleniyor. Önceki "sayı rozeti" ayrımı (`sayiRozetiAyikla`)
    // kaldırıldı: Figma'da alt-metin tek parça ("3 dosya" gibi), ayrı bir çip değil.
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(20.dp), clip = false)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = konteynerIkonTonu(accent), modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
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
private fun NotDefteriSection(course: MyCourseDto, viewModel: CoursewareViewModel) {
    if (viewModel.notYukleniyor && viewModel.notOzeti == null && viewModel.kendiNotlarim == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (viewModel.canManage) OgretmenNotTablosu(viewModel) else OgrenciNotKarti(course, viewModel)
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

// FEAT-B-MODERN — 2026-08-24: tasarım yönü C (koyu) → B (Modern, açık) değişti; bu kart
// Figma "B · Not Defteri" (64:533) spesifikasyonuna göre yeniden çizildi (ring rengi amber→mor
// marka rengi, ödev satırlarına kart kenarlığı, rozet boyutları). Yapı/veri kaynağı aynı kaldı.
// Öğretmen tablosu (OgretmenNotTablosu, üstte) zaten `MaterialTheme.colorScheme.*` tokenlarını
// kullanıyor — Figma'da bu görünüm hiç çizilmedi, o yüzden burada DOKUNULMADI (spesifikasyon gereği).
@Composable
private fun OgrenciNotKarti(course: MyCourseDto, viewModel: CoursewareViewModel) {
    val kart = viewModel.kendiNotlarim
    if (kart == null || kart.odevler.isEmpty()) {
        EmptyHint(Icons.Filled.Grade, "Bu derste henuz odev yok.")
        return
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Not Defterim", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text("${course.name} (${course.code})", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
        }
        // Ortalama kartı — ortalanmış mor (marka) halka + büyük sayı. FEAT-B-MODERN.
        item {
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                    .padding(vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // FEAT-B-MODERN — halka rengi amber'dan marka moru (primary = Brand #6A5AE0)'na
                // çevrildi; arka iz rengi zaten YuzdeHalkasi içinde surfaceVariant (açık gri).
                YuzdeHalkasi(
                    yuzde = ((kart.ortalama ?: 0.0) / 100.0).toFloat(),
                    boyut = 120.dp, kalinlik = 10.dp, renk = MaterialTheme.colorScheme.primary,
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            kart.ortalama?.let { fmtNot(it) } ?: "—",
                            fontSize = 32.sp, fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "/100", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 2.dp, bottom = 5.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Ağırlıklı ortalaman", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // Sayilmayanlari ACIKCA yaziyoruz: okunmamis odev ortalamayi dusurmuyor,
                // ogrenci "neden bu kadar" diye sormadan cevabi gorsun.
                val sayilmayan = buildString {
                    if (kart.bekleyen > 0) append("${kart.bekleyen} okunmayı bekliyor")
                    if (kart.teslimEtmedi > 0) {
                        if (isNotEmpty()) append(" · ")
                        append("${kart.teslimEtmedi} teslim edilmedi")
                    }
                }
                if (sayilmayan.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(sayilmayan, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Text(
                "ÖDEVLER", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        items(kart.odevler, key = { it.assignmentId }) { o ->
            // FEAT-B-MODERN — satır artık beyaz kart + ince kenarlık (spec: bg=surface,
            // border≈outlineVariant, radius 15, padding 15/13); önceki sürüm `background`
            // tonunu kullanıyordu → sayfa zeminiyle aynı renk olup kart hiç ayrışmıyordu.
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(15.dp))
                    .padding(horizontal = 15.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(o.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        when {
                            o.grade != null -> "Ağırlık ${fmtNot(o.weight)}"
                            o.teslimEtti -> "Teslim edildi · henüz okunmadı"
                            else -> "Teslim edilmedi"
                        },
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    o.feedback?.let {
                        Text("Geri bildirim: $it", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (o.grade != null) {
                    // FEAT-B-MODERN — rozet metni 12sp→13sp Bold (spec).
                    Box(
                        Modifier.clip(RoundedCornerShape(11.dp)).background(HandRaiseAmber.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text("${fmtNot(o.grade)}/${fmtNot(o.maxPoints)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = HandRaiseAmber)
                    }
                } else {
                    // FEAT-B-MODERN — "Bekliyor" ağırlığı Bold→Medium (spec: nötr-gri, soluk).
                    Box(
                        Modifier.clip(RoundedCornerShape(11.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text("Bekliyor", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(2.dp))
            Text(
                "Notlandırılmamış ödevler ortalamaya girmiyor.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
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
