package com.bitirmeprojesi.universitynet.ui.meeting

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingDto
import com.bitirmeprojesi.universitynet.ui.theme.BrandOnDark
import com.bitirmeprojesi.universitynet.ui.theme.Coral
import com.bitirmeprojesi.universitynet.ui.theme.CoralDeep
import com.bitirmeprojesi.universitynet.ui.theme.DarkSurface
import com.bitirmeprojesi.universitynet.ui.theme.DarkSurfaceVariant
import com.bitirmeprojesi.universitynet.ui.theme.HandRaiseAmber
import com.bitirmeprojesi.universitynet.ui.theme.Teal
import com.bitirmeprojesi.universitynet.ui.theme.TealDeep
import io.livekit.android.renderer.TextureViewRenderer
import io.livekit.android.room.Room
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * NEDEN VAR: sürmekte olan çağrının görünen yüzü. Tek işi ÇİZMEK — bağlanma, mikrofon,
 * token yenileme, ses yönlendirmesi gibi hiçbir karar burada verilmez (hepsi
 * `MeetingViewModel`'de). Bu ayrım sayesinde ekran yeniden çizilse de çağrı etkilenmez.
 *
 * NEREDE ÇİZİLİYOR: uygulamanın kökündeki `AramaKatmani`. Eskiden `MessagesScreen`'in
 * İÇİNDEYDİ; oradan çıkarılması "aramayı küçültüp sohbete dönme"nin ön koşuluydu.
 *
 * İKİ YERLEŞİM, TEK KABUK:
 *   ≤2 kişi → karşı taraf TAM EKRAN, kendi görüntün küçük ve SÜRÜKLENEBİLİR kartta
 *   3+ kişi → herkes eşit ızgarada (grup araması ve ders için doğru olan bu)
 * Ortak olan yalnız katılımcı kutusu ve renderer; onlar paylaşılıyor, yerleşim ayrı.
 * Tek fonksiyona sıkıştırmak `Box` ile `LazyVerticalGrid` arasında koca bir `when` demekti.
 *
 * FEAT-B-MODERN — renkler artık HİBRİT (Figma "B · Canlı Ders", node 67:123). Tema
 * varsayılanı C→B geçişiyle koyudan AÇIĞA döndü (`Theme.kt`: `darkTheme=false`) → eski
 * "koyu tema sabit, token'lar zaten koyu veriyor" varsayımı artık GEÇERSİZ. Bu ekranda
 * "koyu sabit kalsın" mantığı tamamen kalkmadı, yalnız KAPSAMI daraldı:
 *   • DIŞ ÇERÇEVE beyaz/açık: üst bar zemini, video ızgarasının arka planı, alt kontrol
 *     çubuğunun zemini → artık `colorScheme.surface`/`background` (token, açık tema rengi).
 *   • İÇ ELEMANLAR koyu SABİT kalıyor (video/arama arayüzü geleneği — kontrast/okunabilirlik):
 *     "CANLI" rozeti, katılımcı sayısı rozeti (`DarkSurface`/`BrandOnDark`), "söz istiyor"
 *     rozeti, kontrol düğmelerinin AÇIK durumu (`DarkSurfaceVariant` + beyaz ikon) — bunlar
 *     token'a değil bu ekrana özel sabit renklere bağlı, tema açık/koyu değişse de aynı kalır.
 * Video letterbox'ı (Color.Black) ve isim rozetinin yarı saydam siyah zemini de aynı sebeple
 * SABİT — bunlar temadan değil videonun kendisinden gelen kararlar.
 *
 * İKİ RENDERER AYRINTISI (ikisi de cihazda yaşanmış hatalardan):
 * • `TextureViewRenderer`, `SurfaceViewRenderer` DEĞİL. Sebep iki katlı: (1) ad rozeti ve
 *   konuşuyor çerçevesi videonun ÜSTÜNE çiziliyor, SurfaceView ayrı pencerede render
 *   edildiği için üstündeki Compose katmanları görünmez olur; (2) kendi görüntümüz artık
 *   SÜRÜKLENİYOR — SurfaceView'ın penceresi `offset` ile taşınan düzenle senkron kalmaz,
 *   görüntü ekranda yanlış yerde durur.
 * • `key(video)` ŞART: katılımcının izi DEĞİŞİNCE (kamerayı kapatıp açtı) Compose aynı
 *   View'ı yeniden kullanmasın. Ön/arka kamera geçişi bilerek `switchCamera` ile yapılıyor
 *   ki iz nesnesi AYNI kalsın ve bu yeniden kurulum (siyah flaş) hiç tetiklenmesin.
 */
@Composable
fun CallScreen(viewModel: MeetingViewModel) {
    val toplanti = viewModel.aktifToplanti
    BackHandler { viewModel.ayril() }

    // Video araması sürerken ekran uyumamalı — kimse 30 saniyede bir ekrana dokunmasın.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    var kontrollerGorunur by remember { mutableStateOf(true) }
    var sonEtkilesim by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    val uzakVideoVar = viewModel.katilimcilar.any { !it.benMiyim && it.video != null }
    // Otomatik gizleme YALNIZ "her şey yolunda ve izlenecek bir görüntü var" iken.
    // Bağlanırken gizlemek, kullanıcının "Kapat"a ulaşamaması demek olurdu — en kötü an.
    // Sesli aramada da gizlemiyoruz: ortada saklanacak bir görüntü yok.
    val otomatikGizlenebilir = viewModel.baglandi && viewModel.cagriHatasi == null && uzakVideoVar
    LaunchedEffect(kontrollerGorunur, sonEtkilesim, otomatikGizlenebilir) {
        if (kontrollerGorunur && otomatikGizlenebilir) {
            delay(4000)
            kontrollerGorunur = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) {
                detectTapGestures {
                    kontrollerGorunur = !kontrollerGorunur
                    sonEtkilesim = SystemClock.elapsedRealtime()
                }
            },
    ) {
        val oda = viewModel.room
        when {
            viewModel.baglaniyor || oda == null ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            viewModel.katilimcilar.size <= 2 ->
                IkiliGorunum(oda, viewModel.katilimcilar, viewModel.mikrofonAcik)
            else -> IzgaraGorunum(oda, viewModel.katilimcilar, viewModel.mikrofonAcik)
        }

        AnimatedVisibility(kontrollerGorunur, enter = fadeIn(), exit = fadeOut()) {
            Column {
                Ustbilgi(viewModel, toplanti)
                // "N kişi söz istiyor" — yalnız DERSTE anlamlı (aramada el kaldırma yok);
                // salt bilgi rozeti, dokununca bir şey açılmıyor (etkileşim DersIciPanel'de).
                if (toplanti?.aramaMi != true && viewModel.kalkikEller.isNotEmpty()) {
                    SozIsteyenlerRozeti(viewModel.kalkikEller.size)
                }
            }
        }
        AnimatedVisibility(
            kontrollerGorunur,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(), exit = fadeOut(),
        ) {
            Kontroller(viewModel, toplanti) { sonEtkilesim = SystemClock.elapsedRealtime() }
        }
    }
}

// ── Üst bilgi ────────────────────────────────────────────────────────────────
@Composable
private fun Ustbilgi(viewModel: MeetingViewModel, toplanti: MeetingDto?) {
    // FEAT-B-MODERN: dış çerçeve artık beyaz/opak (Figma B spec) — koyu yarı saydam
    // `background.copy(alpha=0.85f)` açık temada anlamsız kalıyordu (background zaten beyaza
    // yakın), token'ların doğal AÇIK karşılığı `surface` kullanılıyor.
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Küçült: çağrıdan ÇIKMADAN uygulamaya dön. Aşağı ok — "kapat" ile
            // karıştırılmasın diye nötr (onSurfaceVariant), tehlike rengi değil.
            IconButton(onClick = viewModel::kucult, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Filled.ExpandMore,
                    contentDescription = "Aramayı küçült",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(Modifier.weight(1f).padding(start = 6.dp)) {
                // FEAT-B-MODERN: Figma export'ta "text-white" yazıyor ama zemin artık beyaz
                // (Figma'nın otomatik export kusuru — ekran görüntüsünde başlık görünmüyor);
                // okunur olması için onSurface (koyu) kullanılıyor.
                Text(
                    toplanti?.title ?: "Canlı ders",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 17.sp, fontWeight = FontWeight.Bold,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val baglanma = viewModel.baglanmaAni
                    when {
                        viewModel.baglaniyor ->
                            DurumMetni("Bağlanıyor…")
                        // Odadayım ama yalnızım → karşı taraf henüz açmadı. Derste bu
                        // normal (öğretmen erken girer), aramada değil.
                        viewModel.baglandi && toplanti?.aramaMi == true &&
                            viewModel.katilimcilar.size <= 1 ->
                            DurumMetni("Aranıyor…")
                        // Bağlıyken süreyi "CANLI · MM:SS" rozetiyle göster — durum artık
                        // düz metin değil, canlı yayın hissi veren dolu bir pill.
                        baglanma != null -> CanliRozeti(baglanma)
                        else -> DurumMetni("Bağlantı yok")
                    }
                }
            }
            // Katılımcı sayısı rozeti — yalnız bağlıyken anlamlı (bağlanırken/aranırken 0/1
            // sayısı yanıltıcı olurdu).
            if (viewModel.baglandi) {
                KatilimciSayisiRozeti(viewModel.katilimcilar.size)
            }
        }
        // KAYIT GÖSTERGESİ (KVKK aydınlatma): kaydedildiğini bilmeden konuşan olmamalı →
        // gizlenebilir bir yerde değil, başlığın hemen altında, hep aynı yerde.
        if (toplanti?.recordingEnabled == true && viewModel.baglandi) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 6.dp),
            ) {
                Box(
                    Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error),
                )
                Text(
                    "  Kaydediliyor", color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                )
            }
        }
        viewModel.cagriHatasi?.let {
            Text(
                it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun DurumMetni(metin: String) {
    Text(metin, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
}

// FEAT-B-MODERN: "CANLI" rozeti Figma'da SOLID koyu kırmızımsı-kahve zemin + açık somon
// metin (`#4a1a18` / `#ff9b8f`) — açık temada `colorScheme.error.copy(alpha=0.20f)` artık
// pale/açık bir chip verir, Figma'daki koyu chip'i vermez. Bu ekrana özel sabit renk çifti
// (video arayüzü geleneği — dış çerçeve açılsa da bu rozet koyu kalıyor).
private val CanliRozetZemin = Color(0xFF4A1A18)
private val CanliRozetMetin = Color(0xFFFF9B8F)

/** "● CANLI · 04:12" — dolu koyu-kırmızımsı rozet + akan süre (SureSayaci). */
@Composable
private fun CanliRozeti(baslangic: Long) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(CanliRozetZemin)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(CanliRozetMetin))
        Text(
            "  CANLI · ", color = CanliRozetMetin,
            fontSize = 12.sp, fontWeight = FontWeight.Bold,
        )
        SureSayaci(baslangic, CanliRozetMetin, 12.sp)
    }
}

