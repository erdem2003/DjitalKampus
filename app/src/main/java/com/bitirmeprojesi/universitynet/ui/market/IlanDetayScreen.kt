package com.bitirmeprojesi.universitynet.ui.market

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.bitirmeprojesi.universitynet.data.network.dto.ListingDto
import com.bitirmeprojesi.universitynet.data.network.dto.PublicProfileDto
import com.bitirmeprojesi.universitynet.di.NetworkModule
import com.bitirmeprojesi.universitynet.ui.common.Avatar

private val Brand = Color(0xFF6A5AE0)

@Composable
fun IlanDetayScreen(vm: MarketViewModel, ilan: ListingDto,
                    onSaticiyaMesaj: (String) -> Unit) {
    var satici by remember(ilan.sellerId) { mutableStateOf<PublicProfileDto?>(null) }
    // Satıcının adı market'te TUTULMUYOR (bounded context) — identity'den çözülüyor.
    LaunchedEffect(ilan.sellerId) { satici = vm.saticiProfili(ilan.sellerId) }

    var sikayetAcik by remember { mutableStateOf(false) }
    val benimMi = ilan.sellerId == vm.myUserId

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::detayiKapat) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri")
            }
            Text("İlan", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            IconButton(onClick = { vm.favoriDegistir(ilan) }) {
                Icon(
                    if (ilan.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    "Favori",
                    tint = if (ilan.isFavorite) Color(0xFFE53935) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Fotoğraf galerisi — yatay kaydırma. Fotoğraf yoksa yer tutucu.
        if (ilan.mediaIds.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(220.dp).background(Color(0xFFEFEFF4)),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.ShoppingBag, null, tint = Color(0xFFB9BEC9),
                     modifier = Modifier.size(48.dp))
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp)) {
                items(ilan.mediaIds) { mid ->
                    AsyncImage(
                        model = NetworkModule.mediaRawUrl(mid),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.width(280.dp).height(220.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                }
            }
        }

        Column(Modifier.padding(16.dp)) {
            Text(ilan.title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(ilan.fiyatMetni, color = Brand, fontSize = 22.sp, fontWeight = FontWeight.Bold)

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ilan.categoryName?.let { AssistChip(onClick = {}, label = { Text(it) }) }
                // Ders etiketi OPSİYONEL — yoksa hiç çizilmiyor.
                ilan.courseName?.let { AssistChip(onClick = {}, label = { Text(it) }) }
            }

            if (!ilan.aktifMi) {
                Spacer(Modifier.height(10.dp))
                Text(durumMetni(ilan.status), color = Color(0xFFE57373),
                     fontWeight = FontWeight.SemiBold)
            }

            ilan.description?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(14.dp))
                Text(it, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(satici?.avatarMediaId, satici?.fullName ?: "?", size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(satici?.fullName ?: "Satıcı", fontWeight = FontWeight.Medium)
                    Text("${ilan.favoriteCount} favori", fontSize = 12.sp,
                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(20.dp))

            if (benimMi) {
                if (ilan.aktifMi) {
                    Button(onClick = { vm.durumDegistir(ilan, "sold") },
                           modifier = Modifier.fillMaxWidth()) { Text("Satıldı olarak işaretle") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { vm.durumDegistir(ilan, "removed") },
                                   modifier = Modifier.fillMaxWidth()) { Text("İlanı kaldır") }
                } else {
                    Button(onClick = { vm.yenidenYayinla(ilan) },
                           modifier = Modifier.fillMaxWidth()) { Text("Yeniden yayınla") }
                }
            } else {
                Button(
                    onClick = { onSaticiyaMesaj(ilan.sellerId) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Satıcıya mesaj at")
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { sikayetAcik = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Flag, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Şikâyet et")
                }
            }

            if (vm.role == "admin") {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { vm.adminKaldir(ilan) },
                               modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Delete, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Yönetici olarak kaldır")
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (sikayetAcik) {
        var sebep by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { sikayetAcik = false },
            title = { Text("İlanı şikâyet et") },
            text = {
                OutlinedTextField(sebep, { sebep = it }, label = { Text("Sebep") },
                                  modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.sikayetEt(ilan, sebep); sikayetAcik = false },
                    enabled = sebep.trim().length >= 3,
                ) { Text("Gönder") }
            },
            dismissButton = { TextButton(onClick = { sikayetAcik = false }) { Text("Vazgeç") } },
        )
    }
}

private fun durumMetni(status: String) = when (status) {
    "sold" -> "Satıldı"
    "removed" -> "Kaldırıldı"
    "expired" -> "Süresi doldu"
    else -> ""
}
