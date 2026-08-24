package com.bitirmeprojesi.universitynet.ui.courses

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.ui.theme.Brand
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep
import com.bitirmeprojesi.universitynet.ui.theme.Teal
import com.bitirmeprojesi.universitynet.ui.theme.TealDeep
import io.livekit.android.renderer.TextureViewRenderer
import io.livekit.android.room.Room
import io.livekit.android.room.track.VideoTrack

/**
 * Ders çalışma odası ekranı (Blok 8).
 *
 * Canlı ders ekranından (CallScreen) ayrı tutuldu ve sadeleştirildi: burada "dersi bitir",
 * "yoklama", "el kaldır", "atma" YOK — çünkü çalışma odasının sahibi yok, herkes eşit.
 * Kalan tek asimetri: dersin öğretmeni odayı yönetebiliyor (sunucu token'ında `room_admin`),
 * ama arayüzde kimseyi atma düğmesi bilerek yok — ihtiyaç doğarsa eklenir.
 */
// FEAT-B-MODERN — 2026-08-24: tasarım yönü C (koyu) → B (Modern, açık) değişti. Görünüm baştan
// Figma "B · Çalışma Odası" (node 68:35) tasarımına göre yeniden çizildi: düz BEYAZ üst/alt bar
// (yüzen overlay DEĞİL, gerçek Column akışı), teal "canlı" pill + katılımcı sayısı rozeti,
// 170dp sabit yükseklikte iki-sütun karo ızgarası, kesikli-kenarlıklı link-paylaşım kutusu ve
// nötr açık-gri kontrol düğmeleri (yalnız "ayrıl" kırmızı). ViewModel'e (state/aksiyon)
// DOKUNULMADI, yalnız sunum katmanı değişti. Eski "TASARIM-C / node 36:117" notları bu dosyada
// artık geçersiz — güncellendi.
@Composable
fun StudyRoomScreen(
    courseId: String,
    dersAdi: String,
    onGeri: () -> Unit,
    viewModel: StudyRoomViewModel = hiltViewModel(),
) {
    LaunchedEffect(courseId) { viewModel.durumuYukle(courseId) }
    // Odadayken geri tuşu ÖNCE odadan çıkarır: doğrudan ekranı kapatsaydı bağlantı
    // arka planda yaşamaya devam eder, kullanıcı "çıktım" sanırdı.
    BackHandler(enabled = viewModel.baglandi) { viewModel.ayril() }

    // FEAT-B-MODERN — kök zemin artık sabit koyu değil, tema tokenı (`colorScheme.background`).
    // Proje geneli açık temaya döndüğü için buradaki eski `Color(0xFF11151C)` hem kural ihlaliydi
    // (renk sabiti) hem de yeni açık şemayla birlikte okunaksız kalırdı.
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (!viewModel.baglandi) {
            EntryPanel(courseId, dersAdi, viewModel, onGeri)
        } else {
            RoomView(viewModel, dersAdi, onGeri)
        }
    }
}

/**
 * Odaya girmeden önce: kim var, ne olduğu ve "Katıl". Figma'da bu adım TASARLANMADI (yalnız
 * `RoomView` çizildi) — burada dokunulan tek şey, kök zemin açık temaya geçtiği için artık
 * geçersiz olan sabit koyu renkleri proje genelindeki tema tokenlarına çevirmek (kural: renk
 * yalnız `MaterialTheme.colorScheme.*`'dan gelir).
 */
@Composable
private fun EntryPanel(
    courseId: String,
    dersAdi: String,
    viewModel: StudyRoomViewModel,
    onGeri: () -> Unit,
) {
    val durum = viewModel.durum
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            dersAdi,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "Ders çalışma odası — ders saatleri dışında da açık. Kayıt alınmaz.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
        )

        val sayi = durum?.sayi ?: 0
        Text(
            when (sayi) {
                0 -> "Şu an kimse yok — ilk giren sen olabilirsin."
                1 -> "Şu an 1 kişi çalışıyor"
                else -> "Şu an $sayi kişi çalışıyor"
            },
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold,
        )
        durum?.katilimcilar.orEmpty().forEach { k ->
            Text(
                "· ${viewModel.ad(k.userId)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
            )
        }

        viewModel.hata?.let {
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }

        Button(
            onClick = { viewModel.katil(courseId) },
            enabled = !viewModel.baglaniyor,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (viewModel.baglaniyor) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Text("Odaya katıl")
            }
        }
        OutlinedButton(onClick = onGeri, modifier = Modifier.fillMaxWidth()) { Text("Geri") }
    }
}

