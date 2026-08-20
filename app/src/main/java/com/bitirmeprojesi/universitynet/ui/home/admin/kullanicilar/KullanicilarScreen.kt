package com.bitirmeprojesi.universitynet.ui.home.admin.kullanicilar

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.data.network.dto.DepartmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.StudentProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.TeacherProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.UserDto
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminCoral
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminIndigo
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminTeal
import com.bitirmeprojesi.universitynet.ui.home.admin.common.EntityCard
import com.bitirmeprojesi.universitynet.ui.home.admin.common.PanelTopBar
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SectionEmpty
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SectionError
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SectionLoading
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SingleFieldDialog

/**
 * Kullanıcılar sekmesi — liste (rol filtreli) + öğrenci/öğretmen oluşturma (şifre kartı) + öğrenci no.
 */
@Composable
fun KullanicilarScreen(viewModel: KullanicilarViewModel = hiltViewModel()) {
    // Sekmeye her girişte taze kullanıcı listesi.
    LaunchedEffect(Unit) { viewModel.loadUsers() }

    var showCreate by remember { mutableStateOf(false) }
    var studentNumberTarget by remember { mutableStateOf<UserDto?>(null) }

    Column(Modifier.fillMaxSize()) {
        PanelTopBar(title = "Kullanıcılar", subtitle = "Öğrenci ve öğretmen hesapları")

        // Rol filtresi
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RoleChip("Tümü", viewModel.roleFilter == null) { viewModel.setFilter(null) }
            RoleChip("Öğrenci", viewModel.roleFilter == "student") { viewModel.setFilter("student") }
            RoleChip("Öğretmen", viewModel.roleFilter == "teacher") { viewModel.setFilter("teacher") }
        }

        // Arama: ad · e-posta · ÖĞRENCİ NUMARASI (süzme mobilde — bkz. ViewModel).
        OutlinedTextField(
            value = viewModel.query,
            onValueChange = viewModel::onQueryChange,
            placeholder = { Text("Ad, e-posta veya öğrenci no ara") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )

        // Öğrenci numarası artık zorunlu; eski kayıtlarda eksik olanlar SESSİZ kalmasın.
        val numarasiz = viewModel.numarasizOgrenciler
        if (numarasiz.isNotEmpty() && viewModel.query.isBlank()) {
            Surface(color = AdminCoral.copy(alpha = 0.15f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = AdminCoral,
                         modifier = Modifier.size(18.dp))
                    Text(
                        "  ${numarasiz.size} öğrencinin numarası yok — yoklama listesinde numarasız görünürler.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Hata bandı (yükleme dışı hatalar — örn. oluşturma başarısız)
        viewModel.errorMessage?.let { msg ->
            if (viewModel.users.isNotEmpty() || !viewModel.isLoading) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        msg,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }

        Box(Modifier.fillMaxSize()) {
            when {
                viewModel.isLoading && viewModel.users.isEmpty() -> SectionLoading()
                viewModel.errorMessage != null && viewModel.users.isEmpty() ->
                    SectionError(viewModel.errorMessage!!) { viewModel.loadUsers() }
                viewModel.users.isEmpty() ->
                    SectionEmpty(Icons.Outlined.Inbox, "Kullanıcı yok.\nOluşturmak için + butonuna dokun.")
                viewModel.filteredUsers.isEmpty() ->
                    SectionEmpty(Icons.Filled.Search, "\"${viewModel.query}\" ile eşleşen kullanıcı yok.")
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(viewModel.filteredUsers, key = { it.id }) { u ->
                        val numara = viewModel.numberFor(u.id)
                        EntityCard(
                            icon = if (u.role == "teacher") Icons.Outlined.School else Icons.Outlined.Person,
                            accent = if (u.role == "teacher") AdminTeal else AdminIndigo,
                            title = if (u.isBlocked) "${u.fullName} · ENGELLİ" else u.fullName,
                            // Öğrencide numara alt satırda: aynı adlı iki öğrenci ayırt edilebilsin.
                            // Numarası yoksa uyarı metni — sessizce boş bırakmak eksikliği gizlerdi.
                            subtitle = when {
                                u.role != "student" -> "${u.email} · ${roleTr(u.role)}"
                                numara != null -> "$numara · ${u.email}"
                                else -> "Numarası yok · ${u.email}"
                            },
                            onClick = { viewModel.openDetail(u) },      // detay kartı
                            trailing = if (u.role == "student") {
                                { IconButton(onClick = { studentNumberTarget = u }) { Icon(Icons.Outlined.Badge, contentDescription = "Öğrenci no", tint = AdminCoral) } }
                            } else null,
                        )
                    }
                }
            }

            FloatingActionButton(
                onClick = { viewModel.loadDepartments(); showCreate = true },   // bölümleri tazele
                containerColor = AdminIndigo,
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            ) { Icon(Icons.Filled.PersonAddAlt1, contentDescription = "Kullanıcı oluştur") }
        }
    }

    if (showCreate) {
        CreateUserDialog(
            departments = viewModel.departments,
            onConfirm = { fullName, email, role, password, studentNumber, departmentId, classYear ->
                viewModel.createUser(fullName, email, role, password, studentNumber, departmentId, classYear)
                showCreate = false
            },
            onDismiss = { showCreate = false },
        )
    }

    viewModel.createdCredentials?.let { cred ->
        CredentialsDialog(cred = cred, onDismiss = viewModel::dismissCredentials)
    }

    viewModel.detay?.let { d ->
        KullaniciDetayDialog(
            detay = d,
            numara = viewModel.numberFor(d.user.id),
            onBlockToggle = { viewModel.toggleBlock(d.user) },
            onDismiss = viewModel::closeDetail,
        )
    }

    studentNumberTarget?.let { student ->
        SingleFieldDialog(
            title = "Öğrenci no · ${student.fullName}",
            label = "Öğrenci numarası",
            confirmLabel = "Kaydet",
            onConfirm = { number -> viewModel.setStudentNumber(student.id, number) { studentNumberTarget = null } },
            onDismiss = { studentNumberTarget = null },
        )
    }
}

/**
 * Kullanıcı detay kartı — role göre AYRI alanlar.
 *
 * Ad/e-posta identity'nin, akademik alanlar academic'in verisi; ikisi burada birleşiyor
 * (gateway aggregation değil MOBİL aggregation — projedeki mevcut desen).
 */
@Composable
private fun KullaniciDetayDialog(
    detay: KullaniciDetay,
    numara: String?,
    onBlockToggle: () -> Unit,
    onDismiss: () -> Unit,
) {
    val u = detay.user
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(u.fullName) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                DetaySatiri("Rol", roleTr(u.role))
                DetaySatiri("E-posta", u.email)
                DetaySatiri("Hesap", if (u.isBlocked) "Engelli" else "Aktif")
                DetaySatiri("Kayıt", u.createdAt.take(10))

                when {
                    detay.yukleniyor -> {
                        Spacer(Modifier.height(12.dp))
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                    detay.ogrenci != null -> OgrenciDetayi(detay.ogrenci)
                    detay.ogretmen != null -> OgretmenDetayi(detay.ogretmen)
                    detay.profilYok && u.role != "admin" -> {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (u.role == "student")
                                "Akademik profili yok — öğrenci numarası ve bölümü atanmamış."
                            else "Akademik profili yok — öğretmen kendi bilgilerini Ayarlar'dan girer.",
                            style = MaterialTheme.typography.bodySmall, color = AdminCoral,
                        )
                    }
                }
                // Liste ile detay aynı numarayı göstermeli: liste toplu uçtan, detay tekil
                // uçtan besleniyor → ikisi ayrışırsa profil kaydı bozuk demektir.
                if (u.role == "student" && detay.ogrenci == null && numara != null) {
                    DetaySatiri("Öğrenci no", numara)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } },
        dismissButton = {
            // Admin kendini engellemeye çalışırsa backend 400 döner (panel kilitlenmesin).
            TextButton(onClick = { onBlockToggle(); onDismiss() }) {
                Icon(if (u.isBlocked) Icons.Outlined.LockOpen else Icons.Outlined.Block,
                     contentDescription = null, modifier = Modifier.size(18.dp))
                Text(if (u.isBlocked) "  Engeli kaldır" else "  Engelle")
            }
        },
    )
}

