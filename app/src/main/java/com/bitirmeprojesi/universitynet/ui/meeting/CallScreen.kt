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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.graphics.Color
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
import io.livekit.android.renderer.TextureViewRenderer
import io.livekit.android.room.Room
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.delay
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
 * SABİT KOYU RENKLER (tema token'ı YOK): çağrı ekranı her temada koyu kalmalı — video
 * görüntüsünün üzerinde açık zemin okunmaz.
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
            .background(Color(0xFF101216))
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
                    CircularProgressIndicator(color = Color.White)
                }
            viewModel.katilimcilar.size <= 2 -> IkiliGorunum(oda, viewModel.katilimcilar)
            else -> IzgaraGorunum(oda, viewModel.katilimcilar)
        }

        AnimatedVisibility(kontrollerGorunur, enter = fadeIn(), exit = fadeOut()) {
            Ustbilgi(viewModel, toplanti)
        }
        AnimatedVisibility(
            kontrollerGorunur,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(), exit = fadeOut(),
        ) {
            Kontroller(viewModel) { sonEtkilesim = SystemClock.elapsedRealtime() }
        }
    }
}

// ── Üst bilgi ────────────────────────────────────────────────────────────────
@Composable
private fun Ustbilgi(viewModel: MeetingViewModel, toplanti: MeetingDto?) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xCC0B0D10))
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Küçült: çağrıdan ÇIKMADAN uygulamaya dön. Aşağı ok — "kapat" ile
            // karıştırılmasın diye kırmızı değil nötr.
            IconButton(onClick = viewModel::kucult, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Filled.ExpandMore,
                    contentDescription = "Aramayı küçült",
                    tint = Color.White,
                )
            }
            Column(Modifier.weight(1f).padding(start = 6.dp)) {
                Text(
                    toplanti?.title ?: "Canlı ders",
                    color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val baglanma = viewModel.baglanmaAni
                    when {
                        viewModel.baglaniyor ->
                            Text("Bağlanıyor…", color = Color(0xFF9AA3B2), fontSize = 13.sp)
                        // Odadayım ama yalnızım → karşı taraf henüz açmadı. Derste bu
                        // normal (öğretmen erken girer), aramada değil.
                        viewModel.baglandi && toplanti?.aramaMi == true &&
                            viewModel.katilimcilar.size <= 1 ->
                            Text("Aranıyor…", color = Color(0xFF9AA3B2), fontSize = 13.sp)
                        baglanma != null -> SureSayaci(baglanma, Color(0xFF9AA3B2), 13.sp)
                        else ->
                            Text("Bağlantı yok", color = Color(0xFF9AA3B2), fontSize = 13.sp)
                    }
                    // KAYIT GÖSTERGESİ (KVKK aydınlatma): kaydedildiğini bilmeden konuşan
                    // olmamalı → gizlenebilir bir yerde değil, başlıkta.
                    if (toplanti?.recordingEnabled == true && viewModel.baglandi) {
                        Box(
                            Modifier.padding(start = 10.dp).size(8.dp)
                                .clip(CircleShape).background(Color(0xFFE53935)),
                        )
                        Text(
                            "  Kaydediliyor", color = Color(0xFFE57373),
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        viewModel.cagriHatasi?.let {
            Text(
                it, color = Color(0xFFFF8A80), fontSize = 14.sp,
                modifier = Modifier.padding(top = 6.dp),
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
private fun Kontroller(viewModel: MeetingViewModel, onEtkilesim: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 22.dp),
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
            // Ahize "kapalı" DEĞİL, sadece başka bir ses yolu → kırmızı olmasın, nötr kalsın.
            kapaliRenk = Color(0xFF2E3748), kapaliIcerik = Color.White,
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
                YuvarlakDugme(
                    acik = true,
                    acikIkon = Icons.Filled.Cameraswitch,
                    kapaliIkon = Icons.Filled.Cameraswitch,
                    aciklama = "Ön/arka kamera",
                ) { onEtkilesim(); viewModel.kamerayiCevir() }
            }
        }

        Bosluk()
        IconButton(
            onClick = viewModel::ayril,
            modifier = Modifier.size(58.dp).clip(CircleShape).background(Color(0xFFD32F2F)),
            colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
        ) {
            Icon(Icons.Filled.CallEnd, contentDescription = "Aramayı bitir")
        }
    }
}

@Composable
private fun Bosluk() = Box(Modifier.width(16.dp))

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
private fun IkiliGorunum(oda: Room, katilimcilar: List<MeetingViewModel.KatilimciUi>) {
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
                    },
            ) {
                KatilimciKutusu(oda, ben)
            }
        }
    }
}

@Composable
private fun BuyukKatilimci(oda: Room, k: MeetingViewModel.KatilimciUi) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val video = k.video
        if (video != null) {
            key(video) { VideoYuzeyi(oda, video) }
        } else {
            // Sesli arama / kamera kapalı → büyük baş harf rozeti, boş siyah ekran değil.
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(112.dp).clip(CircleShape).background(Color(0xFF2E3748)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            k.ad.trim().take(1).uppercase().ifBlank { "?" },
                            color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        if (k.benMiyim) "Sen" else k.ad,
                        color = Color(0xFFC7CDD6), fontSize = 16.sp,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                }
            }
        }
    }
}

/** 3+ kişi: herkes eşit. Grup araması ve ders için doğru olan bu. */
@Composable
private fun IzgaraGorunum(oda: Room, katilimcilar: List<MeetingViewModel.KatilimciUi>) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 84.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(katilimcilar, key = { it.kimlik.ifBlank { it.ad } }) { k ->
            KatilimciKutusu(oda, k)
        }
    }
}

/** Tek katılımcı kutusu: video varsa video, yoksa baş harf rozeti. */
@Composable
private fun KatilimciKutusu(oda: Room, k: MeetingViewModel.KatilimciUi) {
    val cerceve = if (k.konusuyor) Color(0xFF4CAF50) else Color(0xFF232833)
    val video = k.video
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(RoundedCornerShape(14.dp))
            // Kamera kapalıyken TAM SİYAH. Video varken de siyah zemin doğru: görüntü
            // 3:4 kutuya sığmadığında kenarlarda kalan boşluk siyah kalmalı, gri değil.
            .background(Color.Black)
            .border(2.dp, cerceve, RoundedCornerShape(14.dp)),
    ) {
        if (video != null) {
            key(video) { VideoYuzeyi(oda, video) }
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(64.dp).clip(CircleShape).background(Color(0xFF2E3748)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        k.ad.trim().take(1).uppercase().ifBlank { "?" },
                        color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Text(
            if (k.benMiyim) "Sen" else k.ad,
            color = Color.White,
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0x99000000))
                .padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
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

@Composable
private fun YuvarlakDugme(
    acik: Boolean,
    acikIkon: ImageVector,
    kapaliIkon: ImageVector,
    aciklama: String,
    kapaliRenk: Color = Color(0xFF5A2222),
    kapaliIcerik: Color = Color(0xFFFF8A80),
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(if (acik) Color(0xFF2E3748) else kapaliRenk),
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = if (acik) Color.White else kapaliIcerik,
        ),
    ) {
        Icon(if (acik) acikIkon else kapaliIkon, contentDescription = aciklama)
    }
}
