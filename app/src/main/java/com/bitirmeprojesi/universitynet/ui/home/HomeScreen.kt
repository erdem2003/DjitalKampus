package com.bitirmeprojesi.universitynet.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.bitirmeprojesi.universitynet.data.network.dto.FeedItemDto
import com.bitirmeprojesi.universitynet.di.NetworkModule
import com.bitirmeprojesi.universitynet.data.network.dto.PollOptionDto
import com.bitirmeprojesi.universitynet.ui.assistant.AsistanScreen
import com.bitirmeprojesi.universitynet.ui.notifications.NotificationsScreen
import com.bitirmeprojesi.universitynet.ui.notifications.NotificationsViewModel
import com.bitirmeprojesi.universitynet.ui.theme.BrandContainer
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep
import com.bitirmeprojesi.universitynet.ui.theme.Coral
import com.bitirmeprojesi.universitynet.ui.theme.CoralContainer
import com.bitirmeprojesi.universitynet.ui.theme.OnBrandContainer
import com.bitirmeprojesi.universitynet.ui.theme.OnCoralContainer
import com.bitirmeprojesi.universitynet.ui.theme.OnTealContainer
import com.bitirmeprojesi.universitynet.ui.theme.Teal
import com.bitirmeprojesi.universitynet.ui.theme.TealContainer

