package com.bitirmeprojesi.universitynet.ui.assistant

import android.Manifest
import android.content.pm.PackageManager

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.bitirmeprojesi.universitynet.ui.meeting.aramaViewModel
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
    sesVm: AsistanSesViewModel = hiltViewModel(),
) {
    // Arama katmanıyla AYNI örnek: "arama sürerken sesli asistan açılmasın" kuralı
    // ancak gerçek çağrı durumunu görebilirsek uygulanabilir.
    val aramaVm = aramaViewModel()
    var gecmisAcik by remember { mutableStateOf(false) }
    var silmeOnayi by remember { mutableStateOf(false) }
    val liste = rememberLazyListState()

    // Mikrofon izni. Asistan ekranında ŞU ANA KADAR hiç izin istenmiyordu — sesli mod
    // olmadan gerekmiyordu. Kalıp `MessagesScreen`'deki sesli mesaj kaydının aynısı.
    val context = LocalContext.current
    var mikrofonIzni by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val izinIsteyici = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { verildi -> mikrofonIzni = verildi }

    // Ekrandan çıkarken yarım kayıt kalmasın (mikrofon serbest bırakılsın).
    DisposableEffect(Unit) { onDispose { vm.kayitIptal() } }

    BackHandler(enabled = gecmisAcik) { gecmisAcik = false }

    // Yeni mesaj gelince en alta kay.
    LaunchedEffect(vm.mesajlar.size) {
        if (vm.mesajlar.isNotEmpty()) liste.animateScrollToItem(vm.mesajlar.lastIndex)
    }

    // CANLI SESLİ MOD: açıkken tam ekranı kaplıyor. Yazılı sohbet altta duruyor,
    // kapatınca aynı yerden devam ediliyor.
    if (sesVm.durum != SesDurumu.KAPALI) {
        BackHandler { sesVm.kapat() }
        CanliSesEkrani(sesVm)
        return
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
                sesliCevap = vm.sesliCevap,
                onBack = onBack,
                onSesDegistir = vm::sesliCevabiDegistir,
                onCanliMod = {
                    if (mikrofonIzni) sesVm.sesliModuAc(aramaVm)
                    else izinIsteyici.launch(Manifest.permission.RECORD_AUDIO)
                },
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
                        items(vm.mesajlar) { mesaj ->
                            Baloncuk(mesaj, vm.adim, onSesiCal = vm::sesiCal)
                        }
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
                kayitYapiliyor = vm.kayitYapiliyor,
                kayitSaniye = vm.kayitSaniye,
                onDegisti = vm::girdiDegisti,
                onGonder = vm::gonder,
                onKayitBasla = {
                    // İzin yoksa ilk basışta istenir; o sefer kayıt YAPILMAZ
                    // (MessagesScreen'deki sesli mesajın davranışının aynısı).
                    if (mikrofonIzni) vm.kayitBaslat()
                    else izinIsteyici.launch(Manifest.permission.RECORD_AUDIO)
                },
                onKayitBitir = vm::kayitBitirVeGonder,
                onKayitIptal = vm::kayitIptal,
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
    sesliCevap: Boolean,
    onBack: () -> Unit,
    onSesDegistir: () -> Unit,
    onCanliMod: () -> Unit,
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
            // Canlı sesli mod (Faz 2) — kesintisiz konuşma.
            IconButton(onClick = onCanliMod) {
                Icon(Icons.Filled.GraphicEq, "Canlı sesli konuşma", tint = Color.White)
            }
            // Sesli cevap anahtarı: kütüphanede/derste sesli cevap istenmeyebilir.
            IconButton(onClick = onSesDegistir) {
                Icon(
                    if (sesliCevap) Icons.AutoMirrored.Filled.VolumeUp
                    else Icons.AutoMirrored.Filled.VolumeOff,
                    if (sesliCevap) "Sesli cevap açık" else "Sesli cevap kapalı",
                    tint = Color.White,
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
private fun Baloncuk(mesaj: AsistanMesaji, adimMetni: String?,
                     onSesiCal: (String) -> Unit = {}) {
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
        if (mesaj.araclar.isNotEmpty() || mesaj.sesMediaId != null) {
            Row(
                Modifier.padding(top = 4.dp, start = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Sesli cevabı tekrar dinle. Otomatik oynatma kapalıyken tek dinleme yolu bu.
                mesaj.sesMediaId?.let { id ->
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .clickable { onSesiCal(id) }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.PlayArrow, "Tekrar dinle",
                             tint = MaterialTheme.colorScheme.primary,
                             modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Dinle", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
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
    kayitYapiliyor: Boolean,
    kayitSaniye: Int,
    onDegisti: (String) -> Unit,
    onGonder: () -> Unit,
    onKayitBasla: () -> Unit,
    onKayitBitir: () -> Unit,
    onKayitIptal: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // TUZAK (sesli mesajda yaşandı): kayıt sürerken SAĞDAKİ düğme mount'ta KALMALI.
        // Yerine başka bir composable koyulursa basılı-tut jesti iptal olur ve parmak
        // kalkmadan kayıt biter. O yüzden değişen yalnız SOLDAKİ alan.
        Box(Modifier.weight(1f)) {
            if (kayitYapiliyor) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(9.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "%d:%02d".format(kayitSaniye / 60, kayitSaniye % 60),
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Bırakınca gönderilir",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                    )
                }
            } else {
                OutlinedTextField(
                    value = metin,
                    onValueChange = onDegisti,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Bir şey sor…") },
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    enabled = !gonderiliyor,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        // Metin varsa GÖNDER, boşsa MİKROFON — WhatsApp kalıbı.
        val yaziVar = metin.isNotBlank()
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    when {
                        kayitYapiliyor -> MaterialTheme.colorScheme.error
                        gonderiliyor -> MaterialTheme.colorScheme.surfaceVariant
                        else -> MaterialTheme.colorScheme.primary
                    },
                )
                .then(
                    if (yaziVar || gonderiliyor) Modifier
                    else Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onKayitBasla()
                                // `tryAwaitRelease` false → jest iptal (parmak sürüklendi)
                                if (tryAwaitRelease()) onKayitBitir() else onKayitIptal()
                            },
                        )
                    },
                )
                .then(
                    if (yaziVar && !gonderiliyor)
                        Modifier.clickable { onGonder() }
                    else Modifier,
                ),
            contentAlignment = Alignment.Center,
        ) {
            when {
                gonderiliyor -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                yaziVar -> Icon(Icons.AutoMirrored.Filled.Send, "Gönder", tint = Color.White)
                else -> Icon(Icons.Filled.Mic, "Basılı tutup konuş", tint = Color.White)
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


// ── Canlı sesli mod (Faz 2) ──────────────────────────────────────────────────
/**
 * Kesintisiz konuşma ekranı. Bilerek SADE: burada okunacak bir şey yok, kullanıcı
 * telefonu kulağına götürmüş ya da hoparlörden konuşuyor. Ekranın tek işi durumu
 * söylemek ve kapatma yolunu göstermek.
 */
@Composable
private fun CanliSesEkrani(sesVm: AsistanSesViewModel) {
    val gecis = rememberInfiniteTransition(label = "nabiz")
    val olcek by gecis.animateFloat(
        initialValue = 0.92f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "olcek",
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BrandDeep, Color(0xFF17131F)))),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size((132 * if (sesVm.durum == SesDurumu.DINLIYOR) olcek else 1f).dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.AutoAwesome, null, tint = Color.White,
                 modifier = Modifier.size(52.dp))
        }

        Spacer(Modifier.height(28.dp))
        Text(
            when (sesVm.durum) {
                SesDurumu.BAGLANIYOR -> "Bağlanıyor…"
                SesDurumu.DINLIYOR -> "Seni dinliyorum"
                SesDurumu.HATA -> "Bağlanamadı"
                SesDurumu.KAPALI -> ""
            },
            color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            sesVm.hata ?: "Konuşmaya başlayabilirsin — sözümü kesebilirsin.",
            color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp,
        )

        Spacer(Modifier.height(48.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            // Sessize al: ajan konuşurken kullanıcı arkadaki gürültüyü göndermek istemeyebilir.
            Box(
                Modifier
                    .size(60.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = if (sesVm.mikrofonAcik) 0.16f else 0.34f))
                    .clickable { sesVm.mikrofonuDegistir() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (sesVm.mikrofonAcik) Icons.Filled.Mic else Icons.Filled.MicOff,
                    if (sesVm.mikrofonAcik) "Sessize al" else "Sesi aç",
                    tint = Color.White,
                )
            }
            Box(
                Modifier
                    .size(60.dp).clip(CircleShape)
                    .background(Color(0xFFE5484D))
                    .clickable { sesVm.kapat() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Close, "Sesli modu kapat", tint = Color.White)
            }
        }
    }
}
