package com.bitirmeprojesi.universitynet.ui.meeting

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.livekit.android.renderer.TextureViewRenderer
import io.livekit.android.room.Room
import io.livekit.android.room.track.VideoTrack

/**
 * NEDEN VAR: canlı dersin görünen yüzü. Tek işi ÇİZMEK — bağlanma, mikrofon açma,
 * token yenileme gibi hiçbir karar burada verilmez, hepsi MeetingViewModel'de.
 * Bu ayrım sayesinde ekran döndürülse ya da yeniden çizilse bile çağrı etkilenmiyor.
 *
 * NE YAPIYOR: katılımcı ızgarası + alttaki üç kontrol (mikrofon · kamera · ayrıl).
 * Renkler bilerek sabit (tema token'ı kullanılmıyor): çağrı ekranı her temada koyu
 * kalmalı — video görüntüsünün üzerinde açık zemin okunmuyor.
 *
 * İKİ AYRINTI:
 * • Video için `TextureViewRenderer` kullanılıyor, `SurfaceViewRenderer` değil. Sebep:
 *   ad rozeti ve konuşuyor çerçevesi videonun ÜSTÜNE çiziliyor; SurfaceView ayrı bir
 *   pencerede render edildiği için üstüne çizilen Compose katmanları görünmez olur.
 * • `key(video)` ŞART: katılımcının izi değiştiğinde (kamerayı açtı/kapattı) Compose
 *   aynı View'ı yeniden kullanmasın, yeni renderer kurulsun. Yoksa kutu donuk kalır.
 */
@Composable
fun CallScreen(viewModel: MeetingViewModel, onKapat: () -> Unit) {
    val toplanti = viewModel.aktifToplanti
    BackHandler { viewModel.ayril(); onKapat() }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF101216)).statusBarsPadding().navigationBarsPadding(),
    ) {
        // ── Başlık ───────────────────────────────────────────────────────────
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text(
                toplanti?.title ?: "Canlı ders",
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        viewModel.baglaniyor -> "Bağlanıyor…"
                        // Odadayım ama henüz yalnızım → karşı taraf açmadı. "1 katılımcı"
                        // yazmak yanıltıcıydı: kullanıcı aramanın kurulduğunu sanıyordu.
                        // Derste geçerli değil — orada tek başına olmak normal (öğretmen erken girer).
                        viewModel.baglandi && toplanti?.aramaMi == true &&
                            viewModel.katilimcilar.size <= 1 -> "Aranıyor…"
                        viewModel.baglandi -> "${viewModel.katilimcilar.size} katılımcı"
                        else -> "Bağlantı yok"
                    },
                    color = Color(0xFF9AA3B2), fontSize = 13.sp,
                )
                // KAYIT GÖSTERGESİ (KVKK aydınlatma). Kaydedildiğini bilmeden konuşan
                // kimse olmamalı; bu yüzden gizlenebilir bir yerde değil, başlıkta duruyor.
                if (toplanti?.recordingEnabled == true && viewModel.baglandi) {
                    Box(
                        Modifier.padding(start = 10.dp).size(8.dp)
                            .clip(CircleShape).background(Color(0xFFE53935)),
                    )
                    Text(
                        "  Kaydediliyor",
                        color = Color(0xFFE57373), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        viewModel.cagriHatasi?.let {
            Text(
                it,
                color = Color(0xFFFF8A80),
                fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
            )
        }

        // ── Katılımcı ızgarası ───────────────────────────────────────────────
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val oda = viewModel.room
            if (viewModel.baglaniyor || oda == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(if (viewModel.katilimcilar.size <= 2) 1 else 2),
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(viewModel.katilimcilar, key = { it.kimlik.ifBlank { it.ad } }) { k ->
                        KatilimciKutusu(oda, k)
                    }
                }
            }
        }

        // ── Kontroller ───────────────────────────────────────────────────────
        Row(
            Modifier.fillMaxWidth().padding(vertical = 18.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            YuvarlakDugme(
                acik = viewModel.mikrofonAcik,
                acikIkon = Icons.Filled.Mic,
                kapaliIkon = Icons.Filled.MicOff,
                aciklama = "Mikrofon",
                onClick = { viewModel.mikrofonuDegistir() },
            )

            // Kamera düğmesi yalnız yayınlama yetkisi olana görünür. Öğrencinin token'ı
            // zaten yalnız mikrofona izinli — düğmeyi göstermek boşuna hata üretirdi.
            if (viewModel.kameraYayinlayabilir) {
                Box(Modifier.padding(start = 22.dp)) {
                    YuvarlakDugme(
                        acik = viewModel.kameraAcik,
                        acikIkon = Icons.Filled.Videocam,
                        kapaliIkon = Icons.Filled.VideocamOff,
                        aciklama = "Kamera",
                        onClick = { viewModel.kamerayiDegistir() },
                    )
                }
            }

            Box(Modifier.padding(start = 22.dp)) {
                IconButton(
                    onClick = { viewModel.ayril(); onKapat() },
                    modifier = Modifier.size(58.dp).clip(CircleShape).background(Color(0xFFD32F2F)),
                    colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = "Ayrıl")
                }
            }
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
            // İz değişince yeni renderer kurulsun diye key() ile sarmalanıyor.
            key(video) { VideoYuzeyi(oda, video) }
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(64.dp).clip(CircleShape).background(Color(0xFF2E3748)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        k.ad.trim().take(1).uppercase(),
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
    acikIkon: androidx.compose.ui.graphics.vector.ImageVector,
    kapaliIkon: androidx.compose.ui.graphics.vector.ImageVector,
    aciklama: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(if (acik) Color(0xFF2E3748) else Color(0xFF5A2222)),
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = if (acik) Color.White else Color(0xFFFF8A80),
        ),
    ) {
        Icon(if (acik) acikIkon else kapaliIkon, contentDescription = aciklama)
    }
}
