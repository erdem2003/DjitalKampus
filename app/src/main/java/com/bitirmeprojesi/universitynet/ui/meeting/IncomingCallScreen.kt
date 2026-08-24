package com.bitirmeprojesi.universitynet.ui.meeting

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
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
import com.bitirmeprojesi.universitynet.ui.theme.Brand
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep
import com.bitirmeprojesi.universitynet.ui.theme.Teal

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
 * kullanıcı yarı uykuluyken kırmızı/beyaz ayrımı tereddütsüz okunmalı (CallScreen'deki
 * kararın aynısı).
 *
 * FEAT-B-MODERN: görünüm Figma "B · Gelen Arama" (node 68:2) ile birebir — bu ekranın
 * gradyanı tasarım yönü C→B geçişinden ETKİLENMEDİ, ikisinde de aynı köşegen marka
 * gradyanı (`BrandDeep → Brand → Teal`, zaten `ui/theme/Color.kt`'de tanımlı sabit
 * token'lar, Figma hex'leriyle birebir eşleşiyor) + beyaz zeminli "Kabul et" düğmesi
 * kullanılıyor. Bu üç renk marka kimliğinin PARÇASI olduğu için `TealDeep`/`CoralDeep`
 * gibi ayrı bir "yalnız arama ekranı" sabiti açmaya gerek kalmadı; yalnız düğme rengi
 * (`ReddetKirmizi`) bu dosyaya özgü sabit — kabul ikonu artık `BrandDeep` token'ını
 * doğrudan kullanıyor (Figma spec `#4b39c4` = BrandDeep, ayrı yerel sabit gerekmiyordu).
 */
@Composable
fun IncomingCallScreen(arama: GelenArama, onKabul: () -> Unit, onReddet: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(BrandDeep, Brand, Teal)))
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(32.dp))
        Text(
            "Gelen arama",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(56.dp))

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
            // Dış çember: 2dp %30 opak beyaz kenarlık halkası (Figma'daki avatar çerçevesi).
            Box(
                Modifier.size(140.dp).scale(nabiz).clip(CircleShape)
                    .border(2.dp, Color.White.copy(alpha = 0.3f), CircleShape),
            )
            Avatar(arama.kimlik.avatarMediaId, arama.kimlik.baslik, size = 120.dp)
        }

        Spacer(Modifier.height(28.dp))
        Text(
            arama.kimlik.baslik,
            color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (arama.video) Icons.Filled.Videocam else Icons.Filled.Call,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(16.dp),
            )
            Text(
                "  " + arama.kimlik.altMetin,
                color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp,
            )
        }

        Spacer(Modifier.weight(1f))

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 46.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AnswerButton(
                ikon = Icons.Filled.Close,
                zeminRengi = ReddetKirmizi,
                ikonRengi = Color.White,
                etiket = "Reddet",
                aciklama = "Aramayı reddet",
                onClick = onReddet,
            )
            AnswerButton(
                ikon = if (arama.video) Icons.Filled.Videocam else Icons.Filled.Call,
                zeminRengi = Color.White,
                ikonRengi = BrandDeep,
                etiket = "Kabul et",
                aciklama = "Aramayı kabul et",
                onClick = onKabul,
            )
        }
    }
}

// FEAT-B-MODERN — yalnız bu ekrana özgü tek sabit ton: reddet düğmesinin doygun kırmızısı
// (Figma spec `#e5473d`, mevcut `error`/`errorContainer` token'larından farklı, sabit kalmalı —
// çalan ekran her temada aynı görünmeli).
private val ReddetKirmizi = Color(0xFFE5473D)

/** Büyük yuvarlak cevap düğmesi + altında etiket. Etiket ŞART: yalnız ikonla kırmızı/beyaz
 *  ayrımı renk körü kullanıcılar için okunmaz olurdu. */
@Composable
private fun AnswerButton(
    ikon: androidx.compose.ui.graphics.vector.ImageVector,
    zeminRengi: Color,
    ikonRengi: Color,
    etiket: String,
    aciklama: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(68.dp).clip(CircleShape).background(zeminRengi),
            colors = IconButtonDefaults.iconButtonColors(contentColor = ikonRengi),
        ) {
            Icon(ikon, contentDescription = aciklama, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(etiket, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
    }
}
