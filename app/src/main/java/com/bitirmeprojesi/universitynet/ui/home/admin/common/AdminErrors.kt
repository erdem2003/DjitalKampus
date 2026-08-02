package com.bitirmeprojesi.universitynet.ui.home.admin.common

import retrofit2.HttpException
import java.io.IOException

/** API hatası → kullanıcıya gösterilecek Türkçe mesaj (tüm admin ViewModel'leri paylaşır). */
fun apiErrorMessage(t: Throwable): String = when (t) {
    is HttpException -> when (t.code()) {
        400 -> "Geçersiz istek. Alanları kontrol et."
        401 -> "Oturum süresi doldu. Tekrar giriş yap."
        403 -> "Bu işlem için yetkin yok."
        404 -> "Kayıt bulunamadı."
        409 -> "Bu kayıt zaten mevcut."
        422 -> "Geçersiz veri. Alanları kontrol et."
        else -> "Sunucu hatası (${t.code()})."
    }
    is IOException -> "Sunucuya ulaşılamadı. Bağlantını kontrol et."
    else -> "Bir hata oluştu."
}