// FEAT-B-MODERN: katılımcı sayısı rozeti Figma'da koyu zemin + açık mor metin
// (`#1d1c25` / `#c3b9ff`) — bunlar projede zaten tanımlı sabit token'lar (`DarkSurface` /
// `BrandOnDark`), `surfaceVariant`/`onSurfaceVariant` artık açık tema rengi verdiği için
// buradaki koyu rozeti üretmiyor.
/** Sağ üstteki "N" katılımcı rozeti. */
@Composable
private fun KatilimciSayisiRozeti(sayi: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(DarkSurface)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Icon(
            Icons.Filled.Groups, contentDescription = "Katılımcı sayısı",
            tint = BrandOnDark, modifier = Modifier.size(15.dp),
        )
        Text(
            "  $sayi", color = BrandOnDark,
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        )
    }
}

// FEAT-B-MODERN: Figma'da bu rozetin zemini SOLID koyu amber-kahve (`#2e2410`), alfa'lı
// değil — koyu temada `HandRaiseAmber.copy(alpha=0.22f)` güzel dururdu ama açık temada
// zemin pale amber verir, Figma'daki solid koyu chip'i vermez. `HandRaiseAmber`'ın kendisi
// (`#FFB74D`, Figma `#ffb020`ye yakın) metin/ikon rengi olarak KALIYOR.
private val SozIsteyenlerZemin = Color(0xFF2E2410)

