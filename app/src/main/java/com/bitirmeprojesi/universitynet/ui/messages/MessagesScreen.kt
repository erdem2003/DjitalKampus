package com.bitirmeprojesi.universitynet.ui.messages

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import com.bitirmeprojesi.universitynet.ui.meeting.aramaViewModel
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.bitirmeprojesi.universitynet.data.network.dto.MessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.MessageSearchDto
import com.bitirmeprojesi.universitynet.data.network.dto.RoomDto
import com.bitirmeprojesi.universitynet.di.NetworkModule
import com.bitirmeprojesi.universitynet.ui.common.Avatar
import com.bitirmeprojesi.universitynet.ui.common.ProfileSheet
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep
import kotlinx.coroutines.delay
import java.io.File


/**
 * Sohbet ekranı (öğrenci/öğretmen home içeriği). selectedRoom yoksa oda listesi, varsa sohbet.
 * onLoggedOut: oda listesi başlığındaki çıkış → navigasyon login'e döner.
 */
@Composable
fun MessagesScreen(
    onLoggedOut: () -> Unit,
    showLogout: Boolean = true,          // kabuk (bottom bar) içinde çıkış Ayarlar'da → false
    viewModel: MessagesViewModel = hiltViewModel(),
) {
    // Sekmeye her girişte oda listesi tazelenir (son mesaj + okunmamış sayısı güncel gelsin).
    LaunchedEffect(Unit) { viewModel.loadRooms() }

    // ARAMA EKRANI ARTIK BURADA DEĞİL. Çağrı arayüzü uygulamanın kökünde çiziliyor
    // (`AppNavHost` → `AramaKatmani`). Sebep: gelen arama hangi sekmede olursak olalım
    // görünmeli ve çağrı küçültülüp bu sohbete dönülebilmeli — ikisi de çağrı ekranı
    // sohbetin İÇİNDE yaşarken imkânsızdı.
    val room = viewModel.selectedRoom
    when {
        // Grup kurma ekranı listenin YERİNE geçer (kabuk sekmesi değişmez, geri tuşu iptal eder).
        viewModel.groupCreating -> {
            BackHandler { viewModel.cancelGroupCreate() }
            // Kurulunca VM odayı seçer → bu blok kapanır, sohbet açılır; ek işe gerek yok.
            GroupCreateScreen(viewModel) {}
        }
        room == null -> RoomList(viewModel, onLoggedOut, showLogout)
        else -> {
            BackHandler { viewModel.backToRooms() }
            ChatView(viewModel, room)
        }
    }
    // Grup üyeleri alt sayfası — grup sohbetinin başlığına dokununca açılır.
    if (viewModel.membersOpen) GroupMembersSheet(viewModel)
    // Kişi kartı iki görünümün de ÜSTÜNDE durur (hem listede hem sohbette açılabilsin).
    ProfilKarti(viewModel)
}

// ── Oda listesi ("Sohbetlerim") ──────────────────────────────────────────────
@Composable
private fun RoomList(viewModel: MessagesViewModel, onLoggedOut: () -> Unit, showLogout: Boolean) {
    // FEAT-B-MODERN — Figma "B · Sohbetler" (node 18:2, açık tema). Yön "C — Alternatif"
    // (koyu) tasarımdan "B — Modern" (açık)'a değişti. Farklar: (1) arama kutusu artık
    // gradyan hero'nun İÇİNDE, yarı saydam beyaz zeminle; önceden hero'nun altında ayrı bir
    // OutlinedTextField'dı. (2) oda satırları artık TEK büyük beyaz kart içinde ayraçlarla
    // ayrılıyor; önceden her satır kendi yuvarlatılmış kartıydı. VM bağlantıları
    // (roomQuery/filteredRooms/openRoom/displayName/…) DOKUNULMADAN aynen korundu.
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                    .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, BrandDeep)))
                    .padding(start = 22.dp, end = 14.dp, top = 26.dp, bottom = 20.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Sohbetler",
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.6).sp,
                                color = Color.White,
                            )
                            val okunmamisToplam = viewModel.rooms.sumOf { it.unreadCount }
                            Text(
                                if (okunmamisToplam > 0) "$okunmamisToplam okunmamış sohbet" else "Ders odalarındaki mesajlar",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.78f),
                            )
                        }
                        // Bana bahsedilenler (Blok 4.1) — sohbet listesinden tek dokunuşla.
                        HeroIconButton(Icons.Filled.AlternateEmail, "Bana bahsedilenler", viewModel::openMentions)
                        Spacer(Modifier.size(8.dp))
                        HeroIconButton(Icons.Filled.Edit, "Yeni grup", viewModel::startGroupCreate)
                        if (showLogout) {
                            Spacer(Modifier.size(8.dp))
                            HeroIconButton(Icons.AutoMirrored.Filled.ExitToApp, "Çıkış yap") { viewModel.logout(onLoggedOut) }
                        }
                    }
                    Spacer(Modifier.size(16.dp))
                    // Arama — İŞLEVİ aynı (oda/kişi adı MOBİLDE + sunucudaki mesaj geçmişinde
                    // arama), yalnız Figma'da yeri hero'nun içi + yarı saydam beyaz zemin.
                    // NOT: `pazarAlanRenkleri()` burada KULLANILMADI — o opak `colorScheme.surface`
                    // zemin üretiyor (Pazar'ın beyaz arka planı için), Figma ise bu kutuda saydam
                    // beyaz camsı zemin istiyor → renkler doğrudan spec'teki değerlerle verildi.
                    OutlinedTextField(
                        value = viewModel.roomQuery,
                        // Tek kutu iki aramayı birden besler: yerel (oda/kişi adı) + sunucu (mesaj geçmişi).
                        onValueChange = viewModel::onRoomSearchChange,
                        placeholder = { Text("Sohbet veya kişi ara", color = Color.White.copy(alpha = 0.85f)) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.85f)) },
                        trailingIcon = {
                            if (viewModel.roomQuery.isNotBlank()) {
                                IconButton(onClick = { viewModel.onRoomSearchChange("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Aramayı temizle", tint = Color.White)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White.copy(alpha = 0.18f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.18f),
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Color.White,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // NOT (bilinçli sapma): Figma'da gradyanın altında "Tümü / Dersler / Gruplar /
            // Kişiler" filtre çipleri var ama `MessagesViewModel`'de karşılığı bir filtre
            // state'i YOK (yalnız arama var) — görev talimatı gereği icat edilmedi, atlandı.

            Box(Modifier.fillMaxSize()) {
                val odalar = viewModel.filteredRooms
                when {
                    viewModel.isLoading && viewModel.rooms.isEmpty() ->
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.Center))

                    viewModel.errorMessage != null && viewModel.rooms.isEmpty() ->
                        CenterText(viewModel.errorMessage!!, MaterialTheme.colorScheme.error)

                    viewModel.rooms.isEmpty() ->
                        CenterIconText(Icons.Outlined.ChatBubbleOutline, "Henüz sohbet yok.\nBir derse kaydedildiğinde odası burada görünür.\nSağ üstteki düğmeyle grup kurabilirsin.")

                    // Ad eşleşmesi olmasa bile MESAJ sonucu olabilir → o durumda liste çizilir.
                    odalar.isEmpty() && viewModel.searchResults.isEmpty() ->
                        CenterIconText(Icons.Outlined.ChatBubbleOutline, "Aramaya uyan sohbet yok.")

                    else -> LazyColumn(contentPadding = PaddingValues(16.dp)) {
                        if (odalar.isNotEmpty()) {
                            // Figma: tüm oda satırları TEK büyük beyaz kart içinde, aralarında
                            // ince ayraç. Oda sayısı sınırlı olduğu için (kullanıcının derse
                            // kaydı + kurduğu gruplar) kartın kendisi TEK lazy item — ayrı bir
                            // satır-başına-gölge hilesine gerek kalmadı.
                            item(key = "oda-karti-basi") {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .shadow(elevation = 8.dp, shape = RoundedCornerShape(22.dp), clip = false)
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(MaterialTheme.colorScheme.surface),
                                ) {
                                    odalar.forEachIndexed { index, r ->
                                        RoomRow(
                                            room = r,
                                            title = viewModel.displayName(r),
                                            avatarMediaId = viewModel.roomAvatarMediaId(r),
                                            preview = if (viewModel.isTyping(r.id)) "yazıyor…" else viewModel.lastMessagePreview(r),
                                            typing = viewModel.isTyping(r.id),
                                            online = viewModel.isPeerOnline(r),
                                            muted = viewModel.isMuted(r),
                                        ) { viewModel.openRoom(r) }
                                        // Son satırdan sonra ayraç yok (kartın alt kenarı zaten var).
                                        if (index != odalar.lastIndex) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant,
                                                thickness = 1.dp,
                                                // Sol girinti avatar genişliği kadar (50dp + 16dp yatay padding + 13dp boşluk).
                                                modifier = Modifier.padding(start = 79.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // F12: mobildeki süzme yalnız YÜKLÜ son mesaja bakabiliyor; geçmişte arama
                        // ancak sunucuda mümkün. İki sonuç aynı listede birleşir — üstte sohbetler,
                        // altta o metnin geçtiği mesajlar.
                        if (viewModel.searchResults.isNotEmpty()) {
                            item(key = "mesaj-basligi") {
                                Text(
                                    "Mesajlarda",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 16.dp, bottom = 6.dp, start = 4.dp),
                                )
                            }
                            items(viewModel.searchResults, key = { "arama-" + it.id }) { s ->
                                SearchResultRow(s) { viewModel.openSearchResult(s) }
                                Spacer(Modifier.size(8.dp))
                            }
                        }
                    }
                }
            }
        }

        // Figma FAB — üstteki kalem ikonuyla AYNI aksiyon (yeni grup). Figma'da aksiyon iki
        // yerde tekrar ediyor (hero'daki ikon + FAB); VM'de tek bir "yeni sohbet" karşılığı
        // (`startGroupCreate`) olduğu için ikisi de ona bağlandı — ikinci bir aksiyon icat edilmedi.
        FloatingActionButton(
            onClick = viewModel::startGroupCreate,
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        ) {
            Icon(Icons.Filled.Edit, contentDescription = "Yeni grup")
        }
    }
}

/** Sohbetler başlığındaki gradient hero üzerinde kullanılan yarı saydam beyaz ikon butonu
 *  (Pazar galeri butonuyla aynı desen — `MarketGalleryButton`'ın yuvarlak karşılığı). */
@Composable
private fun HeroIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.18f)),
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

