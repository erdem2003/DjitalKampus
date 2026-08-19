package com.bitirmeprojesi.universitynet.ui.assistant

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep

/**
 * Kampüs asistanı — tam ekran sohbet.
 *
 * Ana Sayfa başlığındaki yıldız ikonundan açılıyor; alt bara 7. sekme EKLENMEDİ
 * (üç kabukta zaten 6 sekme var, Material3 `NavigationBar` 3-5 öğe için tasarlı).
 *
 * Baloncuk stili bilerek `MessagesScreen`'e yakın: kullanıcı için bu da bir sohbet.
 * Fark, cevabın altındaki ARAÇ ROZETLERİ — asistanın bilgiyi nereden aldığını
 * gösteriyor ki kullanıcı uydurma ile gerçeği ayırabilsin.
 */
@Composable
fun AsistanScreen(
    onBack: () -> Unit,
    vm: AsistanViewModel = hiltViewModel(),
) {
    var gecmisAcik by remember { mutableStateOf(false) }
    var silmeOnayi by remember { mutableStateOf(false) }
    val liste = rememberLazyListState()

    BackHandler(enabled = gecmisAcik) { gecmisAcik = false }

    // Yeni mesaj gelince en alta kay.
    LaunchedEffect(vm.mesajlar.size) {
        if (vm.mesajlar.isNotEmpty()) liste.animateScrollToItem(vm.mesajlar.lastIndex)
    }

    if (gecmisAcik) {
        GecmisEkrani(
            vm = vm,
            onKapat = { gecmisAcik = false },
            onTumunuSil = { silmeOnayi = true },
        )
    } else {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .imePadding(),
        ) {
            AsistanBaslik(
                kalanHak = vm.kalanHak,
                onBack = onBack,
                onGecmis = { gecmisAcik = true },
                onYeni = { vm.yeniKonusma() },
            )

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    vm.yukleniyor -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    vm.mesajlar.isEmpty() -> BosDurum(onOrnek = { vm.girdiDegisti(it) })
                    else -> LazyColumn(
                        state = liste,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(vm.mesajlar) { mesaj -> Baloncuk(mesaj, vm.adim) }
                    }
                }
            }

            vm.hata?.let { mesaj ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .clickable { vm.hatayiTemizle() }
                        .padding(12.dp),
                ) {
                    Text(mesaj, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp)
                }
            }

            GirdiSatiri(
                metin = vm.girdi,
                gonderiliyor = vm.gonderiliyor,
                onDegisti = vm::girdiDegisti,
                onGonder = vm::gonder,
            )
        }
    }

    if (silmeOnayi) {
        AlertDialog(
            onDismissRequest = { silmeOnayi = false },
            title = { Text("Tüm geçmiş silinsin mi?") },
            text = { Text("Asistanla yaptığın bütün konuşmalar kalıcı olarak silinecek. Bu işlem geri alınamaz.") },
            confirmButton = {
                TextButton(onClick = { vm.tumGecmisiSil(); silmeOnayi = false; gecmisAcik = false }) {
                    Text("Sil")
                }
            },
            dismissButton = { TextButton(onClick = { silmeOnayi = false }) { Text("Vazgeç") } },
        )
    }
}

// ── Başlık ───────────────────────────────────────────────────────────────────
@Composable
private fun AsistanBaslik(
    kalanHak: Int?,
    onBack: () -> Unit,
    onGecmis: () -> Unit,
    onYeni: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
            .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.primary, BrandDeep)))
            .padding(start = 6.dp, end = 6.dp, top = 26.dp, bottom = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Kampüs Asistanı", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    // Kalan hak yalnızca AZALDIĞINDA gösteriliyor: normalde kullanıcıyı
                    // ilgilendirmeyen bir sayıyı sürekli göstermek gereksiz gürültü.
                    if (kalanHak != null && kalanHak <= 10) "Bugün $kalanHak soru hakkın kaldı"
                    else "Ders programın, ödevlerin, duyurular…",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp,
                )
            }
            IconButton(onClick = onYeni) {
                Icon(Icons.Filled.Add, "Yeni konuşma", tint = Color.White)
            }
            IconButton(onClick = onGecmis) {
                Icon(Icons.Filled.History, "Geçmiş", tint = Color.White)
            }
        }
    }
}

