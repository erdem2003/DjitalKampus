package com.bitirmeprojesi.universitynet.ui.market

// FEAT-B-MODERN — 2026-08-24: tasarım yönü Figma "C · Alternatif" (koyu)'dan "B · Modern"
// (açık) tasarımına döndürüldü. Bu dosya Figma "B · Pazar" (node 64:367) referansına göre
// BAŞTAN yazıldı: düz beyaz üst bar (30sp başlık + dairesel arama ikon butonu), radius-20
// "mor dolu / beyaz+gölgeli" filtre çipleri, 2 sütunlu ilan ızgarası (120dp fotoğraf +
// koyu-teal fiyat + başlık + soluk ders etiketi) ve gradyanlı gölgeli "+" FAB.
// State/mantık MarketViewModel'de AYNEN korundu — bu tur SADECE görünüm (MarketViewModel'e
// dokunulmadı).
//
// Figma mockup'ı yalnız "Tümü / Kitap / Elektronik / ..." kategori çiplerini gösteriyor ama
// gerçek uygulamada VM zaten İKİ ayrı filtre boyutu tutuyor: sekme (Tüm ilanlar / Derslerime
// uygun / Favorilerim / İlanlarım) + kategori. Sekmeyi kaldırmak gerçek bir özelliği
// (favorilerim/ilanlarım) UI'dan düşürürdü → bilinçli olarak İKİ satır çip korundu, ikisi de
// aynı yeni "PazarCip" görseliyle çiziliyor.
//
// Kart gölgesi Figma'da "0px 6px 18px rgba(41,33,89,0.08)" — proje genelinde bu ton zaten
// `Color(0x14292159)` sabit değeriyle temsil ediliyor (bkz. LoginScreen/AttendanceScreen/
// WeeklyScheduleScreen), yeni bir renk sabiti icat edilmedi. Fiyat rengi de aynı sebeple
// ListingDetailScreen'deki kararla BİREBİR: Figma'nın koyu-tealı (#00584B) yeni bir token
// yerine en yakın gerçek şema rengi `onSecondaryContainer`'a eşlendi (tutarlılık — aynı fiyat
// iki ekranda da aynı renkte görünüyor). Ders etiketinin soluk grisi (#B0B0BF) de aynı mantıkla
// `onSurfaceVariant`'a eşlendi — B0B0BF için ayrıca token açmak proje genelindeki "soluk metin"
// tokenını ikizlerdi.

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.bitirmeprojesi.universitynet.data.network.dto.ListingDto
import com.bitirmeprojesi.universitynet.di.NetworkModule
import com.bitirmeprojesi.universitynet.ui.theme.Brand
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep

/**
 * Kampüs pazarı. `onSaticiyaMesaj`: satıcının user_id'si — DM'i kabuk, messaging'in mevcut
 * "aç-veya-getir" ucuyla açıyor. Market-service bu işe hiç karışmıyor.
 */
@Composable
fun MarketScreen(
    onSaticiyaMesaj: (sellerId: String) -> Unit = {},
    viewModel: MarketViewModel = hiltViewModel(),
) {
    when {
        viewModel.olusturmaAcik -> {
            BackHandler { viewModel.olusturmayiKapat() }
            CreateListingScreen(viewModel)
        }
        viewModel.secili != null -> {
            BackHandler { viewModel.detayiKapat() }
            ListingDetailScreen(viewModel, viewModel.secili!!, onSaticiyaMesaj)
        }
        else -> IlanListesi(viewModel)
    }
}

