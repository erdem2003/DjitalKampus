package com.bitirmeprojesi.universitynet.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Uri → Bitmap → uzun kenar maxDim'e küçült → JPEG bayt. Görsel yükleme için ortak
 * (medya mesajı fotoğrafı + avatar). Bant genişliği/depolama için ([[android]] deseni).
 * Hata durumunda null (çağıran kullanıcıya mesaj gösterir).
 */
fun downsizeImageToJpeg(context: Context, uri: Uri, maxDim: Int = 1280, quality: Int = 85): ByteArray? {
    return try {
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it)
        } ?: return null
        val w = bitmap.width
        val h = bitmap.height
        val scale = min(1f, maxDim.toFloat() / max(w, h))
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(bitmap, (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), true)
        } else {
            bitmap
        }
        ByteArrayOutputStream().also { scaled.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
    } catch (e: Exception) {
        null
    }
}