@Composable
private fun OgrenciDetayi(p: StudentProfileDto) {
    Spacer(Modifier.height(6.dp))
    DetaySatiri("Öğrenci no", p.studentNumber)
    DetaySatiri("Bölüm", p.departmentName ?: "—")
    DetaySatiri("Fakülte", p.facultyName ?: "—")
    DetaySatiri("Sınıf", p.classYear?.let { "$it. sınıf" } ?: "—")
    p.entryYear?.let { DetaySatiri("Kayıt yılı", "$it") }
}

@Composable
private fun OgretmenDetayi(p: TeacherProfileDto) {
    Spacer(Modifier.height(6.dp))
    DetaySatiri("Ünvan", p.title ?: "—")
    DetaySatiri("Bölüm", p.departmentName ?: "—")
    DetaySatiri("Fakülte", p.facultyName ?: "—")
    DetaySatiri("Ofis saati", p.officeHours ?: "—")
    DetaySatiri("Ofis", p.officeRoom ?: "—")
    p.bio?.takeIf { it.isNotBlank() }?.let { DetaySatiri("Hakkında", it) }
}

@Composable
private fun DetaySatiri(etiket: String, deger: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(etiket, style = MaterialTheme.typography.bodySmall,
             color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.4f))
        Text(deger, style = MaterialTheme.typography.bodyMedium,
             color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(0.6f))
    }
}