/** Video ızgarasının üstünde amber "N kişi söz istiyor" bilgi rozeti (yalnız gösterge —
 *  el kaldırma/söz verme etkileşimi ders ekranındaki `DersIciPanel`'de kalıyor). */
@Composable
private fun SozIsteyenlerRozeti(sayi: Int) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(50))
                .background(SozIsteyenlerZemin)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Icon(
                Icons.Filled.PanTool, contentDescription = null,
                tint = HandRaiseAmber, modifier = Modifier.size(15.dp),
            )
            Text(
                "  $sayi kişi söz istiyor", color = HandRaiseAmber,
                fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * Geçen süre (00:42 / 1:02:15). Küçültülmüş şerit de bunu kullanıyor.
 *
 * NEDEN AYRI COMPOSABLE: saniye BURADA okunuyor, `CallScreen`'in gövdesinde değil.
 * ViewModel'de bir `saniye` state'i tutup gövdede okusaydık saniyede bir TÜM çağrı
 * ekranı — video kutuları dâhil — yeniden çizilirdi. Burada yalnız bu `Text` çiziliyor.
 *
 * Çıpa `elapsedRealtime`: duvar saati (`currentTimeMillis`) NTP düzeltmesinde zıplar,
 * hatta sayacı GERİ saydırır.
 */
@Composable
fun SureSayaci(baslangic: Long, renk: Color, boyut: TextUnit) {
    var saniye by remember(baslangic) { mutableIntStateOf(0) }
    LaunchedEffect(baslangic) {
        while (true) {
            saniye = ((SystemClock.elapsedRealtime() - baslangic) / 1000)
                .toInt().coerceAtLeast(0)
            delay(1000)
        }
    }
    val s = saniye % 60
    val d = (saniye / 60) % 60
    val h = saniye / 3600
    Text(
        if (h > 0) "%d:%02d:%02d".format(h, d, s) else "%02d:%02d".format(d, s),
        color = renk, fontSize = boyut,
    )
}

// ── Kontroller ───────────────────────────────────────────────────────────────
@Composable
private fun Kontroller(viewModel: MeetingViewModel, toplanti: MeetingDto?, onEtkilesim: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        YuvarlakDugme(
            acik = viewModel.mikrofonAcik,
            acikIkon = Icons.Filled.Mic, kapaliIkon = Icons.Filled.MicOff,
            aciklama = "Mikrofon",
        ) { onEtkilesim(); viewModel.mikrofonuDegistir() }

        Bosluk()
        YuvarlakDugme(
            acik = viewModel.hoparlorAcik,
            acikIkon = Icons.Filled.VolumeUp, kapaliIkon = Icons.Filled.PhoneInTalk,
            aciklama = if (viewModel.hoparlorAcik) "Hoparlör açık" else "Ahize",
            // Ahize "kapalı" DEĞİL, sadece başka bir ses yolu → tehlike rengi değil, nötr kart
            // zemini. FEAT-B-MODERN: `surfaceVariant` açık temada açık gri verip `acik`
            // durumundaki koyu kartla tutarsız dururdu → aynı koyu nötr zemin (DarkSurfaceVariant).
            kapaliRenk = DarkSurfaceVariant,
            kapaliIcerik = Color.White,
        ) { onEtkilesim(); viewModel.hoparloruDegistir() }

        // Kamera düğmeleri yalnız yayınlama yetkisi olana. Öğrencinin token'ı zaten
        // yalnız mikrofona izinli — düğmeyi göstermek boşuna hata üretirdi.
        if (viewModel.kameraYayinlayabilir) {
            Bosluk()
            YuvarlakDugme(
                acik = viewModel.kameraAcik,
                acikIkon = Icons.Filled.Videocam, kapaliIkon = Icons.Filled.VideocamOff,
                aciklama = "Kamera",
            ) { onEtkilesim(); viewModel.kamerayiDegistir() }

            // Çevirme yalnız kamera AÇIKKEN anlamlı.
            if (viewModel.kameraAcik) {
                Bosluk()
                boyutlu(48.dp) {
                    YuvarlakDugme(
                        acik = true,
                        acikIkon = Icons.Filled.Cameraswitch,
                        kapaliIkon = Icons.Filled.Cameraswitch,
                        aciklama = "Ön/arka kamera",
                        boyut = 48.dp,
                    ) { onEtkilesim(); viewModel.kamerayiCevir() }
                }
            }
        }

        // El kaldır — yalnız DERSTE (arama değil). Aynı düğme durum değiştirir, tıpkı
        // `DersIciPanel`'deki gibi (aynı VM metodu — burada yalnız hızlı erişim eklendi,
        // öğrencinin kamera/kontrol çubuğundan elini indirmek için ekranı küçültmesi
        // gerekmesin diye).
        val meetingId = toplanti?.id
        if (toplanti?.aramaMi != true && meetingId != null) {
            Bosluk()
            boyutlu(48.dp) {
                YuvarlakDugme(
                    acik = !viewModel.elimKalkik,
                    acikIkon = Icons.Filled.PanTool, kapaliIkon = Icons.Filled.PanTool,
                    aciklama = if (viewModel.elimKalkik) "Elini indir" else "Söz iste",
                    kapaliRenk = HandRaiseAmber.copy(alpha = 0.24f),
                    kapaliIcerik = HandRaiseAmber,
                    boyut = 48.dp,
                ) { onEtkilesim(); viewModel.eliDegistir(meetingId) }
            }
        }

        // Sohbet — mevcut "küçült" eylemiyle AYNI (`viewModel.kucult()`), yalnız kontrol
        // çubuğundan da ulaşılabilsin diye ikinci bir giriş noktası (üst bardaki ok gibi).
        Bosluk()
        boyutlu(48.dp) {
            YuvarlakDugme(
                acik = true,
                acikIkon = Icons.Filled.ChatBubbleOutline,
                kapaliIkon = Icons.Filled.ChatBubbleOutline,
                aciklama = "Sohbete dön",
                boyut = 48.dp,
            ) { onEtkilesim(); viewModel.kucult() }
        }

        Bosluk()
        IconButton(
            onClick = viewModel::ayril,
            modifier = Modifier.size(58.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.error),
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = MaterialTheme.colorScheme.onError,
            ),
        ) {
            Icon(Icons.Filled.CallEnd, contentDescription = "Aramayı bitir")
        }
    }
}

