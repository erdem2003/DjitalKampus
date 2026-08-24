package com.bitirmeprojesi.universitynet.ui.home.admin.dersler

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.data.network.dto.CourseDto
import com.bitirmeprojesi.universitynet.data.network.dto.DepartmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.ScheduleSlotDto
import com.bitirmeprojesi.universitynet.ui.common.Avatar
import com.bitirmeprojesi.universitynet.ui.courses.CourseScheduleViewModel
import com.bitirmeprojesi.universitynet.ui.courses.ScheduleSlotCreateDialog
import com.bitirmeprojesi.universitynet.ui.courses.gunAdi
import com.bitirmeprojesi.universitynet.ui.courses.saat
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminCoral
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminIndigo
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminTeal
import com.bitirmeprojesi.universitynet.ui.home.admin.common.ConfirmDialog
import com.bitirmeprojesi.universitynet.ui.home.admin.common.EntityCard
import com.bitirmeprojesi.universitynet.ui.home.admin.common.PanelTopBar
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SectionEmpty
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SectionError
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SectionLoading
import com.bitirmeprojesi.universitynet.ui.theme.Brand
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep

/**
 * Dersler sekmesi — iki seviye: ders listesi ↔ seçili ders detayı (öğretmen/öğrenci atama).
 */
@Composable
fun CoursesScreen(viewModel: CoursesViewModel = hiltViewModel()) {
    // Sekmeye her girişte taze: Fakülteler sekmesinde eklenen bölüm burada anında görünsün
    // (eskiden bunun için aksiyon başına elle reload gerekiyordu).
    LaunchedEffect(Unit) { viewModel.loadCourses(); viewModel.loadDepartments() }

    val course = viewModel.selectedCourse

    if (course == null) {
        CourseList(viewModel)
    } else {
        BackHandler { viewModel.backToCourses() }
        CourseDetail(viewModel)
    }
}