@Composable
private fun RoleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

// ── Kullanıcı oluşturma diyaloğu ─────────────────────────────────────────────
@Composable
private fun CreateUserDialog(
    departments: List<DepartmentDto>,
    onConfirm: (fullName: String, email: String, role: String, password: String, studentNumber: String?, departmentId: String?, classYear: Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("student") }
    var password by remember { mutableStateOf("") }
    var studentNumber by remember { mutableStateOf("") }
    var departmentId by remember { mutableStateOf<String?>(null) }
    var deptMenu by remember { mutableStateOf(false) }
    var classYear by remember { mutableStateOf<Int?>(null) }   // 1..4 sınıf (feed hedeflemesi)

    val baseValid = fullName.isNotBlank() && email.isNotBlank() && password.length >= 6
    // Öğrenci ise numara + bölüm + sınıf zorunlu (öğrenci sonradan değiştiremez).
    val studentValid = role != "student" || (studentNumber.isNotBlank() && departmentId != null && classYear != null)
    val valid = baseValid && studentValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kullanıcı oluştur") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = fullName, onValueChange = { fullName = it },
                    label = { Text("Ad soyad") }, singleLine = true,
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = email, onValueChange = { email = it },
                    label = { Text("E-posta") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Text("Rol", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    RoleChip("Öğrenci", role == "student") { role = "student" }
                    RoleChip("Öğretmen", role == "teacher") { role = "teacher" }
                }

                // Öğrenciye özel: öğrenci no + bölüm (oluştururken sabitlenir).
                if (role == "student") {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = studentNumber, onValueChange = { studentNumber = it },
                        label = { Text("Öğrenci numarası") }, singleLine = true,
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Bölüm", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (departments.isEmpty()) {
                        Text("Önce Fakülteler'den bölüm oluştur.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    } else {
                        Box {
                            OutlinedButton(onClick = { deptMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(departments.firstOrNull { it.id == departmentId }?.name ?: "Bölüm seç")
                            }
                            DropdownMenu(expanded = deptMenu, onDismissRequest = { deptMenu = false }) {
                                departments.forEach { d ->
                                    DropdownMenuItem(text = { Text(d.name) }, onClick = { departmentId = d.id; deptMenu = false })
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("Sınıf", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        (1..4).forEach { c ->
                            FilterChip(
                                selected = classYear == c,
                                onClick = { classYear = c },
                                label = { Text("$c. sınıf") },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    label = { Text("Şifre (en az 6)") }, singleLine = true,
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                    trailingIcon = { TextButton(onClick = { password = generatePassword() }) { Text("Üret") } },
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onConfirm(
                        fullName.trim(), email.trim(), role, password,
                        if (role == "student") studentNumber.trim() else null,
                        if (role == "student") departmentId else null,
                        if (role == "student") classYear else null,
                    )
                },
            ) { Text("Oluştur") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

// ── Oluşturulan kullanıcı kimlik bilgisi (şifre görünür) ─────────────────────
@Composable
private fun CredentialsDialog(cred: CreatedCredentials, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kullanıcı oluşturuldu") },
        text = {
            Column {
                Text("${cred.fullName} · ${roleTr(cred.role)}", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                CredRow("E-posta", cred.email) { clipboard.setText(AnnotatedString(cred.email)) }
                Spacer(Modifier.height(8.dp))
                CredRow("Şifre", cred.password) { clipboard.setText(AnnotatedString(cred.password)) }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Bu şifreyi kullanıcıya ilet — güvenlik için tekrar gösterilmez.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tamam") } },
    )
}

@Composable
private fun CredRow(label: String, value: String, onCopy: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontFamily = FontFamily.Monospace, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
        }
        IconButton(onClick = onCopy) { Icon(Icons.Outlined.ContentCopy, contentDescription = "Kopyala", tint = AdminIndigo) }
    }
}

private fun roleTr(role: String): String = when (role) {
    "student" -> "Öğrenci"
    "teacher" -> "Öğretmen"
    "admin" -> "Admin"
    else -> role
}

private fun generatePassword(): String {
    val chars = "abcdefghijkmnpqrstuvwxyz23456789"
    return (1..8).map { chars.random() }.joinToString("")
}
