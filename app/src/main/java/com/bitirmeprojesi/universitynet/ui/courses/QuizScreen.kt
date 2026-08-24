package com.bitirmeprojesi.universitynet.ui.courses

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.R
import com.bitirmeprojesi.universitynet.data.network.dto.QuizDto

/**
 * Çalışma soruları (Blok 10).
 *
 * ONAY KAPISI EKRANDA DA GÖRÜNÜYOR: öğretmen "taslak" rozetli quizi açıp soruları
 * gözden geçirmeden yayınlayamıyor; öğrenci listede yalnız yayınlanmışları görüyor
 * (sunucu taslağı hiç göndermiyor, mobil bir şey gizlemiyor).
 */
@Composable
fun QuizSection(courseId: String, viewModel: QuizViewModel = hiltViewModel()) {
    LaunchedEffect(courseId) { viewModel.basla(courseId) }

    val acik = viewModel.acikQuiz
    if (acik != null) {
        if (viewModel.canManage) TaslakGozdenGecir(viewModel, acik) else QuizCoz(viewModel, acik)
        return
    }

    Column(Modifier.fillMaxSize()) {
        viewModel.mesaj?.let { m ->
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(m, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
                         color = MaterialTheme.colorScheme.onSecondaryContainer)
                    TextButton(onClick = viewModel::mesajiTemizle) { Text("Kapat") }
                }
            }
        }
        if (viewModel.canManage) UretimPaneli(viewModel)

        if (viewModel.yukleniyor && viewModel.quizler.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        if (viewModel.quizler.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (viewModel.canManage) "Henüz quiz yok. Bir materyalden hazırlat."
                    else "Bu derste henüz yayınlanmış çalışma sorusu yok.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(viewModel.quizler, key = { it.id }) { q -> QuizKarti(q, viewModel) }
        }
    }
}

