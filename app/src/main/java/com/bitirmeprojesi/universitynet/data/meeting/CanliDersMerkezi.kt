package com.bitirmeprojesi.universitynet.data.meeting

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import javax.inject.Inject
import javax.inject.Singleton

/** Bildirimden gelen "şu dersin canlı sayfasına git" hedefi. */
data class DersHedefi(val courseId: String, val meetingId: String?)

object DersIntent {
    const val EYLEM_DERSE_GIT = "com.bitirmeprojesi.universitynet.CANLI_DERSE_GIT"
    const val EK_COURSE_ID = "ders_course_id"
    const val EK_MEETING_ID = "ders_meeting_id"
}

/**
 * "Canlı ders başladı" bildirimine dokunulduğunda nereye gidileceğini tutan kutu.
 *
 * NEDEN SINGLETON: bildirim `MainActivity`'ye düşüyor ama hedefi açacak ekran
 * (`MyCoursesScreen`) o an bileşimde bile olmayabilir — kullanıcı Ayarlar sekmesinde
 * olabilir, ya da uygulama kapalıyken bildirime dokunulmuş olabilir. Hedefi bir yerde
 * BEKLETMEK gerekiyor; Activity'nin kendisi yeniden yaratılabildiği için orada duramaz.
 * `GelenAramaMerkezi.bekleyenKabul` ile aynı desen — orada da bildirimden gelen "kabul et"
 * isteği ekran hazır olana kadar kutuda bekliyor.
 *
 * NEDEN COMPOSE STATE: kabuk (`StudentShell`) bunu okuyup sekmeyi "Derslerim"e çeviriyor;
 * düz bir alan olsaydı değişim recomposition tetiklemezdi.
 *
 * TÜKETİLİNCE TEMİZLENİR (`tuketildi`): aksi hâlde kullanıcı dersten çıkıp başka sekmeye
 * geçtiğinde ekran onu tekrar derse fırlatırdı.
 */
@Singleton
class CanliDersMerkezi @Inject constructor() {

    var bekleyenHedef by mutableStateOf<DersHedefi?>(null)
        private set

    /** Bildirimden (push ya da uygulama içi zil listesi) gelen istek. */
    fun derseGit(courseId: String?, meetingId: String?) {
        if (courseId.isNullOrBlank()) return
        bekleyenHedef = DersHedefi(courseId, meetingId?.takeIf { it.isNotBlank() })
    }

    /** Ekran hedefi açtı — kutu boşalsın. */
    fun tuketildi() { bekleyenHedef = null }
}
