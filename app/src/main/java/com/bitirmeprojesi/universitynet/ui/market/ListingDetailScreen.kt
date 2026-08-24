package com.bitirmeprojesi.universitynet.ui.market

// FEAT-B-MODERN — 2026-08-24: tasarım yönü Figma "C · Alternatif" (koyu)'dan "B · Modern"
// (açık) tasarımına döndürüldü. Bu dosya Figma "B · İlan Detayı" (node 67:247) referansına
// göre BAŞTAN yazıldı: 300dp mor gradyanlı hero fotoğraf (üstte yarı-saydam beyaz daire
// geri/favori düğmeleri + altta ortalı galeri nokta göstergesi), beyaz bilgi bölümü
// (koyu-teal fiyat + başlık, gölgeli etiket çipleri, "AÇIKLAMA" bloğu, gölgeli satıcı
// kartı) ve tam genişlik mor "Satıcıya mesaj at" CTA'sı. State/mantık MarketViewModel'de
// AYNEN korundu — bu tur SADECE görünüm.
//
// "DURUM" (item condition — yeni/kullanılmış) rozeti Figma'da var ama backend ListingDto'da
// böyle bir alan YOK (önceki C-portunda da bu tespit edilip atlanmıştı) → bilinçli olarak
// hiç çizilmiyor, icat edilmedi. Karıştırılmasın: ilanın kendi `status`'ü (active/sold/
// removed/expired) AYRI bir gerçek alan, o hâlâ gösteriliyor.
//
// Satıcı kartının ikinci satırı Figma'da "Bölüm · N. sınıf" ama [PublicProfileDto] bu bilgiyi
// TAŞIMIYOR (market-service satıcı adını bile tutmuyor, yalnız identity'den id/ad/avatar
// çözülüyor — bölüm academic'te, buraya aggregation edilmedi). Bilinçli sapma: yerine ilanın
// zaten sahip olduğu `favoriteCount` gösteriliyor (icat edilmiş veri değil, gerçek alan).

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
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
import com.bitirmeprojesi.universitynet.ui.theme.Brand
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep

