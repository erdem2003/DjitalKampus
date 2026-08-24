package com.bitirmeprojesi.universitynet.ui.assistant

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.content.Context
import androidx.annotation.OptIn as AndroidOptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.bitirmeprojesi.universitynet.data.network.dto.ConversationDto
import com.bitirmeprojesi.universitynet.data.repository.AssistantRepository
import com.bitirmeprojesi.universitynet.data.socket.AppSocketManager
import com.bitirmeprojesi.universitynet.di.MediaAuthClient
import com.bitirmeprojesi.universitynet.di.NetworkModule
import com.bitirmeprojesi.universitynet.util.SesKaydedici
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/** Ekranda çizilen tek mesaj. Sunucudaki `messages` satırının UI karşılığı. */
data class AssistantMessage(
    val rol: String,                       // "user" | "assistant"
    val metin: String,
    val araclar: List<String> = emptyList(),
    /** Cevap beklenirken gösterilen geçici baloncuk; gelince gerçeğiyle değişir. */
    val bekliyor: Boolean = false,
    /** Sesli cevabın media_id'si. null → yalnız yazılı cevap (ya da kullanıcı mesajı). */
    val sesMediaId: String? = null,
)

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val repo: AssistantRepository,
    private val socket: AppSocketManager,
    @ApplicationContext private val appContext: Context,
    // Sesli cevap media-service'te `private` kapsamda duruyor → indirmek için token
    // gerekiyor. Bu istemciyi Coil ve ExoPlayer zaten paylaşıyor.
    @MediaAuthClient private val mediaAuthClient: OkHttpClient,
) : ViewModel() {

    private val kaydedici = SesKaydedici(appContext, altKlasor = "asistan")
    private var oynatici: ExoPlayer? = null
    private var sayacIsi: Job? = null

    // Projenin genel çizgisi: StateFlow değil düz `mutableStateOf` (bkz. diğer VM'ler).
    val mesajlar = mutableStateListOf<AssistantMessage>()
    var konusmalar by mutableStateOf<List<ConversationDto>>(emptyList())
        private set
    var aktifKonusmaId by mutableStateOf<String?>(null)
        private set

    var girdi by mutableStateOf("")
        private set
    var gonderiliyor by mutableStateOf(false)
        private set
    var yukleniyor by mutableStateOf(false)
        private set
    var hata by mutableStateOf<String?>(null)
        private set
    /** Ajanın o an baktığı aracın insan-okur adı ("Ders programına bakıyorum…"). */
    var adim by mutableStateOf<String?>(null)
        private set
    var kalanHak by mutableStateOf<Int?>(null)
        private set
    /** Mikrofon basılı, kayıt sürüyor. */
    var kayitYapiliyor by mutableStateOf(false)
        private set
    var kayitSaniye by mutableStateOf(0)
        private set
    /** Sesli cevaplar otomatik çalsın mı (kullanıcı kapatabilir). */
    var sesliCevap by mutableStateOf(true)
        private set

    init {
        konusmalariYukle()
        // Canlı adım bildirimi. Kaçırılırsa hiçbir şey bozulmaz — yalnız bekleme
        // ekranındaki metin genel kalır.
        viewModelScope.launch {
            socket.assistantStep.collect { arac -> if (gonderiliyor) adim = aracMetni(arac) }
        }
    }

    fun girdiDegisti(yeni: String) { girdi = yeni }

    fun hatayiTemizle() { hata = null }

    fun gonder() {
        val metin = girdi.trim()
        if (metin.isEmpty() || gonderiliyor) return

        girdi = ""
        hata = null
        mesajlar.add(AssistantMessage("user", metin))
        mesajlar.add(AssistantMessage("assistant", "", bekliyor = true))
        gonderiliyor = true
        adim = null

        viewModelScope.launch {
            val sonuc = repo.chat(metin, aktifKonusmaId)
            // Bekleyen baloncuk her hâlükârda kalkmalı — hata yolunda da.
            if (mesajlar.isNotEmpty() && mesajlar.last().bekliyor) mesajlar.removeAt(mesajlar.lastIndex)

            sonuc.onSuccess { cevap ->
                aktifKonusmaId = cevap.conversationId
                kalanHak = cevap.remainingToday
                mesajlar.add(AssistantMessage("assistant", cevap.answer, cevap.usedTools.orEmpty()))
                konusmalariYukle()          // yeni konuşma listeye düşsün / sırası değişsin
            }.onFailure { e ->
                hata = hataMetni(e)
                // Soru baloncuğu duruyor; kullanıcı yeniden yazmak zorunda kalmasın diye
                // metni girdi kutusuna geri koyuyoruz.
                if (mesajlar.isNotEmpty() && mesajlar.last().rol == "user") {
                    girdi = mesajlar.removeAt(mesajlar.lastIndex).metin
                }
            }
            gonderiliyor = false
            adim = null
        }
    }

    // ── Sesli mod (Faz 1: bas-konuş) ─────────────────────────────────────────

    fun sesliCevabiDegistir() {
        sesliCevap = !sesliCevap
        if (!sesliCevap) oynatici?.pause()
    }

    /** Mikrofona basıldı. İzin ekranda alınmış olmalı (bkz. AssistantScreen). */
    fun kayitBaslat() {
        if (kayitYapiliyor || gonderiliyor) return
        if (kaydedici.baslat("soru") == null) {
            hata = "Kayıt başlatılamadı. Mikrofon izni verildi mi?"
            return
        }
        kayitYapiliyor = true
        kayitSaniye = 0
        hata = null
        sayacIsi = viewModelScope.launch {
            while (kayitYapiliyor) { delay(1000); kayitSaniye++ }
        }
    }

    /** Parmak kalktı: kaydı durdur, sunucuya gönder, cevabı çal. */
    fun kayitBitirVeGonder() {
        if (!kayitYapiliyor) return
        val saniye = kayitSaniye
        val dosya = kaydediciDurdur()
        // 1 saniyeden kısa kayıt neredeyse her zaman kazadır (düğmeye değdi).
        // Sunucuya gönderip "anlayamadım" cevabı almak, kotadan hak yakardı.
        if (dosya == null || saniye < 1 || !dosya.exists() || dosya.length() == 0L) {
            runCatching { dosya?.delete() }
            return
        }

        mesajlar.add(AssistantMessage("assistant", "", bekliyor = true))
        gonderiliyor = true
        adim = null

        viewModelScope.launch {
            val baytlar = withContext(Dispatchers.IO) {
                runCatching { dosya.readBytes() }.getOrNull()
            }
            runCatching { dosya.delete() }      // ham ses telefonda da kalmasın

            if (baytlar == null) {
                if (mesajlar.isNotEmpty() && mesajlar.last().bekliyor) {
                    mesajlar.removeAt(mesajlar.lastIndex)
                }
                hata = "Kayıt okunamadı."
                gonderiliyor = false
                return@launch
            }

            val sonuc = repo.voice(baytlar, aktifKonusmaId)
            if (mesajlar.isNotEmpty() && mesajlar.last().bekliyor) {
                mesajlar.removeAt(mesajlar.lastIndex)
            }

            sonuc.onSuccess { cevap ->
                aktifKonusmaId = cevap.conversationId
                kalanHak = cevap.remainingToday
                // Sunucunun ANLADIĞI metni gösteriyoruz, kullanıcının söylediğini değil —
                // yanlış anlaşılma ancak böyle fark edilir.
                mesajlar.add(AssistantMessage("user", cevap.question))
                mesajlar.add(AssistantMessage("assistant", cevap.answer,
                                           cevap.usedTools.orEmpty(),
                                           sesMediaId = cevap.audioMediaId))
                if (sesliCevap) cevap.audioMediaId?.let { sesiCal(it) }
                konusmalariYukle()
            }.onFailure { hata = hataMetni(it) }

            gonderiliyor = false
            adim = null
        }
    }

    /** Kaydı iptal et (parmağı kaydırıp bırakma / ekrandan çıkma). */
    fun kayitIptal() {
        if (!kayitYapiliyor) return
        kaydediciDurdur()?.let { runCatching { it.delete() } }
    }

    private fun kaydediciDurdur(): java.io.File? {
        kayitYapiliyor = false
        sayacIsi?.cancel(); sayacIsi = null
        return kaydedici.durdur()
    }

    /**
     * Sesli cevabı çalar. Tek oynatıcı yeniden kullanılıyor — her cevapta yeni bir
     * ExoPlayer kurmak codec'leri baştan açmak demek ve eskisi sızardı.
     */
    @AndroidOptIn(UnstableApi::class)
    fun sesiCal(mediaId: String) {
        val p = oynatici ?: ExoPlayer.Builder(appContext)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(OkHttpDataSource.Factory(mediaAuthClient)))
            .build().also { oynatici = it }
        p.setMediaItem(MediaItem.fromUri(NetworkModule.mediaRawUrl(mediaId)))
        p.prepare()
        p.playWhenReady = true
    }

    override fun onCleared() {
        // Yarım kalan kayıt ve açık oynatıcı ekran kapanınca bırakılmalı: biri mikrofonu,
        // diğeri ses odağını tutar.
        kaydedici.iptal()
        oynatici?.release()
        oynatici = null
        super.onCleared()
    }

    fun yeniKonusma() {
        aktifKonusmaId = null
        mesajlar.clear()
        hata = null
    }

    fun konusmaAc(id: String) {
        aktifKonusmaId = id
        yukleniyor = true
        mesajlar.clear()
        viewModelScope.launch {
            repo.messages(id)
                .onSuccess { liste ->
                    // Geçmişte ses yok: `messages` tablosu ses tutmuyor (yalnız metin +
                    // araç adları). Eski cevapları tekrar dinlemek istenirse ayrı bir
                    // kolon gerekir — bilinçli olarak kapsam dışı.
                    mesajlar.addAll(liste.map {
                        AssistantMessage(it.role, it.content, it.usedTools.orEmpty())
                    })
                }
                .onFailure { hata = hataMetni(it) }
            yukleniyor = false
        }
    }

    fun konusmaSil(id: String) {
        viewModelScope.launch {
            repo.deleteConversation(id).onSuccess {
                if (aktifKonusmaId == id) yeniKonusma()
                konusmalariYukle()
            }.onFailure { hata = hataMetni(it) }
        }
    }

    /** KVKK "unutulma hakkı" — tüm asistan geçmişi. */
    fun tumGecmisiSil() {
        viewModelScope.launch {
            repo.deleteAll().onSuccess {
                yeniKonusma()
                konusmalar = emptyList()
            }.onFailure { hata = hataMetni(it) }
        }
    }

    private fun konusmalariYukle() {
        viewModelScope.launch {
            repo.conversations().onSuccess { konusmalar = it }
        }
    }

    private fun hataMetni(e: Throwable): String = when {
        e is HttpException && e.code() == 429 ->
            "Bugünkü asistan hakkın doldu. Yarın tekrar deneyebilirsin."
        e is HttpException && e.code() == 401 -> "Oturum süresi doldu. Tekrar giriş yap."
        e is HttpException -> "Asistan şu an cevap veremedi (${e.code()})."
        else -> "Bağlantı kurulamadı. İnternetini kontrol et."
    }

    companion object {
        /** Araç adı → kullanıcıya gösterilecek cümle. Sunucu araç ADINI gönderiyor;
         *  Türkçe metni istemci üretiyor (dil sunucuya sızmasın — projenin genel kuralı). */
        fun aracMetni(arac: String): String = when (arac) {
            "ders_programim" -> "Ders programına bakıyorum…"
            "derslerim" -> "Derslerini kontrol ediyorum…"
            "ogretmen_bilgisi" -> "Öğretmen bilgisine bakıyorum…"
            "odevlerim" -> "Ödevlerini tarıyorum…"
            "duyurular" -> "Duyuruları okuyorum…"
            "kisi_ara" -> "Kişi arıyorum…"
            "ders_materyalleri" -> "Ders materyallerine bakıyorum…"
            "yoklama_durumum" -> "Yoklama durumunu çıkarıyorum…"
            "etkinlikler" -> "Etkinlikleri listeliyorum…"
            "pazar_ara" -> "Pazardaki ilanlara bakıyorum…"
            "bildirimlerim" -> "Bildirimlerini kontrol ediyorum…"
            "okunmamis_mesajlar" -> "Okunmamış mesajlarına bakıyorum…"
            else -> "Bilgi topluyorum…"
        }

        /** Cevabın altındaki rozet metni — hangi kaynağa bakıldığını gösterir. */
        fun aracRozeti(arac: String): String = when (arac) {
            "ders_programim" -> "📅 Ders programı"
            "derslerim" -> "📚 Derslerim"
            "ogretmen_bilgisi" -> "👤 Öğretmen bilgisi"
            "odevlerim" -> "📝 Ödevler"
            "duyurular" -> "📢 Duyurular"
            "kisi_ara" -> "🔍 Kişi arama"
            "ders_materyalleri" -> "📎 Materyaller"
            "yoklama_durumum" -> "✅ Yoklama"
            "etkinlikler" -> "🎉 Etkinlikler"
            "pazar_ara" -> "🛒 Pazar"
            "bildirimlerim" -> "🔔 Bildirimler"
            "okunmamis_mesajlar" -> "💬 Mesajlar"
            else -> arac
        }
    }
}
