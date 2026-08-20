package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.SystemApi
import com.bitirmeprojesi.universitynet.data.network.dto.OpsDto
import com.bitirmeprojesi.universitynet.data.network.dto.ReadyDto
import com.bitirmeprojesi.universitynet.data.network.dto.ServisDurumu
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Servis sağlığı + olay akışı toplayıcısı (Blok 3+).
 *
 * Onbir servisin durumu PARALEL çekiliyor (`async`): sırayla yapılsaydı bir servis düştüğünde
 * onun zaman aşımı diğerlerini de bekletir ve pano dakikalarca boş kalırdı — yani panonun
 * en çok işe yaradığı anda en yavaş çalışırdı.
 *
 * Hata = veri: bir servise ulaşılamaması "kırmızı nokta"dır, ekranın hatası değil. Bu yüzden
 * her çağrı kendi içinde yutuluyor ve `ayakta=false` olarak dönüyor.
 */
@Singleton
class SystemRepository @Inject constructor(
    private val api: SystemApi,
    private val authRepository: AuthRepository,
) {

    /** Gateway yolu → ekrandaki ad. Sıra ekranda da bu sırayla çizilir (bağımlılık sırası). */
    private val servisler = listOf(
        "identity" to "Kimlik",
        "academic" to "Akademik",
        "messaging" to "Mesajlaşma",
        "feed" to "Akış",
        "courseware" to "Ders içeriği",
        "media" to "Medya",
        "notification" to "Bildirim",
        "meeting" to "Canlı ders",
        "market" to "Pazar",
        "assistant" to "Asistan",
        "realtime" to "Gerçek zamanlı",
    )

    /**
     * Tüm servislerin durumu. `realtime` (WebSocket kapısı) ve `media`/`assistant`/`notification`
     * `/admin/ops` sunmuyor (outbox'ları yok ya da DB'siz) → o alan null kalır, ekran çizmez.
     */
    suspend fun durumlar(): List<ServisDurumu> = coroutineScope {
        val bearer = runCatching { authRepository.freshBearer() }.getOrNull()
        servisler.map { (yol, etiket) ->
            async {
                val ayakta = runCatching { api.health(yol).isSuccessful }.getOrDefault(false)
                // Ayakta değilse ready/ops denemeye gerek yok: zaman aşımlarını boşuna beklemeyiz.
                val ready: ReadyDto? =
                    if (ayakta) runCatching { api.ready(yol) }.getOrNull() else null
                val ops: OpsDto? =
                    if (ayakta && bearer != null && yol != "realtime")
                        runCatching { api.ops(bearer, yol) }.getOrNull()
                    else null
                ServisDurumu(servis = yol, etiket = etiket, ayakta = ayakta, ready = ready, ops = ops)
            }
        }.map { it.await() }
    }
}