// ── Baloncuk ─────────────────────────────────────────────────────────────────
@Composable
private fun Baloncuk(mesaj: AsistanMesaji, adimMetni: String?) {
    val benim = mesaj.rol == "user"
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (benim) Alignment.End else Alignment.Start,
    ) {
        Box(
            Modifier
                .widthIn(max = 300.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp, topEnd = 18.dp,
                        bottomStart = if (benim) 18.dp else 4.dp,
                        bottomEnd = if (benim) 4.dp else 18.dp,
                    ),
                )
                .background(
                    if (benim) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surface,
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            if (mesaj.bekliyor) {
                YaziyorGostergesi(adimMetni)
            } else {
                Text(
                    mesaj.metin,
                    color = if (benim) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                )
            }
        }

        // Araç rozetleri: cevabın hangi kaynaktan geldiğini gösterir. Asistanın en büyük
        // riski uydurma; "nereden aldım"ı göstermek kullanıcıya doğrulama imkânı veriyor.
        if (mesaj.araclar.isNotEmpty()) {
            Row(
                Modifier.padding(top = 4.dp, start = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                mesaj.araclar.take(3).forEach { arac ->
                    Text(
                        AsistanViewModel.aracRozeti(arac),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

/** Üç nokta + "şu an ne yapıyorum" metni. Metin `assistant.step` olayından geliyor. */
@Composable
private fun YaziyorGostergesi(adimMetni: String?) {
    val gecis = rememberInfiniteTransition(label = "yaziyor")
    val alfa by gecis.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "alfa",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            Box(
                Modifier
                    .padding(end = 4.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = if (i == 0) alfa else alfa * 0.6f)),
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            adimMetni ?: "Düşünüyorum…",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ── Boş durum + örnek sorular ────────────────────────────────────────────────
@Composable
private fun BosDurum(onOrnek: (String) -> Unit) {
    val ornekler = listOf(
        "Bugün dersim var mı?",
        "Bu hafta hangi ödevlerim var?",
        "Yarın kaçta başlıyorum?",
        "Yeni duyuru var mı?",
        "Okunmamış mesajım var mı?",
    )
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Filled.AutoAwesome, null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text("Kampüsle ilgili ne sormak istersin?",
             fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
             color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(6.dp))
        Text("Ders programın, ödevlerin, öğretmen ofis saatleri, duyurular ve daha fazlası.",
             fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(22.dp))
        // Örnek sorular: asistanın NE yapabildiğini anlatmanın en ucuz yolu. Dokununca
        // metin girdi kutusuna yazılıyor (hemen göndermiyor — kullanıcı düzenleyebilsin).
        ornekler.forEach { soru ->
            Text(
                soru,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { onOrnek(soru) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

// ── Girdi satırı ─────────────────────────────────────────────────────────────
@Composable
private fun GirdiSatiri(
    metin: String,
    gonderiliyor: Boolean,
    onDegisti: (String) -> Unit,
    onGonder: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = metin,
            onValueChange = onDegisti,
            modifier = Modifier.weight(1f),
            placeholder = { Text("Bir şey sor…") },
            shape = RoundedCornerShape(24.dp),
            maxLines = 4,
            enabled = !gonderiliyor,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (metin.isBlank() || gonderiliyor) MaterialTheme.colorScheme.surfaceVariant
                    else MaterialTheme.colorScheme.primary,
                )
                .clickable(enabled = metin.isNotBlank() && !gonderiliyor) { onGonder() },
            contentAlignment = Alignment.Center,
        ) {
            if (gonderiliyor) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    Icons.AutoMirrored.Filled.Send, "Gönder",
                    tint = if (metin.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else Color.White,
                )
            }
        }
    }
}

// ── Geçmiş ───────────────────────────────────────────────────────────────────
@Composable
private fun GecmisEkrani(vm: AsistanViewModel, onKapat: () -> Unit, onTumunuSil: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
                .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.primary, BrandDeep)))
                .padding(start = 6.dp, end = 12.dp, top = 26.dp, bottom = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onKapat) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = Color.White)
                }
                Text("Geçmiş konuşmalar", color = Color.White, fontSize = 19.sp,
                     fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onTumunuSil) {
                    Icon(Icons.Filled.Delete, "Tümünü sil", tint = Color.White)
                }
            }
        }

        if (vm.konusmalar.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Henüz konuşma yok.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(vm.konusmalar) { konusma ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { vm.konusmaAc(konusma.id); onKapat() }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        konusma.title ?: "Konuşma",
                        modifier = Modifier.weight(1f),
                        fontSize = 14.sp,
                        maxLines = 2,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(onClick = { vm.konusmaSil(konusma.id) }) {
                        Icon(
                            Icons.Filled.Delete, "Sil",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
