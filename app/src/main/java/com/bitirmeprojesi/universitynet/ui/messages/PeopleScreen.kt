package com.bitirmeprojesi.universitynet.ui.messages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitirmeprojesi.universitynet.data.network.dto.UserDto
import com.bitirmeprojesi.universitynet.ui.common.Avatar
import com.bitirmeprojesi.universitynet.ui.common.ProfileSheet


/**
 * "Keşfet" sekmesi (öğrenci "Arkadaşlar" / öğretmen "Rehber") — tüm okulu bölüm ve role göre keşfet.
 * Kişiye dokun → DM aç-veya-getir → onOpenChat() ile kabuk Sohbetler sekmesine geçer.
 * Kaynak: identity rehberi (ad/rol) + academic rehberi (bölüm) VM'de birleşir; admin listeye girmez.
 *
 * FEAT-B-MODERN — Figma "B · Keşfet" (node 69:2, açık tema). Yön "C — Alternatif" (koyu)
 * tasarımdan "B — Modern" (açık)'a değişti. Farklar: (1) üst bar artık düz beyaz zemin (önceden
 * genel arkaplanla aynıydı, ayrı bir blok değildi); (2) rol çipleri artık ince kenarlıklı/dolu
 * Surface tabanlı (radius 10), önceden M3 FilterChip'in varsayılan görünümüydü; (3) bölüm
 * seçici artık pill biçimli özel bir açılır buton + düz `DropdownMenu` (önceden
 * `ExposedDropdownMenuBox` + etiketli `OutlinedTextField` kutusuydu); (4) kişi satırları artık
 * kendi gölgeli beyaz kartı + sağda ayrı bir "sohbet başlat" ikon butonu ile çiziliyor (önceden
 * satırın tamamı tek büyük tıklama alanıydı, ayrı bir aksiyon ikonu yoktu). VM bağlantıları
 * (peopleQuery/roleFilter/departmentFilter/filteredPeople/openDmWith/openProfile/…) DOKUNULMADAN
 * aynen korundu — `MessagesViewModel`'e HİÇ dokunulmadı.
 *
 * Bilinçli sapma: Figma satır altyazısında öğrencide "Rol · Bölüm · N. sınıf" örneği var ama
 * `MessagesViewModel.profileByUserId` (sınıf bilgisini taşıyan `DirectoryProfileDto.classYear`)
 * PRIVATE ve dışarı bir okuma fonksiyonu yok; VM'e dokunmama kuralı gereği sınıf eklenmedi,
 * "Rol · Bölüm" biçimi (spesifikasyonun öğretmen örneğiyle birebir) korundu.
 */
