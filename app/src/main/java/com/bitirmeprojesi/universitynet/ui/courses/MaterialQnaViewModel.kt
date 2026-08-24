package com.bitirmeprojesi.universitynet.ui.courses

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.KaynakDto
import com.bitirmeprojesi.universitynet.data.repository.AssistantRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/** Sohbet baloncuğu. `kaynaklar` yalnız asistan mesajlarında dolu olur. */
data class MaterialMessage(
    val benden: Boolean,
    val metin: String,
    val kaynaklar: List<KaynakDto> = emptyList(),
)

/**
 * Bir ders materyali hakkında soru-cevap (F27 RAG).
 *
 * Asistanın genel sohbetinden (`AssistantViewModel`) AYRI tutuldu: burada konuşma her zaman
 * TEK bir dokümana bağlı ve cevabın altında kaynak sayfa rozetleri var. Aynı ViewModel'e
 * sıkıştırılsaydı "hangi moddayız" koşulu her yere yayılırdı.
 *
 * Konuşma sunucuda materyale bağlı olarak saklanıyor (`conversations.material_id`), yani
 * takip soruları ("peki bu nasıl çalışıyor?") bağlamı koruyor.
 */
@HiltViewModel
class MaterialQnaViewModel @Inject constructor(
    private val assistant: AssistantRepository,
) : ViewModel() {

    val mesajlar = mutableStateListOf<MaterialMessage>()

    var girdi by mutableStateOf("")
        private set
    var yukleniyor by mutableStateOf(false)
        private set
    var hata by mutableStateOf<String?>(null)
        private set
    var kalanHak by mutableStateOf<Int?>(null)
        private set

    private var konusmaId: String? = null
    private var materyalId: String? = null
    private var dersId: String? = null

    /**
     * İki kapsamdan biri: tek materyal ya da dersin tamamı (materyaller + onaylanmış
     * canlı ders arşivi). Sunucu ikisinden birini ZORUNLU tutuyor; ikisi birden 422.
     */
    fun baslat(materialId: String? = null, courseId: String? = null) {
        if (materyalId == materialId && dersId == courseId) return   // yeniden çizim
        materyalId = materialId
        dersId = courseId
        konusmaId = null
        mesajlar.clear()
        hata = null
    }

    fun girdiDegisti(yeni: String) {
        girdi = yeni
    }

    fun sor() {
        val soru = girdi.trim()
        if (soru.isEmpty() || yukleniyor) return
        if (materyalId == null && dersId == null) return

        girdi = ""
        hata = null
        mesajlar.add(MaterialMessage(benden = true, metin = soru))
        yukleniyor = true

        viewModelScope.launch {
            assistant.ragChat(soru, materialId = materyalId,
                              courseId = dersId, conversationId = konusmaId)
                .onSuccess { cevap ->
                    konusmaId = cevap.conversationId
                    kalanHak = cevap.remainingToday
                    mesajlar.add(
                        MaterialMessage(
                            benden = false,
                            // Cevabın içindeki [K1] etiketleri kullanıcıya gösterilmiyor:
                            // rozetler zaten altta duruyor, metnin içinde de tekrarlamak
                            // okumayı bozar. Etiketler sunucuda doğrulama için gerekliydi.
                            metin = cevap.answer.replace(Regex("""\s*\[K\d+\]"""), ""),
                            kaynaklar = cevap.kaynaklar.orEmpty(),
                        )
                    )
                }
                .onFailure { hata = mesaja(it) }
            yukleniyor = false
        }
    }

    /**
     * Sunucu durumlarını kullanıcının YAPACAĞI ŞEYE göre ayırıyoruz.
     * 404 ile 403'ü aynı metne indirgeseydik öğrenci "yetkim mi yok?" diye ders hocasına
     * giderdi; oysa yapması gereken birkaç dakika beklemek.
     */
    private fun mesaja(t: Throwable): String = when ((t as? HttpException)?.code()) {
        404 -> "Bu içerik henüz aranabilir değil. Yeni eklendiyse birkaç dakika sonra dene."
        403 -> "Bu materyale erişim yetkin yok."
        429 -> "Bugünkü soru hakkın doldu, yarın tekrar dene."
        else -> "Şu an cevap alınamadı. Bağlantını kontrol edip tekrar dene."
    }
}