/** Küçük düğmeleri (48dp) ana Row'un dışına ayrı bir kapsayıcıya almadan boyutlamak için
 *  ince bir sarmalayıcı — `YuvarlakDugme`'nin varsayılan 58dp'sini yalnız burada değiştirir. */
@Composable
private inline fun boyutlu(boyut: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    content()
}

@Composable
private fun Bosluk() = Box(Modifier.width(14.dp))

// ── Yerleşimler ──────────────────────────────────────────────────────────────

/**
 * İkili: karşı taraf tam ekran, kendim küçük ve sürüklenebilir kartta (WhatsApp).
 *
 * SÜRÜKLEME AYRINTILARI:
 * • `Modifier.offset { IntOffset(...) }` — LAMBDA'lı sürüm. Değer alan `offset(x.dp, y.dp)`
 *   her parmak hareketinde recomposition tetikler; lambda'lı sürüm yalnız layout fazında
 *   çalışır, video alt ağacı hiç yeniden çizilmez.
 * • Jest `key(video)`'nun DIŞINDAKİ sarmalayıcıda. İçeride olsaydı iz değişip renderer
 *   yeniden kurulduğunda jest modifier'ı da yıkılır ve parmak "düşerdi".
 */
@Composable
private fun IkiliGorunum(oda: Room, katilimcilar: List<MeetingViewModel.KatilimciUi>, mikrofonAcik: Boolean) {
    val ben = katilimcilar.firstOrNull { it.benMiyim }
    val karsi = katilimcilar.firstOrNull { !it.benMiyim }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (karsi != null) {
            BuyukKatilimci(oda, karsi)
        } else {
            // Henüz kimse yok (aranıyor) → boş siyah yerine kendi görüntümüz tam ekran.
            ben?.let { BuyukKatilimci(oda, it) }
        }

        // Kendi görüntüm yalnız karşı taraf VARKEN küçük kartta; yoksa zaten tam ekranda.
        if (ben != null && karsi != null) {
            val yogunluk = LocalDensity.current
            // Sürükleme sınırları piksel cinsinden; kart 108×144 dp.
            val enPx = with(yogunluk) { maxWidth.toPx() }
            val boyPx = with(yogunluk) { maxHeight.toPx() }
            val kartEn = with(yogunluk) { 108.dp.toPx() }
            val kartBoy = with(yogunluk) { 144.dp.toPx() }

            var kaydirma by remember { mutableStateOf(Offset.Zero) }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .offset { IntOffset(kaydirma.x.roundToInt(), kaydirma.y.roundToInt()) }
                    .width(108.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { degisim, suruklenen ->
                            degisim.consume()
                            // Sağ üstte duruyor → yalnız sola ve aşağı gidebilir.
                            // Üst bilgi ve kontrol çubuğunun altına kaçmasın diye pay var.
                            val yeni = kaydirma + suruklenen
                            kaydirma = Offset(
                                yeni.x.coerceIn(-(enPx - kartEn - 56f), 0f),
                                yeni.y.coerceIn(0f, boyPx - kartBoy - 260f),
                            )
                        }
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
            ) {
                KatilimciKutusu(oda, ben, mikrofonAcik)
            }
        }
    }
}

