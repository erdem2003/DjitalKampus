package com.bitirmeprojesi.universitynet.ui.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitirmeprojesi.universitynet.data.network.dto.RoomMemberDto
import com.bitirmeprojesi.universitynet.data.network.dto.UserDto
import com.bitirmeprojesi.universitynet.ui.common.Avatar
import com.bitirmeprojesi.universitynet.ui.theme.Coral


/**
 * Grup KURMA ekranı: ad + rehberden çoklu kişi seçimi.
 *
 * Kişi listesi Keşfet'in aynısıdır (VM'deki `people` + `peopleQuery` yeniden kullanılır) —
 * ayrı bir rehber çağrısı yapılmaz. Kurucu sunucuda otomatik "admin" üye olur, burada seçilmez.
 *
 * FEAT-B-MODERN — 2026-08-24: Figma "B · Grup Oluştur" (node 67:92, açık tema). Tasarım yönü
 * "C — Alternatif" (koyu)'den "B — Modern" (açık)'a değişti. Farklar: (1) alt kenardaki tam
 * genişlik "Grubu kur" butonu kaldırıldı, tek eylem noktası artık üst bardaki "Oluştur" metin
 * düğmesi (Figma'nın kendisi de tekilleştiriyor); (2) grup adı artık kesikli-kenarlıklı
 * (dekoratif — grup fotoğrafı yükleme VM'de YOK, icat edilmedi) daire + ayrı "GRUP ADI" etiketli
 * mor-kenarlıklı kutu; (3) seçilen kişiler artık arama kutusunun altında yatay bir şerit
 * (kaldırma rozetiyle), önceden yalnız checkbox işaretliydi; (4) kişi satırı checkbox yerine
 * sağda dolu/boş daire ile seçili durumunu gösteriyor. VM bağlantıları
 * (groupName/peopleQuery/filteredPeople/groupPicked/toggleGroupPick/createGroup/…) DOKUNULMADAN
 * aynen korundu.
 */
@Composable
fun GroupCreateScreen(viewModel: MessagesViewModel, onCreated: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // ── Üst bar: geri ok (sol) · "Yeni Grup" (ortalanmış, sabit) · Oluştur (sağ) ──────
        Box(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(vertical = 10.dp),
        ) {
            IconButton(onClick = viewModel::cancelGroupCreate, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri",
                     tint = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                "Yeni Grup",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.Center),
            )
            Box(Modifier.align(Alignment.CenterEnd).padding(end = 10.dp)) {
                if (viewModel.groupBusy) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary,
                                              modifier = Modifier.size(18.dp))
                } else {
                    // Grup TEK KİŞİYLE de kurulabilir (sonradan üye eklenir) — yalnız ad zorunlu.
                    val etkin = viewModel.groupName.isNotBlank()
                    TextButton(onClick = { viewModel.createGroup(onCreated) }, enabled = etkin) {
                        Text(
                            "Oluştur",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (etkin) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // ── Grup adı: kesikli-kenarlıklı foto yer tutucusu + "GRUP ADI" etiketli kutu ────
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DashedPhotoCircle()
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "GRUP ADI",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.size(4.dp))
                OutlinedTextField(
                    value = viewModel.groupName,
                    onValueChange = viewModel::onGroupNameChange,
                    placeholder = { Text("Grup adı", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.primary,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // ── Kişi ara ──────────────────────────────────────────────────────────────────
        OutlinedTextField(
            value = viewModel.peopleQuery,
            onValueChange = viewModel::onPeopleQueryChange,
            placeholder = { Text("Kişi ara", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.outline,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        )

        // ── Seçilen kişiler şeridi (Figma'da yok ama seçim geri bildirimi kaybolmasın diye
        // korunan bilinçli bir ek — üst bardaki eski "N kişi seçildi" alt yazısının yerini
        // aldı). `people` (TAM liste) kullanılıyor: arama süzgeci uygulansa bile seçili kişi
        // şeritte kaybolmamalı.
        val secilenler = viewModel.people.filter { it.id in viewModel.groupPicked }
        if (secilenler.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(secilenler, key = { it.id }) { u ->
                    SecilenKisiCipi(u) { viewModel.toggleGroupPick(u.id) }
                }
            }
        }

        Text(
            "KEŞFET" + if (secilenler.isNotEmpty()) " · ${secilenler.size} seçili" else "",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 6.dp),
        )

        viewModel.errorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error,
                 style = MaterialTheme.typography.bodySmall,
                 modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 6.dp))
        }

        Box(Modifier.weight(1f)) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(viewModel.filteredPeople, key = { it.id }) { u ->
                    val secili = u.id in viewModel.groupPicked
                    KisiSatiri(
                        user = u,
                        secili = secili,
                        // Figma "Bölüm · N. sınıf" istiyor ama sınıf bilgisi bu ekranın VM'inde
                        // yok (icat edilmedi) — bölüm adıyla yetinildi, öğretmende önüne rol eklendi.
                        subtitle = if (u.role == "teacher") {
                            viewModel.departmentName(u.id)?.let { "Öğretmen · $it" } ?: "Öğretmen"
                        } else {
                            viewModel.departmentName(u.id)
                        },
                        onClick = { viewModel.toggleGroupPick(u.id) },
                    )
                }
            }
        }
    }
}

/** Grup fotoğrafı yer tutucusu — salt dekoratif (VM'de fotoğraf yükleme akışı YOK, icat edilmedi). */
@Composable
private fun DashedPhotoCircle() {
    val kenar = MaterialTheme.colorScheme.outline
    Box(
        Modifier
            .size(64.dp)
            .drawBehind {
                drawCircle(
                    color = kenar,
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = kenar, modifier = Modifier.size(22.dp))
    }
}

/** Seçilen kişiler şeridindeki tek kişi: avatar + ad + sağ üst kaldırma rozeti. */
@Composable
private fun SecilenKisiCipi(user: UserDto, onRemove: () -> Unit) {
    Column(
        modifier = Modifier.width(56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Avatar(user.avatarMediaId, user.fullName, size = 52.dp)
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .border(1.2.dp, Coral, CircleShape)
                    .clickable { onRemove() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Seçimi kaldır", tint = Coral,
                     modifier = Modifier.size(11.dp))
            }
        }
        Spacer(Modifier.size(4.dp))
        Text(
            user.fullName.substringBefore(" "),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Keşfet listesindeki kişi kartı: beyaz kart + gölge, sağda dolu/boş seçim dairesi. */
@Composable
private fun KisiSatiri(user: UserDto, secili: Boolean, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(elevation = 3.dp, shape = RoundedCornerShape(15.dp), clip = false)
            .clip(RoundedCornerShape(15.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(user.avatarMediaId, user.fullName, size = 42.dp)
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                user.fullName,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.size(8.dp))
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .then(
                    if (secili) Modifier.background(MaterialTheme.colorScheme.primary)
                    else Modifier.border(1.6.dp, MaterialTheme.colorScheme.outline, CircleShape)
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (secili) {
                Icon(Icons.Filled.Check, contentDescription = null,
                     tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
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
                        Icon(Icons.Filled.PersonAdd, contentDescription = "Üye ekle", tint = MaterialTheme.colorScheme.primary)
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
                "admin" -> Text("Yönetici", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                "teacher" -> Text("Öğretmen", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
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
