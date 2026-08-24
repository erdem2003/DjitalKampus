package com.bitirmeprojesi.universitynet.ui.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitirmeprojesi.universitynet.data.network.dto.MessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.ReactionDto


/** Baloncuğa uzun basınca çıkan emoji paleti. Küme İSTEMCİDE — sunucu emoji bilmez (F11). */
private val EMOJI_PALETI = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

/**
 * Mesaj eylem sayfası (F10/F11/F14/F17): uzun basınca açılır.
 *
 * Üstte emoji paleti (tek dokunuşla tepki), altında eylemler. Hangi eylemin görüneceği
 * yetkiye göre değişir — "herkesten sil" yalnız gönderene/oda yetkilisine, "sabitle"
 * yalnız sabitleme yetkisi olana. Sunucu aynı kuralları zaten uyguluyor; buradaki
 * gizleme sadece kullanıcıya 403 yedirmemek için.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageActionSheet(viewModel: MessagesViewModel, message: MessageDto) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    var silOnayi by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = viewModel::closeActions, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            // ── Emoji paleti ────────────────────────────────────────────────
            val benimTepkim = message.reactions.orEmpty().firstOrNull { it.mine }?.emoji
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EMOJI_PALETI.forEach { emoji ->
                    val secili = emoji == benimTepkim
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (secili) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
                            // Seçili emojiye tekrar dokunmak tepkiyi KALDIRIR (VM karar verir).
                            .clickable { viewModel.toggleReaction(message.id, emoji) },
                        contentAlignment = Alignment.Center,
                    ) { Text(emoji, fontSize = 24.sp) }
                }
            }

            EylemSatiri(Icons.AutoMirrored.Filled.Reply, "Yanıtla") { viewModel.startReply(message) }

            if (!message.content.isNullOrBlank()) {
                EylemSatiri(Icons.Filled.ContentCopy, "Kopyala") {
                    clipboard.setText(AnnotatedString(message.content))
                    viewModel.closeActions()
                }
            }

            EylemSatiri(Icons.AutoMirrored.Filled.ArrowForward, "İlet") { viewModel.startForward(message) }

            if (viewModel.canPin) {
                val sabitliMi = viewModel.selectedRoom?.pinnedMessageId == message.id
                EylemSatiri(Icons.Filled.PushPin, if (sabitliMi) "Sabitlemeyi kaldır" else "Sabitle") {
                    if (sabitliMi) viewModel.unpinMessage() else viewModel.pinMessage(message.id)
                    viewModel.closeActions()
                }
            }

            // "Benden sil" HERKESE açık: kimsenin verisine dokunmuyor, yalnız kendi görünümü.
            EylemSatiri(Icons.Filled.Delete, "Benden sil") { viewModel.deleteForMe(message.id) }

            if (viewModel.canDeleteForAll(message)) {
                EylemSatiri(Icons.Filled.DeleteForever, "Herkesten sil", tehlikeli = true) {
                    silOnayi = true          // geri alınamaz → önce onay
                }
            }
        }
    }

    if (silOnayi) {
        AlertDialog(
            onDismissRequest = { silOnayi = false },
            title = { Text("Herkesten silinsin mi?") },
            text = { Text("Mesajın içeriği herkes için kaldırılır. Bu işlem geri alınamaz.") },
            confirmButton = {
                TextButton(onClick = { silOnayi = false; viewModel.deleteForEveryone(message.id) }) {
                    Text("Sil", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { silOnayi = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun EylemSatiri(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tehlikeli: Boolean = false,
    onClick: () -> Unit,
) {
    val renk = if (tehlikeli) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = renk)
        Spacer(Modifier.size(16.dp))
        Text(text, color = renk, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * İletme penceresi (F17): mesajı hangi sohbetlere göndereceğini seç.
 *
 * Yeni backend ucu GEREKMEDİ — mevcut gönderme ucu kullanılıyor ve medyada AYNI media_id
 * paylaşılıyor (dosya kopyalanmıyor; media-service içerik deposu, aynı fiş birden çok
 * mesajda durabilir).
 */
