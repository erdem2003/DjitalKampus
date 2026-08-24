package com.bitirmeprojesi.universitynet.ui.home.admin.kullanicilar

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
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
import com.bitirmeprojesi.universitynet.ui.common.Avatar
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminCoral
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminIndigo
import com.bitirmeprojesi.universitynet.ui.home.admin.common.PanelTopBar
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SectionEmpty
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SectionError
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SectionLoading
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SingleFieldDialog
import com.bitirmeprojesi.universitynet.ui.theme.Brand
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep
import com.bitirmeprojesi.universitynet.ui.theme.CoralContainer

// FEAT-B-MODERN — Figma (64:433) "engellenmiş kullanıcı" satırı: proje paletindeki
// `OnCoralContainer` (#5A1500, AdminUi/theme'de tanımlı) Figma'nın kullandığı #b23a17 ile
// örtüşmüyor; zemin (`CoralContainer` = #FFE0D6) mockup'la BİREBİR aynı olduğu için o
// KULLANILDI, yalnız metin tonu için burada YEREL bir sabit eklendi (paylaşımlı AdminUi.kt'ye
// dokunulmadı — yalnız bu ekranda geçerli).
private val BlockedRowBackground = Color(0xFFFFF1EE)
private val BlockedRowText = Color(0xFFB23A17)

/**
 * Kullanıcılar sekmesi — liste (rol filtreli) + öğrenci/öğretmen oluşturma (şifre kartı) + öğrenci no.
 */
