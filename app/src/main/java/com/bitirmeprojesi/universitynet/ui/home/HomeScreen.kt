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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.bitirmeprojesi.universitynet.data.network.dto.FeedItemDto
import com.bitirmeprojesi.universitynet.data.network.dto.PollOptionDto
import com.bitirmeprojesi.universitynet.di.NetworkModule
import com.bitirmeprojesi.universitynet.ui.assistant.AssistantScreen
import com.bitirmeprojesi.universitynet.ui.notifications.NotificationsScreen
import com.bitirmeprojesi.universitynet.ui.notifications.NotificationsViewModel
import com.bitirmeprojesi.universitynet.ui.theme.Brand
import com.bitirmeprojesi.universitynet.ui.theme.BrandContainer
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep
import com.bitirmeprojesi.universitynet.ui.theme.Coral
import com.bitirmeprojesi.universitynet.ui.theme.CoralContainer
import com.bitirmeprojesi.universitynet.ui.theme.CoralDeep
import com.bitirmeprojesi.universitynet.ui.theme.CoralLight
import com.bitirmeprojesi.universitynet.ui.theme.OnBrandContainer
import com.bitirmeprojesi.universitynet.ui.theme.OnCoralContainer
import com.bitirmeprojesi.universitynet.ui.theme.OnTealContainer
import com.bitirmeprojesi.universitynet.ui.theme.Teal
import com.bitirmeprojesi.universitynet.ui.theme.TealContainer
import java.time.Duration
import java.time.OffsetDateTime

/**
 * Ana Sayfa — feed akışı (duyuru/anket/etkinlik). Öğretmen/admin sağ altta "+" ile oluşturur.
 *
 * FEAT-B-MODERN — 2026-08-24: tasarım yönü Figma "C · Alternatif" (koyu)'dan "B · Modern"
 * (açık) tasarımına döndürüldü. Bu dosya Figma "B · Ana Sayfa (Akış)" (node 16:2) referansına
 * göre BAŞTAN yazıldı: köşegen indigo gradyanlı üst blok (avatar + selamlama + zil + arama
 * kutusu), altında beyaz zeminde tür filtre çipleri, sonra beyaz kart akışı (duyuru: pill
 * rozet üstte; anket: pill rozet + teal oy barları; etkinlik: gradyan banner + tarih rozeti +
 * "Katılacağım" butonu) ve sağ altta gradyanlı dairemsi "+" FAB. ViewModel sözleşmesi
 * (userName/role/items/isLoading/error/canPost/canDelete/load/vote/delete/openArchive/
 * closeArchive/arsivAcik/arsiv) ve creating/showNotifs/showAsistan/arsivAcik dallanması
 * AYNEN korundu — bu tur SADECE akış listesi görünümü (CreateFeedContent'e dokunulmadı).
 *
 * Eski "TASARIM-C" (koyu) notu geçersiz: tema varsayılanı artık AÇIK (bkz. Theme.kt).
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = hiltViewModel(),
    notificationsVm: NotificationsViewModel = hiltViewModel(),
) {
    var creating by remember { mutableStateOf(false) }
    var showNotifs by remember { mutableStateOf(false) }
    var showAsistan by remember { mutableStateOf(false) }
    // Tür filtresi (Tümü/Duyuru/Anket/Etkinlik), yalnız görünümü süzer; backend'e yeni
    // parametre gitmiyor, ViewModel'e yeni state açılmadı.
    var selectedType by remember { mutableStateOf<String?>(null) }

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
        AssistantScreen(onBack = { showAsistan = false })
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
                name = viewModel.userName,
                unread = notificationsVm.unread,
                onBell = { showNotifs = true; notificationsVm.load() },
                onAsistan = { showAsistan = true },
                // Yalnız admin: süresi dolmuş içerik arşivi.
                onArsiv = if (viewModel.canSeeArchive) ({ viewModel.openArchive() }) else null,
            )
            FeedFilterRow(selected = selectedType, onSelect = { selectedType = it })

            val filtered = if (selectedType == null) viewModel.items else viewModel.items.filter { it.type == selectedType }

            Box(Modifier.fillMaxSize()) {
                when {
                    viewModel.isLoading && viewModel.items.isEmpty() ->
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.Center))

                    viewModel.error != null && viewModel.items.isEmpty() ->
                        CenterText(viewModel.error!!, MaterialTheme.colorScheme.error)

                    viewModel.items.isEmpty() ->
                        EmptyFeed()

                    filtered.isEmpty() ->
                        CenterText("Bu türde içerik yok.", MaterialTheme.colorScheme.onSurfaceVariant)

                    else -> LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            FeedCard(item, viewModel)
                        }
                    }
                }
            }
        }

        if (viewModel.canPost) {
            // FEAT-B-MODERN — Figma: 58×58 radius20 gradyanlı dairemsi FAB, güçlü gölge.
            // Material3 FloatingActionButton tek düz renk kabul ettiği için gradyan dolgu
            // düz Box + clickable ile elle kuruldu. onClick mantığı AYNEN korundu.
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .size(58.dp)
                    .shadow(elevation = 14.dp, shape = RoundedCornerShape(20.dp), clip = false)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Brand, BrandDeep)))
                    .clickable { viewModel.loadTargetingData(); creating = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Add, contentDescription = "İçerik oluştur", tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
    }
}

// ── Üst gradyan blok (Figma: avatar + selamlama + zil + arama kutusu) ─────────
@Composable
private fun HomeHeader(
    name: String,
    unread: Int,
    onBell: () -> Unit,
    onAsistan: () -> Unit,
    onArsiv: (() -> Unit)?,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
            // Figma: linear-gradient(147deg, #6A5AE0, #4B39C4) — Brand → BrandDeep köşegen.
            .background(Brush.linearGradient(listOf(Brand, BrandDeep)))
            .padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Yarı-saydam beyaz avatar rozeti — baş harf (görsel avatar HomeViewModel'de yok).
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Merhaba, ${name.ifBlank { "Hoş geldin" }}",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                )
                // NOT (bilinçli sapma): Figma'da ikinci satırda "{Bölüm} · {N}. sınıf" var.
                // HomeViewModel'e DOKUNULMADI — myClassYear/myDepartmentId zaten hesaplanıyor
                // ama `private set` ile dışa kapalı, ekrana yeni bir alan açmak ViewModel
                // değişikliği gerektirirdi (görev kapsamı dışı) → ikinci satır atlandı.
            }
            Spacer(Modifier.width(6.dp))
            // Figma yalnız zil ikonunu gösteriyor; asistan/arşiv erişimi kaybolmasın diye aynı
            // yarı-saydam düğme stiliyle yanına eklendi (bilinçli, davranış kaybı yok).
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onArsiv != null) GhostIconButton(Icons.Filled.History, "Süresi geçenler", onArsiv)
                GhostIconButton(Icons.Filled.AutoAwesome, "Kampüs Asistanı", onAsistan)
                Box {
                    GhostIconButton(Icons.Filled.Notifications, "Bildirimler", onBell)
                    if (unread > 0) {
                        // Figma: sayısal Badge değil, küçük coral nokta rozeti.
                        Box(
                            Modifier
                                .size(9.dp)
                                .align(Alignment.TopEnd)
                                .offset(x = (-2).dp, y = 2.dp)
                                .clip(CircleShape)
                                .background(Coral),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        // Arama kutusu — GÖRSEL-ONLY (backend araması yok, davranış icat edilmedi).
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.18f))
                .clickable {}
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Duyuru, ders veya kişi ara", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        }
    }
}

/** Gradyan blok üstünde yarı-saydam beyaz dairemsi ikon düğmesi. */
@Composable
private fun GhostIconButton(icon: ImageVector, contentDescription: String?, onClick: () -> Unit) {
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.18f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(19.dp))
    }
}

