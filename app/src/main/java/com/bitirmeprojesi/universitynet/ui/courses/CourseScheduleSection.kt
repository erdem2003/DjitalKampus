package com.bitirmeprojesi.universitynet.ui.courses

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.data.network.dto.ScheduleSlotDto

/**
 * Ders detayı → "Ders saatleri" bölümü. Öğretmen/admin oturum ekler-siler, öğrenci görür.
 * Program haftalık tekrar eder (tarih yok, sadece gün + saat) — bu yüzden takvim değil gün seçici var.
 */
@Composable
fun CourseScheduleSection(courseId: String, viewModel: CourseScheduleViewModel = hiltViewModel()) {
    LaunchedEffect(courseId) { viewModel.start(courseId) }
    var showAdd by remember { mutableStateOf(false) }
    var duzenlenen by remember { mutableStateOf<ScheduleSlotDto?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            viewModel.error?.let { msg ->
                Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::clearError) { Text("Kapat") }
                    }
                }
            }

            when {
                viewModel.isLoading && viewModel.slots.isEmpty() ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }

                viewModel.slots.isEmpty() ->
                    Column(
                        Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (viewModel.canManage) "Bu dersin saati girilmemiş.\nAşağıdan ekleyebilirsin."
                            else "Bu dersin saati henüz girilmemiş.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(viewModel.slots, key = { it.id }) { s ->
                        SlotCard(
                            slot = s,
                            canManage = viewModel.canManage,
                            onEdit = { duzenlenen = s },
                            onDelete = { viewModel.deleteSlot(s.id) },
                        )
                    }
                }
            }
        }

        if (viewModel.canManage) {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Ders saati") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            )
        }
    }

    if (showAdd) {
        ScheduleSlotCreateDialog(
            isWorking = viewModel.isWorking,
            onConfirm = { gun, bas, bit, derslik ->
                viewModel.addSlot(gun, bas, bit, derslik) { showAdd = false }
            },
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
private fun SlotCard(slot: ScheduleSlotDto, canManage: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface)
            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Gün rozeti
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(gunKisa(slot.dayOfWeek), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("${saat(slot.startTime)} – ${saat(slot.endTime)}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(
                slot.classroom?.takeIf { it.isNotBlank() } ?: gunAdi(slot.dayOfWeek),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (canManage) {
            IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Edit, contentDescription = "Düzenle", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}

// ── Oturum ekleme/düzenleme diyaloğu: gün çipleri + iki saat seçici + derslik ─
// Admin paneli (DerslerScreen) de bunu kullanıyor → private DEĞİL.
// mevcut != null ise DÜZENLEME kipi: alanlar o oturumun değerleriyle açılır.
@Composable
fun ScheduleSlotCreateDialog(
    isWorking: Boolean,
    onConfirm: (Int, String, String, String?) -> Unit,
    onDismiss: () -> Unit,
    mevcut: ScheduleSlotDto? = null,
) {
    var gun by remember { mutableStateOf(mevcut?.dayOfWeek ?: 0) }
    var bas by remember { mutableStateOf(mevcut?.startTime?.let { saat(it) }) }
    var bit by remember { mutableStateOf(mevcut?.endTime?.let { saat(it) }) }
    var derslik by remember { mutableStateOf(mevcut?.classroom.orEmpty()) }

    val gecerli = bas != null && bit != null && bit!! > bas!!

    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        title = { Text(if (mevcut != null) "Ders saatini düzenle" else "Ders saati ekle") },
        text = {
            Column {
                Text("Gün", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                // 7 gün tek satıra sığmaz → iki satır (Pzt..Per / Cum..Paz)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0..3).forEach { i -> GunCipi(i, gun) { gun = i } }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (4..6).forEach { i -> GunCipi(i, gun) { gun = i } }
                }

                Spacer(Modifier.height(14.dp))
                SaatSecici("Başlangıç", bas) { bas = it }
                Spacer(Modifier.height(8.dp))
                SaatSecici("Bitiş", bit) { bit = it }

                if (bas != null && bit != null && !gecerli) {
                    Spacer(Modifier.height(6.dp))
                    Text("Bitiş saati başlangıçtan sonra olmalı.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = derslik, onValueChange = { derslik = it },
                    label = { Text("Derslik (opsiyonel)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            // Düzenlemede derslik boşsa "" gider → backend dersliği TEMİZLER (null "dokunma" demek).
            TextButton(
                enabled = gecerli && !isWorking,
                onClick = { onConfirm(gun, bas!!, bit!!, if (mevcut != null) derslik else derslik.ifBlank { null }) },
            ) {
                if (isWorking) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                else Text(if (mevcut != null) "Kaydet" else "Ekle")
            }
        },
        dismissButton = { TextButton(enabled = !isWorking, onClick = onDismiss) { Text("Vazgeç") } },
    )
}

@Composable
private fun GunCipi(index: Int, secili: Int, onClick: () -> Unit) {
    FilterChip(selected = secili == index, onClick = onClick, label = { Text(gunKisa(index), fontSize = 12.sp) })
}

/** Saat seçer, "HH:mm" döndürür (backend'in beklediği biçim). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaatSecici(etiket: String, deger: String?, onPicked: (String) -> Unit) {
    var goster by remember { mutableStateOf(false) }
    val state = rememberTimePickerState(is24Hour = true)

    OutlinedButton(onClick = { goster = true }, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (deger != null) "$etiket: $deger" else "$etiket saati seç")
    }
    if (goster) {
        Dialog(onDismissRequest = { goster = false }) {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    TimePicker(state = state)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { goster = false }) { Text("İptal") }
                        TextButton(onClick = {
                            onPicked("%02d:%02d".format(state.hour, state.minute))
                            goster = false
                        }) { Text("Tamam") }
                    }
                }
            }
        }
    }
}
