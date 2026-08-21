package com.bitirmeprojesi.universitynet.ui.messages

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitirmeprojesi.universitynet.data.network.dto.RoomMemberDto
import com.bitirmeprojesi.universitynet.ui.common.Avatar

private val Brand = Color(0xFF6A5AE0)

/**
 * Grup KURMA ekranı: ad + rehberden çoklu kişi seçimi.
 *
 * Kişi listesi Keşfet'in aynısıdır (VM'deki `people` + `peopleQuery` yeniden kullanılır) —
 * ayrı bir rehber çağrısı yapılmaz. Kurucu sunucuda otomatik "admin" üye olur, burada seçilmez.
 */
@Composable
fun GroupCreateScreen(viewModel: MessagesViewModel, onCreated: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = viewModel::cancelGroupCreate) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
            }
            Column(Modifier.weight(1f)) {
                Text("Yeni grup", fontSize = 22.sp, fontWeight = FontWeight.Bold,
                     color = MaterialTheme.colorScheme.onBackground)
                Text(
                    if (viewModel.groupPicked.isEmpty()) "Ad ver, kişileri seç"
                    else "${viewModel.groupPicked.size} kişi seçildi",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        OutlinedTextField(
            value = viewModel.groupName,
            onValueChange = viewModel::onGroupNameChange,
            label = { Text("Grup adı") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        )

        OutlinedTextField(
            value = viewModel.peopleQuery,
            onValueChange = viewModel::onPeopleQueryChange,
            placeholder = { Text("Kişi ara…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
        )

        Box(Modifier.weight(1f)) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(viewModel.filteredPeople, key = { it.id }) { u ->
                    val secili = u.id in viewModel.groupPicked
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                            .clickable { viewModel.toggleGroupPick(u.id) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = secili, onCheckedChange = { viewModel.toggleGroupPick(u.id) })
                        Avatar(u.avatarMediaId, u.fullName, size = 38.dp)
                        Spacer(Modifier.size(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(u.fullName, fontWeight = FontWeight.SemiBold,
                                 style = MaterialTheme.typography.bodyLarge,
                                 color = MaterialTheme.colorScheme.onSurface)
                            viewModel.departmentName(u.id)?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall,
                                     color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        viewModel.errorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error,
                 style = MaterialTheme.typography.bodySmall,
                 modifier = Modifier.padding(horizontal = 16.dp))
        }

        // Grup TEK KİŞİYLE de kurulabilir (sonradan üye eklenir) — bu yüzden yalnız ad zorunlu.
        Button(
            onClick = { viewModel.createGroup(onCreated) },
            enabled = viewModel.groupName.isNotBlank() && !viewModel.groupBusy,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) {
            if (viewModel.groupBusy) {
                CircularProgressIndicator(strokeWidth = 2.dp, color = Color.White,
                                          modifier = Modifier.size(18.dp))
            } else {
                Text("Grubu kur")
            }
        }
    }
}

/**
 * Oda üyeleri sayfası — sohbet başlığına dokununca açılır. İKİ oda türünde kullanılır:
 *   • grup → yönetici üye ekler/çıkarır, herkes gruptan ayrılabilir
 *   • DERS odası → yalnız LİSTE: üyeliği academic olayları yönetir (tek yazar kuralı).
 *     Ekleme/çıkarma/ayrılma uçları ders odasında zaten 403 döner; düğmeleri de göstermiyoruz.
 * Üye adları messaging'in users_read projeksiyonundan gelir (identity'ye çağrı yok).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupMembersSheet(viewModel: MessagesViewModel) {
    var eklemeAcik by remember { mutableStateOf(false) }
    var ayrilOnay by remember { mutableStateOf(false) }
    val grupMu = viewModel.isGroupRoom

    ModalBottomSheet(onDismissRequest = viewModel::closeMembers) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).heightIn(max = 520.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (grupMu) "Üyeler" else "Katılımcılar", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("${viewModel.members.size} kişi",
                         style = MaterialTheme.typography.bodySmall,
                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (grupMu && viewModel.amGroupAdmin) {
                    IconButton(onClick = { eklemeAcik = true }) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = "Üye ekle", tint = Brand)
                    }
                }
                if (grupMu) {
                    IconButton(onClick = { ayrilOnay = true }) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Gruptan ayrıl",
                             tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // Ortak boş saat (Blok 5): üye listesi zaten elde, ayrı kişi seçimi gerekmiyor.
            // Ders odasında da anlamlı ("bu dersin grubu ne zaman toplanabilir").
            OutlinedButton(
                onClick = { viewModel.ortakBoslukBul() },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Icon(Icons.Filled.EventAvailable, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Ortak boş saat bul")
            }

            LazyColumn(
                Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                items(viewModel.members, key = { it.userId }) { m ->
                    UyeSatiri(
                        member = m,
                        benMiyim = m.userId == viewModel.myUserId,
                        online = viewModel.isUserOnline(m.userId),
                        silinebilir = grupMu && viewModel.amGroupAdmin && m.userId != viewModel.myUserId,
                        onClick = { viewModel.openProfile(m.userId, m.fullName, null, m.avatarMediaId) },
                        onRemove = { viewModel.removeMember(m.userId) },
                    )
                }
            }
        }
    }

    if (eklemeAcik) {
        UyeEkleDialog(
            viewModel = viewModel,
            onDismiss = { eklemeAcik = false },
            onConfirm = { secilenler -> viewModel.addMembers(secilenler); eklemeAcik = false },
        )
    }

    if (ayrilOnay) {
        AlertDialog(
            onDismissRequest = { ayrilOnay = false },
            title = { Text("Gruptan ayrıl") },
            text = { Text("Bu gruptan ayrılmak istediğine emin misin? Mesajları artık göremezsin.") },
            confirmButton = {
                TextButton(onClick = { ayrilOnay = false; viewModel.leaveGroup() }) {
                    Text("Ayrıl", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { ayrilOnay = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun UyeSatiri(
    member: RoomMemberDto,
    benMiyim: Boolean,
    online: Boolean,
    silinebilir: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val ad = member.fullName ?: "Kullanıcı"
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Avatar(member.avatarMediaId, ad, size = 40.dp)
            if (online) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(12.dp)
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(6.dp))
                        .padding(2.dp)
                        .background(Color(0xFF22C55E), RoundedCornerShape(4.dp)),
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (benMiyim) "$ad (sen)" else ad, fontWeight = FontWeight.SemiBold,
                 style = MaterialTheme.typography.bodyLarge)
            // Grupta 'admin' = yönetici. Ders odasında rol academic olayından gelir (teacher/student).
            when (member.role) {
                "admin" -> Text("Yönetici", style = MaterialTheme.typography.bodySmall, color = Brand)
                "teacher" -> Text("Öğretmen", style = MaterialTheme.typography.bodySmall, color = Brand)
                "student" -> Text("Öğrenci", style = MaterialTheme.typography.bodySmall,
                                  color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // F15: bu üye sohbeti en son ne zaman okudu. Baloncuktaki çift tik de AYNI
            // kolondan türetiliyor (room_members.last_read_at) — burada ham hâliyle görünür.
            // Çevrimiçi olanda gösterilmez: zaten "şu an bakıyor" bilgisi daha taze.
            if (!benMiyim && !online) {
                Text(
                    member.lastReadAt?.let { "Son okuma: " + okumaZamani(it) } ?: "Henüz açmadı",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (silinebilir) {
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Close, contentDescription = "Gruptan çıkar",
                     tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/** ISO zaman → "bugün 14:32" / "11.08 14:32". Ekstra bağımlılık yok (sohbet listesindeki desen). */
private fun okumaZamani(iso: String): String {
    if (iso.length < 16) return "-"
    val tarih = iso.substring(0, 10)
    val saat = iso.substring(11, 16)
    return if (tarih == java.time.LocalDate.now().toString()) "bugün $saat"
           else "${tarih.substring(8, 10)}.${tarih.substring(5, 7)} $saat"
}

/** Üye ekleme penceresi — rehberde olup grupta OLMAYAN kişiler (çoklu seçim). */
@Composable
private fun UyeEkleDialog(
    viewModel: MessagesViewModel,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit,
) {
    var secilen by remember { mutableStateOf<Set<String>>(emptySet()) }
    val adaylar = viewModel.addableUsers

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Üye ekle") },
        text = {
            if (adaylar.isEmpty()) {
                Text("Eklenebilecek kişi kalmadı.")
            } else {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(adaylar, key = { it.id }) { u ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    secilen = if (u.id in secilen) secilen - u.id else secilen + u.id
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = u.id in secilen,
                                onCheckedChange = {
                                    secilen = if (u.id in secilen) secilen - u.id else secilen + u.id
                                },
                            )
                            Text(u.fullName, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(secilen.toList()) }, enabled = secilen.isNotEmpty()) {
                Text("Ekle")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}


// ── Ortak boş saat sonucu (Blok 5) ───────────────────────────────────────────
/**
 * Kesişen boş aralıklar. Burada GÖSTERİLEMEYEN şey önemli: kimin ne zaman derste olduğu.
 * Sunucu o veriyi hiç döndürmüyor (yalnız aralıklar) — yani gizlilik ekranın insafına
 * bırakılmış bir seçim değil, veri sınırının kendisi.
 */
// ModalBottomSheet Material3'te hâlâ deneysel API → OptIn şart (GroupMembersSheet'te de var).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrtakBoslukSheet(viewModel: MessagesViewModel) {
    ModalBottomSheet(onDismissRequest = viewModel::boslukKapat) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).heightIn(max = 560.dp)) {
            Text("Ortak boş saatler", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("${viewModel.boslukKisiSayisi} kişinin kesişen boşlukları",
                 style = MaterialTheme.typography.bodySmall,
                 color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (viewModel.boslukProgramsiz.isNotEmpty()) {
                Spacer(Modifier.size(8.dp))
                // Programsız kişi HER SAAT boş sayılıyor → sonuç olduğundan geniş görünür.
                Text(
                    "${viewModel.boslukProgramsizAdlar()} için ders programı yok; bu kişiler " +
                        "her saat boş sayıldı.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            when {
                viewModel.boslukYukleniyor ->
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }

                viewModel.bosluklar.isEmpty() ->
                    Text("Bu hafta ortak boş saat bulunamadı.",
                         Modifier.padding(vertical = 24.dp),
                         color = MaterialTheme.colorScheme.onSurfaceVariant)

                else -> LazyColumn(
                    Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                ) {
                    // Güne göre grupla: aynı günün aralıkları alt alta okunur olsun.
                    val gunler = viewModel.bosluklar.groupBy { it.dayOfWeek }.toSortedMap()
                    gunler.forEach { (gun, araliklar) ->
                        item(key = "gun-$gun") {
                            Text(gunAdi(gun), fontWeight = FontWeight.SemiBold,
                                 color = MaterialTheme.colorScheme.onSurface,
                                 modifier = Modifier.padding(top = 6.dp))
                        }
                        items(araliklar, key = { "$gun-${it.startTime}" }) { a ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${a.startTime} – ${a.endTime}", modifier = Modifier.weight(1f),
                                     color = MaterialTheme.colorScheme.onSurface)
                                Text(sureMetni(a.dakika), style = MaterialTheme.typography.labelSmall,
                                     color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.size(12.dp))
        }
    }
}

private fun gunAdi(gun: Int): String = listOf(
    "Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar",
).getOrElse(gun) { "?" }

private fun sureMetni(dakika: Int): String =
    if (dakika >= 60) "${dakika / 60} sa ${(dakika % 60).takeIf { it > 0 }?.let { "$it dk" } ?: ""}".trim()
    else "$dakika dk"