/**
 * Ana Sayfa — feed akışı (duyuru/anket/etkinlik). Öğretmen/admin sağ altta "İçerik" ile oluşturur.
 * Kart tipleri renk aksanlı: duyuru=indigo, anket=teal, etkinlik=coral (tema ile tutarlı).
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = hiltViewModel(),
    notificationsVm: NotificationsViewModel = hiltViewModel(),
) {
    var creating by remember { mutableStateOf(false) }
    var showNotifs by remember { mutableStateOf(false) }
    var showAsistan by remember { mutableStateOf(false) }

    // Sekmeye HER girişte taze veri: kabuk `when(selected)` kullandığı için sekme değişince bu
    // composable yeniden kurulur → LaunchedEffect(Unit) tekrar çalışır. ViewModel korunduğu için
    // eski liste ekranda kalır (boş ekran titremesi olmaz), veri arkadan tazelenir.
    LaunchedEffect(Unit) {
        viewModel.load()
        notificationsVm.refreshUnread()                        // zil rozeti sayacı
    }

    if (creating) {
        CreateFeedContent(viewModel = viewModel, onClose = { creating = false })
        return
    }
    if (showNotifs) {
        NotificationsScreen(notificationsVm, onBack = { showNotifs = false; notificationsVm.refreshUnread() })
        return
    }
    // Asistan alt bara 7. SEKME olarak eklenmedi: üç kabukta zaten 6 sekme var ve
    // Material3 `NavigationBar` 3-5 öğe için tasarlı. Bildirim ekranıyla aynı kalıp:
    // tam ekran dal, geri dönünce Ana Sayfa olduğu gibi duruyor.
    if (showAsistan) {
        AsistanScreen(onBack = { showAsistan = false })
        return
    }
    // Süresi geçenler (admin): akıştan düşmüş ama silinmemiş içeriklerin tek görünür yeri.
    if (viewModel.arsivAcik) {
        SuresiGecenlerEkrani(viewModel)
        return
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            HomeHeader(
                viewModel.userName, viewModel.role,
                unread = notificationsVm.unread,
                onBell = { showNotifs = true; notificationsVm.load() },
                onAsistan = { showAsistan = true },
                // Yalnız admin: süresi dolmuş içerik arşivi.
                onArsiv = if (viewModel.canSeeArchive) ({ viewModel.openArchive() }) else null,
            )

            Box(Modifier.fillMaxSize()) {
                when {
                    viewModel.isLoading && viewModel.items.isEmpty() ->
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.Center))

                    viewModel.error != null && viewModel.items.isEmpty() ->
                        CenterText(viewModel.error!!, MaterialTheme.colorScheme.error)

                    viewModel.items.isEmpty() ->
                        EmptyFeed()

                    else -> LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(viewModel.items, key = { it.id }) { item ->
                            FeedCard(item, viewModel)
                        }
                    }
                }
            }
        }

        if (viewModel.canPost) {
            ExtendedFloatingActionButton(
                onClick = { viewModel.loadTargetingData(); creating = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("İçerik") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            )
        }
    }
}

// ── Gradient başlık ───────────────────────────────────────────────────────────
// Yenile düğmesi YOK: sekmeye her girişte veri kendiliğinden tazeleniyor.
@Composable
private fun HomeHeader(
    name: String,
    role: String,
    unread: Int,
    onBell: () -> Unit,
    onAsistan: () -> Unit,
    onArsiv: (() -> Unit)? = null,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
            .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.primary, BrandDeep)))
            .padding(start = 22.dp, end = 12.dp, top = 26.dp, bottom = 22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Merhaba,", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
                Text(name.ifBlank { "Hoş geldin" }, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("${roleTr(role)} · Akış", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
            }
            // Asistan: zilin solunda. Girişi burada tutmanın sebebi alt barın dolu olması
            // (bkz. AsistanScreen dosya başı) — kullanıcı her rolde Ana Sayfa'ya düşüyor.
            if (onArsiv != null) {
                IconButton(onClick = onArsiv) {
                    Icon(Icons.Filled.History, contentDescription = "Süresi geçenler", tint = Color.White)
                }
            }
            IconButton(onClick = onAsistan) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = "Kampüs Asistanı", tint = Color.White)
            }
            // Zil: okunmamış varsa rozet. Dokununca bildirim listesi açılır.
            IconButton(onClick = onBell) {
                BadgedBox(badge = {
                    if (unread > 0) Badge { Text(if (unread > 99) "99+" else unread.toString()) }
                }) {
                    Icon(Icons.Filled.Notifications, contentDescription = "Bildirimler", tint = Color.White)
                }
            }
        }
    }
}

// ── Kart dağıtıcı ─────────────────────────────────────────────────────────────
@Composable
private fun FeedCard(item: FeedItemDto, viewModel: HomeViewModel) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
    ) {
        // Üst satır: tür rozeti + zaman + (yetki varsa) sil.
        Row(verticalAlignment = Alignment.CenterVertically) {
            when (item.type) {
                "poll" -> TypePill("Anket", TealContainer, OnTealContainer, Icons.Filled.HowToVote)
                "event" -> TypePill("Etkinlik", CoralContainer, OnCoralContainer, Icons.Filled.Event)
                else -> TypePill("Duyuru", BrandContainer, OnBrandContainer, Icons.Filled.Campaign)
            }
            Spacer(Modifier.weight(1f))
            Text(feedTime(item.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (viewModel.canDelete(item)) {
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = { viewModel.delete(item.id) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        when (item.type) {
            "event" -> EventBody(item)
            else -> {
                Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                if (!item.body.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(item.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (!item.mediaId.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            AsyncImage(
                model = NetworkModule.mediaRawUrl(item.mediaId),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp)),
            )
        }

        if (item.type == "poll") {
            Spacer(Modifier.height(12.dp))
            PollBody(item, onVote = { optionId -> viewModel.vote(item.id, optionId) })
        }
    }
}

// ── Etkinlik gövdesi (tarih rozeti + yer/zaman) ──────────────────────────────
@Composable
private fun EventBody(item: FeedItemDto) {
    Row(verticalAlignment = Alignment.Top) {
        // Tarih rozeti
        Column(
            Modifier.clip(RoundedCornerShape(14.dp)).background(CoralContainer).padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(eventDay(item.eventStart), color = OnCoralContainer, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(eventMonth(item.eventStart), color = OnCoralContainer, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            if (!item.body.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(item.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
            IconLine(Icons.Filled.Schedule, eventTimeRange(item.eventStart, item.eventEnd))
            if (!item.eventLocation.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                IconLine(Icons.Filled.Place, item.eventLocation)
            }
        }
    }
}

@Composable
private fun IconLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = Coral, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ── Anket gövdesi (oy barları) ────────────────────────────────────────────────
@Composable
private fun PollBody(item: FeedItemDto, onVote: (String) -> Unit) {
    val options = item.pollOptions.orEmpty()
    val total = options.sumOf { it.votes }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { opt ->
            PollOptionRow(opt, total, mine = opt.id == item.myVoteOptionId, onClick = { onVote(opt.id) })
        }
        Text(
            if (total == 0) "Henüz oy yok · dokunup oy ver" else "$total oy",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PollOptionRow(option: PollOptionDto, total: Int, mine: Boolean, onClick: () -> Unit) {
    val pct = if (total > 0) option.votes.toFloat() / total else 0f
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() },
    ) {
        // Dolu oran (teal); seçtiğim daha koyu.
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(pct)
                .background(if (mine) Teal.copy(alpha = 0.35f) else Teal.copy(alpha = 0.18f)),
        )
        Row(
            Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (mine) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Teal, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(option.text, style = MaterialTheme.typography.bodyMedium, fontWeight = if (mine) FontWeight.SemiBold else FontWeight.Normal, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.weight(1f))
            Text("%${(pct * 100).toInt()}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ── Tür rozeti ────────────────────────────────────────────────────────────────
@Composable
private fun TypePill(label: String, container: Color, content: Color, icon: ImageVector) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(container).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, color = content, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EmptyFeed() {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Outlined.Inbox, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text("Henüz içerik yok.\nSana yönelik duyuru, anket ve etkinlikler burada görünür.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CenterText(text: String, color: Color) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = color, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
    }
}

// ── Tarih/zaman yardımcıları (ISO "yyyy-MM-ddTHH:mm...") ──────────────────────
private val TR_MONTHS = arrayOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")

private fun feedTime(iso: String): String {
    if (iso.length < 16 || iso[10] != 'T') return ""
    val d = iso.substring(8, 10).trimStart('0')
    val m = iso.substring(5, 7).toIntOrNull()?.let { TR_MONTHS.getOrNull(it - 1) } ?: ""
    return "$d $m ${iso.substring(11, 16)}"
}

private fun eventDay(iso: String?): String =
    if (iso != null && iso.length >= 10) iso.substring(8, 10).trimStart('0') else "—"

private fun eventMonth(iso: String?): String =
    if (iso != null && iso.length >= 7) iso.substring(5, 7).toIntOrNull()?.let { TR_MONTHS.getOrNull(it - 1) } ?: "" else ""

private fun eventTimeRange(start: String?, end: String?): String {
    val s = if (start != null && start.length >= 16) start.substring(11, 16) else ""
    val e = if (end != null && end.length >= 16) end.substring(11, 16) else ""
    val day = start?.let { feedTime(it).substringBeforeLast(' ') } ?: ""
    return if (e.isNotBlank()) "$day · $s – $e" else "$day · $s"
}

private fun roleTr(role: String): String = when (role) {
    "student" -> "Öğrenci"
    "teacher" -> "Öğretmen"
    "admin" -> "Admin"
    else -> role
}


// ── Süresi geçenler (admin arşivi) ───────────────────────────────────────────
/**
 * Süresi dolmuş içerikler. Bu bir "çöp kutusu" DEĞİL: kayıt duruyor, yalnız akıştan düştü.
 * `auto_delete` işaretli olanlar sunucudaki temizlik görevi çalışana kadar burada görünür
 * ve "otomatik silinecek" etiketiyle işaretlenir — beklenmedik kayıp olmasın.
 */
