package com.bitirmeprojesi.universitynet.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.bitirmeprojesi.universitynet.di.NetworkModule

/**
 * Kişi kartı — bir kullanıcıya dokununca açılan alt sayfa.
 *
 * Veri İKİ kaynaktan gelir ve burada birleşir (mobil aggregation):
 *   identity  → ad, rol, avatar   (GET /identity/users/{id})
 *   academic  → bölüm             (rehber projeksiyonu)
 * Bu ayrım bilinçli: kimlik identity'nin, akademik yapı academic'in verisi; servisler
 * birbirinin tablosuna bakmadığı için birleştirme istemcide yapılır.
 *
 * Öğretmende ayrıca ünvan + "Hakkında" + ofis saati/odası gösterilir (F7). Bu alanları öğretmen
 * Ayarlar'dan kendisi girer; amaç öğrencinin "hocaya ne zaman, nerede uğrayabilirim" sorusunu
 * kimseye sormadan yanıtlaması. Alan boşsa satır hiç çizilmez.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(
    fullName: String,
    role: String,
    avatarMediaId: String?,
    department: String?,
    online: Boolean,
    loading: Boolean = false,
    title: String? = null,          // öğretmen ünvanı ("Dr. Öğr. Üyesi")
    bio: String? = null,            // hakkında / kısa özgeçmiş
    officeHours: String? = null,
    officeRoom: String? = null,
    faculty: String? = null,        // öğrencide fakülte
    classYear: Int? = null,         // öğrencide sınıf
    onMessage: (() -> Unit)? = null,   // null → "Mesaj gönder" düğmesi gizlenir (zaten o sohbetteysen)
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    var fullscreen by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box {
                // Avatara dokun → tam ekran (avatarı olmayan kişide anlamsız, o yüzden koşullu)
                Avatar(
                    avatarMediaId, fullName, size = 96.dp,
                    modifier = if (avatarMediaId != null) Modifier.clickable { fullscreen = true } else Modifier,
                )
                if (online) {
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .size(22.dp)
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(11.dp))
                            .padding(3.dp)
                            .background(Color(0xFF22C55E), RoundedCornerShape(9.dp)),
                    )
                }
            }
            Spacer(Modifier.size(14.dp))
            Text(fullName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.size(4.dp))
            Text(
                // Ünvan varsa rolün yerine o yazılır: "Dr. Öğr. Üyesi · Bilgisayar" daha bilgilendirici.
                (title?.takeIf { it.isNotBlank() } ?: roleLabel(role)) + (department?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (online) {
                Spacer(Modifier.size(2.dp))
                Text("çevrimiçi", style = MaterialTheme.typography.bodySmall,
                     color = Color(0xFF22C55E), fontWeight = FontWeight.SemiBold)
            }
            if (loading) {
                Spacer(Modifier.size(16.dp))
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            }

            // ── Öğretmen bilgileri — hangisi doluysa o çizilir ──
            if (!bio.isNullOrBlank()) {
                Spacer(Modifier.size(18.dp))
                Column(Modifier.fillMaxWidth()) {
                    Text("Hakkında", style = MaterialTheme.typography.labelMedium,
                         color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.size(4.dp))
                    Text(bio, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            // Bilgi kutusu: öğretmende ofis, öğrencide fakülte/sınıf. Dolu satır yoksa hiç çizilmez.
            val satirlar: List<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, String>> =
                listOfNotNull(
                    officeHours?.takeIf { it.isNotBlank() }?.let { Triple(Icons.Outlined.Schedule, "Ofis saatleri", it) },
                    officeRoom?.takeIf { it.isNotBlank() }?.let { Triple(Icons.Outlined.MeetingRoom, "Ofis", it) },
                    faculty?.takeIf { it.isNotBlank() }?.let { Triple(Icons.Outlined.AccountBalance, "Fakülte", it) },
                    classYear?.let { Triple(Icons.Outlined.School, "Sınıf", "$it. sınıf") },
                )
            if (satirlar.isNotEmpty()) {
                Spacer(Modifier.size(14.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    satirlar.forEach { (ikon, etiket, deger) -> BilgiSatiri(ikon, etiket, deger) }
                }
            }
            if (onMessage != null) {
                Spacer(Modifier.size(20.dp))
                Button(onClick = onMessage, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Mesaj gönder")
                }
            }
        }
    }

    if (fullscreen && avatarMediaId != null) {
        Dialog(onDismissRequest = { fullscreen = false },
               properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { fullscreen = false }) {
                AsyncImage(
                    model = NetworkModule.mediaRawUrl(avatarMediaId),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                )
                IconButton(onClick = { fullscreen = false }, modifier = Modifier.align(Alignment.TopEnd)) {
                    Icon(Icons.Filled.Close, contentDescription = "Kapat", tint = Color.White)
                }
            }
        }
    }
}

/** İkon + etiket + değer (ofis saati / oda satırları). */
@Composable
private fun BilgiSatiri(icon: androidx.compose.ui.graphics.vector.ImageVector, etiket: String, deger: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(10.dp))
        Column {
            Text(etiket, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(deger, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface,
                 fontWeight = FontWeight.Medium)
        }
    }
}

private fun roleLabel(role: String) = when (role) {
    "student" -> "Öğrenci"
    "teacher" -> "Öğretmen"
    "admin" -> "Yönetici"
    else -> role
}
