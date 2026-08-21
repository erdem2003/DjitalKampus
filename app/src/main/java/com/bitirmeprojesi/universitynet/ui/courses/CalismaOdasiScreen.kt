package com.bitirmeprojesi.universitynet.ui.courses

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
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
@Composable
fun CalismaOdasiScreen(
    courseId: String,
    dersAdi: String,
    onGeri: () -> Unit,
    viewModel: CalismaOdasiViewModel = hiltViewModel(),
) {
    LaunchedEffect(courseId) { viewModel.durumuYukle(courseId) }
    // Odadayken geri tuşu ÖNCE odadan çıkarır: doğrudan ekranı kapatsaydı bağlantı
    // arka planda yaşamaya devam eder, kullanıcı "çıktım" sanırdı.
    BackHandler(enabled = viewModel.baglandi) { viewModel.ayril() }

    Box(Modifier.fillMaxSize().background(Color(0xFF11151C))) {
        if (!viewModel.baglandi) {
            GirisPaneli(courseId, dersAdi, viewModel, onGeri)
        } else {
            OdaGorunumu(viewModel, onGeri)
        }
    }
}

/** Odaya girmeden önce: kim var, ne olduğu ve "Katıl". */
@Composable
private fun GirisPaneli(
    courseId: String,
    dersAdi: String,
    viewModel: CalismaOdasiViewModel,
    onGeri: () -> Unit,
) {
    val durum = viewModel.durum
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(dersAdi, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(
            "Ders çalışma odası — ders saatleri dışında da açık. Kayıt alınmaz.",
            color = Color(0xFFB0BEC5), fontSize = 13.sp,
        )

        val sayi = durum?.sayi ?: 0
        Text(
            when (sayi) {
                0 -> "Şu an kimse yok — ilk giren sen olabilirsin."
                1 -> "Şu an 1 kişi çalışıyor"
                else -> "Şu an $sayi kişi çalışıyor"
            },
            color = Color.White, fontWeight = FontWeight.SemiBold,
        )
        durum?.katilimcilar.orEmpty().forEach { k ->
            Text("· ${viewModel.ad(k.userId)}", color = Color(0xFFB0BEC5), fontSize = 13.sp)
        }

        viewModel.hata?.let {
            Text(it, color = Color(0xFFFF8A80), fontSize = 13.sp)
        }

        Button(
            onClick = { viewModel.katil(courseId) },
            enabled = !viewModel.baglaniyor,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B7A4B)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (viewModel.baglaniyor) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp, color = Color.White, modifier = Modifier.size(18.dp),
                )
            } else {
                Text("Odaya katıl")
            }
        }
        Button(
            onClick = onGeri,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E3748)),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Geri") }
    }
}

@Composable
private fun OdaGorunumu(viewModel: CalismaOdasiViewModel, onGeri: () -> Unit) {
    val oda = viewModel.odaNesnesi()
    Box(Modifier.fillMaxSize()) {
        if (oda != null) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 80.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(viewModel.katilimcilar, key = { it.kimlik.ifBlank { it.ad } }) { k ->
                    KatilimciKutusu(oda, k)
                }
            }
        }

        Text(
            "Çalışma odası · ${viewModel.katilimcilar.size} kişi",
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 28.dp),
        )

        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            YuvarlakDugme(viewModel.mikrofonAcik, Icons.Filled.Mic, Icons.Filled.MicOff, "Mikrofon") {
                viewModel.mikrofonuDegistir()
            }
            YuvarlakDugme(viewModel.kameraAcik, Icons.Filled.Videocam, Icons.Filled.VideocamOff, "Kamera") {
                viewModel.kamerayiDegistir()
            }
            IconButton(
                onClick = { viewModel.ayril(); onGeri() },
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFD32F2F)),
                modifier = Modifier.size(56.dp).clip(CircleShape).background(Color(0xFFD32F2F)),
            ) {
                Icon(Icons.Filled.CallEnd, contentDescription = "Çık", tint = Color.White)
            }
        }
    }
}

/** Tek katılımcı kutusu: video varsa video, yoksa baş harf rozeti (CallScreen deseni). */
@Composable
private fun KatilimciKutusu(oda: Room, k: CalismaOdasiViewModel.KatilimciUi) {
    val cerceve = if (k.konusuyor) Color(0xFF4CAF50) else Color(0xFF232833)
    val video = k.video
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(RoundedCornerShape(14.dp))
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
 * WebRTC video yüzeyi. `initVideoRenderer` LiveKit'in EGL bağlamını View'a bağlar —
 * bu çağrı olmadan yüzey siyah kalır. `onRelease` izi çözüp View'ı serbest bırakır;
 * yapılmazsa her açılışta bir renderer sızar (CallScreen'de aynı not var).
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
            .size(52.dp)
            .clip(CircleShape)
            .background(if (acik) Color(0xFF2E3748) else Color(0xFF5A2222)),
    ) {
        Icon(
            if (acik) acikIkon else kapaliIkon,
            contentDescription = aciklama,
            tint = if (acik) Color.White else Color(0xFFFF8A80),
        )
    }
}