// ── Tür filtresi (YENİ, yerel state — CreateFeedContent/backend değişmedi) ────
@Composable
private fun FeedFilterRow(selected: String?, onSelect: (String?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FeedFilterChip("Tümü", selected == null) { onSelect(null) }
        FeedFilterChip("Duyuru", selected == "announcement") { onSelect("announcement") }
        FeedFilterChip("Anket", selected == "poll") { onSelect("poll") }
        FeedFilterChip("Etkinlik", selected == "event") { onSelect("event") }
    }
}

@Composable
private fun FeedFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        shadowElevation = if (selected) 0.dp else 3.dp,
        tonalElevation = 0.dp,
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

// ── Kart dağıtıcı ─────────────────────────────────────────────────────────────
@Composable
private fun FeedCard(item: FeedItemDto, viewModel: HomeViewModel) {
    when (item.type) {
        "poll" -> FeedCardShell(item, viewModel, badgeLabel = "Anket", badgeContainer = TealContainer, badgeContent = OnTealContainer) {
            PollCardBody(item, viewModel)
        }
        "event" -> EventCard(item, viewModel)
        else -> FeedCardShell(item, viewModel, badgeLabel = "Duyuru", badgeContainer = BrandContainer, badgeContent = OnBrandContainer) {
            AnnouncementCardBody(item)
        }
    }
}

/**
 * Duyuru/anket ortak beyaz kart kabuğu (Figma B: radius 22, hafif gölge, iç dolgu 18dp,
 * üstte satır-içi pill rozet). Sol renk şeridi (Figma C'nin izi) kaldırıldı.
 *
 * NOT (bilinçli sapma): Figma'da yazar adı + avatarı da kartın alt satırında var
 * (ör. "Prof. Dr. …"). `FeedItemDto` yalnız `authorId` (UUID) taşıyor — isim çözümü yapan bir
 * rehber çağrısı bu ekranda yok ve HomeViewModel'e dokunulmadı → yazar satırı eklenmedi,
 * yerine üstteki pill rozetin yanında zaman etiketi gösteriliyor (mevcut davranışın aynısı).
 */
