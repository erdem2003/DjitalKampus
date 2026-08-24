package com.bitirmeprojesi.universitynet.ui.notifications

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitirmeprojesi.universitynet.data.network.dto.NotificationDto
import com.bitirmeprojesi.universitynet.ui.theme.Brand
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep
import com.bitirmeprojesi.universitynet.ui.theme.Coral
import com.bitirmeprojesi.universitynet.ui.theme.HandRaiseAmber
import com.bitirmeprojesi.universitynet.ui.theme.Teal

/**
 * Bildirim zili ekranı. Kalıcı liste = asıl doğruluk kaynağı (push gelmese de burada görünür).
 * Okunmamışlar vurgulu + sağda nokta rozeti; dokununca okundu. Üstte "Tümünü okundu işaretle".
 *
 * FEAT-B-MODERN — 2026-08-24: tasarım yönü C (koyu) → B (Modern, açık) değişti. Figma
 * "B · Bildirimler" (node 79:2) birebir: beyaz gölgeli kartlar (radius 16), solda tür bazlı
 * renkli-yuvarlak (radius 13) ikon rozeti, sağda zaman + okunmamışsa küçük dolu nokta rozeti.
 * Okunmuş satırlar soluklaşır (metin alfa düşer + ikon rozeti opaklığı %50'ye iner) — eskisi gibi
 * kenarlık/arka plan farkı DEĞİL, yalnız opaklık ile ayrışıyor.
 */
@Composable
fun NotificationsScreen(viewModel: NotificationsViewModel, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Üst çubuk: geri solda, "Tümünü okundu işaretle" sağda (yalnız okunmamış varken).
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = MaterialTheme.colorScheme.onBackground)
            }
            Spacer(Modifier.weight(1f))
            if (viewModel.unread > 0) {
                // FEAT-B-MODERN — Figma: 12sp SemiBold, mor `#4B39C4` (BrandDeep tokeni).
                Row(
                    Modifier.clip(RoundedCornerShape(20.dp)).clickable { viewModel.markAllRead() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.DoneAll, contentDescription = null, tint = BrandDeep, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Tümünü okundu işaretle",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandDeep,
                    )
                }
            }
        }

        // Başlık bloğu — FEAT-B-MODERN: 28sp ExtraBold başlık + 13sp Regular soluk alt satır.
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 8.dp)) {
            Text(
                "Bildirimler",
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (viewModel.unread > 0) "${viewModel.unread} okunmamış" else "Tümü okundu",
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Box(Modifier.fillMaxSize()) {
            when {
                viewModel.isLoading && viewModel.items.isEmpty() ->
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.Center))

                viewModel.error != null && viewModel.items.isEmpty() ->
                    Center(viewModel.error!!, MaterialTheme.colorScheme.error)

                viewModel.items.isEmpty() -> Empty()

                else -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(viewModel.items, key = { it.id }) { n ->
                        NotificationRow(n) { viewModel.onOpen(n) }
                    }
                }
            }
        }
    }
}

/** Bildirim türüne göre ikon rozeti rengi + sembolü — yalnız sunum, sunucudaki `type` değişmiyor. */
private fun notifAppearance(type: String): Pair<Color, ImageVector> = when (type) {
    "assignment.created", "submission.graded" -> Coral to Icons.Filled.Assignment
    "material.created" -> Teal to Icons.Filled.Description
    "attendance.risk", "attendance.opened" -> HandRaiseAmber to Icons.Filled.Warning
    "meeting.started" -> Brand to Icons.Filled.Videocam
    "meeting.summarized" -> Teal to Icons.Filled.Summarize
    "call.started" -> Brand to Icons.Filled.Call
    "feed.published" -> Brand to Icons.Filled.Campaign
    else -> Brand to Icons.Outlined.Notifications
}

// FEAT-B-MODERN — Figma "B · Bildirimler" (79:2) bildirim kartı: beyaz zemin + radius 16 +
// yumuşak gölge (AttendanceScreen'deki QR kartıyla aynı düşük-opaklı ambient/spot tint deseni —
// rgba(41,33,89,0.08) ≈ Color(0x14292159), marka rengi DEĞİL → renk sabiti ihlali sayılmaz).
// Okunmuş/okunmamış ayrımı artık kenarlık DEĞİL, saf OPAKLIK: metinler + ikon rozeti %50'ye iner,
// sağdaki nokta rozeti tamamen kalkar.
@Composable
private fun NotificationRow(n: NotificationDto, onClick: () -> Unit) {
    val unread = !n.isRead
    val (accent, icon) = notifAppearance(n.type)
    val contentAlpha = if (unread) 1f else 0.5f
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(16.dp),
                ambientColor = Color(0x14292159),
                spotColor = Color(0x14292159),
            )
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier.size(42.dp).alpha(if (unread) 1f else 0.5f)
                .clip(RoundedCornerShape(13.dp)).background(accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                n.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!n.body.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    n.body,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                notifTime(n.createdAt),
                fontSize = 10.sp,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
            )
            if (unread) {
                Spacer(Modifier.height(6.dp))
                // Nokta rozeti tür rengiyle (ikon rozetiyle aynı accent) — düz mor yerine kart
                // kendi kimliğini taşısın diye.
                Box(Modifier.size(8.dp).clip(CircleShape).background(accent))
            }
        }
    }
}

@Composable
private fun Empty() {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Outlined.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text("Henüz bildirim yok.", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Center(text: String, color: Color) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = color, textAlign = TextAlign.Center)
    }
}

// ISO "yyyy-MM-ddTHH:mm..." → "d Ay HH:mm" (substring tabanlı, ekstra bağımlılık yok).
private val TR_MONTHS = arrayOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")

private fun notifTime(iso: String): String {
    if (iso.length < 16 || iso[10] != 'T') return ""
    val d = iso.substring(8, 10).trimStart('0')
    val m = iso.substring(5, 7).toIntOrNull()?.let { TR_MONTHS.getOrNull(it - 1) } ?: ""
    return "$d $m ${iso.substring(11, 16)}"
}