@Composable
private fun BuyukKatilimci(oda: Room, k: MeetingViewModel.KatilimciUi) {
    val video = k.video
    Box(
        Modifier.fillMaxSize().background(
            if (video != null) SolidColor(Color.Black) else karoGradyani(k.kimlik),
        ),
    ) {
        if (video != null) {
            key(video) { VideoYuzeyi(oda, video) }
        } else {
            // Sesli arama / kamera kapalı → gradyan zemin üstünde büyük baş harf rozeti.
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(112.dp).clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            k.ad.trim().take(1).uppercase().ifBlank { "?" },
                            color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        if (k.benMiyim) "Sen" else k.ad,
                        color = Color.White, fontSize = 16.sp,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                }
            }
        }
    }
}

/** 3+ kişi: herkes eşit. Grup araması ve ders için doğru olan bu. */
@Composable
private fun IzgaraGorunum(oda: Room, katilimcilar: List<MeetingViewModel.KatilimciUi>, mikrofonAcik: Boolean) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 84.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(katilimcilar, key = { _, k -> k.kimlik.ifBlank { k.ad } }) { _, k ->
            KatilimciKutusu(oda, k, mikrofonAcik)
        }
    }
}

/**
 * Tek katılımcı kutusu: video varsa video, yoksa kişiye özel gradyan zemin + baş harf rozeti.
 *
 * Mikrofon ikonu yalnız KENDİ kutumuzda gösteriliyor: `KatilimciUi` uzak katılımcının
 * mikrofon durumunu taşımıyor (LiveKit'te iz her zaman var, yalnız `muted` — bu alanı
 * ViewModel'e eklemek onun state şeklini değiştirmek demekti, TASARIM-C kapsamı dışı).
 * Bu yüzden "mikrofon ikonu + isim" rozeti gerçek veri olduğumuz kendi kutumuzda tam,
 * diğerlerinde yalnız isim.
 */
