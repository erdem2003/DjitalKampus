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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.bitirmeprojesi.universitynet.data.network.dto.MessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.RoomDto
import com.bitirmeprojesi.universitynet.di.NetworkModule
import com.bitirmeprojesi.universitynet.ui.common.Avatar
import com.bitirmeprojesi.universitynet.ui.common.ProfileSheet
import java.io.File

private val Brand = Color(0xFF6A5AE0)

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
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Sohbetler", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Text("Ders odalarındaki mesajlar", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = viewModel::startGroupCreate) {
                Icon(Icons.Filled.GroupAdd, contentDescription = "Yeni grup", tint = Brand)
            }
            if (showLogout) {
                IconButton(onClick = { viewModel.logout(onLoggedOut) }) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Çıkış yap", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Arama — Keşfet'teki kutunun aynısı; oda adı/kişi adı + son mesaj metninde arar (mobilde süzülür).
        OutlinedTextField(
            value = viewModel.roomQuery,
            onValueChange = viewModel::onRoomQueryChange,
            placeholder = { Text("Sohbetlerde ara…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (viewModel.roomQuery.isNotBlank()) {
                    IconButton(onClick = { viewModel.onRoomQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Aramayı temizle")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
        )

        Box(Modifier.fillMaxSize()) {
            val odalar = viewModel.filteredRooms
            when {
                viewModel.isLoading && viewModel.rooms.isEmpty() ->
                    CircularProgressIndicator(color = Brand, modifier = Modifier.align(Alignment.Center))

                viewModel.errorMessage != null && viewModel.rooms.isEmpty() ->
                    CenterText(viewModel.errorMessage!!, MaterialTheme.colorScheme.error)

                viewModel.rooms.isEmpty() ->
                    CenterIconText(Icons.Outlined.ChatBubbleOutline, "Henüz sohbet yok.\nBir derse kaydedildiğinde odası burada görünür.\nSağ üstteki düğmeyle grup kurabilirsin.")

                odalar.isEmpty() ->
                    CenterIconText(Icons.Outlined.ChatBubbleOutline, "Aramaya uyan sohbet yok.")

                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(odalar, key = { it.id }) { r ->
                        RoomRow(
                            room = r,
                            title = viewModel.displayName(r),
                            avatarMediaId = viewModel.roomAvatarMediaId(r),
                            preview = if (viewModel.isTyping(r.id)) "yazıyor…" else viewModel.lastMessagePreview(r),
                            typing = viewModel.isTyping(r.id),
                            online = viewModel.isPeerOnline(r),
                        ) { viewModel.openRoom(r) }
                    }
                }
            }
        }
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
    onClick: () -> Unit,
) {
    val isDm = room.type == "dm"
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // DM'de kişinin avatarı (yoksa baş harfi); ders/grupta sohbet ikonu.
        if (isDm) {
            Box {
                Avatar(avatarMediaId, title, size = 44.dp)
                if (online) {
                    // Çevrimiçi noktası — avatarın sağ altında, zeminle çerçevelenmiş (WhatsApp deseni)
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
        } else {
            Box(
                Modifier.size(44.dp).background(Brand.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = Brand, modifier = Modifier.size(22.dp)) }
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            // Önizleme varsa son mesaj, yoksa oda türü ("Ders sohbeti" vb.)
            Text(
                preview.ifBlank { roomTypeTr(room.type) },
                style = MaterialTheme.typography.bodySmall,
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
                style = MaterialTheme.typography.labelSmall,
                color = if (room.unreadCount > 0) Brand else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (room.unreadCount > 0) {
                Spacer(Modifier.size(4.dp))
                Box(
                    Modifier
                        .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                        .background(Brand, RoundedCornerShape(11.dp))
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
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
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
            Column(
                Modifier
                    .weight(1f)
                    // Başlığa dokun → DM'de karşı tarafın kartı, grup ve DERS odasında katılımcı listesi.
                    // Ders odasında liste SALT OKUNUR (üyeliği academic olayları yönetir).
                    .clickable(
                        enabled = (room.type == "dm" && room.peerId != null) ||
                            room.type == "group" || room.type == "course"
                    ) {
                        if (room.type == "dm") {
                            room.peerId?.let {
                                viewModel.openProfile(it, viewModel.displayName(room), null, room.peerAvatarMediaId)
                            }
                        } else {
                            viewModel.openMembers()
                        }
                    },
            ) {
                Text(viewModel.displayName(room), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                // Öncelik: "yazıyor…" > "çevrimiçi" > oda türü
                val yaziyor = viewModel.isTyping(room.id)
                val online = viewModel.isPeerOnline(room)
                Text(
                    when {
                        yaziyor -> "yazıyor…"
                        online -> "çevrimiçi"
                        room.type == "group" -> "Grup · üyeleri gör"
                        room.type == "course" -> "Ders odası · katılımcıları gör"
                        else -> roomTypeTr(room.type)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (yaziyor || online) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (yaziyor || online) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
            // Yenile düğmesi yok: oda açılınca mesajlar zaten çekiliyor, yenileri WS ile canlı geliyor.
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                viewModel.isLoading && viewModel.messages.isEmpty() ->
                    CircularProgressIndicator(color = Brand, modifier = Modifier.align(Alignment.Center))
                viewModel.messages.isEmpty() ->
                    CenterIconText(Icons.Outlined.ChatBubbleOutline, "Henüz mesaj yok.\nİlk mesajı sen yaz.")
                else -> LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(viewModel.messages, key = { it.id }) { m ->
                        MessageBubble(
                            m,
                            isMine = m.senderId == viewModel.myUserId,
                            downloading = viewModel.downloadingMediaId == m.mediaId,
                            showSender = room.type != "dm" && m.senderId != viewModel.myUserId,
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
                            Icon(Icons.Filled.AttachFile, contentDescription = "Ek", tint = Brand)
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
                            onValueChange = { draft = it; viewModel.onTyping(room.id) },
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
                        onClick = { viewModel.send(draft); draft = "" },
                        enabled = !viewModel.isSending,
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gönder", tint = Brand)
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
        DropdownMenuItem(text = { Text("Fotoğraf") }, leadingIcon = { Icon(Icons.Filled.Photo, null, tint = Brand) },
            onClick = { onDismiss(); onPhoto() })
        DropdownMenuItem(text = { Text("Video") }, leadingIcon = { Icon(Icons.Filled.Videocam, null, tint = Brand) },
            onClick = { onDismiss(); onVideo() })
        DropdownMenuItem(text = { Text("Kamera") }, leadingIcon = { Icon(Icons.Filled.PhotoCamera, null, tint = Brand) },
            onClick = { onDismiss(); onCamera() })
        DropdownMenuItem(text = { Text("Belge") }, leadingIcon = { Icon(Icons.Filled.InsertDriveFile, null, tint = Brand) },
            onClick = { onDismiss(); onDocument() })
        DropdownMenuItem(text = { Text("Ses") }, leadingIcon = { Icon(Icons.Filled.AudioFile, null, tint = Brand) },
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
        Icon(Icons.Filled.Mic, contentDescription = "Sesli mesaj (basılı tut)", tint = Brand)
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
                    Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(Brand.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(kindIcon(att.kind), contentDescription = null, tint = Brand, modifier = Modifier.size(26.dp)) }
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
            CircularProgressIndicator(color = Brand, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
        } else {
            IconButton(onClick = { viewModel.sendPendingAttachment(caption) }) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gönder", tint = Brand)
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

@Composable
private fun MessageBubble(
    message: MessageDto,
    isMine: Boolean,
    downloading: Boolean,
    showSender: Boolean = false,          // ders/grup odasında başkasının mesajında gönderen adı
    onSenderClick: () -> Unit = {},
    onImageClick: (String) -> Unit,
    onPlayClick: (String) -> Unit,
    onFileClick: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start) {
        Column(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .background(
                    if (isMine) Brand else MaterialTheme.colorScheme.surfaceVariant,
                    RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            // Gönderen adı (yalnız ders/grup odasında, başkasının baloncuğunda) — dokun → kişi kartı.
            if (showSender && !message.senderName.isNullOrBlank()) {
                Text(
                    message.senderName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Brand,
                    modifier = Modifier.padding(bottom = 2.dp).clickable { onSenderClick() },
                )
            }
            // Medya türüne göre: foto (tam ekran), video/ses (oynatıcı), belge (indir+aç).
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
                            .clickable { onImageClick(mediaId) },
                    )
                    "video" -> VideoBubble { onPlayClick(mediaId) }
                    "audio" -> AudioBubble(isMine) { onPlayClick(mediaId) }
                    else -> FileBubble(isMine, downloading) { onFileClick() }
                }
            }
            // Metin (varsa; medya-only mesajda null olabilir).
            if (!message.content.isNullOrBlank()) {
                Text(
                    message.content,
                    color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            Text(
                hhmm(message.createdAt),
                color = if (isMine) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.End).padding(horizontal = 4.dp),
            )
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

// Ses baloncuğu — oynat ikonu + etiket; dokununca oynatıcı.
@Composable
private fun AudioBubble(isMine: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.clickable { onClick() }.padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = "Sesi oynat", tint = if (isMine) Color.White else Brand)
        Spacer(Modifier.size(6.dp))
        Text("Ses kaydı", color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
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