/**
 * Bağlı durumdaki oda ekranı — Figma "B · Çalışma Odası" (node 68:35) birebir: beyaz üst bar
 * (geri + canlı nokta + başlık + "N kişi" pill'i) → iki-sütun katılımcı ızgarası → kesikli
 * link-paylaşım kutusu → beyaz alt kontrol çubuğu. Not defteri/sohbet Figma'da var ama bu
 * ekranda o özellikler YOK (mesajlaşma yok) → bilinçli olarak eklenmedi.
 */
@Composable
private fun RoomView(viewModel: StudyRoomViewModel, dersAdi: String, onGeri: () -> Unit) {
    val oda = viewModel.odaNesnesi()
    Column(Modifier.fillMaxSize()) {
        StudyRoomTopBar(
            dersAdi = dersAdi,
            kisiSayisi = viewModel.katilimcilar.size,
            onGeri = { viewModel.ayril(); onGeri() },
        )

        Column(Modifier.weight(1f).fillMaxWidth()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (oda != null) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(viewModel.katilimcilar, key = { it.kimlik.ifBlank { it.ad } }) { k ->
                            ParticipantBox(oda, k, viewModel.mikrofonAcik)
                        }
                    }
                }
            }
            ShareLinkPanel(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }

        StudyRoomBottomBar(
            mikrofonAcik = viewModel.mikrofonAcik,
            kameraAcik = viewModel.kameraAcik,
            onMikrofon = viewModel::mikrofonuDegistir,
            onKamera = viewModel::kamerayiDegistir,
            onAyril = { viewModel.ayril(); onGeri() },
        )
    }
}

/**
 * Düz beyaz üst bar: solda geri + 22dp teal "canlı" nokta + başlık, sağda açık-teal pill
 * (7dp nokta + "N kişi"), altta ders adı + "kalıcı oda".
 *
 * FEAT-B-MODERN — Figma'da nokta rengi "yeşil" ama projede ayrı bir yeşil marka tokenı YOK
 * (yalnız Brand/Teal/Coral/Amber ailesi tanımlı — bkz. `Color.kt`); `AttendanceScreen`'de
 * "katıldı" başarı yeşilinin de aynı sebeple `secondary` (Teal) tokenına bağlandığı emsal
 * izlendi. Yeni bir renk sabiti eklemek yerine bilinçli sapma.
 */
@Composable
private fun StudyRoomTopBar(dersAdi: String, kisiSayisi: Int, onGeri: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        tonalElevation = 0.dp,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onGeri, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Box(
                        Modifier
                            .padding(start = 4.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary),
                    )
                    Text(
                        "Çalışma Odası",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSecondaryContainer),
                    )
                    Text(
                        "$kisiSayisi kişi",
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(
                "$dersAdi · kalıcı oda",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 72.dp, top = 2.dp),
            )
        }
    }
}

/**
 * Kesikli-kenarlıklı link paylaşım kutusu (Figma "B" tasarımında var). ViewModel'de "oda
 * linkini paylaş" aksiyonu YOK (özellik bu turda kapsam dışı, [[StudyRoomViewModel]]'e
 * dokunulmadı) → bilinçli olarak yalnız görsel, tıklama alanı yok.
 */
@Composable
private fun ShareLinkPanel(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .dashedBorder(
                color = MaterialTheme.colorScheme.outline,
                cornerRadius = 16.dp,
                strokeWidth = 1.4.dp,
            )
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.Link,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Text(
            "Katılmak için oda linkini paylaş",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

/** Compose'da hazır dashed-border modifier yok — `drawBehind` + `PathEffect.dashPathEffect` ile elle çiziliyor. */
private fun Modifier.dashedBorder(color: Color, cornerRadius: Dp, strokeWidth: Dp): Modifier =
    this.drawBehind {
        val stroke = Stroke(
            width = strokeWidth.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
        )
        drawRoundRect(
            color = color,
            cornerRadius = CornerRadius(cornerRadius.toPx()),
            style = stroke,
        )
    }

/**
 * Düz beyaz alt kontrol çubuğu: mikrofon + kamera (nötr açık-gri, `RoundButton`) + ayrıl
 * (büyük, kırmızı). Figma'da üçüncü bir "sohbet" ikonu de var ama bu ekranda mesajlaşma
 * özelliği YOK — eski C tasarımındaki gerekçeyle aynı sebepten eklenmedi.
 */
@Composable
private fun StudyRoomBottomBar(
    mikrofonAcik: Boolean,
    kameraAcik: Boolean,
    onMikrofon: () -> Unit,
    onKamera: () -> Unit,
    onAyril: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(mikrofonAcik, Icons.Filled.Mic, Icons.Filled.MicOff, "Mikrofon", onMikrofon)
            Spacer(Modifier.width(20.dp))
            RoundButton(kameraAcik, Icons.Filled.Videocam, Icons.Filled.VideocamOff, "Kamera", onKamera)
            Spacer(Modifier.width(20.dp))
            IconButton(
                onClick = onAyril,
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error),
            ) {
                Icon(
                    Icons.Filled.CallEnd,
                    contentDescription = "Çık",
                    tint = MaterialTheme.colorScheme.onError,
                )
            }
        }
    }
}

