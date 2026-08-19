package com.bitirmeprojesi.universitynet.ui.market

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

private val Brand = Color(0xFF6A5AE0)

@Composable
fun IlanOlusturScreen(vm: MarketViewModel) {
    var baslik by remember { mutableStateOf("") }
    var aciklama by remember { mutableStateOf("") }
    var fiyat by remember { mutableStateOf("") }
    var kategori by remember { mutableStateOf<Int?>(null) }
    var ders by remember { mutableStateOf<String?>(null) }

    val fotoSecici = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> uri?.let { vm.fotoEkle(it) } }

    val gecerli = baslik.trim().length >= 3 && kategori != null

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::olusturmayiKapat) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri")
            }
            Text("İlan ver", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        }

        Column(Modifier.padding(horizontal = 16.dp)) {
            // ── Fotoğraflar ──
            Text("Fotoğraflar (en fazla 5)", fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(vm.bekleyenFotolar) { uri ->
                    Box {
                        AsyncImage(
                            model = uri, contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(96.dp).clip(RoundedCornerShape(10.dp)),
                        )
                        IconButton(
                            onClick = { vm.fotoCikar(uri) },
                            modifier = Modifier.align(Alignment.TopEnd).size(24.dp),
                        ) {
                            Icon(Icons.Filled.Close, "Kaldır", tint = Color.White,
                                 modifier = Modifier.background(Color(0x88000000)).size(16.dp))
                        }
                    }
                }
                if (vm.bekleyenFotolar.size < 5) {
                    item {
                        Box(
                            Modifier.size(96.dp).clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFEFEFF4))
                                .clickable {
                                    fotoSecici.launch(PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, "Fotoğraf ekle",
                                 tint = Color(0xFF9AA3B2))
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            OutlinedTextField(baslik, { baslik = it }, label = { Text("Başlık") },
                              singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(aciklama, { aciklama = it }, label = { Text("Açıklama") },
                              minLines = 3, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                fiyat, { fiyat = it },
                label = { Text("Fiyat (₺)") },
                placeholder = { Text("Boş bırakırsan ücretsiz") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))
            Text("Kategori", fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(vm.kategoriler) { k ->
                    FilterChip(selected = kategori == k.id, onClick = { kategori = k.id },
                               label = { Text(k.name) })
                }
            }

            // Ders bağlantısı İSTEĞE BAĞLI: kalem/silgi gibi ilanlarda boş bırakılır.
            if (vm.derslerim.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("Ders (isteğe bağlı)", fontWeight = FontWeight.Medium)
                Text("Ders malzemesiyse seç — o dersi alanlar kolayca bulur.",
                     fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 8.dp)) {
                    item {
                        FilterChip(selected = ders == null, onClick = { ders = null },
                                   label = { Text("Yok") })
                    }
                    items(vm.derslerim) { d ->
                        FilterChip(selected = ders == d.id, onClick = { ders = d.id },
                                   label = { Text(d.code) })
                    }
                }
            }

            vm.hata?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    kategori?.let { vm.ilanOlustur(it, baslik, aciklama, fiyat, ders) {} }
                },
                enabled = gecerli && !vm.gonderiliyor,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                if (vm.gonderiliyor) {
                    CircularProgressIndicator(color = Color.White,
                                              modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("Yayınla")
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
