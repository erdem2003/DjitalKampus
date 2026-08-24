package com.bitirmeprojesi.universitynet.ui.courses

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.StudyRoomStatusDto
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.data.repository.DirectoryRepository
import com.bitirmeprojesi.universitynet.data.repository.MeetingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.livekit.android.LiveKit
import io.livekit.android.RoomOptions
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.Room
import io.livekit.android.room.participant.Participant
import io.livekit.android.room.track.Track
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

/**
 * Ders çalışma odası (Blok 8) — dersin KALICI sesli/görüntülü odası.
 *
 * NEDEN `MeetingViewModel`'İN İÇİNE KONMADI: o sınıf bir TOPLANTI SATIRI etrafında kurulu
 * (`MeetingDto`: başlat/bitir/yoklama/özet/el kaldırma; token yenilemesi bile
 * `/meetings/{id}/join`'e gidiyor). Çalışma odasının satırı YOK; oradaki her yolun
 * "ders mi, arama mı, çalışma odası mı" diye üçe ayrılması, kullanıcının cihazda
 * doğruladığı çağrı katmanını riske atardı. Burada yalnız gerçekten gereken var:
 * bağlan · mikrofon/kamera · katılımcılar · ayrıl.
 *
 * ÜÇ NOT:
 *  • `onCleared` odayı bırakır — geri tuşuna basınca mikrofon açık kalmamalı (KVKK, pil).
 *  • Token 15 dakikalık ve YENİLENMİYOR: LiveKit token'ı yalnız GİRİŞTE doğruluyor,
 *    süre dolunca bağlantı kopmuyor. Kopma olursa kullanıcı tekrar giriyor ve taze
 *    token alıyor — yetki de o an yeniden ölçülüyor.
 *  • KAYIT YOK (sunucuda `egress=null`): öğrencilerin kendi aralarındaki konuşma
 *    kaydedilmez. Bu, ders kaydından ayrıldığı en önemli nokta.
 */
