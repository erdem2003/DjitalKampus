package com.bitirmeprojesi.universitynet.ui.courses

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.MaterialDto
import com.bitirmeprojesi.universitynet.data.network.dto.QuizDenemeDto
import com.bitirmeprojesi.universitynet.data.network.dto.QuizDto
import com.bitirmeprojesi.universitynet.data.repository.AssistantRepository
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.data.repository.CoursewareRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

/**
 * Materyalden çalışma sorusu / quiz (Blok 10).
 *
 * İKİ AYRI AKIŞ, tek ViewModel:
 *   ÖĞRETMEN: materyal seç → üretimi kuyruğa ver → taslağı gözden geçir (düzelt/sil) → YAYINLA
 *   ÖĞRENCİ : yayınlanmış quizi çöz → bitir → sonuç + yanlışlarda KAYNAK PARÇA
 *
 * Üretim ASENKRON: sunucu 202 döner ve quiz `generating` durumunda başlar. Bu yüzden
 * liste `yenile()` ile tazeleniyor — "hazır mı" sorusunun cevabı ancak kuyruktaki iş
 * bitince değişiyor. Otomatik yoklama (polling) YOK: kullanıcı ekranı çekip yeniliyor;
 * dakikalar sürebilen bir işi saniyede bir sormak hem pil hem sunucu israfı olurdu.
 */