/**
 * Tek katılımcı kutusu. Video yoksa gradyan zemin (kendi kutucuğu Teal→TealDeep + Teal
 * kenarlık, diğerleri Brand→BrandDeep, kenarlıksız) üstünde büyük baş harf (Figma deseni) —
 * bu renk/gradyan mantığı zaten tema tokenlarından geliyordu, DEĞİŞTİRİLMEDİ.
 * `kendiMikrofonAcik` yalnız `k.benMiyim` iken kullanılıyor — uzak katılımcıların mikrofon
 * durumu ViewModel'de tutulmuyor, o yüzden onlarda rozet sabit "açık" gösteriliyor
 * (bilinçli basitleştirme; veri gelirse buraya bağlanır).
 */
// FEAT-B-MODERN — karo artık sabit oranlı (3:4 aspectRatio) değil, Figma'nın "170dp sabit
// yükseklik + eşit genişlik" ölçüsüne göre `height(170.dp)` (iki-sütun ızgara zaten genişliği
// eşit paylaştırıyor). Mikrofon rozetinin zemini spec'teki `rgba(0,0,0,0.35)`'e çekildi ve
// ikon yerine "yuvarlak nokta + ad" (Figma metni) birebir okunarak mikrofon-ikonu bir renkli
// noktaya çevrildi (yeşil/teal=açık, kırmızı=kapalı).
@Composable
private fun ParticipantBox(oda: Room, k: StudyRoomViewModel.ParticipantUi, kendiMikrofonAcik: Boolean) {
    val video = k.video
    val gradyan = if (k.benMiyim) {
        Brush.linearGradient(listOf(Teal, TealDeep))
    } else {
        Brush.linearGradient(listOf(Brand, BrandDeep))
    }
    val sekil = RoundedCornerShape(16.dp)
    // NOT: Color ve Brush ayrı `background()` yükleridir, if/else içinde karıştırılamaz
    // (ortak tip Modifier olacak şekilde her dal kendi background()'ını çağırıyor).
    val zemin = if (video != null) Modifier.background(Color.Black) else Modifier.background(gradyan)
    val kenarlik = if (k.benMiyim) Modifier.border(2.5.dp, Teal, sekil) else Modifier
    Box(
        Modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(sekil)
            .then(zemin)
            .then(kenarlik),
    ) {
        if (video != null) {
            key(video) { VideoSurface(oda, video) }
        } else {
            // Sağ üstte hafif saydam beyaz halka dekoru (Figma).
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
            )
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    k.ad.trim().take(1).uppercase().ifBlank { "?" },
                    color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0x59000000))
                .padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val mikrofonAcikMi = if (k.benMiyim) kendiMikrofonAcik else true
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (mikrofonAcikMi) Teal else MaterialTheme.colorScheme.error),
            )
            Text(
                (if (k.benMiyim) "Sen" else k.ad),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 5.dp),
            )
        }
    }
}

/**
 * WebRTC video yüzeyi. `initVideoRenderer` LiveKit'in EGL bağlamını View'a bağlar —
 * bu çağrı olmadan yüzey siyah kalır. `onRelease` izi çözüp View'ı serbest bırakır;
 * yapılmazsa her açılışta bir renderer sızar (CallScreen'de aynı not var).
 */
@Composable
private fun VideoSurface(oda: Room, video: VideoTrack) {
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
 * Mikrofon/kamera düğmesi — Figma'nın "açık-gri zeminli nötr buton" isteği birebir: zemin
 * HER İKİ durumda da nötr `surfaceVariant`, yalnız ikon rengi durum bildiriyor (açık=onSurfaceVariant,
 * kapalı=error). Kırmızı yalnızca büyük "ayrıl" butonuna ayrılsın diye zemin kapalı durumda da
 * kırmızıya boyanmıyor — bilinçli sapma (eski C tasarımında zemin de kırmızıya dönüyordu).
 */
@Composable
private fun RoundButton(
    acik: Boolean,
    acikIkon: androidx.compose.ui.graphics.vector.ImageVector,
    kapaliIkon: androidx.compose.ui.graphics.vector.ImageVector,
    aciklama: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Icon(
            if (acik) acikIkon else kapaliIkon,
            contentDescription = aciklama,
            tint = if (acik) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
    }
}
