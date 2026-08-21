package com.bitirmeprojesi.universitynet.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.bitirmeprojesi.universitynet.data.network.dto.CreateFeedItemRequest
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * İçerik oluştur (öğretmen/admin) — tür seçici + başlık/içerik + hedefleme (rol/sınıf çipleri) +
 * ankette seçenekler / etkinlikte yer & tarih. Tema renkleriyle sade, tutarlı form.
 */
@Composable
fun CreateFeedContent(viewModel: HomeViewModel, onClose: () -> Unit) {
    // ── İçerik ömrü (0005) ───────────────────────────────────────────────────
    // İki AYRI karar: tarih "ne zaman akıştan düşsün", anahtar "düşünce tamamen silinsin mi".
    // Silme geri alınamaz olduğu için varsayılan KAPALI; tarih yoksa anahtar da anlamsız.
    var expiresIso by remember { mutableStateOf<String?>(null) }
    var autoDelete by remember { mutableStateOf(false) }

    var type by remember { mutableStateOf("announcement") }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    val roles = remember { mutableStateListOf<String>() }        // boş = herkes
    val classes = remember { mutableStateListOf<Int>() }         // boş = tüm sınıflar
    val options = remember { mutableStateListOf("", "") }        // anket seçenekleri
    var location by remember { mutableStateOf("") }
    var startIso by remember { mutableStateOf<String?>(null) }
    var endIso by remember { mutableStateOf<String?>(null) }
    var facultyId by remember { mutableStateOf<String?>(null) }      // null = tüm fakülteler
    var departmentId by remember { mutableStateOf<String?>(null) }   // null = seçili fakültenin tümü

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.selectImage(uri)
    }

    val validOptions = options.map { it.trim() }.filter { it.isNotBlank() }
    val canSubmit = title.isNotBlank() &&
        (type != "poll" || validOptions.size >= 2) &&
        (type != "event" || startIso != null) &&
        !viewModel.isPosting

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri") }
            Text("İçerik oluştur", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        }

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SectionLabel("Tür")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TypeChip("Duyuru", type == "announcement") { type = "announcement" }
                TypeChip("Anket", type == "poll") { type = "poll" }
                TypeChip("Etkinlik", type == "event") { type = "event" }
            }

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = title, onValueChange = { title = it },
                label = { Text("Başlık") }, singleLine = true,
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
            )

            if (type != "poll") {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = body, onValueChange = { body = it },
                    label = { Text(if (type == "event") "Açıklama (opsiyonel)" else "İçerik") },
                    shape = RoundedCornerShape(14.dp), minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (type == "poll") {
                Spacer(Modifier.height(14.dp))
                SectionLabel("Seçenekler")
                options.forEachIndexed { i, value ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = value, onValueChange = { options[i] = it },
                            placeholder = { Text("Seçenek ${i + 1}") }, singleLine = true,
                            shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f),
                        )
                        if (options.size > 2) {
                            IconButton(onClick = { options.removeAt(i) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Kaldır", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                OutlinedButton(onClick = { options.add("") }, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Seçenek ekle")
                }
            }

            if (type == "event") {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = location, onValueChange = { location = it },
                    label = { Text("Yer (opsiyonel)") }, singleLine = true,
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                DateTimeField("Başlangıç", startIso) { startIso = it }
                Spacer(Modifier.height(8.dp))
                DateTimeField("Bitiş (opsiyonel)", endIso) { endIso = it }
            }

            Spacer(Modifier.height(16.dp))
            SectionLabel("Kimler görsün? (boş = herkes)")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MultiChip("Öğrenciler", roles.contains("student")) { toggle(roles, "student") }
                MultiChip("Öğretmenler", roles.contains("teacher")) { toggle(roles, "teacher") }
            }

            Spacer(Modifier.height(10.dp))
            SectionLabel("Sınıflar (boş = tümü)")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..4).forEach { c -> MultiChip("$c. sınıf", classes.contains(c)) { toggle(classes, c) } }
            }

            // ── Fakülte → Bölüm hedeflemesi (opsiyonel) ──────────────────────────
            Spacer(Modifier.height(14.dp))
            SectionLabel("Hedef birim (boş = tüm okul)")
            val selectedFaculty = viewModel.faculties.firstOrNull { it.id == facultyId }
            PickerButton(
                text = selectedFaculty?.name ?: "Tüm fakülteler",
                options = listOf(null to "Tüm fakülteler") + viewModel.faculties.map { it.id to it.name },
                onPick = { picked -> facultyId = picked; departmentId = null },   // fakülte değişince bölümü sıfırla
            )
            if (facultyId != null) {
                Spacer(Modifier.height(8.dp))
                val facultyDepts = viewModel.departments.filter { it.facultyId == facultyId }
                val selectedDept = facultyDepts.firstOrNull { it.id == departmentId }
                PickerButton(
                    text = selectedDept?.name ?: "Tüm bölümler",
                    options = listOf(null to "Tüm bölümler") + facultyDepts.map { it.id to it.name },
                    onPick = { picked -> departmentId = picked },
                )
            }

            // ── Görsel (opsiyonel) ───────────────────────────────────────────────
            Spacer(Modifier.height(14.dp))
            SectionLabel("Görsel (opsiyonel)")
            val image = viewModel.pendingImage
            if (image == null) {
                OutlinedButton(
                    onClick = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Görsel ekle")
                }
            } else {
                Box {
                    AsyncImage(
                        model = image,
                        contentDescription = "Seçilen görsel",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(14.dp)),
                    )
                    IconButton(
                        onClick = { viewModel.clearImage() },
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                            .size(30.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.5f)),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Görseli kaldır", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // ── Görünürlük süresi ────────────────────────────────────────────
            Spacer(Modifier.height(16.dp))
            Text("Görünürlük süresi", style = MaterialTheme.typography.labelMedium,
                 color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Boş bırakırsan süresiz kalır. Tarih verirsen o andan sonra akıştan düşer " +
                 "ama silinmez — yalnız admin arşivinde görünür.",
                 style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            DateTimeField("Son gösterim tarihi (opsiyonel)", expiresIso) { expiresIso = it }
            if (expiresIso != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("Süresi bitince tamamen sil", color = MaterialTheme.colorScheme.onSurface)
                        Text("Kayıt geri getirilemez — arşivde de kalmaz.",
                             style = MaterialTheme.typography.labelSmall,
                             color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = autoDelete, onCheckedChange = { autoDelete = it })
                }
                TextButton(onClick = { expiresIso = null; autoDelete = false }) {
                    Text("Süreyi kaldır")
                }
            }

            viewModel.error?.let { msg ->
                Spacer(Modifier.height(10.dp))
                Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    val req = CreateFeedItemRequest(
                        type = type,
                        title = title.trim(),
                        body = body.trim().ifBlank { null }.takeIf { type != "poll" },
                        targetRoles = roles.toList(),
                        targetClasses = classes.toList(),
                        pollOptions = if (type == "poll") validOptions else emptyList(),
                        eventLocation = location.trim().ifBlank { null }.takeIf { type == "event" },
                        eventStart = startIso.takeIf { type == "event" },
                        eventEnd = endIso.takeIf { type == "event" },
                        facultyId = facultyId,
                        departmentId = departmentId,
                        expiresAt = expiresIso,
                        // Tarih yoksa anahtar gönderilmez: sunucu bu birleşimi 422 ile reddediyor.
                        autoDelete = autoDelete && expiresIso != null,
                    )
                    viewModel.create(req, onDone = onClose)
                },
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                if (viewModel.isPosting) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                } else {
                    Text("Paylaş", fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ── Tarih + saat seçici (etkinlik) ────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimeField(label: String, value: String?, onPicked: (String) -> Unit) {
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var pickedDateMillis by remember { mutableStateOf<Long?>(null) }
    val dateState = rememberDatePickerState()
    val timeState = rememberTimePickerState(is24Hour = true)

    OutlinedButton(onClick = { showDate = true }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.Event, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(if (value != null) "$label: ${prettyDateTime(value)}" else "$label seç")
    }

    if (showDate) {
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = { pickedDateMillis = dateState.selectedDateMillis; showDate = false; showTime = true }) { Text("İleri") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("İptal") } },
        ) { DatePicker(state = dateState) }
    }

    if (showTime) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { showTime = false }) {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    TimePicker(state = timeState)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showTime = false }) { Text("İptal") }
                        TextButton(onClick = {
                            val millis = pickedDateMillis
                            if (millis != null) {
                                val date = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
                                val ldt = LocalDateTime.of(date.year, date.monthValue, date.dayOfMonth, timeState.hour, timeState.minute)
                                onPicked(ldt.toString())   // "2026-09-01T14:00" → backend datetime
                            }
                            showTime = false
                        }) { Text("Tamam") }
                    }
                }
            }
        }
    }
}

private val TR_MONTHS = arrayOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
private fun prettyDateTime(iso: String): String {
    if (iso.length < 16) return iso
    val d = iso.substring(8, 10).trimStart('0')
    val m = iso.substring(5, 7).toIntOrNull()?.let { TR_MONTHS.getOrNull(it - 1) } ?: ""
    return "$d $m ${iso.substring(11, 16)}"
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
}

@Composable
private fun TypeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = Color.White,
        ),
    )
}

/** Açılır seçici (fakülte/bölüm) — null = "tümü" seçeneği. options: (id? to görünen ad). */
@Composable
private fun PickerButton(text: String, options: List<Pair<String?, String>>, onPick: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Text(text)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (id, label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { onPick(id); open = false })
            }
        }
    }
}

@Composable
private fun MultiChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}

private fun <T> toggle(list: MutableList<T>, value: T) {
    if (list.contains(value)) list.remove(value) else list.add(value)
}