@Composable
private fun KatilimciKutusu(oda: Room, k: MeetingViewModel.KatilimciUi, mikrofonAcik: Boolean? = null) {
    val cerceve = if (k.konusuyor) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
    val video = k.video
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(RoundedCornerShape(14.dp))
            // Video varken siyah zemin doğru: görüntü 3:4 kutuya sığmadığında kenarda kalan
            // boşluk siyah kalmalı. Video yokken kişiye özel gradyan (placeholder).
            .background(if (video != null) SolidColor(Color.Black) else karoGradyani(k.kimlik))
            .border(2.dp, cerceve, RoundedCornerShape(14.dp)),
    ) {
        if (video != null) {
            key(video) { VideoYuzeyi(oda, video) }
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(64.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        k.ad.trim().take(1).uppercase().ifBlank { "?" },
                        color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0x99000000))
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            if (k.benMiyim && mikrofonAcik != null) {
                Icon(
                    if (mikrofonAcik) Icons.Filled.Mic else Icons.Filled.MicOff,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp),
                )
                Box(Modifier.width(4.dp))
            }
            Text(if (k.benMiyim) "Sen" else k.ad, color = Color.White, fontSize = 12.sp)
        }
    }
}

/**
 * Kişiye göre döngüsel gradyan (Brand↔BrandDeep / Teal↔TealDeep / Coral↔CoralDeep) — video
 * kapalıyken kutunun boş siyah kalmaması için. `kimlik`'in hash'i döngüyü belirliyor: aynı
 * kişi her yeniden çizimde AYNI rengi alır (grid yeniden sıralanınca renk zıplamasın diye
 * konum değil kimlik esas alındı).
 */