/**
 * "Bana bahsedilenler" (Blok 4.1).
 *
 * Satır bileşeni ARAMA sonucuyla ortak (`SearchResultRow`): ikisi de "hangi sohbette, kim,
 * ne zaman, hangi satır" sorusunu cevaplıyor ve sunucu ikisinde de aynı şekli döndürüyor.
 * Ayrı bir satır çizmek aynı düzeni ikinci kez bakımlamak olurdu.
 */
@Composable
private fun MentionsDialog(viewModel: MessagesViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::closeMentions,
        title = { Text("Bana bahsedilenler") },
        text = {
            when {
                viewModel.mentionsLoading ->
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                viewModel.mentions.isEmpty() ->
                    Text(
                        "Henüz kimse sana @ ile seslenmemiş. Bir sohbette adın anıldığında " +
                            "burada görünecek — sohbeti sessize almış olsan bile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(viewModel.mentions, key = { it.id }) { m ->
                        SearchResultRow(m) { viewModel.openMention(m) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = viewModel::closeMentions) { Text("Kapat") } },
    )
}


/** Sohbet listesindeki sunucu arama sonucu satırı (F12) — hangi sohbette geçtiğini de yazar. */
@Composable
private fun SearchResultRow(sonuc: MessageSearchDto, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(12.dp),
    ) {
        Text(
            sonuc.content.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            // DM'de odanın adı boş → başlık karşı tarafın adıdır (sunucu peer_name gönderiyor).
            listOfNotNull(
                sonuc.peerName ?: sonuc.roomName?.ifBlank { null },
                sonuc.senderName,
                saatKisa(sonuc.createdAt),
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RoomRow(
    room: RoomDto,
    title: String,
    avatarMediaId: String?,
    preview: String,
    typing: Boolean = false,
    online: Boolean = false,
    muted: Boolean = false,
    onClick: () -> Unit,
) {
    val isDm = room.type == "dm"
    // Avatar DM'de kişinin, GRUPTA grubun kendi fotoğrafı (F13); ders odasında ikon kalır
    // (görünümünü kullanıcı yönetmiyor, üyeliği bile academic olaylarından geliyor).
    val avatarliMi = isDm || room.type == "group"
    // FEAT-B-MODERN — satır artık kendi kartını çizmiyor: RoomList tüm satırları TEK büyük
    // beyaz kartın içine koyup aralarına ayraç ekliyor (Figma "B" tasarımı). Burada yalnız
    // tıklama alanı + iç boşluk kaldı; zemin/gölge/köşe RoomList'in kartında.
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (avatarliMi) {
            Box {
                Avatar(avatarMediaId, title, size = 50.dp)
                if (online) {
                    // Çevrimiçi noktası — avatarın sağ altında, zeminle çerçevelenmiş (WhatsApp deseni)
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .size(14.dp)
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(7.dp))
                            .padding(2.dp)
                            .background(Color(0xFF22C55E), RoundedCornerShape(5.dp)),
                    )
                }
            }
        } else {
            Box(
                Modifier.size(50.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp)) }
        }
        Spacer(Modifier.size(13.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // F16: sessize alınmış sohbet — rozet yine görünür, yalnız PUSH susar.
                if (muted) {
                    Spacer(Modifier.size(5.dp))
                    Icon(Icons.Filled.NotificationsOff, contentDescription = "Sessize alındı",
                         tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                }
            }
            // Önizleme varsa son mesaj, yoksa oda türü ("Ders sohbeti" vb.)
            Text(
                preview.ifBlank { roomTypeTr(room.type) },
                fontSize = 13.sp,
                color = if (typing) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // okunmamış varsa önizleme de koyulaşsın (WhatsApp deseni)
                fontWeight = if (room.unreadCount > 0 || typing) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
        Spacer(Modifier.size(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                saatKisa(room.lastMessageAt),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (room.unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (room.unreadCount > 0) {
                Spacer(Modifier.size(4.dp))
                Box(
                    Modifier
                        .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(11.dp))
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (room.unreadCount > 99) "99+" else room.unreadCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

/** ISO zaman → "14:32" (bugünse) ya da "11.08". Ekstra bağımlılık yok, substring yeterli. */
private fun saatKisa(iso: String?): String {
    if (iso.isNullOrBlank() || iso.length < 16) return ""
    val tarih = iso.substring(0, 10)          // 2026-08-11
    val saat = iso.substring(11, 16)          // 14:32
    val bugun = java.time.LocalDate.now().toString()
    return if (tarih == bugun) saat else "${tarih.substring(8, 10)}.${tarih.substring(5, 7)}"
}

/** Kişi kartı — VM'de seçili profil varsa alt sayfayı gösterir, yoksa hiçbir şey çizmez. */
@Composable
private fun ProfilKarti(viewModel: MessagesViewModel) {
    val profil = viewModel.selectedProfile ?: return
    val ogretmen = viewModel.selectedTeacher          // öğretmen değilse null → o satırlar çizilmez
    val ogrenci = viewModel.selectedStudent
    ProfileSheet(
        fullName = profil.fullName,
        role = profil.role,
        avatarMediaId = profil.avatarMediaId,
        // Bölüm adı önce rol-özgü profilden (taze), yoksa rehber projeksiyonundan.
        department = ogretmen?.departmentName ?: ogrenci?.departmentName ?: viewModel.profileDepartment(profil.id),
        online = viewModel.isUserOnline(profil.id),
        loading = viewModel.profileLoading,
        title = ogretmen?.title,
        bio = ogretmen?.bio,
        officeHours = ogretmen?.officeHours,
        officeRoom = ogretmen?.officeRoom,
        faculty = ogrenci?.facultyName,
        classYear = ogrenci?.classYear,
        // Zaten o kişiyle DM'deysen düğme gereksiz; ders/grup odasından açıldıysa DM başlat.
        onMessage = if (viewModel.selectedRoom?.peerId == profil.id) null else {
            {
                viewModel.closeProfile()
                viewModel.openDmWithId(profil.id) {}
            }
        },
        onDismiss = viewModel::closeProfile,
    )
}

// ── Sohbet ───────────────────────────────────────────────────────────────────
@Composable
private fun ChatView(viewModel: MessagesViewModel, room: RoomDto) {
    // Aynı ViewModelStoreOwner → MessagesScreen'dekiyle AYNI örnek. Ayrı bir örnek
    // olsaydı iki farklı çağrı durumu oluşur ve ekran hangisini çizeceğini bilemezdi.
    // Kök çağrı katmanıyla AYNI örnek olmak ZORUNDA (Activity kapsamlı): "ara"ya
    // basınca çağrı bu örnekte kurulur, ekranı çizen katman başka örneğe bakarsa
    // hiçbir şey görünmez.
    val arama = aramaViewModel()
    // Oda değişince "burada arama sürüyor mu" diye sor — grup aramasına sonradan
    // katılmanın tek yolu bu (arama başlarken uygulaması kapalı olan kişi push alır,
    // açan kişi ise bu şeridi görür).
    LaunchedEffect(room.id) {
        if (room.type != "course") arama.odayiIzle(room.id) else arama.surenAramayiUnut()
    }
    // Metin kutusu artık VM'de: @bahsetme algılaması ve alıntı/gönderim mantığı aynı yerde olsun
    // (ekranda kalsaydı VM bahsetme önerisini metne göre üretemezdi).
    val draft = viewModel.messageDraft
    val listState = rememberLazyListState()
    var vurgulanan by remember { mutableStateOf<String?>(null) }   // zıplanan mesaj (kısa parlama)
    var menuAcik by remember { mutableStateOf(false) }             // başlıktaki ⋮ menüsü
    val context = LocalContext.current
    var fullscreenId by remember { mutableStateOf<String?>(null) }   // tam ekran görüntülenen foto media_id'si
    var playerId by remember { mutableStateOf<String?>(null) }       // oynatılan video/ses media_id'si
    var attachMenu by remember { mutableStateOf(false) }             // ataç menüsü açık mı
    var cameraUri by remember { mutableStateOf<Uri?>(null) }         // kamera geçici dosya uri'si
    var hasAudioPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val audioPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasAudioPerm = granted
    }

    // Seçiciler — hepsi seçilince ÖNCE önizleme açar (selectAttachment), göndermez.
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.selectAttachment(uri, "image")
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.selectAttachment(uri, "video")
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) cameraUri?.let { viewModel.selectAttachment(it, "image") }
    }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.selectAttachment(uri, "file")
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.selectAttachment(uri, "audio")
    }

    // Yeni mesaj gelince en alta kaydır.
    LaunchedEffect(viewModel.messages.size) {
        if (viewModel.messages.isNotEmpty()) listState.animateScrollToItem(viewModel.messages.lastIndex)
    }

    // Alıntıya/arama sonucuna dokununca o mesaja zıpla + kısa süre vurgula (F10/F12).
    val hedefMesaj = viewModel.scrollToMessageId
    LaunchedEffect(hedefMesaj) {
        if (hedefMesaj == null) return@LaunchedEffect
        val idx = viewModel.messages.indexOfFirst { it.id == hedefMesaj }
        viewModel.consumeScrollTarget()
        if (idx < 0) return@LaunchedEffect
        listState.animateScrollToItem(idx)
        vurgulanan = hedefMesaj
        delay(1500)                 // parlama sönsün; kalıcı vurgu dikkat dağıtırdı
        vurgulanan = null
    }

    // İndirilen belgeyi harici uygulamada aç (VM tetikler → tek seferlik).
    val fileToOpen = viewModel.fileToOpen
    LaunchedEffect(fileToOpen) {
        if (fileToOpen != null) {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(fileToOpen, viewModel.fileToOpenMime ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching { context.startActivity(Intent.createChooser(intent, "Belgeyi aç")) }
            viewModel.consumeFileToOpen()
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = viewModel::backToRooms) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
            }

            // Başlıkta profil fotoğrafı (WhatsApp): DM'de karşı tarafın avatarı + çevrimiçi noktası,
            // grupta grubun fotoğrafı, ders odasında ikon (görünümünü kullanıcı yönetmiyor).
            // Fotoğrafa dokunmak başlıkla AYNI şeyi yapar (kişi kartı / katılımcı listesi).
            val basligaDokun = {
                if (room.type == "dm") {
                    room.peerId?.let {
                        viewModel.openProfile(it, viewModel.displayName(room), null,
                                              room.peerAvatarMediaId)
                    }
                } else viewModel.openMembers()
            }
            if (room.type == "course") {
                Box(
                    Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .clickable { basligaDokun() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null,
                         tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            } else {
                Box(Modifier.clickable { basligaDokun() }) {
                    Avatar(viewModel.roomAvatarMediaId(room), viewModel.displayName(room), size = 38.dp)
                    if (viewModel.isPeerOnline(room)) {
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .size(12.dp)
                                .background(MaterialTheme.colorScheme.background, CircleShape)
                                .padding(2.dp)
                                .background(Color(0xFF22C55E), CircleShape),
                        )
                    }
                }
            }
            Spacer(Modifier.size(10.dp))

            Column(
                Modifier
                    .weight(1f)
                    // Başlığa dokun → DM'de karşı tarafın kartı, grup ve DERS odasında katılımcı listesi.
                    // Ders odasında liste SALT OKUNUR (üyeliği academic olayları yönetir).
                    // Fotoğrafla aynı davranış (yukarıdaki basligaDokun).
                    .clickable(
                        enabled = (room.type == "dm" && room.peerId != null) ||
                            room.type == "group" || room.type == "course"
                    ) { basligaDokun() },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(viewModel.displayName(room), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                    // F16: sessize alınmış sohbette başlıkta çanla ikonu (WhatsApp deseni).
                    if (viewModel.isMuted(room)) {
                        Spacer(Modifier.size(6.dp))
                        Icon(Icons.Filled.NotificationsOff, contentDescription = "Sessize alındı",
                             tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                }
                // Öncelik: "yazıyor…" > "çevrimiçi" > "son görülme" (F22) > oda türü
                val yaziyor = viewModel.isTyping(room.id)
                val online = viewModel.isPeerOnline(room)
                val sonGorulme = viewModel.peerLastSeen(room)
                Text(
                    when {
                        yaziyor -> "yazıyor…"
                        online -> "çevrimiçi"
                        room.type == "dm" && sonGorulme != null -> sonGorulmeMetni(sonGorulme)
                        room.type == "group" -> "Grup · üyeleri gör"
                        room.type == "course" -> "Ders odası · katılımcıları gör"
                        else -> roomTypeTr(room.type)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (yaziyor || online) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (yaziyor || online) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
            // ── SESLİ / GÖRÜNTÜLÜ ARAMA ──────────────────────────────────────
            // Ders odasında GÖSTERİLMEZ: canlı dersin kendi ekranı var ve orada kayıt,
            // yoklama, özet gibi bambaşka bir akış işliyor.
            if (room.type != "course") {
                IconButton(onClick = { arama.aramaBaslat(room.id, video = false) }) {
                    Icon(Icons.Filled.Call, contentDescription = "Sesli ara", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { arama.aramaBaslat(room.id, video = true) }) {
                    Icon(Icons.Filled.Videocam, contentDescription = "Görüntülü ara", tint = MaterialTheme.colorScheme.primary)
                }
            }
            // Sohbet içinde metin arama (F12) — gerisi ⋮ menüsünde.
            IconButton(onClick = viewModel::openSearch) {
                Icon(Icons.Filled.Search, contentDescription = "Sohbette ara",
                     tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                IconButton(onClick = { menuAcik = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Sohbet menüsü",
                         tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DropdownMenu(expanded = menuAcik, onDismissRequest = { menuAcik = false }) {
                    DropdownMenuItem(
                        text = { Text("Medya") },
                        leadingIcon = { Icon(Icons.Filled.PhotoLibrary, null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = { menuAcik = false; viewModel.openGallery() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (viewModel.isMuted(room)) "Sessizliği kaldır" else "Sessize al") },
                        leadingIcon = {
                            Icon(if (viewModel.isMuted(room)) Icons.Filled.Notifications
                                 else Icons.Filled.NotificationsOff, null, tint = MaterialTheme.colorScheme.primary)
                        },
                        onClick = { menuAcik = false; viewModel.toggleMute(room) },
                    )
                    // Grup adı/fotoğrafı yalnız YÖNETİCİ değiştirebilir; ders odasının adı
                    // academic'ten geldiği için orada seçenek hiç gösterilmez.
                    if (viewModel.isGroupRoom && viewModel.amGroupAdmin) {
                        DropdownMenuItem(
                            text = { Text("Grubu düzenle") },
                            leadingIcon = { Icon(Icons.Filled.Edit, null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = { menuAcik = false; viewModel.openGroupEdit() },
                        )
                    }
                }
            }
        }

        // Odada arama SÜRÜYORSA katılma şeridi. Grup aramasına sonradan katılmanın
        // tek yolu bu: arama başladığında uygulaması kapalı olan push alır, açık olan
        // canlı olay alır, sohbeti sonradan açan ise burayı görür.
        arama.surenArama?.let { a ->
            OngoingCallBanner(onJoin = { arama.katil(a) })
        }

        // F17: sabitlenmiş mesaj şeridi — herkes aynısını görür; dokun → o mesaja zıpla.
        if (room.pinnedMessageId != null) {
            PinnedBanner(
                content = room.pinnedContent,
                canUnpin = viewModel.canPin,
                onClick = { viewModel.jumpToMessage(room.pinnedMessageId) },
                onUnpin = viewModel::unpinMessage,
            )
        }

        // F12: arama çubuğu — açıkken mesaj listesinin ÜSTÜNDE sonuçları gösterir.
        if (viewModel.searchOpen) {
            ChatSearchBar(viewModel)
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                viewModel.isLoading && viewModel.messages.isEmpty() ->
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.Center))
                viewModel.messages.isEmpty() ->
                    CenterIconText(Icons.Outlined.ChatBubbleOutline, "Henüz mesaj yok.\nİlk mesajı sen yaz.")
                else -> LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(viewModel.messages, key = { it.id }) { m ->
                        val baskasinin = m.senderId != viewModel.myUserId
                        MessageBubble(
                            viewModel = viewModel,
                            message = m,
                            isMine = !baskasinin,
                            downloading = viewModel.downloadingMediaId == m.mediaId,
                            showSender = room.type != "dm" && baskasinin,
                            // F13: grup/ders odasında baloncuk yanında gönderen avatarı.
                            // Avatar users_read projeksiyonundan üye listesiyle geliyor (ek çağrı yok).
                            showAvatar = room.type != "dm" && baskasinin,
                            avatarMediaId = viewModel.members
                                .firstOrNull { it.userId == m.senderId }?.avatarMediaId,
                            vurgulu = vurgulanan == m.id,
                            onSenderClick = { viewModel.openProfile(m.senderId, m.senderName) },
                            onImageClick = { fullscreenId = it },
                            onPlayClick = { playerId = it },
                            onFileClick = { viewModel.openDocument(m) },
                        )
                    }
                }
            }
        }

        viewModel.errorMessage?.let { msg ->
            Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }

        // F20: "@" yazılınca üye önerileri (metin kutusunun hemen üstünde).
        MentionSuggestions(viewModel)

        // F10: yanıtlanan mesajın alıntı şeridi (metin kutusunun üstünde).
        viewModel.replyingTo?.let { yanit ->
            ReplyStrip(
                message = yanit,
                senderLabel = if (yanit.senderId == viewModel.myUserId) "Sen"
                              else yanit.senderName ?: "Mesaj",
                onCancel = viewModel::cancelReply,
            )
        }

        // Bekleyen ek varsa: önizleme + açıklama + gönder (yüklenirken spinner). Yoksa: normal mesaj kutusu.
        val pending = viewModel.pendingAttachment
        if (pending != null) {
            PendingAttachmentPanel(pending, viewModel)
        } else {
            // DİKKAT: kayıt sürerken de bu Row/mic MOUNT'ta kalır (aksi halde basılı-tut jesti iptal olur) —
            // ortadaki alan metin kutusu ↔ kayıt göstergesi arasında değişir, mic yerinde durur.
            val recording = viewModel.isRecording
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Ataç: menü aç → foto/video/kamera/belge/ses. (Kayıtta gizli.)
                if (!recording) {
                    Box {
                        IconButton(onClick = { attachMenu = true }, enabled = !viewModel.isSending) {
                            Icon(Icons.Filled.AttachFile, contentDescription = "Ek", tint = MaterialTheme.colorScheme.primary)
                        }
                        AttachMenu(
                            expanded = attachMenu,
                            onDismiss = { attachMenu = false },
                            onPhoto = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            onVideo = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                            onCamera = { val u = createImageUri(context); cameraUri = u; cameraLauncher.launch(u) },
                            onDocument = { docPicker.launch(arrayOf("*/*")) },
                            onAudio = { audioPicker.launch(arrayOf("audio/*")) },
                        )
                    }
                }
                Box(Modifier.weight(1f)) {
                    if (recording) {
                        RecordingIndicator(viewModel.recordingSeconds)
                    } else {
                        OutlinedTextField(
                            value = draft,
                            // onDraftChange hem "yazıyor" sinyalini gönderir hem "@" algılar (F20).
                            onValueChange = { viewModel.onDraftChange(it, room.id) },
                            placeholder = { Text("Mesaj yaz…") },
                            shape = RoundedCornerShape(24.dp),
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                // Metin varsa Gönder; boşsa/kayıtta Mikrofon (basılı tut → kaydet, bırak → gönder).
                if (!recording && draft.isNotBlank()) {
                    IconButton(
                        // Metni VM temizler (gönderim başarılıysa) — burada sıfırlansaydı
                        // hata durumunda kullanıcının yazdığı kaybolurdu.
                        onClick = { viewModel.send(draft) },
                        enabled = !viewModel.isSending,
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gönder", tint = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    MicButton(
                        enabled = !viewModel.isSending,
                        onStart = {
                            if (hasAudioPerm) viewModel.startRecording()
                            else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onStop = { viewModel.stopRecordingAndSend() },
                        onCancel = { viewModel.cancelRecording() },
                    )
                }
            }
        }
    }

    // Tam ekran görüntüleyiciler (baloncuğa dokununca). Dialog = ayrı pencere, konumdan bağımsız.
    fullscreenId?.let { id -> FullscreenImageDialog(id) { fullscreenId = null } }
    playerId?.let { id -> FullscreenPlayerDialog(viewModel, id) { playerId = null } }

    // Faz 4 katmanları — hepsi sohbetin ÜSTÜNDE açılır.
    viewModel.actionMessage?.let { m -> MessageActionSheet(viewModel, m) }   // uzun bas menüsü
    ForwardDialog(viewModel)                                                 // ilet (forwarding null ise çizmez)
    if (viewModel.galleryOpen) MediaGalleryDialog(viewModel) { fullscreenId = it }
    if (viewModel.mentionsOpen) MentionsDialog(viewModel)
    if (viewModel.boslukAcik) OrtakBoslukSheet(viewModel)   // Blok 5: ortak boş saat sonucu
    if (viewModel.groupEditOpen) GroupEditDialog(viewModel)
}

/**
 * Odada süren aramaya katılma şeridi.
 *
 * Ayrı bir "katıl" ucu YOK ve gerekmiyor: sunucudaki `POST /calls` idempotent olduğu
 * için başlıktaki arama düğmesi de aynı odaya sokardı. Bu şerit yalnız görünürlük
 * sağlıyor — "burada bir arama var" bilgisi sohbeti açan kişiye başka türlü ulaşmıyor.
 */
@Composable
private fun OngoingCallBanner(onJoin: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF25D366).copy(alpha = 0.16f))   // WhatsApp yeşili tonu
            .clickable { onJoin() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Sesli mi görüntülü mü ayrımı YOK: kamera sunucuda tutulmuyor, kişi başına
        // bir tercih (biri kamerasını açmışken diğeri kapalı olabilir). Katılan mikrofonla
        // girer, isterse içeriden kamerayı açar.
        Icon(
            Icons.Filled.Call,
            contentDescription = null,
            tint = Color(0xFF128C7E),
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.size(10.dp))
        Text(
            "Arama sürüyor — katılmak için dokun",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** F17: sabitlenmiş mesaj şeridi. Sabitleme ODAYA ait → herkes aynısını görür. */
@Composable
private fun PinnedBanner(content: String?, canUnpin: Boolean, onClick: () -> Unit, onUnpin: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
            .clickable { onClick() }
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.size(8.dp))
        Text(
            content?.ifBlank { "Sabitlenmiş mesaj" } ?: "Sabitlenmiş mesaj",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (canUnpin) {
            IconButton(onClick = onUnpin, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Sabitlemeyi kaldır",
                     tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/**
 * F12: sohbet içi arama çubuğu + sonuç listesi.
 *
 * Arama SUNUCUDA yapılıyor (trigram index) — sohbet listesindeki eski arama mobilde süzüyordu
 * ama o yalnız YÜKLÜ son mesaja bakabiliyordu; geçmişte arama ancak sunucuda mümkün.
 */
@Composable
private fun ChatSearchBar(viewModel: MessagesViewModel) {
    val toplam = viewModel.searchMatchCount
    val yeterliSorgu = viewModel.searchQuery.trim().length >= 2

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = viewModel.searchQuery,
            onValueChange = viewModel::onSearchQueryChange,
            placeholder = { Text("Mesajlarda ara…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = viewModel::closeSearch) {
                    Icon(Icons.Filled.Close, contentDescription = "Aramayı kapat")
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(6.dp))

        // Sayaç + ↑/↓ — WhatsApp'ta arama SONUÇ LİSTESİ değil, sohbetin içinde gezinmedir.
        // "n / toplam" ve iki ok: ↑ geçmişe, ↓ bugüne. Uçlarda ok pasifleşir (başa sarmaz).
        when {
            viewModel.searchBusy ->
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))

            yeterliSorgu && toplam == 0 ->
                Text("0", style = MaterialTheme.typography.labelMedium,
                     color = MaterialTheme.colorScheme.onSurfaceVariant)

            toplam > 0 -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${viewModel.searchIndex + 1}/$toplam",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                // ↑ = daha eski (index artar) — en eskideyken pasif.
                IconButton(
                    onClick = viewModel::previousMatch,
                    enabled = viewModel.searchIndex < toplam - 1,
                    modifier = Modifier.size(34.dp),
                ) { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Önceki eşleşme") }
                // ↓ = daha yeni (index azalır) — en yenideyken pasif.
                IconButton(
                    onClick = viewModel::nextMatch,
                    enabled = viewModel.searchIndex > 0,
                    modifier = Modifier.size(34.dp),
                ) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Sonraki eşleşme") }
            }
        }
    }
}

/** F20: "@" yazılınca çıkan üye önerileri. Liste ODANIN ÜYELERİNDEN (rehberin tamamı değil). */
@Composable
private fun MentionSuggestions(viewModel: MessagesViewModel) {
    val adaylar = viewModel.mentionCandidates
    if (adaylar.isEmpty()) return
    LazyColumn(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 180.dp)
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        items(adaylar, key = { it.userId }) { uye ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.pickMention(uye) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(uye.avatarMediaId, uye.fullName ?: "?", size = 28.dp)
                Spacer(Modifier.size(10.dp))
                Text(uye.fullName ?: "", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** F18: sohbette paylaşılan medya — ızgara görünüm (ayrı uç değil, mesaj listesinin süzülmüşü). */
@Composable
private fun MediaGalleryDialog(viewModel: MessagesViewModel, onImageClick: (String) -> Unit) {
    Dialog(onDismissRequest = viewModel::closeGallery, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Paylaşılan medya", fontSize = 20.sp, fontWeight = FontWeight.Bold,
                     modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground)
                IconButton(onClick = viewModel::closeGallery) {
                    Icon(Icons.Filled.Close, contentDescription = "Kapat")
                }
            }
            when {
                viewModel.galleryLoading ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                viewModel.galleryItems.isEmpty() ->
                    CenterIconText(Icons.Filled.PhotoLibrary, "Bu sohbette paylaşılan medya yok.")
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(viewModel.galleryItems, key = { it.id }) { m ->
                        val mediaId = m.mediaId ?: return@items
                        Box(
                            Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    // Yalnız fotoğraf tam ekran açılır; diğer türlerde ızgarada
                                    // tür ikonu gösterilip dokunuş yok sayılır (oynatma sohbette).
                                    if (m.mediaKind == "image") { viewModel.closeGallery(); onImageClick(mediaId) }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (m.mediaKind == "image") {
                                AsyncImage(
                                    model = NetworkModule.mediaRawUrl(mediaId),
                                    contentDescription = "Fotoğraf",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(kindIcon(m.mediaKind ?: "file"), contentDescription = null,
                                     tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** F13: grup adı + fotoğrafı düzenleme (yalnız grup yöneticisi). */
@Composable
private fun GroupEditDialog(viewModel: MessagesViewModel) {
    val room = viewModel.selectedRoom ?: return
    var ad by remember { mutableStateOf(room.name) }
    val fotoSecici = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.changeGroupPhoto(uri)
    }

    AlertDialog(
        onDismissRequest = viewModel::closeGroupEdit,
        title = { Text("Grubu düzenle") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(contentAlignment = Alignment.Center) {
                    Avatar(room.avatarMediaId, room.name, size = 84.dp)
                    if (viewModel.groupBusy) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp,
                                                  modifier = Modifier.size(28.dp))
                    }
                }
                Spacer(Modifier.size(8.dp))
                Row {
                    TextButton(onClick = {
                        fotoSecici.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text("Fotoğraf seç") }
                    if (room.avatarMediaId != null) {
                        TextButton(onClick = viewModel::removeGroupPhoto) {
                            Text("Kaldır", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = ad,
                    onValueChange = { ad = it },
                    label = { Text("Grup adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { viewModel.renameGroup(ad); viewModel.closeGroupEdit() },
                enabled = ad.isNotBlank() && !viewModel.groupBusy,
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = viewModel::closeGroupEdit) { Text("Kapat") } },
    )
}

/** F22: "en son ne zaman görüldü" → "bugün 14:32'de görüldü" / "11.08'de görüldü". */
private fun sonGorulmeMetni(iso: String): String {
    if (iso.length < 16) return "çevrimdışı"
    val tarih = iso.substring(0, 10)
    val saat = iso.substring(11, 16)
    val bugun = java.time.LocalDate.now().toString()
    return if (tarih == bugun) "bugün $saat'de görüldü"
           else "${tarih.substring(8, 10)}.${tarih.substring(5, 7)}'de görüldü"
}

// Ataç menüsü — 5 medya kaynağı. Seçim önizleme açar (hemen göndermez).
@Composable
private fun AttachMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onPhoto: () -> Unit,
    onVideo: () -> Unit,
    onCamera: () -> Unit,
    onDocument: () -> Unit,
    onAudio: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text("Fotoğraf") }, leadingIcon = { Icon(Icons.Filled.Photo, null, tint = MaterialTheme.colorScheme.primary) },
            onClick = { onDismiss(); onPhoto() })
        DropdownMenuItem(text = { Text("Video") }, leadingIcon = { Icon(Icons.Filled.Videocam, null, tint = MaterialTheme.colorScheme.primary) },
            onClick = { onDismiss(); onVideo() })
        DropdownMenuItem(text = { Text("Kamera") }, leadingIcon = { Icon(Icons.Filled.PhotoCamera, null, tint = MaterialTheme.colorScheme.primary) },
            onClick = { onDismiss(); onCamera() })
        DropdownMenuItem(text = { Text("Belge") }, leadingIcon = { Icon(Icons.Filled.InsertDriveFile, null, tint = MaterialTheme.colorScheme.primary) },
            onClick = { onDismiss(); onDocument() })
        DropdownMenuItem(text = { Text("Ses") }, leadingIcon = { Icon(Icons.Filled.AudioFile, null, tint = MaterialTheme.colorScheme.primary) },
            onClick = { onDismiss(); onAudio() })
    }
}

// Kamera için cache/camera altında geçici jpeg → FileProvider uri (TakePicture buraya yazar).
private fun createImageUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "cam_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

// Mikrofon — WhatsApp gibi BASILI TUT: bas→kaydet, bırak→gönder (jest iptaliyse onCancel).
@Composable
private fun MicButton(enabled: Boolean, onStart: () -> Unit, onStop: () -> Unit, onCancel: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        onStart()
                        val released = tryAwaitRelease()   // parmak kalkana kadar bekler
                        if (released) onStop() else onCancel()
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Mic, contentDescription = "Sesli mesaj (basılı tut)", tint = MaterialTheme.colorScheme.primary)
    }
}

// Kayıt göstergesi — kırmızı nokta + süre + ipucu (metin kutusunun yerini alır; mic yerinde kalır).
@Composable
private fun RecordingIndicator(seconds: Int) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFE53935)))
        Spacer(Modifier.size(8.dp))
        Text(formatSeconds(seconds), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
        Spacer(Modifier.weight(1f))
        Text("Bırakınca gönderilir", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

private fun formatSeconds(s: Int): String = "%d:%02d".format(s / 60, s % 60)

// ── Ek gönderme önizlemesi (küçük önizleme + açıklama + gönder; yüklenirken spinner) ─────────
@Composable
private fun PendingAttachmentPanel(att: PendingAttachment, viewModel: MessagesViewModel) {
    var caption by remember { mutableStateOf("") }
    val sending = viewModel.isSending

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // İptal (gönderim sürerken kapalı).
        IconButton(onClick = viewModel::clearPendingAttachment, enabled = !sending) {
            Icon(Icons.Filled.Close, contentDescription = "İptal", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Küçük önizleme (görselde resim, diğerlerinde tür ikonu); yüklenirken üstünde dönen spinner.
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            if (att.kind == "image") {
                AsyncImage(
                    model = att.uri,
                    contentDescription = "Seçilen fotoğraf",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)),
                )
            } else {
                Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(kindIcon(att.kind), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp)) }
            }
            if (sending) {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                }
            }
        }
        Spacer(Modifier.size(8.dp))
        OutlinedTextField(
            value = caption,
            onValueChange = { caption = it },
            placeholder = { Text("Açıklama ekle…") },
            shape = RoundedCornerShape(24.dp),
            maxLines = 3,
            enabled = !sending,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(8.dp))
        if (sending) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
        } else {
            IconButton(onClick = { viewModel.sendPendingAttachment(caption) }) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gönder", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private fun kindIcon(kind: String) = when (kind) {
    "video" -> Icons.Filled.Videocam
    "audio" -> Icons.Filled.AudioFile
    else -> Icons.Filled.InsertDriveFile
}

// ── Tam ekran fotoğraf (pinch-zoom + kapat) ──────────────────────────────────
@Composable
private fun FullscreenImageDialog(mediaId: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        var scale by remember { mutableStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        val transform = rememberTransformableState { zoomChange, panChange, _ ->
            scale = (scale * zoomChange).coerceIn(1f, 5f)
            offset = if (scale > 1f) offset + panChange else Offset.Zero
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.97f))) {
            AsyncImage(
                model = NetworkModule.mediaRawUrl(mediaId),
                contentDescription = "Fotoğraf",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y)
                    .transformable(transform),
            )
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Kapat", tint = Color.White)
            }
        }
    }
}

// ── Tam ekran video/ses oynatıcı (ExoPlayer + PlayerView) ────────────────────
@OptIn(UnstableApi::class)
@Composable
private fun FullscreenPlayerDialog(viewModel: MessagesViewModel, mediaId: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val player = remember(mediaId) { viewModel.createPlayer(mediaId) }
        DisposableEffect(player) { onDispose { player.release() } }   // pencere kapanınca player'ı bırak
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } },
                modifier = Modifier.fillMaxSize(),
            )
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Kapat", tint = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    viewModel: MessagesViewModel,
    message: MessageDto,
    isMine: Boolean,
    downloading: Boolean,
    showSender: Boolean = false,          // ders/grup odasında başkasının mesajında gönderen adı
    showAvatar: Boolean = false,          // F13: grup/ders odasında baloncuk yanında gönderen avatarı
    avatarMediaId: String? = null,
    vurgulu: Boolean = false,             // aramadan/alıntıdan zıplandı → kısa süre vurgulanır
    onSenderClick: () -> Unit = {},
    onImageClick: (String) -> Unit,
    onPlayClick: (String) -> Unit,
    onFileClick: () -> Unit,
) {
    // F10: sağa kaydır → yanıtla (WhatsApp jesti). Parmak kalkınca eşiği geçtiyse tetiklenir.
    var suruklemeX by remember(message.id) { mutableStateOf(0f) }
    val esik = 120f

    Row(
        Modifier
            .fillMaxWidth()
            .pointerInput(message.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (suruklemeX > esik && !message.isDeleted) viewModel.startReply(message)
                        suruklemeX = 0f
                    },
                    onDragCancel = { suruklemeX = 0f },
                ) { _, delta ->
                    // Yalnız SAĞA kaydırma sayılır; sol tarafa esneme yok (liste kaydırmasıyla
                    // karışmasın diye üst sınır da var).
                    suruklemeX = (suruklemeX + delta).coerceIn(0f, esik * 1.4f)
                }
            }
            .graphicsLayer { translationX = suruklemeX },
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        // Grup/ders odasında başkasının baloncuğunun SOLUNDA gönderen avatarı (WhatsApp deseni).
        if (showAvatar) {
            Avatar(avatarMediaId, message.senderName ?: "?", size = 28.dp,
                   modifier = Modifier.padding(end = 6.dp).clickable { onSenderClick() })
        }
        // Baloncuk + tepki çipleri tek sütunda: çipler baloncuğun DIŞINDA, ALTINDA durur
        // (WhatsApp'ta da öyle — baloncuğun içine girseler metinle karışır ve baloncuğu şişirirler).
        Column(horizontalAlignment = if (isMine) Alignment.End else Alignment.Start) {
            Column(
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    // clip ÖNCE: uzun-bas dalgası (ripple) baloncuğun yuvarlak köşelerine kırpılsın,
                    // köşelerden taşmasın.
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        when {
                            vurgulu -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)   // zıplanan mesaj kısa süre parlar
                            isMine -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                    // Uzun bas → eylem sayfası (yanıtla/tepki/kopyala/ilet/sabitle/sil).
                    // Silinmiş mesajda VM zaten açmıyor.
                    .combinedClickable(onLongClick = { viewModel.openActions(message) }, onClick = {})
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                // F14: "herkesten silin"miş mesaj — satır DURUR (alıntı zinciri kopmasın), içeriği yok.
                if (message.isDeleted) {
                    Text(
                        "Bu mesaj silindi",
                        color = (if (isMine) Color.White else MaterialTheme.colorScheme.onSurface).copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    BaloncukAltSatiri(viewModel, message, isMine)
                    return@Column
                }

                // Gönderen adı (yalnız ders/grup odasında, başkasının baloncuğunda) — dokun → kişi kartı.
                if (showSender && !message.senderName.isNullOrBlank()) {
                    Text(
                        message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 2.dp).clickable { onSenderClick() },
                    )
                }

                // F10: alıntı şeridi — dokun → yanıtlanan mesaja zıpla.
                QuotedPreview(message, isMine) { viewModel.jumpToMessage(message.replyToId) }

                // Medya türüne göre: foto (tam ekran), video (oynatıcı), ses (baloncuk içi), belge (indir+aç).
                val mediaId = message.mediaId
                if (mediaId != null) {
                    when (message.mediaKind) {
                        "image" -> AsyncImage(
                            model = NetworkModule.mediaRawUrl(mediaId),
                            contentDescription = "Fotoğraf",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .padding(bottom = if (!message.content.isNullOrBlank()) 6.dp else 2.dp)
                                .size(220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                // Görselin kendi combinedClickable'ı: yoksa uzun bas jesti burada
                                // yutulur ve fotoğrafa uzun basınca eylem sayfası açılmazdı.
                                .combinedClickable(
                                    onClick = { onImageClick(mediaId) },
                                    onLongClick = { viewModel.openActions(message) },
                                ),
                        )
                        "video" -> VideoBubble { onPlayClick(mediaId) }
                        // F19: ses artık baloncuğun İÇİNDE çalıyor (eskiden tam ekran siyah oynatıcıdaydı).
                        "audio" -> InlineAudioBubble(viewModel, mediaId, isMine)
                        else -> FileBubble(isMine, downloading) { onFileClick() }
                    }
                }

                // Metin (varsa; medya-only mesajda null olabilir). @bahsetmeler vurgulanır (F20).
                if (!message.content.isNullOrBlank()) {
                    Text(
                        bahsetmeliMetin(message, viewModel, isMine),
                        color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }

                BaloncukAltSatiri(viewModel, message, isMine)
            }

            // F11: tepki çipleri baloncuğun ALTINDA. Negatif offset ile üstteki baloncuğa hafifçe
            // biniyor (WhatsApp görünümü); çipe dokunmak kendi tepkini koyar/kaldırır.
            ReactionChips(message.reactions.orEmpty()) { emoji ->
                viewModel.toggleReaction(message.id, emoji)
            }
        }
    }
}

/**
 * Baloncuğun alt satırı: saat + (kendi mesajımda) okundu tiki (F15).
 *
 * ColumnScope uzantısı olması ŞART: `fillMaxWidth()` kullanılsaydı baloncuk kısa bir mesajda
 * bile widthIn'in üst sınırına (300dp) yayılırdı. `align(End)` genişliği zorlamadan sağa yaslar.
 */
@Composable
private fun ColumnScope.BaloncukAltSatiri(viewModel: MessagesViewModel, message: MessageDto, isMine: Boolean) {
    val renk = if (isMine) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.align(Alignment.End).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(hhmm(message.createdAt), color = renk, fontSize = 10.sp)
        // Okundu bilgisi YALNIZ kendi mesajlarımda anlamlı. DM'de çift tik, grupta "okuyan sayısı" —
        // ikisi de room_members.last_read_at'ten TÜRETİLİYOR (mesaj başına okundu satırı yok).
        if (isMine && !message.isDeleted) {
            val odaTipi = viewModel.selectedRoom?.type
            Spacer(Modifier.size(4.dp))
            if (odaTipi == "dm") {
                val okundu = viewModel.isReadByPeer(message)
                Icon(
                    if (okundu) Icons.Filled.DoneAll else Icons.Filled.Done,
                    contentDescription = if (okundu) "Okundu" else "Gönderildi",
                    tint = if (okundu) Color(0xFF7DD3FC) else renk,   // okunduğunda mavi (WhatsApp)
                    modifier = Modifier.size(14.dp),
                )
            } else {
                val sayi = viewModel.readCount(message)
                if (sayi > 0) {
                    Icon(Icons.Filled.DoneAll, contentDescription = "Okuyan", tint = Color(0xFF7DD3FC),
                         modifier = Modifier.size(14.dp))
                    Text(" $sayi", color = renk, fontSize = 10.sp)
                }
            }
        }
    }
}

/**
 * Mesaj metnindeki "@Ad Soyad" parçalarını vurgular (F20).
 *
 * Ayrıştırma İSMİ ARAYARAK yapılıyor, "@"den sonrasını tahmin ederek değil: adlar boşluk
 * içerdiği için "@Ali Veli"nin nerede bittiği metne bakarak bilinemez. Kimin anıldığını
 * zaten sunucu söylüyor (mention_ids) → o kişilerin adları metinde aranıyor.
 */
@Composable
private fun bahsetmeliMetin(message: MessageDto, viewModel: MessagesViewModel, isMine: Boolean): AnnotatedString {
    val metin = message.content.orEmpty()
    val anilanIdler = message.mentionIds.orEmpty()
    // Arama açıkken eşleşen metin SARI zeminle vurgulanır (WhatsApp deseni).
    val aranan = if (viewModel.searchOpen) viewModel.searchQuery.trim() else ""

    if (anilanIdler.isEmpty() && aranan.length < 2) return AnnotatedString(metin)

    val adlar = viewModel.members
        .filter { it.userId in anilanIdler }
        .mapNotNull { it.fullName }
        .map { "@$it" }

    val vurguRengi = if (isMine) Color(0xFFD8D2FF) else MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        append(metin)
        // 1) @bahsetmeler — marka rengi + kalın
        adlar.forEach { etiket ->
            var i = metin.indexOf(etiket)
            while (i >= 0) {
                addStyle(SpanStyle(color = vurguRengi, fontWeight = FontWeight.SemiBold),
                         i, i + etiket.length)
                i = metin.indexOf(etiket, i + etiket.length)
            }
        }
        // 2) Arama eşleşmesi — sarı zemin, koyu yazı. Bahsetmeden SONRA uygulanıyor ki
        //    ikisi çakışınca arama vurgusu üstte kalsın (kullanıcı o an onu arıyor).
        //    Büyük/küçük harf duyarsız: sunucu da ILIKE ile eşleştiriyor.
        if (aranan.length >= 2) {
            var i = metin.indexOf(aranan, ignoreCase = true)
            while (i >= 0) {
                addStyle(
                    SpanStyle(background = Color(0xFFFFE066), color = Color(0xFF1A1A1A),
                              fontWeight = FontWeight.SemiBold),
                    i, i + aranan.length,
                )
                i = metin.indexOf(aranan, i + aranan.length, ignoreCase = true)
            }
        }
    }
}

// Video baloncuğu — siyah kutu + büyük oynat ikonu; dokununca tam ekran oynatıcı.
@Composable
private fun VideoBubble(onClick: () -> Unit) {
    Box(
        Modifier
            .padding(bottom = 6.dp)
            .size(width = 220.dp, height = 140.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Filled.PlayCircle, contentDescription = "Videoyu oynat", tint = Color.White, modifier = Modifier.size(52.dp)) }
}

/**
 * Sesli mesaj — baloncuğun İÇİNDE oynar (F19). Eskiden tam ekran siyah oynatıcı açılıyordu;
 * WhatsApp'ta ses sohbetin akışını bozmadan yerinde çalar.
 *
 * Oynatıcı TEMBEL kurulur: her ses baloncuğu için peşinen ExoPlayer açsaydık, 20 sesli mesajlık
 * bir sohbette 20 oynatıcı + 20 soket açılırdı. İlk dokunuşta kurulur, baloncuk ekrandan
 * çıkınca (DisposableEffect) bırakılır.
 */
@Composable
private fun InlineAudioBubble(viewModel: MessagesViewModel, mediaId: String, isMine: Boolean) {
    var player by remember(mediaId) { mutableStateOf<ExoPlayer?>(null) }
    var playing by remember(mediaId) { mutableStateOf(false) }
    var oran by remember(mediaId) { mutableStateOf(0f) }
    var konum by remember(mediaId) { mutableStateOf(0L) }

    DisposableEffect(mediaId) { onDispose { player?.release() } }

    // İlerleme çubuğu: oynarken 200 ms'de bir tazelenir. Sadece oynarken dönüyor →
    // duran baloncuk CPU harcamaz.
    LaunchedEffect(player, playing) {
        val p = player ?: return@LaunchedEffect
        while (playing) {
            konum = p.currentPosition
            val toplam = p.duration
            oran = if (toplam > 0) (konum.toFloat() / toplam).coerceIn(0f, 1f) else 0f
            if (p.playbackState == Player.STATE_ENDED) {
                playing = false; oran = 1f
                p.seekTo(0); p.pause()          // baştan dinlenebilsin
            }
            delay(200)
        }
    }

    val renk = if (isMine) Color.White else MaterialTheme.colorScheme.primary
    Row(
        Modifier.padding(horizontal = 4.dp, vertical = 4.dp).widthIn(min = 180.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = {
                val mevcut = player
                if (mevcut == null) {
                    player = viewModel.createPlayer(mediaId)   // createPlayer playWhenReady=true
                    playing = true
                } else if (mevcut.isPlaying) {
                    mevcut.pause(); playing = false
                } else {
                    mevcut.play(); playing = true
                }
            },
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (playing) "Duraklat" else "Sesi oynat",
                tint = renk,
            )
        }
        Spacer(Modifier.size(6.dp))
        Column(Modifier.weight(1f)) {
            LinearProgressIndicator(
                progress = { oran },
                color = renk,
                trackColor = renk.copy(alpha = 0.25f),
                modifier = Modifier.fillMaxWidth().height(3.dp),
            )
            Spacer(Modifier.size(3.dp))
            Text(
                if (konum > 0) formatSeconds((konum / 1000).toInt()) else "Sesli mesaj",
                color = if (isMine) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
            )
        }
    }
}

// Belge baloncuğu — dosya ikonu + "aç"; dokununca indirilir ve harici uygulamada açılır (indirirken spinner).
@Composable
private fun FileBubble(isMine: Boolean, downloading: Boolean, onClick: () -> Unit) {
    val tint = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.clickable(enabled = !downloading) { onClick() }.padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (downloading) {
            CircularProgressIndicator(color = tint, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        } else {
            Icon(Icons.Filled.InsertDriveFile, contentDescription = null, tint = tint)
        }
        Spacer(Modifier.size(6.dp))
        Text(if (downloading) "İndiriliyor…" else "Belgeyi aç", color = tint, style = MaterialTheme.typography.bodyMedium)
    }
}

// ── Yardımcılar ──────────────────────────────────────────────────────────────
@Composable
private fun CenterText(text: String, color: Color) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = color, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CenterIconText(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
        Spacer(Modifier.size(12.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun roomTypeTr(type: String): String = when (type) {
    "course" -> "Ders odası"
    "group" -> "Grup"
    "dm" -> "Özel mesaj"
    else -> type
}

// ISO "…T12:23:33…" → "12:23" (basit; TZ dönüşümü sonra).
private fun hhmm(iso: String): String = if (iso.length >= 16 && iso[10] == 'T') iso.substring(11, 16) else ""
