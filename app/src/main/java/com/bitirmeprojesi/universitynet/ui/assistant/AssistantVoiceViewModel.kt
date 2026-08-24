package com.bitirmeprojesi.universitynet.ui.assistant

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.repository.AssistantRepository
import com.bitirmeprojesi.universitynet.ui.meeting.MeetingViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.livekit.android.LiveKit
import io.livekit.android.RoomOptions
import io.livekit.android.room.Room
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/** Sesli oturumun hâli. Ekran buna bakıp ne çizeceğine karar veriyor. */
enum class SesDurumu { KAPALI, BAGLANIYOR, DINLIYOR, HATA }

/**
 * Faz 2 — asistanla KESİNTİSİZ sesli konuşma.
 *
 * NEDEN `MeetingViewModel`'DEN AYRI: o ViewModel Activity kapsamlı ve TEK YUVALI
 * (`if (baglaniyor || baglandi) return`) — aynı anda ikinci bir odaya bağlanamıyor,
 * ayrıca `ayril()` içinde katılımcı sayma / `/end` çağırma gibi aramaya özgü mantık
 * var; asistan odasında hiçbiri anlamlı değil. Ortak olan yalnız ~30 satırlık
 * "LiveKit odasına bağlan" kalıbı, o da buraya kopyalandı.
 *
 * ÇAKIŞMA KURALI: arama sürerken sesli asistan AÇILMIYOR. Tek mikrofon, tek ses
 * odağı; iki oda birden bağlanınca kullanıcı iki sesi üst üste duyar ve hangisinin
 * kapandığını anlayamaz. Kararı `sesliModuAc` veriyor.
 *
 * KONUŞMANIN KENDİSİ SUNUCUDA: VAD, söz kesme, STT, ajan ve TTS'in tamamı
 * `assistant-voice-worker` tarafında. Buradaki iş yalnız mikrofonu yayınlamak ve
 * gelen sesi çalmak — LiveKit ikisini de kendisi yapıyor.
 */
@HiltViewModel
class AssistantVoiceViewModel @Inject constructor(
    private val repo: AssistantRepository,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    var durum by mutableStateOf(SesDurumu.KAPALI)
        private set
    var hata by mutableStateOf<String?>(null)
        private set
    var mikrofonAcik by mutableStateOf(true)
        private set

    private var oda: Room? = null
    /** Bağlanma nesli — "kapat"a bağlanırken basıldığında yoldaki işi iptal eder.
     *  (Aynı yarış `MeetingViewModel`de yaşanmış ve orada da böyle çözülmüştü.) */
    private var nesil = 0

    /**
     * Sesli modu açar. `aramaVm` verilirse önce çakışma kontrolü yapılır.
     * @return açıldıysa true; arama sürdüğü için reddedildiyse false.
     */
    fun sesliModuAc(aramaVm: MeetingViewModel?): Boolean {
        if (durum != SesDurumu.KAPALI) return true
        if (aramaVm?.aktifToplanti != null) {
            hata = "Arama sürerken sesli asistan açılamaz."
            return false
        }
        baglan()
        return true
    }

    private fun baglan() {
        val benim = ++nesil
        durum = SesDurumu.BAGLANIYOR
        hata = null

        viewModelScope.launch {
            repo.voiceSession()
                .onSuccess { oturum ->
                    if (benim != nesil) return@onSuccess       // yolda kapatıldı
                    val r = LiveKit.create(
                        appContext = appContext,
                        // Sesli asistanda video yok; adaptif akış/dynacast video içindir.
                        options = RoomOptions(adaptiveStream = false, dynacast = false),
                    )
                    try {
                        r.connect(oturum.url, oturum.token)
                        if (benim != nesil) { r.disconnect(); return@onSuccess }
                        r.localParticipant.setMicrophoneEnabled(true)
                        oda = r
                        mikrofonAcik = true
                        durum = SesDurumu.DINLIYOR
                    } catch (e: Exception) {
                        r.disconnect()
                        hata = "Sesli moda bağlanılamadı."
                        durum = SesDurumu.HATA
                    }
                }
                .onFailure { e ->
                    if (benim != nesil) return@onFailure
                    hata = when {
                        e is HttpException && e.code() == 429 ->
                            "Bugünkü asistan hakkın doldu."
                        e is HttpException -> "Sesli mod şu an açılamadı (${e.code()})."
                        else -> "Bağlantı kurulamadı."
                    }
                    durum = SesDurumu.HATA
                }
        }
    }

    fun mikrofonuDegistir() {
        val r = oda ?: return
        viewModelScope.launch {
            mikrofonAcik = !mikrofonAcik
            runCatching { r.localParticipant.setMicrophoneEnabled(mikrofonAcik) }
                .onFailure { mikrofonAcik = !mikrofonAcik }
        }
    }

    fun kapat() {
        nesil++                       // yoldaki bağlanmayı da iptal et
        oda?.disconnect()
        oda = null
        durum = SesDurumu.KAPALI
        hata = null
    }

    override fun onCleared() {
        // Bu VM ekran kapsamlı, `onCleared` gerçekten çalışıyor. Bağlantı burada
        // kapanmazsa mikrofon açık kalır ve sunucudaki ajan oturumu boş odada bekler.
        kapat()
        super.onCleared()
    }
}