@Composable
private fun SuresiGecenlerEkrani(viewModel: HomeViewModel) {
    BackHandler { viewModel.closeArchive() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = viewModel::closeArchive) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
            }
            Column(Modifier.weight(1f)) {
                Text("Süresi geçenler", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                     color = MaterialTheme.colorScheme.onBackground)
                Text("Akıştan düştü, kayıt duruyor", style = MaterialTheme.typography.bodySmall,
                     color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        when {
            viewModel.arsivYukleniyor && viewModel.arsiv.isEmpty() ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

            viewModel.arsiv.isEmpty() ->
                CenterText("Süresi geçmiş içerik yok.", MaterialTheme.colorScheme.onSurfaceVariant)

            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(viewModel.arsiv, key = { it.id }) { item ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.title, fontWeight = FontWeight.SemiBold,
                                 color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                listOfNotNull(
                                    turAdi(item.type),
                                    item.expiresAt?.let { "bitti: " + it.take(16).replace('T', ' ') },
                                    if (item.autoDelete) "otomatik silinecek" else null,
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.autoDelete) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { viewModel.deleteFromArchive(item.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Kalıcı sil",
                                 tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

private fun turAdi(type: String): String = when (type) {
    "announcement" -> "Duyuru"
    "poll" -> "Anket"
    "event" -> "Etkinlik"
    else -> type
}