@Composable
fun UsersScreen(viewModel: UsersViewModel = hiltViewModel()) {
    // Sekmeye her girişte taze kullanıcı listesi.
    LaunchedEffect(Unit) { viewModel.loadUsers() }

    var showCreate by remember { mutableStateOf(false) }
    var studentNumberTarget by remember { mutableStateOf<UserDto?>(null) }

    Column(Modifier.fillMaxSize()) {
        // FEAT-B-MODERN — "+ " butonu Figma'da üst satırda (FAB DEĞİL); PanelTopBar zaten bir
        // `actions` yuvası sunuyor (paylaşımlı bileşen yeniden yazılmadı, yuvası dolduruldu).
        // Figma (64:433): düz `primary` zemin yerine köşegen Brand→BrandDeep gradyan
        // (AdminHomeScreen başlık bloğuyla aynı `Brush.linearGradient` deseni).
        PanelTopBar(
            title = "Kullanıcılar",
            subtitle = "Öğrenci ve öğretmen hesapları",
            actions = {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(Brand, BrandDeep)))
                        .clickable { viewModel.loadDepartments(); showCreate = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = "Kullanıcı oluştur",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
        )

        // FEAT-B-MODERN — Figma: kenarlıklı kutu yerine beyaz zemin + yumuşak gölge (proje
        // genelindeki `0x14292159` gölge deseni, bkz. AdminHomeScreen/NotificationsScreen).
        // Odaklanınca ince `primary` kenarlık KALDI (görsel spec dışı ama odak göstergesi
        // erişilebilirlik için faydalı — bilinçli sapma).
        // Arama: ad · e-posta · ÖĞRENCİ NUMARASI (süzme mobilde — bkz. ViewModel).
        OutlinedTextField(
            value = viewModel.query,
            onValueChange = viewModel::onQueryChange,
            placeholder = { Text("İsim, e-posta veya numara ara", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = Color.Transparent,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .shadow(
                    elevation = 6.dp,
                    shape = RoundedCornerShape(14.dp),
                    ambientColor = Color(0x14292159),
                    spotColor = Color(0x14292159),
                ),
        )

        // FEAT-B-MODERN — 4 rol çipi (Tümü/Öğrenci/Öğretmen/Admin), hepsi kendi sayısıyla
        // AYNI ANDA görünür (bkz. ViewModel `roleCounts` — artık sunucuya gitmiyor).
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val counts = viewModel.roleCounts
            RoleCountChip("Tümü", viewModel.users.size, viewModel.roleFilter == null) { viewModel.setFilter(null) }
            RoleCountChip("Öğrenci", counts["student"] ?: 0, viewModel.roleFilter == "student") { viewModel.setFilter("student") }
            RoleCountChip("Öğretmen", counts["teacher"] ?: 0, viewModel.roleFilter == "teacher") { viewModel.setFilter("teacher") }
            RoleCountChip("Admin", counts["admin"] ?: 0, viewModel.roleFilter == "admin") { viewModel.setFilter("admin") }
        }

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
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    items(viewModel.filteredUsers, key = { it.id }) { u ->
                        val ogrenciProfil = viewModel.studentProfiles[u.id]
                        UserRow(
                            user = u,
                            numara = ogrenciProfil?.studentNumber,
                            departmentName = ogrenciProfil?.departmentName,
                            onClick = { viewModel.openDetail(u) },      // detay kartı — davranış AYNEN korundu
                            onEditNumber = { studentNumberTarget = u },
                        )
                    }
                }
            }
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
        UserDetailDialog(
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
private fun UserDetailDialog(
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
                DetailRow("Rol", roleLabel(u.role))
                DetailRow("E-posta", u.email)
                DetailRow("Hesap", if (u.isBlocked) "Engelli" else "Aktif")
                DetailRow("Kayıt", u.createdAt.take(10))

                when {
                    detay.yukleniyor -> {
                        Spacer(Modifier.height(12.dp))
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                    detay.ogrenci != null -> StudentDetail(detay.ogrenci)
                    detay.ogretmen != null -> TeacherDetail(detay.ogretmen)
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
                    DetailRow("Öğrenci no", numara)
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
private fun StudentDetail(p: StudentProfileDto) {
    Spacer(Modifier.height(6.dp))
    DetailRow("Öğrenci no", p.studentNumber)
    DetailRow("Bölüm", p.departmentName ?: "—")
    DetailRow("Fakülte", p.facultyName ?: "—")
    DetailRow("Sınıf", p.classYear?.let { "$it. sınıf" } ?: "—")
    p.entryYear?.let { DetailRow("Kayıt yılı", "$it") }
}

@Composable
private fun TeacherDetail(p: TeacherProfileDto) {
    Spacer(Modifier.height(6.dp))
    DetailRow("Ünvan", p.title ?: "—")
    DetailRow("Bölüm", p.departmentName ?: "—")
    DetailRow("Fakülte", p.facultyName ?: "—")
    DetailRow("Ofis saati", p.officeHours ?: "—")
    DetailRow("Ofis", p.officeRoom ?: "—")
    p.bio?.takeIf { it.isNotBlank() }?.let { DetailRow("Hakkında", it) }
}

@Composable
private fun DetailRow(etiket: String, deger: String) {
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

/**
 * FEAT-B-MODERN — Figma "Tümü 1248 / Öğrenci 1104 / …" çipi: etiket + sayı tek rozette.
 * Seçili: `primary` zemin + `onPrimary` metin (proje `primary` token'ı zaten Brand/#6a5ae0 ile
 * birebir — bkz. Theme.kt). Seçili değil: kenarlık YERİNE `surface` zemin + yumuşak gölge
 * (Figma: tam pill radius 20, önceki radius 10'dan büyütüldü).
 */
@Composable
private fun RoleCountChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val container = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .then(
                if (!selected) {
                    Modifier.shadow(
                        elevation = 6.dp,
                        shape = shape,
                        ambientColor = Color(0x14292159),
                        spotColor = Color(0x14292159),
                    )
                } else Modifier,
            )
            .clip(shape)
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$label $count", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = content)
    }
}

/** Rol/durum rozeti (rol adı ya da "Engelli"). `onClick` verilirse dokunulabilir (bkz. altta). */
@Composable
private fun RoleBadge(label: String, container: Color, content: Color, onClick: (() -> Unit)? = null) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(container)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = content)
    }
}

/**
 * Kullanıcı satırı — Figma "B · Admin Kullanıcılar" (64:433). Sol: paylaşımlı `Avatar`
 * (yeniden icat edilmedi). Orta: ad + role göre değişen alt metin. Sağ: rol rozeti.
 * Engellenmiş kullanıcıda satırın tamamı sıcak coral tona döner + rozet "Engelli" olur.
 *
 * FEAT-B-MODERN — Figma'da kenarlık YOK, yumuşak gölge var (proje genelindeki `0x14292159`
 * gölge deseni); `BorderStroke`/`error` renkleri kaldırıldı, engellenmiş satır artık dosyanın
 * başındaki `BlockedRowBackground`/`BlockedRowText` yerel sabitleriyle (Figma #fff1ee/#b23a17)
 * boyanıyor.
 */
@Composable
private fun UserRow(
    user: UserDto,
    numara: String?,
    departmentName: String?,
    onClick: () -> Unit,
    onEditNumber: () -> Unit,
) {
    val blocked = user.isBlocked
    val containerColor = if (blocked) BlockedRowBackground else MaterialTheme.colorScheme.surface
    val shape = RoundedCornerShape(16.dp)

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = shape,
                ambientColor = Color(0x14292159),
                spotColor = Color(0x14292159),
            ),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(avatarMediaId = user.avatarMediaId, name = user.fullName, size = 42.dp)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    user.fullName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (blocked) BlockedRowText else MaterialTheme.colorScheme.onSurface,
                )
                // FEAT-B-MODERN — öğretmende Figma "bölüm · oda" gösteriyor ama bu bilgi TOPLU
                // uçtan gelmiyor (yalnız openDetail'in tekil academic çağrısında); burada icat
                // etmek yerine zaten elde olan e-postayı gösteriyoruz (veri kaybı/ek ağ turu yok).
                val alt = when {
                    user.role == "student" && numara != null -> "$numara · ${departmentName ?: "Bölüm yok"}"
                    user.role == "student" -> "Numara atanmadı"
                    else -> user.email
                }
                Text(alt, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.size(8.dp))
            if (blocked) {
                RoleBadge("Engelli", CoralContainer, BlockedRowText)
            } else {
                // Öğrencide rozet aynı zamanda "numara ata/düzelt" kısayolu — Figma bu ekranda
                // ayrı bir düzenleme ikonu göstermiyor ama mevcut özelliği (numara atama)
                // sessizce kaldırmak yerine rozete taşındı; diğer rollerde yalnız etiket.
                RoleBadge(
                    label = roleLabel(user.role),
                    container = MaterialTheme.colorScheme.surfaceVariant,
                    content = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = if (user.role == "student") onEditNumber else null,
                )
            }
        }
    }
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
                Text("${cred.fullName} · ${roleLabel(cred.role)}", fontWeight = FontWeight.SemiBold)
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

private fun roleLabel(role: String): String = when (role) {
    "student" -> "Öğrenci"
    "teacher" -> "Öğretmen"
    "admin" -> "Admin"
    else -> role
}

private fun generatePassword(): String {
    val chars = "abcdefghijkmnpqrstuvwxyz23456789"
    return (1..8).map { chars.random() }.joinToString("")
}