@HiltViewModel
class StudyRoomViewModel @Inject constructor(
    private val repo: MeetingRepository,
    private val auth: AuthRepository,
    private val directory: DirectoryRepository,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    data class ParticipantUi(
        val kimlik: String,
        val ad: String,
        val benMiyim: Boolean,
        val konusuyor: Boolean,
        val video: VideoTrack?,
    )

    var baglaniyor by mutableStateOf(false); private set
    var baglandi by mutableStateOf(false); private set
    var hata by mutableStateOf<String?>(null); private set
    var mikrofonAcik by mutableStateOf(true); private set
    var kameraAcik by mutableStateOf(false); private set
    var yonetebilir by mutableStateOf(false); private set     // dersin öğretmeni
    var katilimcilar by mutableStateOf<List<ParticipantUi>>(emptyList()); private set

    /** Odaya girmeden önceki "şu an kim çalışıyor" listesi. */
    var durum by mutableStateOf<StudyRoomStatusDto?>(null); private set

    private var room: Room? = null
    private var olayIsi: Job? = null
    private var adlar: Map<String, String> = emptyMap()

    /** Odaya girmeden durumu sor. Hata KRİTİK DEĞİL: liste boş kalır, kapı yine açılır. */
    fun durumuYukle(courseId: String) {
        viewModelScope.launch {
            repo.calismaOdasiDurumu(courseId).onSuccess { durum = it }
            adlariYukle()
        }
    }

    private suspend fun adlariYukle() {
        if (adlar.isNotEmpty()) return
        directory.directory().onSuccess { k -> adlar = k.associate { it.id to it.fullName } }
    }

    fun ad(userId: String): String = adlar[userId] ?: "Kişi ${userId.take(6)}"

    fun katil(courseId: String) {
        if (baglaniyor || baglandi) return
        baglaniyor = true; hata = null
        viewModelScope.launch {
            val paket = repo.calismaOdasinaKatil(courseId).getOrElse {
                hata = hataMetni(it); baglaniyor = false; return@launch
            }
            yonetebilir = paket.canManageRoom
            adlariYukle()

            val r = LiveKit.create(
                appContext = appContext,
                options = RoomOptions(adaptiveStream = true, dynacast = true),
            )
            room = r
            olaylariDinle(r)
            try {
                r.connect(paket.url, paket.token)
                r.localParticipant.setMicrophoneEnabled(mikrofonAcik)
                baglandi = true
                katilimcilariTazele(r)
            } catch (t: Throwable) {
                hata = "Çalışma odasına bağlanılamadı: ${t.message ?: "bilinmeyen hata"}"
                temizle()
            } finally {
                baglaniyor = false
            }
        }
    }

    fun mikrofonuDegistir() {
        val r = room ?: return
        viewModelScope.launch {
            mikrofonAcik = !mikrofonAcik
            runCatching { r.localParticipant.setMicrophoneEnabled(mikrofonAcik) }
                .onFailure { mikrofonAcik = !mikrofonAcik }
        }
    }

    fun kamerayiDegistir() {
        val r = room ?: return
        viewModelScope.launch {
            kameraAcik = !kameraAcik
            runCatching { r.localParticipant.setCameraEnabled(kameraAcik) }
                .onFailure { kameraAcik = !kameraAcik }
        }
    }

    fun ayril() = temizle()

    fun hatayiTemizle() { hata = null }

    /** Ekranın video çizebilmesi için odanın kendisi gerekiyor (renderer'ı ona bağlıyoruz). */
    fun odaNesnesi(): Room? = room

    private fun olaylariDinle(r: Room) {
        olayIsi?.cancel()
        olayIsi = viewModelScope.launch {
            r.events.collect { olay ->
                when (olay) {
                    is RoomEvent.Disconnected -> { baglandi = false; temizle() }
                    else -> katilimcilariTazele(r)
                }
            }
        }
    }

    private fun katilimcilariTazele(r: Room) {
        val yerel = r.localParticipant
        val liste = mutableListOf(
            ParticipantUi(
                kimlik = yerel.identity?.value.orEmpty(),
                ad = auth.currentName()?.takeIf { it.isNotBlank() } ?: "Sen",
                benMiyim = true,
                konusuyor = yerel.isSpeaking,
                video = acikVideo(yerel),
            ),
        )
        r.remoteParticipants.values.forEach { p ->
            val kimlik = p.identity?.value.orEmpty()
            liste += ParticipantUi(kimlik, ad(kimlik), false, p.isSpeaking, acikVideo(p))
        }
        katilimcilar = liste
    }

    /**
     * Katılımcının GERÇEKTEN yayında olan video izi; kamera kapalıysa null.
     * `muted` kontrolü ŞART: LiveKit kamera kapatılınca izi yayından KALDIRMIYOR,
     * yalnız susturuyor — bakmasaydık kapalı kamerada donmuş son kare kalırdı.
     */
    private fun acikVideo(p: Participant): VideoTrack? {
        val yayin = p.getTrackPublication(Track.Source.CAMERA) ?: return null
        if (yayin.muted) return null
        return yayin.track as? VideoTrack
    }

    private fun temizle() {
        olayIsi?.cancel(); olayIsi = null
        val r = room
        room = null
        baglandi = false
        katilimcilar = emptyList()
        kameraAcik = false
        runCatching { r?.disconnect() }
        runCatching { r?.release() }
    }

    override fun onCleared() {
        temizle()      // geri tuşundan sonra mikrofon açık kalmasın
        super.onCleared()
    }

    private fun hataMetni(t: Throwable): String = when (t) {
        is HttpException -> when (t.code()) {
            403 -> "Bu dersin çalışma odasına giremezsin."
            503 -> "Çalışma odası şu an açılamıyor, birazdan tekrar dene."
            else -> "Sunucu hatası (${t.code()})."
        }
        is IOException -> "Sunucuya ulaşılamadı."
        else -> "Bir hata oluştu."
    }
}
