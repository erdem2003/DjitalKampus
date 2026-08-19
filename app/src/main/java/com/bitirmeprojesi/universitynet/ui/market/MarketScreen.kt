package com.bitirmeprojesi.universitynet.ui.market

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

private val Brand = Color(0xFF6A5AE0)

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
            IlanOlusturScreen(viewModel)
        }
        viewModel.secili != null -> {
            BackHandler { viewModel.detayiKapat() }
            IlanDetayScreen(viewModel, viewModel.secili!!, onSaticiyaMesaj)
        }
        else -> IlanListesi(viewModel)
    }
}

// ── Liste ────────────────────────────────────────────────────────────────────
@Composable
private fun IlanListesi(vm: MarketViewModel) {
    val grid = rememberLazyGridState()
    // Son satıra yaklaşınca sonraki sayfa (keyset cursor).
    val sonaYakin by remember {
        derivedStateOf {
            val son = grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            son >= grid.layoutInfo.totalItemsCount - 4
        }
    }
    LaunchedEffect(sonaYakin) { if (sonaYakin) vm.dahaYukle() }

    Scaffold(
        floatingActionButton = {
            if (vm.ilanVerebilir) {
                ExtendedFloatingActionButton(
                    onClick = vm::olusturmayiAc,
                    containerColor = Brand,
                    contentColor = Color.White,
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text("İlan ver") },
                )
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "Pazar",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp),
            )

            OutlinedTextField(
                value = vm.arama,
                onValueChange = vm::aramaDegis,
                placeholder = { Text("İlan ara…") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vm.aramaUygula() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
            ) {
                items(MarketSekmesi.entries.toList()) { s ->
                    FilterChip(
                        selected = vm.sekme == s,
                        onClick = { vm.sekmeSec(s) },
                        label = { Text(sekmeAdi(s)) },
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
            ) {
                item {
                    FilterChip(selected = vm.kategoriFiltre == null,
                               onClick = { vm.kategoriSec(null) }, label = { Text("Tümü") })
                }
                items(vm.kategoriler) { k ->
                    FilterChip(selected = vm.kategoriFiltre == k.id,
                               onClick = { vm.kategoriSec(k.id) }, label = { Text(k.name) })
                }
            }

            vm.hata?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp,
                     modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            }

            Box(Modifier.fillMaxSize()) {
                when {
                    vm.yukleniyor && vm.ilanlar.isEmpty() ->
                        CircularProgressIndicator(color = Brand,
                                                  modifier = Modifier.align(Alignment.Center))
                    vm.ilanlar.isEmpty() -> BosDurum(vm.sekme)
                    else -> LazyVerticalGrid(
                        state = grid,
                        columns = GridCells.Fixed(2),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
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

@Composable
private fun BosDurum(sekme: MarketSekmesi) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Outlined.ShoppingBag, null, tint = Color(0xFF9AA3B2),
             modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text(
            when (sekme) {
                MarketSekmesi.FAVORILER -> "Henüz favori ilanın yok."
                MarketSekmesi.ILANLARIM -> "Henüz ilan vermedin."
                MarketSekmesi.DERSLERIM -> "Aldığın derslere uygun ilan yok."
                MarketSekmesi.HEPSI -> "Henüz ilan yok.\nİlk ilanı sen ver."
            },
            color = Color(0xFF9AA3B2), fontSize = 14.sp,
        )
    }
}

@Composable
private fun IlanKarti(ilan: ListingDto, onTikla: () -> Unit, onFavori: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().clickable { onTikla() },
    ) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Color(0xFFEFEFF4))) {
                ilan.mediaIds.firstOrNull()?.let {
                    AsyncImage(
                        model = NetworkModule.mediaRawUrl(it),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } ?: Icon(Icons.Outlined.ShoppingBag, null, tint = Color(0xFFB9BEC9),
                          modifier = Modifier.align(Alignment.Center).size(40.dp))

                IconButton(
                    onClick = onFavori,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                        .size(32.dp).clip(CircleShape).background(Color(0x66000000)),
                ) {
                    Icon(
                        if (ilan.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favori",
                        tint = if (ilan.isFavorite) Color(0xFFE53935) else Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(Modifier.padding(10.dp)) {
                Text(ilan.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                     fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text(ilan.fiyatMetni, color = Brand, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                // Ders etiketi OPSİYONEL — yalnız varsa çizilir.
                ilan.courseName?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, fontSize = 11.sp, color = Color(0xFF128C7E), maxLines = 1,
                         overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun sekmeAdi(s: MarketSekmesi) = when (s) {
    MarketSekmesi.HEPSI -> "Tüm ilanlar"
    MarketSekmesi.DERSLERIM -> "Derslerime uygun"
    MarketSekmesi.FAVORILER -> "Favorilerim"
    MarketSekmesi.ILANLARIM -> "İlanlarım"
}