@Composable
fun ForwardDialog(viewModel: MessagesViewModel) {
    val mesaj = viewModel.forwarding ?: return
    var secilenler by remember { mutableStateOf<Set<String>>(emptySet()) }

    AlertDialog(
        onDismissRequest = viewModel::cancelForward,
        title = { Text("İlet") },
        text = {
            Column {
                Text(
                    mesaj.content?.take(60) ?: mediaEtiketi(mesaj.mediaKind),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.size(8.dp))
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    // Mesajın ZATEN bulunduğu oda listede yok (kendine iletmek anlamsız).
                    items(viewModel.rooms.filter { it.id != mesaj.roomId }, key = { it.id }) { oda ->
                        val secili = oda.id in secilenler
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    secilenler = if (secili) secilenler - oda.id else secilenler + oda.id
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = secili, onCheckedChange = null)
                            Spacer(Modifier.size(8.dp))
                            Text(viewModel.displayName(oda), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (viewModel.forwardBusy) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            } else {
                TextButton(
                    onClick = { viewModel.forwardTo(secilenler) },
                    enabled = secilenler.isNotEmpty(),
                ) { Text("Gönder (${secilenler.size})") }
            }
        },
        dismissButton = { TextButton(onClick = viewModel::cancelForward) { Text("Vazgeç") } },
    )
}

private fun mediaEtiketi(kind: String?): String = when (kind) {
    "image" -> "📷 Fotoğraf"
    "video" -> "🎬 Video"
    "audio" -> "🎤 Sesli mesaj"
    "file" -> "📎 Belge"
    else -> ""
}

/**
 * Input üstündeki alıntı şeridi (F10) — "şu mesajı yanıtlıyorsun".
 * Sağdaki X alıntıyı iptal eder; gönderim anında VM zaten alıntıyı donduruyor.
 */
@Composable
fun ReplyStrip(message: MessageDto, senderLabel: String, onCancel: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 3.dp, height = 34.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
        Spacer(Modifier.size(8.dp))
        Column(Modifier.weight(1f)) {
            Text(senderLabel, style = MaterialTheme.typography.labelMedium,
                 fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            Text(
                message.content?.take(80) ?: mediaEtiketi(message.mediaKind),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        IconButton(onClick = onCancel) {
            Icon(Icons.Filled.Close, contentDescription = "Yanıtı iptal et",
                 tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Baloncuğun İÇİNDEKİ alıntı önizlemesi (F10). Dokununca yanıtlanan mesaja zıplanır.
 *
 * Metin sunucuda kopyalanmıyor, her okumada kaynaktan geliyor → mesaj sonradan silinirse
 * burası da kendiliğinden "Bu mesaj silindi" olur.
 */
@Composable
fun QuotedPreview(message: MessageDto, isMine: Boolean, onClick: () -> Unit) {
    if (message.replyToId == null) return
    val zemin = if (isMine) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface
    val metinRengi = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .padding(bottom = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(zemin)
            .clickable { onClick() }
            .padding(start = 8.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 3.dp, height = 28.dp)
            .background(if (isMine) Color.White else MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
        Spacer(Modifier.size(8.dp))
        Column {
            Text(
                message.replyToSenderName ?: "Mesaj",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = metinRengi.copy(alpha = 0.9f),
            )
            Text(
                when {
                    message.replyToIsDeleted == true -> "Bu mesaj silindi"
                    !message.replyToContent.isNullOrBlank() -> message.replyToContent
                    else -> mediaEtiketi(message.replyToMediaKind)
                },
                style = MaterialTheme.typography.bodySmall,
                color = metinRengi.copy(alpha = 0.75f),
                maxLines = 1,
            )
        }
    }
}

/**
 * Baloncuğun ALTINDAKİ tepki çipleri (F11): emoji + sayı; kendi tepkin vurgulu.
 * Çipe dokunmak tepkiyi kaldırır/koyar (aynı emojiyse kaldırır — VM karar verir).
 *
 * Baloncuğun DIŞINDA durduğu için kendi zemini + ince çerçevesi var: sohbet arka planının
 * üstünde yüzüyormuş gibi görünsün (WhatsApp'taki hap görünümü). Negatif y kaydırma ile
 * baloncuğun alt kenarına hafifçe biniyor.
 */
@Composable
fun ReactionChips(reactions: List<ReactionDto>, onToggle: (String) -> Unit) {
    if (reactions.isEmpty()) return
    Row(
        Modifier.offset(y = (-6).dp).padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        reactions.forEach { r ->
            Row(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (r.mine) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.surface
                    )
                    .border(
                        width = if (r.mine) 1.dp else 0.5.dp,
                        color = if (r.mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .clickable { onToggle(r.emoji) }
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(r.emoji, fontSize = 13.sp)
                if (r.count > 1) {
                    Spacer(Modifier.size(3.dp))
                    Text(
                        r.count.toString(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (r.mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
