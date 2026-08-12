package com.bitirmeprojesi.universitynet.ui.home.admin.dersler

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitirmeprojesi.universitynet.data.network.dto.DepartmentDto
import com.bitirmeprojesi.universitynet.data.network.dto.DirectoryProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.FacultyDto
import com.bitirmeprojesi.universitynet.data.network.dto.UserDto

/**
 * Derse TOPLU kullanıcı ekleme diyaloğu (öğrenci ve öğretmen için aynı bileşen).
 *
 * Süzgeç zinciri: fakülte → bölüm (seçili fakülteye göre daralır) → sınıf (yalnız öğrencide) → isim araması.
 * Süzme tamamen MOBİLDE yapılır: veri küçük (okul çapında kullanıcı listesi) ve zaten iki uçtan
 * (identity ad/rol + academic bölüm/sınıf) çekilip user_id ile birleşiyor.
 *
 * Bölüm/sınıf bilgisi academic PROFİLİNDEN gelir; profili olmayan kullanıcı "—" görünür ve
 * bölüm/sınıf süzgeci uygulandığında elenir (bilerek: hedeflenen gruba ait olduğu bilinmiyor).
 */
@Composable
fun UserMultiPickerDialog(
    title: String,
    candidates: List<UserDto>,                       // zaten ekli olanlar ÇAĞIRAN tarafından ayıklanmış
    profileByUserId: Map<String, DirectoryProfileDto>,
    faculties: List<FacultyDto>,
    departments: List<DepartmentDto>,
    showClassFilter: Boolean,                        // öğrencide true, öğretmende false
    isWorking: Boolean,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var facultyId by remember { mutableStateOf<String?>(null) }
    var departmentId by remember { mutableStateOf<String?>(null) }
    var classYear by remember { mutableStateOf<Int?>(null) }
    var query by remember { mutableStateOf("") }
    val secili = remember { mutableListOf<String>().toMutableStateList() }

    // Fakülte değişince eski bölüm seçimi geçersiz kalabilir → temizle.
    val bolumSecenekleri = departments.filter { facultyId == null || it.facultyId == facultyId }

    val suzulmus = candidates.filter { u ->
        val p = profileByUserId[u.id]
        val fakulteUyar = facultyId == null || p?.facultyId == facultyId
        val bolumUyar = departmentId == null || p?.departmentId == departmentId
        val sinifUyar = classYear == null || p?.classYear == classYear
        val isimUyar = query.isBlank() || u.fullName.contains(query, ignoreCase = true)
        fakulteUyar && bolumUyar && sinifUyar && isimUyar
    }
    val hepsiSecili = suzulmus.isNotEmpty() && suzulmus.all { it.id in secili }

    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        title = { Text(title) },
        text = {
            Column {
                // ── Süzgeçler ──
                Secici(
                    etiket = "Fakülte",
                    secilenAd = faculties.firstOrNull { it.id == facultyId }?.name,
                    secenekler = faculties.map { it.id to it.name },
                    onSec = { id -> facultyId = id; departmentId = null },
                )
                Spacer(Modifier.height(6.dp))
                Secici(
                    etiket = "Bölüm",
                    secilenAd = bolumSecenekleri.firstOrNull { it.id == departmentId }?.name,
                    secenekler = bolumSecenekleri.map { it.id to it.name },
                    onSec = { id -> departmentId = id },
                )

                if (showClassFilter) {
                    Spacer(Modifier.height(8.dp))
                    Text("Sınıf", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = classYear == null, onClick = { classYear = null }, label = { Text("Tümü", fontSize = 12.sp) })
                        (1..4).forEach { y ->
                            FilterChip(
                                selected = classYear == y,
                                onClick = { classYear = if (classYear == y) null else y },
                                label = { Text("$y", fontSize = 12.sp) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    label = { Text("İsimle ara") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )

                // ── Tümünü seç / seçim sayacı ──
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(
                        checked = hepsiSecili,
                        enabled = suzulmus.isNotEmpty(),
                        onCheckedChange = { isaretle ->
                            // "Tümü" yalnız SÜZÜLMÜŞ listeyi kapsar; başka süzgeçteki seçimler korunur.
                            if (isaretle) suzulmus.forEach { if (it.id !in secili) secili.add(it.id) }
                            else suzulmus.forEach { secili.remove(it.id) }
                        },
                    )
                    Text(
                        "Tümünü seç (${suzulmus.size})",
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                    )
                    if (secili.isNotEmpty()) {
                        Text("${secili.size} seçili", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                    }
                }

                // ── Liste ──
                if (suzulmus.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            if (candidates.isEmpty()) "Eklenecek kimse kalmadı." else "Bu süzgece uyan kimse yok.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        items(suzulmus, key = { it.id }) { u ->
                            val p = profileByUserId[u.id]
                            KullaniciSatiri(
                                ad = u.fullName,
                                altBilgi = listOfNotNull(
                                    p?.departmentName,
                                    p?.classYear?.let { "$it. sınıf" },
                                ).joinToString(" · ").ifBlank { u.email },
                                secili = u.id in secili,
                                onToggle = { if (u.id in secili) secili.remove(u.id) else secili.add(u.id) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = secili.isNotEmpty() && !isWorking, onClick = { onConfirm(secili.toList()) }) {
                if (isWorking) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.width(18.dp).height(18.dp))
                else Text("Ekle (${secili.size})")
            }
        },
        dismissButton = { TextButton(enabled = !isWorking, onClick = onDismiss) { Text("Vazgeç") } },
    )
}

@Composable
private fun KullaniciSatiri(ad: String, altBilgi: String, secili: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = secili, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f)) {
            Text(ad, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(altBilgi, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "Tümü" seçeneği olan basit açılır liste (null = süzgeç yok). */
@Composable
private fun Secici(
    etiket: String,
    secilenAd: String?,
    secenekler: List<Pair<String, String>>,
    onSec: (String?) -> Unit,
) {
    var acik by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { acik = true }, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
            Text("$etiket: ${secilenAd ?: "Tümü"}", modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = acik, onDismissRequest = { acik = false }) {
            DropdownMenuItem(text = { Text("Tümü") }, onClick = { onSec(null); acik = false })
            secenekler.forEach { (id, ad) ->
                DropdownMenuItem(text = { Text(ad) }, onClick = { onSec(id); acik = false })
            }
        }
    }
}