@Composable
private fun karoGradyani(kimlik: String): Brush {
    val cs = MaterialTheme.colorScheme
    val ciftler = listOf(
        cs.primary to cs.primary.copy(alpha = 0.55f),
        Teal to TealDeep,
        Coral to CoralDeep,
    )
    val (ust, alt) = ciftler[abs(kimlik.hashCode()) % ciftler.size]
    return Brush.linearGradient(listOf(ust, alt))
}

/**
 * WebRTC video yüzeyi.
 *
 * `initVideoRenderer` LiveKit'in EGL bağlamını View'a bağlar — bu çağrı olmadan yüzey
 * siyah kalır. `onRelease` ekran kapanınca izi çözüp View'ı serbest bırakır; yapılmazsa
 * her açılışta bir renderer sızar ve birkaç girişten sonra uygulama görüntü çizemez olur.
 */
@Composable
private fun VideoYuzeyi(oda: Room, video: VideoTrack) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            TextureViewRenderer(ctx).also { v ->
                oda.initVideoRenderer(v)
                video.addRenderer(v)
            }
        },
        onRelease = { v ->
            runCatching { video.removeRenderer(v) }
            runCatching { v.release() }
        },
    )
}

/**
 * FEAT-B-MODERN: normal (aktif/`acik`) düğme zemini artık `DarkSurfaceVariant` (`#2A2934`
 * — Figma'daki `#2a2934` ile birebir) + BEYAZ ikon, `surfaceVariant`/`onSurfaceVariant`
 * DEĞİL — o token açık temada açık gri verir, Figma'daki koyu daireyi vermez (kontrol
 * çubuğu iç elemanları koyu sabit kalıyor, dış çerçeve beyaz olsa da). `kapaliRenk`/
 * `kapaliIcerik` (mikrofon/kamera KAPALI = tehlike) DEĞİŞMEDİ — zaten tema bağımsız.
 */
@Composable
private fun YuvarlakDugme(
    acik: Boolean,
    acikIkon: ImageVector,
    kapaliIkon: ImageVector,
    aciklama: String,
    kapaliRenk: Color = MaterialTheme.colorScheme.errorContainer,
    kapaliIcerik: Color = MaterialTheme.colorScheme.onErrorContainer,
    boyut: androidx.compose.ui.unit.Dp = 58.dp,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(boyut)
            .clip(CircleShape)
            .background(if (acik) DarkSurfaceVariant else kapaliRenk),
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = if (acik) Color.White else kapaliIcerik,
        ),
    ) {
        Icon(if (acik) acikIkon else kapaliIkon, contentDescription = aciklama)
    }
}