// ── Ders listesi ─────────────────────────────────────────────────────────────
// FEAT-B-MODERN — Figma node "B · Admin Dersler" (onaylanan tasarım): büyük başlık + sağda
// gradyanlı (Brand→BrandDeep) "+" butonu, pill (radius 20) bölüm filtre çipleri, gölgeli
// avatar-rozetli ders satırları + soluk chevron. Yalnız LİSTE görünümü; ders detayı
// (öğretmen/öğrenci atama, CourseDetail) Figma'da karşılığı olmadığı için DOKUNULMADI.
@Composable
private fun CourseList(viewModel: CoursesViewModel) {
    var showCreate by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    // FEAT-B-MODERN — bölüm süzgeci yalnız ekranda tutuluyor (ViewModel'e yeni alan eklenmedi):
    // `courses` zaten TAM liste, süzme burada yapılıyor (Keşfet/Pazar'daki "süzme mobilde" deseni).
    var seciliBolum by remember { mutableStateOf<String?>(null) }

    val filteredCourses = remember(viewModel.courses, seciliBolum) {
        if (seciliBolum == null) viewModel.courses else viewModel.courses.filter { it.departmentId == seciliBolum }
    }

    Column(Modifier.fillMaxSize()) {
        // FEAT-B-MODERN — eski PanelTopBar yerine Figma'nın başlık + "+" düzeni; ekleme tetiği
        // AYNI kaldı (bölümleri tazele + oluşturma diyaloğunu aç). Ayrı bir FAB'a gerek kalmadığı
        // için alt-sağ ExtendedFloatingActionButton kaldırıldı (iki "ekle" affordance'ı olmasın).
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Dersler",
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            // FEAT-B-MODERN — düz `primary` zemin yerine Figma'daki köşegen marka gradyanı
            // (Brand→BrandDeep, NotificationsScreen'deki "İçerik oluştur" düğmesiyle aynı desen).
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(Brand, BrandDeep)))
                    .clickable { viewModel.loadDepartments(); showCreate = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Ders ekle", tint = MaterialTheme.colorScheme.onPrimary)
            }
        }

        // FEAT-B-MODERN — bölüm filtre çipleri: "Tümü" + departments (gerçek ad, kısaltma icat edilmedi).
        if (viewModel.departments.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    DepartmentChip(etiket = "Tümü", secili = seciliBolum == null) { seciliBolum = null }
                }
                items(viewModel.departments, key = { it.id }) { d ->
                    DepartmentChip(etiket = d.name, secili = seciliBolum == d.id) {
                        seciliBolum = if (seciliBolum == d.id) null else d.id
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Box(Modifier.fillMaxSize()) {
            when {
                viewModel.isLoading && viewModel.courses.isEmpty() -> SectionLoading()
                viewModel.errorMessage != null && viewModel.courses.isEmpty() ->
                    SectionError(viewModel.errorMessage!!) { viewModel.loadCourses() }
                viewModel.courses.isEmpty() ->
                    SectionEmpty(Icons.Outlined.Inbox, "Henüz ders yok.\nEklemek için + butonuna dokun.")
                filteredCourses.isEmpty() ->
                    SectionEmpty(Icons.Outlined.Inbox, "Bu bölümde ders yok.")
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    items(filteredCourses, key = { it.id }) { c ->
                        CourseRow(
                            course = c,
                            // FEAT-B-MODERN — VERİ SAPMASI: Figma satırında "CS101 · Evrim Güler ·
                            // 42 öğrenci" görünüyor ama CourseDto'da öğretmen adı/öğrenci sayısı
                            // YOK — yalnız bir derse TIKLANINCA (openCourse→loadMembers) tek tek
                            // çekiliyor. Tüm dersler için toplu bir uç olmadığından her satır
                            // başına ayrı istek atmak (N+1) liste=ucuz/detay=pahalı mimarisini
                            // bozardı. Bunun yerine zaten yüklü `departments` state'i kullanılıyor.
                            subtitle = "${c.code} · ${viewModel.departmentLabel(c.departmentId)}",
                            onClick = { viewModel.openCourse(c) },
                            onLongClick = { deleteTarget = c.id to "${c.code} ${c.name}" },
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateCourseDialog(
            departments = viewModel.departments,
            departmentLabel = viewModel::departmentLabel,
            onConfirm = { deptId, code, name ->
                viewModel.createCourse(deptId, code, name)
                showCreate = false
            },
            onDismiss = { showCreate = false },
        )
    }

    deleteTarget?.let { (id, label) ->
        ConfirmDialog(
            title = "Dersi sil",
            text = "\"$label\" silinsin mi? Atamalar ve kayıtlar da silinir.",
            onConfirm = { viewModel.deleteCourse(id); deleteTarget = null },
            onDismiss = { deleteTarget = null },
        )
    }
}

/**
 * FEAT-B-MODERN — bölüm filtre çipi. Figma tam pill (radius 20) + kenarlıksız gölge istiyor;
 * Material3 `FilterChip`in kenarlığı hafif gölgeyle birlikte kullanılamadığı için MarketScreen'in
 * `PazarCip`iyle AYNI desene (elle `Surface` + `shadowElevation`, kenarlık yok) geçildi —
 * tutarlılık için.
 */
@Composable
private fun DepartmentChip(etiket: String, secili: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (secili) Brand else MaterialTheme.colorScheme.surface,
        contentColor = if (secili) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        shadowElevation = if (secili) 0.dp else 3.dp,
    ) {
        Text(
            etiket,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            fontSize = 12.sp,
            fontWeight = if (secili) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

/**
 * FEAT-B-MODERN — ders satırı: sol avatar-rozet (ders kodunun baş harfi) + ad/alt-metin + chevron.
 * Kenarlıksız beyaz kart + hafif gölge (Figma: `0px 2px 8px rgba(41,33,89,0.05)`, radius 16) —
 * NotificationsScreen'deki satır gölgesiyle AYNI desen (elle `shadow()`, ton daha hafif). Silme
 * aksiyonu Figma satırında görünür bir kontrol olarak yok (yalnız chevron var); mevcut silme
 * özelliğini kaybetmemek için ikinci bir buton eklemek yerine UZUN BASMA'ya taşındı (Android'de
 * yerleşik bir desen — kısa dokunuş=aç, uzun basış=sil).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CourseRow(course: CourseDto, subtitle: String, onClick: () -> Unit, onLongClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(16.dp),
                ambientColor = Color(0x0D292159),
                spotColor = Color(0x0D292159),
            )
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // FEAT-B-MODERN — paylaşımlı Avatar bileşeni DEĞİŞTİRİLMEDİ; zaten var olan `shape`
        // parametresiyle (varsayılan CircleShape) Figma'nın köşeli-yuvarlak rozetine yaklaşıldı.
        // Bileşen tek baş harf alıyor (`name.take(1)`) → "CS"/"MA" gibi iki harfli rozet
        // istense de Avatar.kt'ye dokunulmadığı için tek harfle kalıyor (kabul edilebilir sapma).
        Avatar(avatarMediaId = null, name = course.code, size = 46.dp, shape = RoundedCornerShape(14.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(course.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        // FEAT-B-MODERN — Figma'da soluk gri (#C0C0CC) chevron; renk sabiti YAZILMADI,
        // tema tonu alpha ile soluklaştırıldı.
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        )
    }
}

// ── Ders detayı (atamalar) ───────────────────────────────────────────────────
@Composable
private fun CourseDetail(viewModel: CoursesViewModel) {
    val course = viewModel.selectedCourse!!
    var showTeacherPicker by remember { mutableStateOf(false) }
    var showStudentPicker by remember { mutableStateOf(false) }

    val teacherById = viewModel.allTeachers.associateBy { it.id }
    val studentById = viewModel.allStudents.associateBy { it.id }
    val assignedTeacherIds = viewModel.courseTeachers.map { it.teacherId }.toSet()
    val enrolledStudentIds = viewModel.courseStudents.map { it.studentId }.toSet()

    Column(Modifier.fillMaxSize()) {
        PanelTopBar(title = "${course.code} · ${course.name}", subtitle = "Ders detayı", onBack = { viewModel.backToCourses() })

        viewModel.errorMessage?.let { msg ->
            Text(
                msg,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        // Toplu ekleme sonucu ("3 eklendi, 1 zaten ekliydi") — dokununca kapanır.
        viewModel.bulkResultMessage?.let { msg ->
            Text(
                msg,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clickable { viewModel.consumeBulkResult() }
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            // Ders saatleri (academic course_schedule — öğretmen tarafındakiyle AYNI uçlar)
            AdminCourseSchedule(course.id)

            Spacer(Modifier.height(20.dp))

            // Öğretmenler
            SectionRow("Öğretmenler", "Öğretmen ekle") { showTeacherPicker = true }
            Spacer(Modifier.height(8.dp))
            if (viewModel.courseTeachers.isEmpty()) {
                EmptyLine("Bu derse henüz öğretmen atanmadı.")
            } else {
                viewModel.courseTeachers.forEach { t ->
                    MemberRow(
                        title = teacherById[t.teacherId]?.fullName ?: "Öğretmen",
                        subtitle = teacherById[t.teacherId]?.email,
                        accent = AdminTeal,
                        onRemove = { viewModel.unassignTeacher(t.teacherId) },
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(20.dp))

            // Öğrenciler
            SectionRow("Öğrenciler", "Öğrenci ekle") { showStudentPicker = true }
            Spacer(Modifier.height(8.dp))
            if (viewModel.courseStudents.isEmpty()) {
                EmptyLine("Bu derse henüz öğrenci kaydedilmedi.")
            } else {
                viewModel.courseStudents.forEach { s ->
                    MemberRow(
                        title = studentById[s.studentId]?.fullName ?: "Öğrenci",
                        subtitle = studentById[s.studentId]?.email,
                        accent = AdminIndigo,
                        onRemove = { viewModel.unenrollStudent(s.studentId) },
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    if (showTeacherPicker) {
        UserMultiPickerDialog(
            title = "Öğretmen ekle",
            candidates = viewModel.allTeachers.filter { it.id !in assignedTeacherIds },
            profileByUserId = viewModel.profileByUserId,
            faculties = viewModel.faculties,
            departments = viewModel.departments,
            showClassFilter = false,             // öğretmende sınıf kavramı yok
            isWorking = viewModel.isBulkWorking,
            onConfirm = { ids -> viewModel.bulkAssignTeachers(ids) { showTeacherPicker = false } },
            onDismiss = { showTeacherPicker = false },
        )
    }
    if (showStudentPicker) {
        UserMultiPickerDialog(
            title = "Öğrenci ekle",
            candidates = viewModel.allStudents.filter { it.id !in enrolledStudentIds },
            profileByUserId = viewModel.profileByUserId,
            faculties = viewModel.faculties,
            departments = viewModel.departments,
            showClassFilter = true,
            isWorking = viewModel.isBulkWorking,
            onConfirm = { ids -> viewModel.bulkEnrollStudents(ids) { showStudentPicker = false } },
            onDismiss = { showStudentPicker = false },
        )
    }
}

/**
 * Ders saatleri — admin ders detayının ilk bölümü. Öğretmen tarafıyla AYNI ViewModel ve aynı
 * ekleme diyaloğu kullanılır (ui.courses); burada yalnız yerleşim admin paneline uyarlanır:
 * kaydırılan sütunun içinde olduğu için FAB değil "Saat ekle" satır düğmesi var.
 */
@Composable
private fun AdminCourseSchedule(courseId: String, viewModel: CourseScheduleViewModel = hiltViewModel()) {
    LaunchedEffect(courseId) { viewModel.start(courseId) }
    var showAdd by remember { mutableStateOf(false) }
    var duzenlenen by remember { mutableStateOf<ScheduleSlotDto?>(null) }

    SectionRow("Ders saatleri", "Saat ekle") { showAdd = true }
    Spacer(Modifier.height(8.dp))

    viewModel.error?.let { msg ->
        Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
    }

    if (viewModel.slots.isEmpty()) {
        EmptyLine("Bu dersin haftalık saati girilmemiş.")
    } else {
        viewModel.slots.forEach { s ->
            EntityCard(
                icon = Icons.Outlined.Schedule,
                accent = AdminIndigo,
                title = "${gunAdi(s.dayOfWeek)} · ${saat(s.startTime)} – ${saat(s.endTime)}",
                subtitle = s.classroom?.takeIf { it.isNotBlank() },
                trailing = {
                    Row {
                        IconButton(onClick = { duzenlenen = s }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Düzenle", tint = AdminTeal)
                        }
                        IconButton(onClick = { viewModel.deleteSlot(s.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Sil", tint = AdminCoral)
                        }
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showAdd) {
        ScheduleSlotCreateDialog(
            isWorking = viewModel.isWorking,
            onConfirm = { gun, bas, bit, derslik -> viewModel.addSlot(gun, bas, bit, derslik) { showAdd = false } },
            onDismiss = { showAdd = false },
        )
    }

    duzenlenen?.let { s ->
        ScheduleSlotCreateDialog(
            isWorking = viewModel.isWorking,
            onConfirm = { gun, bas, bit, derslik ->
                viewModel.updateSlot(s.id, gun, bas, bit, derslik) { duzenlenen = null }
            },
            onDismiss = { duzenlenen = null },
            mevcut = s,
        )
    }
}

@Composable
private fun SectionRow(title: String, action: String, onAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun EmptyLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun MemberRow(title: String, subtitle: String?, accent: androidx.compose.ui.graphics.Color, onRemove: () -> Unit) {
    EntityCard(
        icon = Icons.Outlined.Person,
        accent = accent,
        title = title,
        subtitle = subtitle,
        trailing = {
            IconButton(onClick = onRemove) {
                Icon(Icons.Outlined.PersonRemove, contentDescription = "Çıkar", tint = AdminCoral)
            }
        },
    )
}

// ── Diyaloglar ───────────────────────────────────────────────────────────────
@Composable
private fun CreateCourseDialog(
    departments: List<DepartmentDto>,
    departmentLabel: (String) -> String,
    onConfirm: (departmentId: String, code: String, name: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var deptId by remember { mutableStateOf(departments.firstOrNull()?.id ?: "") }
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    val valid = deptId.isNotBlank() && code.isNotBlank() && name.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yeni ders") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (departments.isEmpty()) {
                    Text(
                        "Önce Yapı sekmesinden bir bölüm oluştur.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Text("Bölüm", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Box {
                        OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (deptId.isBlank()) "Bölüm seç" else departmentLabel(deptId))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            departments.forEach { d ->
                                DropdownMenuItem(text = { Text(d.name) }, onClick = { deptId = d.id; menuOpen = false })
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = code, onValueChange = { code = it },
                        label = { Text("Ders kodu (örn. CS101)") }, singleLine = true,
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        label = { Text("Ders adı") }, singleLine = true,
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onConfirm(deptId, code.trim(), name.trim()) }) { Text("Oluştur") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

// NOT: eski tekli `UserPickerDialog` kaldırıldı — yerine süzgeçli + çoklu seçimli
// `UserMultiPickerDialog` geçti (tek kişi eklemek isteyen tek kutu işaretler).
