package com.bitirmeprojesi.universitynet.ui.meeting

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import com.bitirmeprojesi.universitynet.data.meeting.GelenArama
import com.bitirmeprojesi.universitynet.ui.common.Avatar

/**
 * NEDEN VAR: telefon çalarken kullanıcının görmesi gereken tek ekran — kim arıyor,
 * kabul mü red mi. Bugüne kadar bunun yerine sohbetin içinde ince bir şerit vardı ve
 * o şerit kullanıcı O SOHBETİ açık tutmuyorsa hiç görünmüyordu.
 *
 * NEREDE ÇİZİLİYOR: `AramaKatmani`, yani uygulama kökünde — hangi sekmede olursan ol
 * ekranı kaplar. Bu ekranın kendisi hiçbir karar vermez: kabul/reddet katmana bildirilir.
 *
 * ZİL BURADA ÇALMAZ. Sesi `GelenAramaMerkezi` yönetiyor, çünkü ekran açılmadan önce de
 * (uygulama arka plandayken bildirimle) çalması gerekebiliyor ve ekranın bileşimde
 * olmasına bağlanamaz.
 *
 * TASARIM: renkler bilerek sabit ve koyu — çalan ekran her temada aynı görünmeli,
 * kullanıcı yarı uykuluyken yeşil/kırmızı ayrımı tereddütsüz okunmalı (CallScreen'deki
 * kararın aynısı).
 */
@Composable
fun IncomingCallScreen(arama: GelenArama, onKabul: () -> Unit, onReddet: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF14171C), Color(0xFF0B0D10))),
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(72.dp))

        // Nabız gibi büyüyüp küçülen halka: telefonun ÇALDIĞINI sessiz modda da anlatır
        // (sessiz moddayken ne ses ne titreşim var — ekranda hareket olmasa donmuş görünürdü).
        val gecis = rememberInfiniteTransition(label = "zil")
        val nabiz by gecis.animateFloat(
            initialValue = 1f, targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse,
            ),
            label = "nabiz",
        )
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(168.dp).scale(nabiz).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.06f)),
            )
            Avatar(arama.kimlik.avatarMediaId, arama.kimlik.baslik, size = 132.dp)
        }

        Spacer(Modifier.height(28.dp))
        Text(
            arama.kimlik.baslik,
            color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (arama.video) Icons.Filled.Videocam else Icons.Filled.Call,
                contentDescription = null,
                tint = Color(0xFF9AA3B2),
                modifier = Modifier.size(16.dp),
            )
            Text(
                "  " + arama.kimlik.altMetin,
                color = Color(0xFF9AA3B2), fontSize = 15.sp,
            )
        }

        Spacer(Modifier.weight(1f))

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 46.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            CevapDugmesi(
                ikon = Icons.Filled.CallEnd,
                renk = Color(0xFFD32F2F),
                etiket = "Reddet",
                aciklama = "Aramayı reddet",
                onClick = onReddet,
            )
            CevapDugmesi(
                ikon = if (arama.video) Icons.Filled.Videocam else Icons.Filled.Call,
                renk = Color(0xFF25D366),          // WhatsApp yeşili
                etiket = "Kabul et",
                aciklama = "Aramayı kabul et",
                onClick = onKabul,
            )
        }
    }
}

/** Büyük yuvarlak cevap düğmesi + altında etiket. Etiket ŞART: yalnız ikonla kırmızı/yeşil
 *  ayrımı renk körü kullanıcılar için okunmaz olurdu. */
@Composable
private fun CevapDugmesi(
    ikon: androidx.compose.ui.graphics.vector.ImageVector,
    renk: Color,
    etiket: String,
    aciklama: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(72.dp).clip(CircleShape).background(renk),
            colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
        ) {
            Icon(ikon, contentDescription = aciklama, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(etiket, color = Color(0xFFC7CDD6), fontSize = 13.sp)
    }
}