@HiltViewModel
class QuizViewModel @Inject constructor(
    private val assistant: AssistantRepository,
    private val courseware: CoursewareRepository,
    auth: AuthRepository,
) : ViewModel() {

    val canManage: Boolean = auth.currentRole().let { it == "teacher" || it == "admin" }

    private var courseId: String = ""

    var quizler by mutableStateOf<List<QuizDto>>(emptyList()); private set
    var materyaller by mutableStateOf<List<MaterialDto>>(emptyList()); private set
    var yukleniyor by mutableStateOf(false); private set
    var calisiyor by mutableStateOf(false); private set
    var mesaj by mutableStateOf<String?>(null); private set

    /** Açık quiz (öğretmende taslak gözden geçirme, öğrencide çözme). */
    var acikQuiz by mutableStateOf<QuizDto?>(null); private set
    /** Süren denemenin cevapları: soru id → seçilen şık (ekran işaretli göstersin diye). */
    val secimler = mutableStateMapOf<String, Int>()
    var sonuc by mutableStateOf<QuizDenemeDto?>(null); private set

    fun basla(courseId: String) {
        if (this.courseId == courseId && quizler.isNotEmpty()) return
        this.courseId = courseId
        yenile()
    }

    fun yenile() {
        if (courseId.isBlank()) return
        yukleniyor = true
        viewModelScope.launch {
            assistant.dersinQuizleri(courseId)
                .onSuccess { quizler = it }
                .onFailure { mesaj = hataMetni(it) }
            // Öğretmenin "hangi materyalden?" seçimi için. Öğrenciye gerekmiyor.
            if (canManage && materyaller.isEmpty()) {
                courseware.listMaterials(courseId).onSuccess { materyaller = it }
            }
            yukleniyor = false
        }
    }

    fun mesajiTemizle() { mesaj = null }

    // ── Öğretmen ────────────────────────────────────────────────────────────
    fun quizIste(materialId: String, soruSayisi: Int) {
        if (calisiyor) return
        calisiyor = true; mesaj = null
        viewModelScope.launch {
            assistant.quizIste(materialId, soruSayisi)
                .onSuccess {
                    quizler = listOf(it) + quizler
                    mesaj = "Sorular hazırlanıyor. Birkaç dakika sürebilir; " +
                        "hazır olunca listede \"taslak\" olarak görünecek."
                }
                .onFailure { e ->
                    // 400 = materyal henüz indekslenmemiş (sorular parçalardan üretiliyor).
                    mesaj = if ((e as? HttpException)?.code() == 400)
                        "Bu materyal henüz aranabilir değil; birkaç dakika sonra tekrar dene."
                    else hataMetni(e)
                }
            calisiyor = false
        }
    }

    /** Taslağı gözden geçirmek için aç (öğretmende doğru cevaplar DAHİL gelir). */
    fun quiziAc(quiz: QuizDto) {
        acikQuiz = quiz
        sonuc = null
        secimler.clear()
        viewModelScope.launch {
            assistant.quizDetayi(quiz.id).onSuccess { acikQuiz = it }
                .onFailure { mesaj = hataMetni(it) }
        }
    }

    fun quiziKapat() { acikQuiz = null; sonuc = null; secimler.clear() }

    fun soruSil(questionId: String) {
        val quiz = acikQuiz ?: return
        viewModelScope.launch {
            assistant.soruSil(quiz.id, questionId)
                .onSuccess {
                    acikQuiz = quiz.copy(sorular = quiz.sorular.filter { it.id != questionId })
                }
                .onFailure { mesaj = hataMetni(it) }
        }
    }

    fun dogruCevabiDegistir(questionId: String, yeniIndex: Int) {
        val quiz = acikQuiz ?: return
        viewModelScope.launch {
            assistant.soruDuzelt(quiz.id, questionId, null, null, yeniIndex, null)
                .onSuccess { yeni ->
                    acikQuiz = quiz.copy(
                        sorular = quiz.sorular.map { if (it.id == questionId) yeni else it },
                    )
                }
                .onFailure { mesaj = hataMetni(it) }
        }
    }

    /** ONAY KAPISI. Bu çağrıdan önce hiçbir öğrenci soruları göremiyor. */
    fun yayinla() {
        val quiz = acikQuiz ?: return
        if (calisiyor) return
        calisiyor = true
        viewModelScope.launch {
            assistant.quizYayinla(quiz.id)
                .onSuccess { yeni ->
                    acikQuiz = quiz.copy(status = yeni.status, publishedAt = yeni.publishedAt)
                    quizler = quizler.map { if (it.id == quiz.id) it.copy(status = "published") else it }
                    mesaj = "Quiz yayınlandı; öğrenciler artık çözebilir."
                }
                .onFailure { mesaj = hataMetni(it) }
            calisiyor = false
        }
    }

    fun quizSil(quizId: String) {
        viewModelScope.launch {
            assistant.quizSil(quizId)
                .onSuccess {
                    quizler = quizler.filter { it.id != quizId }
                    if (acikQuiz?.id == quizId) quiziKapat()
                }
                .onFailure { mesaj = hataMetni(it) }
        }
    }

    // ── Öğrenci ─────────────────────────────────────────────────────────────
    /** Denemeyi başlatır: sorular CEVAPSIZ gelir, deneme kimliği aynı yanıtta. */
    fun denemeBaslat(quiz: QuizDto) {
        if (calisiyor) return
        calisiyor = true; mesaj = null; sonuc = null; secimler.clear()
        viewModelScope.launch {
            assistant.denemeBaslat(quiz.id)
                .onSuccess { acikQuiz = it }
                .onFailure { mesaj = hataMetni(it) }
            calisiyor = false
        }
    }

    /**
     * Şık işaretle. Sunucu doğru/yanlış DÖNMÜYOR (bilerek) → ekranda yalnız "işaretlendi"
     * görünür. İkinci kez cevaplamak sunucuda 400: aynı denemede fikir değiştirilemiyor,
     * o yüzden yerel seçim de KİLİTLENİYOR (kullanıcı boşuna denemesin).
     */
    fun cevapla(questionId: String, secilen: Int) {
        val quiz = acikQuiz ?: return
        val attemptId = quiz.attemptId ?: return
        if (secimler.containsKey(questionId)) return
        secimler[questionId] = secilen
        viewModelScope.launch {
            assistant.cevapla(attemptId, questionId, secilen).onFailure {
                secimler.remove(questionId)          // gitmediyse geri al, tekrar denesin
                mesaj = hataMetni(it)
            }
        }
    }

    /** Denemeyi bitirir → puan + doğru cevaplar + yanlışlarda kaynak parça. */
    fun bitir() {
        val attemptId = acikQuiz?.attemptId ?: return
        if (calisiyor) return
        calisiyor = true
        viewModelScope.launch {
            assistant.denemeyiBitir(attemptId)
                .onSuccess { sonuc = it }
                .onFailure { mesaj = hataMetni(it) }
            calisiyor = false
        }
    }

    private fun hataMetni(t: Throwable): String = when (t) {
        is HttpException -> when (t.code()) {
            400 -> "İstek geçersiz."
            403 -> "Bunun için yetkin yok."
            404 -> "Bulunamadı."
            429 -> "Bugünlük asistan hakkın doldu."
            else -> "Sunucu hatası (${t.code()})."
        }
        is IOException -> "Sunucuya ulaşılamadı."
        else -> "Bir hata oluştu."
    }
}