/** Öğretmen: materyalden quiz hazırlat (üretim kuyruğa girer, 202). */
@Composable
private fun UretimPaneli(viewModel: QuizViewModel) {
    var acik by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = { acik = true },
        enabled = !viewModel.calisiyor,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
        Text("  Materyalden soru hazırlat")
    }

    if (acik) {
        var secili by remember { mutableStateOf<String?>(null) }
        var adet by remember { mutableStateOf("10") }
        AlertDialog(
            onDismissRequest = { acik = false },
            title = { Text("Soru hazırlat") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sorular materyalin indekslenmiş parçalarından üretilir; " +
                         "sen onaylamadan hiçbir öğrenciye gitmez.",
                         style = MaterialTheme.typography.labelSmall,
                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (viewModel.materyaller.isEmpty()) {
                        Text("Bu derste materyal yok.")
                    }
                    viewModel.materyaller.forEach { m ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (secili == m.id) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent,
                                )
                                .clickable { secili = m.id }
                                .padding(8.dp),
                        ) { Text(m.title) }
                    }
                    OutlinedTextField(
                        value = adet, onValueChange = { adet = it },
                        label = { Text("Soru sayısı (1-20)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                val sayi = adet.toIntOrNull()
                TextButton(
                    enabled = secili != null && sayi != null && sayi in 1..20,
                    onClick = { viewModel.quizIste(secili!!, sayi!!); acik = false },
                ) { Text("Hazırlat") }
            },
            dismissButton = { TextButton(onClick = { acik = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun QuizKarti(q: QuizDto, viewModel: QuizViewModel) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().clickable {
            when {
                viewModel.canManage -> viewModel.quiziAc(q)
                q.status == "published" -> viewModel.denemeBaslat(q)
                else -> Unit
            }
        },
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(q.baslik ?: "Çalışma soruları", fontWeight = FontWeight.SemiBold,
                     color = MaterialTheme.colorScheme.onSurface)
                Text(
                    when (q.status) {
                        "generating" ->
                            (q.istenenSoru?.let { "$it soru hazırlanıyor… " } ?: "Hazırlanıyor… ") +
                                "(birkaç dakika sürebilir)"
                        "draft" -> "Taslak · ${q.soruSayisi} soru · onayını bekliyor"
                        "published" -> "${q.soruSayisi} soru · yayında"
                        else -> "Hazırlanamadı: ${q.hata ?: "bilinmeyen hata"}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (q.status == "failed") MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (viewModel.canManage) {
                IconButton(onClick = { viewModel.quizSil(q.id) }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil",
                         tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * Öğretmenin onay ekranı. Model yanlış soru üretir; buradaki üç eylem bu yüzden var:
 * doğru cevabı düzelt · kötü soruyu sil · sonra yayınla.
 */
@Composable
private fun TaslakGozdenGecir(viewModel: QuizViewModel, quiz: QuizDto) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = viewModel::quiziKapat) { Text("← Liste") }
            Text(
                if (quiz.status == "published") "Yayında" else "Taslak · onayını bekliyor",
                modifier = Modifier.weight(1f).padding(start = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
            if (quiz.status == "draft") {
                Button(onClick = viewModel::yayinla, enabled = !viewModel.calisiyor && quiz.sorular.isNotEmpty()) {
                    Text("Yayınla")
                }
            }
        }
        viewModel.mesaj?.let {
            Text(it, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall,
                 color = MaterialTheme.colorScheme.primary)
        }
        LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(quiz.sorular, key = { it.id }) { s ->
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Text("${s.sira}. ${s.soru}", Modifier.weight(1f),
                                 fontWeight = FontWeight.Medium,
                                 color = MaterialTheme.colorScheme.onSurface)
                            if (quiz.status == "draft") {
                                IconButton(onClick = { viewModel.soruSil(s.id) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Soruyu sil",
                                         tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        s.secenekler.forEachIndexed { i, secenek ->
                            val dogru = s.dogruIndex == i
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable(enabled = quiz.status == "draft") {
                                        // Modelin cevap anahtarı yanlışsa öğretmen burada
                                        // düzeltiyor: yayınlandıktan sonra DEĞİŞTİRİLEMİYOR.
                                        viewModel.dogruCevabiDegistir(s.id, i)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Filled.CheckCircle, contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (dogru) Color(0xFF2E7D32) else MaterialTheme.colorScheme.outline,
                                )
                                Text("  $secenek", color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        s.aciklama?.let {
                            Text("Açıklama: $it", style = MaterialTheme.typography.labelSmall,
                                 color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        kaynakMetni(s.kaynak)?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall,
                                 color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

/** {parca_no, sayfa, alinti} → "Kaynak: sayfa 12" (alıntı uzun, karta sığmıyor). */
private fun kaynakMetni(kaynak: Map<String, Any?>?): String? {
    if (kaynak.isNullOrEmpty()) return null
    val sayfa = (kaynak["sayfa"] as? Number)?.toInt()
    val parca = (kaynak["parca_no"] as? Number)?.toInt()
    return when {
        sayfa != null && sayfa > 0 -> "Kaynak: sayfa $sayfa"
        parca != null -> "Kaynak: materyal parça $parca"
        else -> null
    }
}

/**
 * Öğrencinin çözme ekranı.
 *
 * İki kural ekranda da görünüyor:
 *  • Şıkka basınca DOĞRU/YANLIŞ gösterilmiyor — sunucu da dönmüyor. Gösterseydik
 *    öğrenci tek tek deneyip geri dönerek quizi çözerdi.
 *  • İşaretlenen şık KİLİTLENİYOR: aynı denemede fikir değiştirilemiyor (şemadaki PK).
 */
@Composable
private fun QuizCoz(viewModel: QuizViewModel, quiz: QuizDto) {
    val sonuc = viewModel.sonuc

    // FEAT-B-MODERN — Figma "B · Quiz" (node 69:71): sonuç yokken TEK SORU/sayfa sayfa akış
    // (önceki "C — Alternatif" koyu tasarımın yerini açık/Modern aldı, akış aynı kaldı).
    // Sonuç ekranı Figma'da tasarlanmadı; mevcut liste/özet görünümü aşağıda AYNEN korunuyor.
    if (sonuc == null) {
        QuizCozSayfaSayfa(viewModel, quiz)
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = viewModel::quiziKapat) { Text("← Liste") }
            Text(
                "Sonuç: ${sonuc.dogruSayisi ?: 0}/${sonuc.soruSayisi ?: 0} doğru",
                modifier = Modifier.weight(1f).padding(start = 8.dp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        viewModel.mesaj?.let {
            Text(it, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall,
                 color = MaterialTheme.colorScheme.error)
        }

        LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(sonuc.sorular, key = { it.questionId }) { s ->
                    val dogruMu = s.dogruMu == true
                    Surface(
                        color = if (dogruMu) MaterialTheme.colorScheme.surfaceVariant
                                else MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text("${s.sira}. ${s.soru}", fontWeight = FontWeight.Medium,
                                 color = MaterialTheme.colorScheme.onSurface)
                            s.secenekler.forEachIndexed { i, secenek ->
                                val dogruSik = s.dogruIndex == i
                                val benimSecimim = s.secilenIndex == i
                                Text(
                                    (if (dogruSik) "✓ " else if (benimSecimim) "✗ " else "   ") + secenek,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        dogruSik -> Color(0xFF2E7D32)
                                        benimSecimim -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            s.aciklama?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall,
                                     color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            // Yanlış cevabın karşılığı "yanlış" değil "konu şurada":
                            // RAG'in kaynak gösterimi burada ikinci kez işe yarıyor.
                            if (!dogruMu) {
                                kaynakMetni(s.kaynak)?.let {
                                    Text(it, style = MaterialTheme.typography.labelSmall,
                                         fontWeight = FontWeight.SemiBold,
                                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                item {
                    OutlinedButton(onClick = { viewModel.denemeBaslat(quiz) },
                                   modifier = Modifier.fillMaxWidth()) {
                        Text("Tekrar çöz")
                    }
                    Text("Quiz bir sınav değil, çalışma aracı — istediğin kadar tekrar çözebilirsin.",
                         style = MaterialTheme.typography.labelSmall,
                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
        }
    }
}

/**
 * FEAT-B-MODERN — Figma "B · Quiz" (node 69:71) çözme akışı: tek soru ekranda, "Sonraki
 * soru" ile ilerlenir, açık/Modern tema. Yalnız GÖRÜNÜM/gezinme burada; kayıt/kilit/bitirme
 * kuralları hâlâ `QuizViewModel`de (`cevapla` bir kez seçilince kilitleniyor, `bitir` sonucu
 * getiriyor).
 *
 * Doğru/yanlış rengi burada da YOK — sunucu zaten `dogru_index`i öğrenciye göndermiyor,
 * göstersek bile gösterecek bir şey yok (kural QuizCoz'un üstündeki yorumla aynı).
 */
@Composable
private fun QuizCozSayfaSayfa(viewModel: QuizViewModel, quiz: QuizDto) {
    var soruIndex by remember(quiz.id) { mutableStateOf(0) }
    // Öğretmen taslakken soru silmiş olabilir; deneme başladıktan sonra bu ekranda
    // olmaz ama savunma amaçlı sınır aşılmasın.
    if (quiz.sorular.isNotEmpty() && soruIndex > quiz.sorular.lastIndex) {
        soruIndex = quiz.sorular.lastIndex
    }
    val sonSoru = soruIndex >= quiz.sorular.lastIndex

    // FEAT-B-MODERN — dış zemin açık (background token), üst bar+kartlar beyaz (surface)
    // üzerinde yükseliyor; koyu temadaki tek-düzlem yaklaşımının yerini bu aldı.
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().padding(bottom = 84.dp)) {
            // Üst bar: düz BEYAZ zemin — kapat (✕, solda) + "n / toplam" sayacı (sağda).
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = viewModel::quiziKapat) {
                    Icon(
                        Icons.Filled.Close, contentDescription = "Kapat",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    "${soruIndex + 1} / ${quiz.sorular.size}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // İlerleme çubuğu
            LinearProgressIndicator(
                progress = { (soruIndex + 1f) / quiz.sorular.size.coerceAtLeast(1) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )

            viewModel.mesaj?.let {
                Text(it, Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                     style = MaterialTheme.typography.bodySmall,
                     color = MaterialTheme.colorScheme.error)
            }

            if (quiz.sorular.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Bu quizde soru kalmadı.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                val s = quiz.sorular[soruIndex]
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp)) {
                    // FEAT-B-MODERN — "Soru" maskotu: sol üst köşede 40dp dairesel rozet,
                    // açık-coral zemin (tertiaryContainer). Yalnız görsel kimlik, tıklanamaz.
                    Image(
                        painter = painterResource(id = R.drawable.mascot_soru),
                        contentDescription = null,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiaryContainer),
                        contentScale = ContentScale.Crop,
                    )
                    Box(Modifier.height(12.dp))

                    // Kaynak rozeti: quiz başlığı varsa o, yoksa sorunun kaynağından türet.
                    (quiz.baslik ?: kaynakMetni(s.kaynak))?.let { kaynak ->
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                kaynak,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(Modifier.height(16.dp))
                    }

                    Text(
                        s.soru,
                        fontSize = 20.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    Box(Modifier.height(20.dp))

                    val secilen = viewModel.secimler[s.id]
                    s.secenekler.forEachIndexed { i, secenek ->
                        val isaretli = secilen == i
                        val harf = ('A' + i).toString()
                        // FEAT-B-MODERN — şık kartı: beyaz zemin (surface) + ince kenarlık;
                        // seçiliyken açık-mor konteyner (primaryContainer) + kalın mor kenarlık.
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(
                                    if (isaretli) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface,
                                )
                                .border(
                                    if (isaretli) 1.6.dp else 1.dp,
                                    if (isaretli) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(15.dp),
                                )
                                .clickable(enabled = secilen == null) { viewModel.cevapla(s.id, i) }
                                .padding(15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (isaretli) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    harf,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (isaretli) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                "  $secenek",
                                fontSize = 14.sp,
                                color = if (isaretli) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Alt sabit "Sonraki soru" / "Bitir" butonu — açık zemin üzerinde tam genişlik.
        if (quiz.sorular.isNotEmpty()) {
            Button(
                onClick = { if (sonSoru) viewModel.bitir() else soruIndex++ },
                enabled = !viewModel.calisiyor,
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                contentPadding = PaddingValues(vertical = 16.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                if (viewModel.calisiyor) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        if (sonSoru) "Bitir" else "Sonraki soru",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
            }
        }
    }
}
