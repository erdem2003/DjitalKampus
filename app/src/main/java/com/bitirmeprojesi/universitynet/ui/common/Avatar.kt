package com.bitirmeprojesi.universitynet.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.bitirmeprojesi.universitynet.di.NetworkModule

/**
 * Kullanıcı/grup avatarı (WhatsApp gibi). avatarMediaId varsa Coil ile /media/{id}/raw'dan çizer
 * (auth'lu ImageLoader), yoksa adın baş harfini gösterir. Sohbet listesi + Keşfet + gerekince her yerde.
 *
 * TASARIM-C: renk sabiti yerine tema token'ı (`colorScheme.primary`) — koyu şemada okunur kalır.
 * `shape` parametresi VARSAYILAN yuvarlak (kişi); grup avatarı çağıran taraf `RoundedCornerShape`
 * geçerek kare-köşeli gösterebilir (WhatsApp'ta kişi/grup ayrımı böyle okunur).
 */
@Composable
fun Avatar(avatarMediaId: String?, name: String, size: Dp, modifier: Modifier = Modifier, shape: Shape = CircleShape) {
    val brand = MaterialTheme.colorScheme.primary
    Box(
        modifier.size(size).clip(shape).background(brand.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        if (avatarMediaId != null) {
            AsyncImage(
                model = NetworkModule.mediaRawUrl(avatarMediaId),
                contentDescription = "Profil fotoğrafı",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                name.take(1).uppercase().ifBlank { "?" },
                color = brand,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.4f).sp,
            )
        }
    }
}