@Composable
fun ListingDetailScreen(vm: MarketViewModel, ilan: ListingDto,
                    onSaticiyaMesaj: (String) -> Unit) {
    var satici by remember(ilan.sellerId) { mutableStateOf<PublicProfileDto?>(null) }
    // Satıcının adı market'te TUTULMUYOR (bounded context) — identity'den çözülüyor.
    LaunchedEffect(ilan.sellerId) { satici = vm.saticiProfili(ilan.sellerId) }

    var sikayetAcik by remember { mutableStateOf(false) }
    val benimMi = ilan.sellerId == vm.myUserId

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        // Hero — 300dp mor gradyan (Figma: linear-gradient(144°, #6A5AE0, #4B39C4) = Brand→BrandDeep,
        // marka tokenlarıyla birebir), gerçek fotoğraf varsa üstüne AsyncImage çizilir.
        Box(Modifier.fillMaxWidth().height(300.dp)) {
            val kapak = ilan.mediaIds.firstOrNull()
            if (kapak != null) {
                AsyncImage(
                    model = NetworkModule.mediaRawUrl(kapak),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Brand, BrandDeep))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.ShoppingBag, null, tint = Color.White.copy(alpha = 0.85f),
                         modifier = Modifier.size(56.dp))
                }
            }

            Row(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MarketGalleryButton(onClick = vm::detayiKapat) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = Color.White)
                }
                MarketGalleryButton(onClick = { vm.favoriDegistir(ilan) }) {
                    Icon(
                        if (ilan.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        "Favori",
                        tint = if (ilan.isFavorite) Color(0xFFE53935) else Color.White,
                    )
                }
            }

            if (ilan.mediaIds.size > 1) {
                GalleryDots(
                    adet = ilan.mediaIds.size,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
                )
            }
        }

        // Bilgi bölümü — beyaz zemin.
        Column(
            Modifier
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 22.dp, vertical = 22.dp),
        ) {
            // "DURUM" (item condition) rozeti Figma'da sağda ama backend'de alan yok → çizilmiyor.
            Text(
                ilan.fiyatMetni,
                // Figma "koyu-teal" (#00584B) → hardcode yerine en yakın gerçek token:
                // onSecondaryContainer, açık şemada tam da Teal üstünde okunan koyu yeşil-teal.
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(ilan.title, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                 color = MaterialTheme.colorScheme.onSurface)

            if (ilan.categoryName != null || ilan.courseName != null) {
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ilan.categoryName?.let { MarketDetailChip(it) }
                    // Ders etiketi OPSİYONEL — yoksa hiç çizilmiyor.
                    ilan.courseName?.let { MarketDetailChip(it) }
                }
            }

            if (!ilan.aktifMi) {
                Spacer(Modifier.height(10.dp))
                Text(statusText(ilan.status), color = MaterialTheme.colorScheme.error,
                     fontWeight = FontWeight.SemiBold)
            }

            ilan.description?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(20.dp))
                Text(
                    "AÇIKLAMA", fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(it, fontSize = 14.sp, lineHeight = 20.sp,
                     color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(20.dp))

            // Satıcı kartı — gölgeli beyaz kart (Figma: 0px 4px 14px rgba(41,33,89,0.08), radius16).
            Row(
                Modifier
                    .fillMaxWidth()
                    .shadow(elevation = 6.dp, shape = RoundedCornerShape(16.dp), clip = false)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(satici?.avatarMediaId, satici?.fullName ?: "?", size = 44.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(satici?.fullName ?: "Satıcı", fontSize = 14.sp, fontWeight = FontWeight.Bold,
                         color = MaterialTheme.colorScheme.onSurface)
                    // Figma "Bölüm · N. sınıf" istiyor ama bu veri PublicProfileDto'da yok
                    // (bkz. dosya başı yorumu) → gerçekten sahip olduğumuz favori sayısı gösterildi.
                    Text("${ilan.favoriteCount} favori", fontSize = 11.sp,
                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!benimMi) {
                    IconButton(
                        onClick = { onSaticiyaMesaj(ilan.sellerId) },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Chat, "Mesaj at",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            if (benimMi) {
                if (ilan.aktifMi) {
                    Button(
                        onClick = { vm.durumDegistir(ilan, "sold") },
                        shape = RoundedCornerShape(15.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Satıldı olarak işaretle", fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { vm.durumDegistir(ilan, "removed") },
                        shape = RoundedCornerShape(15.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("İlanı kaldır") }
                } else {
                    Button(
                        onClick = { vm.yenidenYayinla(ilan) },
                        shape = RoundedCornerShape(15.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Yeniden yayınla", fontWeight = FontWeight.Bold) }
                }
            } else {
                // Alt CTA — Figma: tam genişlik dolu mor (#6A5AE0 = Brand) buton, radius15.
                Button(
                    onClick = { onSaticiyaMesaj(ilan.sellerId) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Satıcıya mesaj at", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { sikayetAcik = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Flag, null, modifier = Modifier.size(16.dp),
                         tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text("Şikâyet et", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (vm.role == "admin") {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { vm.adminKaldir(ilan) },
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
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
                                  colors = pazarAlanRenkleri(),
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

/**
 * Galerinin üstündeki yarı saydam beyaz daire ikon butonu (geri / favori).
 * FEAT-B-MODERN: Figma 40×40 DAİRE + %22 opaklık (önceki C tasarımında rounded-13dp + %20'ydi) —
 * imza (onClick, icon) AYNEN korundu, yalnız içi yeniden çizildi.
 */
@Composable
private fun MarketGalleryButton(onClick: () -> Unit, icon: @Composable () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.22f)),
    ) { icon() }
}

/** Galeri alt-ortasındaki nokta göstergesi — ilk fotoğraf aktif sayılır (statik, kaydırıcı yok). */
@Composable
private fun GalleryDots(adet: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(adet) { i ->
            val aktif = i == 0
            Box(
                Modifier
                    .height(6.dp)
                    .width(if (aktif) 18.dp else 6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = if (aktif) 0.95f else 0.45f)),
            )
        }
    }
}

/**
 * Kategori/ders küçük pill etiketi.
 * FEAT-B-MODERN: Figma gölgeli beyaz kart (border değil) — 0px 2px 6px rgba(41,33,89,0.06), radius10.
 */
@Composable
private fun MarketDetailChip(metin: String) {
    Box(
        Modifier
            .shadow(elevation = 2.dp, shape = RoundedCornerShape(10.dp), clip = false)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(metin, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
             color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun statusText(status: String) = when (status) {
    "sold" -> "Satıldı"
    "removed" -> "Kaldırıldı"
    "expired" -> "Süresi doldu"
    else -> ""
}
