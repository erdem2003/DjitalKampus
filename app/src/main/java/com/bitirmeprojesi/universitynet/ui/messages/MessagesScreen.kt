package com.bitirmeprojesi.universitynet.ui.messages

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.data.network.dto.MessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.RoomDto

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
    val room = viewModel.selectedRoom
    if (room == null) {
        RoomList(viewModel, onLoggedOut, showLogout)
    } else {
        BackHandler { viewModel.backToRooms() }
        ChatView(viewModel, room)
    }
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
            IconButton(onClick = viewModel::loadRooms) {
                Icon(Icons.Filled.Refresh, contentDescription = "Yenile", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (showLogout) {
                IconButton(onClick = { viewModel.logout(onLoggedOut) }) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Çıkış yap", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Box(Modifier.fillMaxSize()) {
            when {
                viewModel.isLoading && viewModel.rooms.isEmpty() ->
                    CircularProgressIndicator(color = Brand, modifier = Modifier.align(Alignment.Center))

                viewModel.errorMessage != null && viewModel.rooms.isEmpty() ->
                    CenterText(viewModel.errorMessage!!, MaterialTheme.colorScheme.error)

                viewModel.rooms.isEmpty() ->
                    CenterIconText(Icons.Outlined.ChatBubbleOutline, "Henüz sohbet yok.\nBir derse kaydedildiğinde odası burada görünür.")

                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(viewModel.rooms, key = { it.id }) { r ->
                        RoomRow(r, viewModel.displayName(r)) { viewModel.openRoom(r) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomRow(room: RoomDto, title: String, onClick: () -> Unit) {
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
        Box(
            Modifier.size(44.dp).background(Brand.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            // DM'de kişinin baş harfi, ders/grupta sohbet ikonu.
            if (isDm) Text(title.take(1).uppercase().ifBlank { "?" }, color = Brand, fontWeight = FontWeight.Bold)
            else Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = Brand, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(roomTypeTr(room.type), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ── Sohbet ───────────────────────────────────────────────────────────────────
@Composable
private fun ChatView(viewModel: MessagesViewModel, room: RoomDto) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    // Yeni mesaj gelince en alta kaydır.
    LaunchedEffect(viewModel.messages.size) {
        if (viewModel.messages.isNotEmpty()) listState.animateScrollToItem(viewModel.messages.lastIndex)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = viewModel::backToRooms) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
            }
            Column(Modifier.weight(1f)) {
                Text(viewModel.displayName(room), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Text(roomTypeTr(room.type), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { viewModel.loadMessages(room.id) }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Yenile", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
                        MessageBubble(m, isMine = m.senderId == viewModel.myUserId)
                    }
                }
            }
        }

        viewModel.errorMessage?.let { msg ->
            Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }

        // Gönderme kutusu
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Mesaj yaz…") },
                shape = RoundedCornerShape(24.dp),
                maxLines = 4,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.size(8.dp))
            IconButton(
                onClick = { viewModel.send(draft); draft = "" },
                enabled = draft.isNotBlank() && !viewModel.isSending,
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gönder", tint = if (draft.isNotBlank()) Brand else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MessageBubble(message: MessageDto, isMine: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start) {
        Column(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .background(
                    if (isMine) Brand else MaterialTheme.colorScheme.surfaceVariant,
                    RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                message.content,
                color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                hhmm(message.createdAt),
                color = if (isMine) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.End),
            )
        }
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