// ── Liste ────────────────────────────────────────────────────────────────────
@Composable
private fun IlanListesi(vm: MarketViewModel) {
    val grid = rememberLazyGridState()
    // Son satıra yaklaşınca sonraki sayfa (keyset cursor) — davranış AYNEN korundu.
    val sonaYakin by remember {
        derivedStateOf {
            val son = grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            son >= grid.layoutInfo.totalItemsCount - 4
        }
    }
    LaunchedEffect(sonaYakin) { if (sonaYakin) vm.dahaYukle() }

    // Arama, ikon butonuyla açılıp kapanan yerel bir görünürlük anahtarı;
    // vm.arama/vm.aramaUygula() (asıl arama state'i) hiç değişmedi.
    var aramaGorunur by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (vm.ilanVerebilir) {
                // FEAT-B-MODERN — Figma: 58×58 radius20 gradyanlı FAB + güçlü gölge (HomeScreen'in
                // "İçerik oluştur" FAB'ıyla birebir aynı desen). onClick mantığı AYNEN korundu.
                Box(
                    Modifier
                        .size(58.dp)
                        .shadow(elevation = 14.dp, shape = RoundedCornerShape(20.dp), clip = false)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(Brand, BrandDeep)))
                        .clickable(onClick = vm::olusturmayiAc),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Add, "İlan ver", tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
        ) {
            // Üst bar — düz BEYAZ zemin (Figma): başlık solda + sağda dairesel arama ikon butonu.
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Pazar",
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    PazarAramaButonu(
                        aktif = aramaGorunur,
                        onClick = { aramaGorunur = !aramaGorunur },
                    )
                }

                if (aramaGorunur) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = vm.arama,
                        onValueChange = vm::aramaDegis,
                        placeholder = { Text("İlan ara…") },
                        leadingIcon = { Icon(Icons.Filled.Search, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = pazarAlanRenkleri(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { vm.aramaUygula() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Sekme çipleri (Tüm ilanlar / Derslerime uygun / Favorilerim / İlanlarım) — Figma
            // mockup'ında yok ama VM'in gerçek filtre boyutu; aynı yeni çip görseliyle çiziliyor.
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 20.dp),
            ) {
                items(MarketTab.entries.toList()) { s ->
                    PazarCip(
                        secili = vm.sekme == s,
                        etiket = sekmeAdi(s),
                        onClick = { vm.sekmeSec(s) },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Kategori çipleri (Figma "B · Pazar"): "Tümü" seçili mor dolu, diğerleri
            // beyaz + hafif gölge + gri metin, radius 20. Kategori listesi VM'den (mevcut state KORUNDU).
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 20.dp),
            ) {
                item {
                    PazarCip(
                        secili = vm.kategoriFiltre == null,
                        etiket = "Tümü",
                        onClick = { vm.kategoriSec(null) },
                    )
                }
                items(vm.kategoriler) { k ->
                    PazarCip(
                        secili = vm.kategoriFiltre == k.id,
                        etiket = k.name,
                        onClick = { vm.kategoriSec(k.id) },
                    )
                }
            }

            vm.hata?.let {
                Text(
                    it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
            }

            Box(Modifier.fillMaxSize()) {
                when {
                    vm.yukleniyor && vm.ilanlar.isEmpty() ->
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    vm.ilanlar.isEmpty() -> BosDurum(vm.sekme)
                    else -> LazyVerticalGrid(
                        state = grid,
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(vm.ilanlar, key = { it.id }) { ilan ->
                            IlanKarti(ilan, onTikla = { vm.ilaniAc(ilan.id) },
                                      onFavori = { vm.favoriDegistir(ilan) })
                        }
                    }
                }
            }
        }
    }
}

/** Dairesel, ince kenarlıklı arama ikon butonu (Figma: 42×42) — dokununca arama alanını açar/kapatır. */
@Composable
private fun PazarAramaButonu(aktif: Boolean, onClick: () -> Unit) {
    val kenarlik = if (aktif) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, kenarlik, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Search, "Ara",
            tint = if (aktif) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Ortak filtre çipi (Figma "B · Pazar"): seçili → dolu `primary` zemin + beyaz metin;
 * seçili değil → beyaz zemin + hafif gölge (kenarlık YOK, `shadowElevation` ile) + gri metin.
 * Radius 20. Sekme ve kategori satırlarının ikisi de bunu kullanır.
 */
@Composable
private fun PazarCip(secili: Boolean, etiket: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (secili) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (secili) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        shadowElevation = if (secili) 0.dp else 3.dp,
    ) {
        Text(
            etiket,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            fontSize = 13.sp,
            fontWeight = if (secili) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun BosDurum(sekme: MarketTab) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Outlined.ShoppingBag, null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
             modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text(
            when (sekme) {
                MarketTab.FAVORITES -> "Henüz favori ilanın yok."
                MarketTab.MY_LISTINGS -> "Henüz ilan vermedin."
                MarketTab.MY_COURSES -> "Aldığın derslere uygun ilan yok."
                MarketTab.ALL -> "Henüz ilan yok.\nİlk ilanı sen ver."
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
        )
    }
}

/**
 * İlan kartı (Figma "B · Pazar"): beyaz kart, radius 18, gölge `rgba(41,33,89,0.08)`
 * (`Color(0x14292159)` — proje genelindeki aynı ton), 120dp fotoğraf/gradyan üst blok,
 * altında fiyat/başlık/ders etiketi. Kenarlık kaldırıldı — modern kart dilinde yalnız gölge var.
 */
@Composable
private fun IlanKarti(ilan: ListingDto, onTikla: () -> Unit, onFavori: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = Color(0x14292159),
                spotColor = Color(0x14292159),
                clip = false,
            )
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onTikla() },
    ) {
        Box(Modifier.fillMaxWidth().height(120.dp)) {
            val gorsel = ilan.mediaIds.firstOrNull()
            if (gorsel != null) {
                AsyncImage(
                    model = NetworkModule.mediaRawUrl(gorsel),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                // Gerçek fotoğraf yoksa marka gradient'li yer tutucu (yeni renk sabiti değil — ui/theme/Color.kt).
                Box(
                    Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Brand, BrandDeep))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.ShoppingBag, null, tint = Color.White.copy(alpha = 0.85f),
                         modifier = Modifier.size(36.dp))
                }
            }

            IconButton(
                onClick = onFavori,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    .size(30.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.38f)),
            ) {
                Icon(
                    if (ilan.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "Favori",
                    tint = if (ilan.isFavorite) MaterialTheme.colorScheme.error else Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Column(Modifier.padding(start = 12.dp, top = 11.dp, end = 12.dp, bottom = 13.dp)) {
            // Figma "koyu-teal" (#00584B) → ListingDetailScreen'deki kararla AYNI token.
            Text(ilan.fiyatMetni, color = MaterialTheme.colorScheme.onSecondaryContainer,
                 fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            Spacer(Modifier.height(4.dp))
            Text(ilan.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                 fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                 color = MaterialTheme.colorScheme.onSurface)
            // Ders etiketi OPSİYONEL — yalnız varsa çizilir.
            ilan.courseName?.let {
                Spacer(Modifier.height(4.dp))
                Text(it, fontSize = 10.sp, fontWeight = FontWeight.Normal,
                     color = MaterialTheme.colorScheme.onSurfaceVariant,
                     maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun sekmeAdi(s: MarketTab) = when (s) {
    MarketTab.ALL -> "Tüm ilanlar"
    MarketTab.MY_COURSES -> "Derslerime uygun"
    MarketTab.FAVORITES -> "Favorilerim"
    MarketTab.MY_LISTINGS -> "İlanlarım"
}

/** Pazar ekranlarının OutlinedTextField'ları için ortak renk seti (token'lardan — açık/koyu tema fark etmez). */
@Composable
internal fun pazarAlanRenkleri() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** Küçük caps etiket — "üstte etiket + altında kutu" form deseni (İlan Oluştur ekranı). */
@Composable
internal fun PazarAlanEtiketi(metin: String) {
    Text(
        metin.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}
