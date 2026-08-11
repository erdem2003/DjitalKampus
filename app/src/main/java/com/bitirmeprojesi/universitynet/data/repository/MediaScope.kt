package com.bitirmeprojesi.universitynet.data.repository

/**
 * Medya KAPSAMI — yüklenen dosyayı kimin görebileceği.
 *
 * Sunucu tarafında `/media/{id}/raw` artık "giriş yapmış olmak"la yetinmiyor: dosyanın kapsamına
 * bakıp yetkiyi o kapsamın sahibi servise soruyor (oda üyeliği → messaging, ders erişimi →
 * courseware). Bu yüzden yükleme yaparken doğru kapsamı vermek ZORUNLU; verilmezse dosya
 * [PRIVATE] olur ve yalnız yükleyen görebilir (mesajdaki fotoğrafı karşı taraf açamaz).
 */
object MediaScope {
    /** Okulun tamamı görebilir: avatar, feed (duyuru/anket/etkinlik) görseli. */
    const val PUBLIC = "public"

    /** Yalnız yükleyen. Güvenli varsayılan — kapsam bilinmiyorsa buraya düşülür. */
    const val PRIVATE = "private"

    /** Sohbet eki: yalnız o odanın üyeleri. */
    fun room(roomId: String) = "room:$roomId"

    /** Ders dosyası (materyal/ödev/teslim): yalnız dersin öğretmeni + kayıtlı öğrencileri. */
    fun course(courseId: String) = "course:$courseId"
}
