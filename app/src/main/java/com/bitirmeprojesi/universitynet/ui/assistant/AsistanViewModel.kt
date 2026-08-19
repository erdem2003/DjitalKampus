package com.bitirmeprojesi.universitynet.ui.assistant

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.ConversationDto
import com.bitirmeprojesi.universitynet.data.repository.AssistantRepository
import com.bitirmeprojesi.universitynet.data.socket.AppSocketManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/** Ekranda çizilen tek mesaj. Sunucudaki `messages` satırının UI karşılığı. */
data class AsistanMesaji(
    val rol: String,                       // "user" | "assistant"
    val metin: String,
    val araclar: List<String> = emptyList(),
    /** Cevap beklenirken gösterilen geçici baloncuk; gelince gerçeğiyle değişir. */
    val bekliyor: Boolean = false,
)

@HiltViewModel
class AsistanViewModel @Inject constructor(
    private val repo: AssistantRepository,
    private val socket: AppSocketManager,
) : ViewModel() {

    // Projenin genel çizgisi: StateFlow değil düz `mutableStateOf` (bkz. diğer VM'ler).
    val mesajlar = mutableStateListOf<AsistanMesaji>()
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
        mesajlar.add(AsistanMesaji("user", metin))
        mesajlar.add(AsistanMesaji("assistant", "", bekliyor = true))
        gonderiliyor = true
        adim = null

        viewModelScope.launch {
            val sonuc = repo.chat(metin, aktifKonusmaId)
            // Bekleyen baloncuk her hâlükârda kalkmalı — hata yolunda da.
            if (mesajlar.isNotEmpty() && mesajlar.last().bekliyor) mesajlar.removeAt(mesajlar.lastIndex)

            sonuc.onSuccess { cevap ->
                aktifKonusmaId = cevap.conversationId
                kalanHak = cevap.remainingToday
                mesajlar.add(AsistanMesaji("assistant", cevap.answer, cevap.usedTools.orEmpty()))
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
                    mesajlar.addAll(liste.map {
                        AsistanMesaji(it.role, it.content, it.usedTools.orEmpty())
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
