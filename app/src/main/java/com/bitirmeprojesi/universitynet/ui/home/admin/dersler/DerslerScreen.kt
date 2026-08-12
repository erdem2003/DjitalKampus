package com.bitirmeprojesi.universitynet.ui.home.admin.dersler

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.data.network.dto.DepartmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.ScheduleSlotDto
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

/**
 * Dersler sekmesi — iki seviye: ders listesi ↔ seçili ders detayı (öğretmen/öğrenci atama).
 */
@Composable
fun DerslerScreen(viewModel: DerslerViewModel = hiltViewModel()) {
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
@Composable
private fun CourseList(viewModel: DerslerViewModel) {
    var showCreate by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    Column(Modifier.fillMaxSize()) {
        PanelTopBar(title = "Dersler", subtitle = "Ders oluştur, öğretmen/öğrenci ata")

        Box(Modifier.fillMaxSize()) {
            when {
                viewModel.isLoading && viewModel.courses.isEmpty() -> SectionLoading()
                viewModel.errorMessage != null && viewModel.courses.isEmpty() ->
                    SectionError(viewModel.errorMessage!!) { viewModel.loadCourses() }
                viewModel.courses.isEmpty() ->
                    SectionEmpty(Icons.Outlined.Inbox, "Henüz ders yok.\nEklemek için + butonuna dokun.")
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(viewModel.courses, key = { it.id }) { c ->
                        EntityCard(
                            icon = Icons.AutoMirrored.Outlined.MenuBook,
                            accent = AdminIndigo,
                            title = "${c.code} · ${c.name}",
                            subtitle = viewModel.departmentLabel(c.departmentId),
                            onClick = { viewModel.openCourse(c) },
                            trailing = {
                                IconButton(onClick = { deleteTarget = c.id to "${c.code} ${c.name}" }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Sil", tint = AdminCoral)
                                }
                            },
                        )
                    }
                }
            }

            ExtendedFloatingActionButton(
                onClick = { viewModel.loadDepartments(); showCreate = true },   // bölümleri tazele (başka sekmede eklenmiş olabilir)
                containerColor = AdminIndigo,
                contentColor = Color.White,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Ders ekle") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            )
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

// ── Ders detayı (atamalar) ───────────────────────────────────────────────────
@Composable
private fun CourseDetail(viewModel: DerslerViewModel) {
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
