package com.bitirmeprojesi.universitynet.ui.courses

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.R
import com.bitirmeprojesi.universitynet.data.network.dto.KaynakDto

/**
 * Ders materyali hakkında soru-cevap ekranı (F27 RAG).
 *
 * Genel asistan sohbetinden ayıran şey KAYNAK ROZETLERİ: her cevabın altında "s. 12" gibi
 * rozetler var ve dokunulunca dokümandaki ilgili alıntı gösteriliyor. Bu, öğrencinin
 * cevabı doğrulayabilmesi için — ders çalışırken "asistan öyle dedi" yetmez, nereden
 * geldiğini görmesi gerekir.
 *
 * FEAT-B-MODERN — 2026-08-24: tasarım yönü C (koyu) → B (Modern, açık) değişti. Görünüm
 * Figma "B · Materyal Soru-Cevap" (node 68:68) tasarımına baştan uyarlandı — üst bar artık
 * düz beyaz zemin + Rehber maskotlu yuvarlak avatar rozeti, kullanıcı baloncuğu dolu mor,
 * kaynak rozeti açık-teal hap. ViewModel'e dokunulmadı, yalnız sunum katmanı değişti.
 * Eski TASARIM-C (node 40:101) notları burada güncellendi.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaterialQnaScreen(
    baslik: String,
    onGeri: () -> Unit,
    materialId: String? = null,
    courseId: String? = null,
    viewModel: MaterialQnaViewModel = hiltViewModel(),
) {
    LaunchedEffect(materialId, courseId) { viewModel.baslat(materialId, courseId) }
    BackHandler(onBack = onGeri)

    var acikKaynak by remember { mutableStateOf<KaynakDto?>(null) }
    val liste = rememberLazyListState()

    // Yeni mesaj gelince en alta kay — yoksa cevap ekranın dışında kalır ve kullanıcı
    // "cevap gelmedi" sanır.
    LaunchedEffect(viewModel.mesajlar.size) {
        if (viewModel.mesajlar.isNotEmpty()) liste.animateScrollToItem(viewModel.mesajlar.lastIndex)
    }

    Scaffold(
        topBar = { QnaTopBar(baslik = baslik, dersKapsami = courseId != null, onGeri = onGeri) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding()) {

            // FEAT-B-MODERN — materyal rozeti: yalnız tek bir dokümana soru soruluyorsa
            // (ders geneli/arşiv sohbetinde değil) hangi dosyanın konuşulduğunu hatırlatır.
            if (courseId == null && materialId != null) {
                MaterialBadge(dosyaAdi = baslik)
            }

            if (viewModel.mesajlar.isEmpty()) {
                StartState(dersKapsami = courseId != null, modifier = Modifier.weight(1f))
            } else {
                LazyColumn(
                    state = liste,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(viewModel.mesajlar) { m ->
                        Bubble(m) { acikKaynak = it }
                    }
                }
            }

            viewModel.hata?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            InputRow(viewModel)
        }
    }

    acikKaynak?.let { k ->
        AlertDialog(
            onDismissRequest = { acikKaynak = null },
            confirmButton = { TextButton(onClick = { acikKaynak = null }) { Text("Kapat") } },
            title = {
                Text(when {
                    k.tur == "ders_ozeti" -> k.dersTarihi?.let { "${dayMonth(it)} tarihli ders" } ?: "Ders kaydı"
                    k.sayfa != null -> "Sayfa ${k.sayfa}"
                    else -> "Dokümandan"
                })
            },
            text = { Text(k.alinti, style = MaterialTheme.typography.bodyMedium) },
        )
    }
}

// FEAT-B-MODERN — Figma "B" üst barı: düz beyaz zemin (C'nin marka gradyanının aksine),
// geri oku + Rehber maskotlu 32dp yuvarlak avatar rozeti + iki satırlı başlık. Başlık
// SABİT "Materyal Sorucusu" (Figma'daki genel etiket); gerçek materyal/ders adı alt
// satırda. Alt satırda Figma "ders kodu" da gösteriyor (ör. "· CS101") ama backend'den bu
// ekrana yalnız ders adı/id'si geliyor, kodu yok — bilinçli sapma: ders koduna yer
// AÇILMADI, ViewModel'e yeni bir çağrı eklemek bu turun kapsamı dışında.
@Composable
private fun QnaTopBar(baslik: String, dersKapsami: Boolean, onGeri: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onGeri) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Geri",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.size(4.dp))
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            // Rehber maskotu — projenin genel asistan karakteri, avatar rozetinin içinde.
            Image(
                painter = painterResource(id = R.drawable.mascot_rehber),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        }
        Spacer(Modifier.size(10.dp))
        Column {
            Text(
                "Materyal Sorucusu",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                if (dersKapsami) "Ders arşivi · $baslik" else baslik,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

// FEAT-B-MODERN — üst bar altında, mesaj listesinden önce: hangi dosyaya soru sorulduğunu
// gösteren ince rozet (rounded-13dp beyaz yüzey + kenarlık + mor-kenarlıklı belge ikonu).
@Composable
private fun MaterialBadge(dosyaAdi: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(13.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(6.dp))
                .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Description,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.size(8.dp))
        Text(
            dosyaAdi,
            maxLines = 1,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StartState(dersKapsami: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                if (dersKapsami) Icons.Filled.Videocam else Icons.Filled.MenuBook,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.size(12.dp))
            Text(
                if (dersKapsami) "Bu ders hakkında soru sor" else "Bu materyal hakkında soru sor",
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.size(4.dp))
            Text(
                if (dersKapsami)
                    "Cevaplar dersin materyallerinden ve hocanın onayladığı\nders kayıtlarından üretilir."
                else
                    "Cevaplar yalnızca bu dokümandan üretilir ve\nhangi sayfada geçtiği gösterilir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// FEAT-B-MODERN — baloncuk köşeleri Figma'daki gibi ASİMETRİK: konuşan tarafa bakan köşe
// küçük (6dp), diğer üçü büyük (18dp). Kullanıcı baloncuğu artık DOLU MOR zemin + beyaz
// metin (Figma "B"); AI baloncuğu beyaz zemin + ince kenarlık (C'deki lavanta konteyner
// kaldırıldı — B'de kullanıcı tarafı marka rengini taşıyor, AI tarafı nötr kalıyor).
@Composable
private fun Bubble(m: MaterialMessage, onKaynak: (KaynakDto) -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (m.benden) Alignment.End else Alignment.Start,
    ) {
        val sekil = if (m.benden) {
            RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 6.dp)
        } else {
            RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 18.dp)
        }
        Box(
            Modifier
                .widthIn(max = 270.dp)
                .clip(sekil)
                .then(
                    if (!m.benden) {
                        Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, sekil)
                    } else Modifier
                )
                .background(
                    if (m.benden) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surface
                )
                .padding(horizontal = 15.dp, vertical = 12.dp),
        ) {
            Text(
                m.metin,
                fontSize = 14.sp,
                color = if (m.benden) Color.White
                        else MaterialTheme.colorScheme.onSurface,
            )
        }

        if (m.kaynaklar.isNotEmpty()) {
            Spacer(Modifier.size(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                m.kaynaklar.forEach { k ->
                    SourceBadge(k) { onKaynak(k) }
                }
            }
        }
    }
}

// FEAT-B-MODERN — açık-teal hap rozet (secondaryContainer = TealContainer, Figma'daki
// #EFF8F6'nın karşılığı olan marka tonu) + küçük nokta + "Kaynak: …" metni. Figma metni
// "Kaynak: sayfa {N}, \"{başlık}\"" biçiminde ama sunucu kaynak başına doküman başlığı
// DÖNDÜRMÜYOR (KaynakDto'da böyle bir alan yok) — bilinçli sapma: başlık kısmı atlandı,
// "Kaynak: sayfa N" / "Kaynak: {tarih} dersi" biçimi korundu.
@Composable
private fun SourceBadge(k: KaynakDto, onTikla: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable(onClick = onTikla)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondary)
        )
        Spacer(Modifier.size(6.dp))
        Text(
            // Üç durum: ders kaydı → tarih · doküman → sayfa · sayfası olmayan biçim
            // (DOCX) → düz "Kaynak". "s. null" göstermek hatadan beter olurdu.
            when {
                k.tur == "ders_ozeti" -> k.dersTarihi?.let { "Kaynak: ${dayMonth(it)} dersi" } ?: "Kaynak: ders kaydı"
                k.sayfa != null -> "Kaynak: sayfa ${k.sayfa}"
                else -> "Kaynak"
            },
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

@Composable
private fun InputRow(viewModel: MaterialQnaViewModel) {
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // FEAT-B-MODERN — tam kapsül giriş kutusu (rounded-24dp), beyaz zemin + ince kenarlık.
        OutlinedTextField(
            value = viewModel.girdi,
            onValueChange = viewModel::girdiDegisti,
            modifier = Modifier.weight(1f),
            placeholder = {
                Text(
                    "Materyal hakkında sor…",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
            ),
            maxLines = 4,
            enabled = !viewModel.yukleniyor,
        )
        Spacer(Modifier.size(8.dp))
        // FEAT-B-MODERN — gönder butonu kare-yuvarlak (17dp köşe) + Brand→Teal gradyan
        // (Figma "linear-gradient(37deg, #6A5AE0 21%, #12A594 69%)" — aynı iki marka
        // tokenından, hardcoded hex yok). Yükleniyorken aynı kutunun içinde beyaz spinner
        // gösterilir (buton mantığı KORUNDU, yalnız görünüm gradyan kutuya çevrildi).
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(
                    Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (viewModel.yukleniyor) {
                // Buton yerine spinner: RAG cevabı arama + rerank + model demek, 3-8 sn sürebilir.
                CircularProgressIndicator(
                    Modifier.size(22.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
            } else {
                IconButton(
                    onClick = viewModel::sor,
                    enabled = viewModel.girdi.isNotBlank(),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send, contentDescription = "Gönder",
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

/** ISO tarihten "12 Mart" üretir. Ekstra bağımlılık yok — substring tabanlı,
 *  projedeki diğer tarih yardımcılarıyla aynı kalıp. */
private fun dayMonth(iso: String): String {
    val aylar = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
                       "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
    return runCatching {
        val gun = iso.substring(8, 10).trimStart('0')
        val ay = aylar[iso.substring(5, 7).toInt() - 1]
        "$gun $ay"
    }.getOrDefault("Ders kaydı")
}
