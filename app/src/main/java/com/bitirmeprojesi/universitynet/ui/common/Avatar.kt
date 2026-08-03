package com.bitirmeprojesi.universitynet.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.bitirmeprojesi.universitynet.di.NetworkModule

private val Brand = Color(0xFF6A5AE0)

/**
 * Yuvarlak kullanıcı avatarı (WhatsApp gibi). avatarMediaId varsa Coil ile /media/{id}/raw'dan çizer
 * (auth'lu ImageLoader), yoksa adın baş harfini gösterir. Sohbet listesi + Keşfet + gerekince her yerde.
 */
@Composable
fun Avatar(avatarMediaId: String?, name: String, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(Brand.copy(alpha = 0.14f)),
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
                color = Brand,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.4f).sp,
            )
        }
    }
}
