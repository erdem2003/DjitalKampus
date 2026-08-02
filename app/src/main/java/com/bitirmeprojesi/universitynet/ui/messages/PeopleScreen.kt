package com.bitirmeprojesi.universitynet.ui.messages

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitirmeprojesi.universitynet.data.network.dto.UserDto

private val Brand = Color(0xFF6A5AE0)

/**
 * "Keşfet" sekmesi (öğrenci "Arkadaşlar" / öğretmen "Rehber") — tüm okulu bölüm ve role göre keşfet.
 * Kişiye dokun → DM aç-veya-getir → onOpenChat() ile kabuk Sohbetler sekmesine geçer.
 * Kaynak: identity rehberi (ad/rol) + academic rehberi (bölüm) VM'de birleşir; admin listeye girmez.
 */
@Composable
fun PeopleScreen(
    title: String,
    viewModel: MessagesViewModel,
    onOpenChat: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Text("Bölüm ve role göre kişi bul, sohbet başlat", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = viewModel::loadDirectory) {
                Icon(Icons.Filled.Refresh, contentDescription = "Yenile", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        OutlinedTextField(
            value = viewModel.peopleQuery,
            onValueChange = viewModel::onPeopleQueryChange,
            placeholder = { Text("İsimle ara…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        )

        // Rol çipleri: Herkes / Öğrenciler / Öğretmenler
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RoleChip("Herkes", viewModel.roleFilter == null) { viewModel.onRoleFilterChange(null) }
            RoleChip("Öğrenciler", viewModel.roleFilter == "student") { viewModel.onRoleFilterChange("student") }
            RoleChip("Öğretmenler", viewModel.roleFilter == "teacher") { viewModel.onRoleFilterChange("teacher") }
        }

        // Bölüm filtresi (açılır menü) — yalnız bölüm varsa göster.
        if (viewModel.departmentOptions.isNotEmpty()) {
            DepartmentDropdown(
                options = viewModel.departmentOptions,
                selectedId = viewModel.departmentFilter,
                onSelect = viewModel::onDepartmentFilterChange,
            )
        }

        Box(Modifier.fillMaxSize()) {
            val people = viewModel.filteredPeople
            when {
                viewModel.peopleLoading && viewModel.people.isEmpty() ->
                    CircularProgressIndicator(color = Brand, modifier = Modifier.align(Alignment.Center))

                viewModel.peopleError != null && viewModel.people.isEmpty() ->
                    CenterText(viewModel.peopleError!!, MaterialTheme.colorScheme.error)

                people.isEmpty() ->
                    CenterIconText("Bu filtreye uygun kişi yok.")

                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(people, key = { it.id }) { u ->
                        PersonRow(u, viewModel.departmentName(u.id), enabled = !viewModel.openingDm) {
                            viewModel.openDmWith(u, onOpenChat)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Brand.copy(alpha = 0.16f),
            selectedLabelColor = Brand,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DepartmentDropdown(
    options: List<Pair<String, String>>,   // (id, ad)
    selectedId: String?,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedId }?.second ?: "Tüm bölümler"

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text("Bölüm") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.menuAnchor().fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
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

@Composable
private fun PersonRow(user: UserDto, department: String?, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).background(Brand.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(user.fullName.take(1).uppercase().ifBlank { "?" }, color = Brand, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(user.fullName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            // Alt satır: "Öğrenci · Bilgisayar Mühendisliği" (bölüm yoksa yalnız rol).
            Text(
                roleTr(user.role) + (department?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