@Composable
private fun FeedCardShell(
    item: FeedItemDto,
    viewModel: HomeViewModel,
    badgeLabel: String,
    badgeContainer: Color,
    badgeContent: Color,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.clip(RoundedCornerShape(20.dp)).background(badgeContainer).padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(badgeLabel, color = badgeContent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.weight(1f))
                Text(feedTime(item.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (viewModel.canDelete(item)) {
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = { viewModel.delete(item.id) }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun AnnouncementCardBody(item: FeedItemDto) {
    Column {
        Text(item.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        if (!item.body.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                item.body,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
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
    }
}

@Composable
private fun PollCardBody(item: FeedItemDto, viewModel: HomeViewModel) {
    Column {
        Text(item.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        if (!item.body.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                item.body,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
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
        Spacer(Modifier.height(12.dp))
        PollBody(item, onVote = { optionId -> viewModel.vote(item.id, optionId) })
    }
}

// ── Etkinlik kartı (Figma B: gradyan banner üstte + beyaz gövde altta) ────────
@Composable
private fun EventCard(item: FeedItemDto, viewModel: HomeViewModel) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(124.dp)
                    // Figma: linear-gradient(151deg, #F2643D, #FF9A5B) — Coral → açık coral uç.
                    .background(Brush.linearGradient(listOf(Coral, CoralLight))),
            ) {
                // Dekoratif iki hafif-saydam daire (Figma banner deseni).
                Box(
                    Modifier.size(90.dp).align(Alignment.TopEnd).offset(x = 30.dp, y = (-34).dp)
                        .clip(CircleShape).background(Color.White.copy(alpha = 0.08f)),
                )
                Box(
                    Modifier.size(56.dp).align(Alignment.BottomStart).offset(x = (-14).dp, y = 22.dp)
                        .clip(CircleShape).background(Color.White.copy(alpha = 0.08f)),
                )
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.Top) {
                    Column(
                        Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).padding(horizontal = 11.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(eventDay(item.eventStart), color = CoralDeep, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(eventMonth(item.eventStart), color = CoralDeep, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "ETKİNLİK",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    if (viewModel.canDelete(item)) {
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = { viewModel.delete(item.id) }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Column(Modifier.padding(18.dp)) {
                Text(item.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(6.dp))
                EventMetaLine(item)
                if (!item.body.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        item.body,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!item.mediaId.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    AsyncImage(
                        model = NetworkModule.mediaRawUrl(item.mediaId),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(14.dp)),
                    )
                }
                Spacer(Modifier.height(14.dp))
                // FEAT-B-MODERN — RSVP ucu backend'de yok (bilinçli sapma, mevcut davranışın
                // devamı): buton görsel-only, tam-genişlik açık-coral zemin + koyu-coral metin.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CoralContainer)
                        .clickable {}
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Katılacağım", color = OnCoralContainer, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

/** Konum + saat aralığı TEK satırda, beyaz kart gövdesi içinde (nötr metin tonu). */
@Composable
private fun EventMetaLine(item: FeedItemDto) {
    val parts = listOfNotNull(
        eventTimeRange(item.eventStart, item.eventEnd).takeIf { it.isNotBlank() },
        item.eventLocation?.takeIf { it.isNotBlank() },
    )
    if (parts.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(parts.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                if (total == 0) "Henüz oy yok · dokunup oy ver" else "$total oy",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            gunKaldi(item.expiresAt)?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = Teal, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * NOT (bilinçli sapma): Figma "en yüksek oy teal dolgu" diyor; burada `mine` (kullanıcının
 * KENDİ oyu) vurgulanıyor — mevcut `vote()` davranışının UX'i (kendi seçimini görmek) daha
 * faydalı bulunduğu için korundu, yalnız renk paleti TealContainer/OnTealContainer'a çevrildi.
 */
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
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(pct)
                .background(if (mine) TealContainer else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.10f)),
        )
        Row(
            Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (mine) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Teal, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                option.text,
                fontSize = 13.sp,
                fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal,
                color = if (mine) OnTealContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                "%${(pct * 100).toInt()}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (mine) OnTealContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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

/**
 * Anket kartında "· N gün kaldı" (yalnız `expiresAt` doluysa). ISO karşılaştırması düz
 * string/substring ile YAPILMAZ (sunucu UTC yazar, telefon +03:00) — `OffsetDateTime` ile
 * gerçek zaman farkı hesaplanır (bkz. [[backend]] bilinen tuzaklar).
 */
private fun gunKaldi(expiresAt: String?): String? {
    if (expiresAt.isNullOrBlank()) return null
    return runCatching {
        val kalan = Duration.between(OffsetDateTime.now(), OffsetDateTime.parse(expiresAt))
        if (kalan.isNegative) return null
        val gun = kalan.toDays()
        when {
            gun <= 0 -> "bugün son gün"
            gun == 1L -> "1 gün kaldı"
            else -> "$gun gün kaldı"
        }
    }.getOrNull()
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