@Composable
fun PeopleScreen(
    title: String,
    viewModel: MessagesViewModel,
    onOpenChat: () -> Unit,
) {
    // Sekmeye her girişte rehber tazelenir (yeni kayıtlı kişiler / değişen bölümler görünsün).
    LaunchedEffect(Unit) { viewModel.loadDirectory() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Üst bar — düz beyaz zemin (Figma: başlık + arama + filtreler hepsi bu blokta).
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 14.dp),
        ) {
            Text(
                title,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(Modifier.size(16.dp))

            OutlinedTextField(
                value = viewModel.peopleQuery,
                onValueChange = viewModel::onPeopleQueryChange,
                placeholder = {
                    Text(
                        "İsimle ara",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.outline,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.size(10.dp))

            // Rol çipleri: Herkes / Öğrenciler / Öğretmenler
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RoleChip("Herkes", viewModel.roleFilter == null) { viewModel.onRoleFilterChange(null) }
                RoleChip("Öğrenciler", viewModel.roleFilter == "student") { viewModel.onRoleFilterChange("student") }
                RoleChip("Öğretmenler", viewModel.roleFilter == "teacher") { viewModel.onRoleFilterChange("teacher") }
            }

            // Bölüm filtresi (açılır pill) — yalnız bölüm varsa göster.
            if (viewModel.departmentOptions.isNotEmpty()) {
                Spacer(Modifier.size(10.dp))
                DepartmentDropdown(
                    options = viewModel.departmentOptions,
                    selectedId = viewModel.departmentFilter,
                    onSelect = viewModel::onDepartmentFilterChange,
                )
            }
        }

        Box(Modifier.fillMaxSize()) {
            val people = viewModel.filteredPeople
            when {
                viewModel.peopleLoading && viewModel.people.isEmpty() ->
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.Center))

                viewModel.peopleError != null && viewModel.people.isEmpty() ->
                    CenterText(viewModel.peopleError!!, MaterialTheme.colorScheme.error)

                people.isEmpty() ->
                    CenterIconText("Bu filtreye uygun kişi yok.")

                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(people, key = { it.id }) { u ->
                        PersonRow(
                            user = u,
                            department = viewModel.departmentName(u.id),
                            enabled = !viewModel.openingDm,
                            online = viewModel.isUserOnline(u.id),
                            // Avatara dokun → kişi kartı; satıra/mesaj butonuna dokun → doğrudan DM (eski davranış korunur)
                            onAvatarClick = { viewModel.openProfile(u.id, u.fullName, u.role, u.avatarMediaId) },
                        ) { viewModel.openDmWith(u, onOpenChat) }
                    }
                }
            }
        }
    }

    // Kişi kartı — avatara dokununca açılır. Karttaki "Mesaj gönder" DM'i açıp
    // Sohbetler sekmesine geçirir (onOpenChat kabuktan gelir).
    val profil = viewModel.selectedProfile
    if (profil != null) {
        val ogretmen = viewModel.selectedTeacher      // öğretmen değilse null → o satırlar çizilmez
        val ogrenci = viewModel.selectedStudent
        ProfileSheet(
            fullName = profil.fullName,
            role = profil.role,
            avatarMediaId = profil.avatarMediaId,
            department = ogretmen?.departmentName ?: ogrenci?.departmentName ?: viewModel.profileDepartment(profil.id),
            online = viewModel.isUserOnline(profil.id),
            loading = viewModel.profileLoading,
            title = ogretmen?.title,
            bio = ogretmen?.bio,
            officeHours = ogretmen?.officeHours,
            officeRoom = ogretmen?.officeRoom,
            faculty = ogrenci?.facultyName,
            classYear = ogrenci?.classYear,
            onMessage = {
                viewModel.closeProfile()
                viewModel.openDmWithId(profil.id) { onOpenChat() }
            },
            onDismiss = viewModel::closeProfile,
        )
    }
}

/** Rol çipi — seçiliyse dolu mor zemin + beyaz metin, değilse ince kenarlıklı beyaz + gri metin (Figma: radius 10). */
@Composable
private fun RoleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 0.dp,
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Bölüm açılır seçici — ince kenarlıklı pill buton + düz `DropdownMenu` (Figma: "Bölüm: {ad}" + ok ikonu). */
@Composable
private fun DepartmentDropdown(
    options: List<Pair<String, String>>,   // (id, ad)
    selectedId: String?,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedId }?.second ?: "Tümü"

    Box {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = 0.dp,
        ) {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Bölüm: $selectedLabel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.size(4.dp))
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Tüm bölümler") },
                onClick = { onSelect(null); expanded = false },
            )
            options.forEach { (id, name) ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = { onSelect(id); expanded = false },
                )
            }
        }
    }
}

/** Kişi satırı — beyaz gölgeli kart, solda avatar (+çevrimiçi noktası), sağda sohbet başlat butonu. */
@Composable
private fun PersonRow(
    user: UserDto,
    department: String?,
    enabled: Boolean,
    online: Boolean = false,
    onAvatarClick: () -> Unit = {},
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(elevation = 3.dp, shape = RoundedCornerShape(15.dp), clip = false)
            .clip(RoundedCornerShape(15.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(enabled = enabled) { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.clickable(enabled = enabled) { onAvatarClick() }) {
            Avatar(user.avatarMediaId, user.fullName, size = 44.dp)
            if (online) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(13.dp)
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(7.dp))
                        .padding(2.dp)
                        .background(Color(0xFF22C55E), RoundedCornerShape(5.dp)),
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(user.fullName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            // Alt satır: "Öğrenci · Bilgisayar Mühendisliği" (bölüm yoksa yalnız rol).
            Text(
                roleTr(user.role) + (department?.let { " · $it" } ?: ""),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.size(8.dp))
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
        ) {
            Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = "Sohbet başlat",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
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
        Icon(Icons.Outlined.PersonSearch, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
        Spacer(Modifier.size(12.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)

    }
}

private fun roleTr(role: String): String = when (role) {
    "student" -> "Öğrenci"
    "teacher" -> "Öğretmen"
    "admin" -> "Admin"
    else -> role
}
