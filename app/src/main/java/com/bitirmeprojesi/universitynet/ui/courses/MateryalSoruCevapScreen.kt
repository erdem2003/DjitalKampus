package com.bitirmeprojesi.universitynet.ui.courses

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.data.network.dto.KaynakDto

/**
 * Ders materyali hakkında soru-cevap ekranı (F27 RAG).
 *
 * Genel asistan sohbetinden ayıran şey KAYNAK ROZETLERİ: her cevabın altında "s. 12" gibi
 * rozetler var ve dokunulunca dokümandaki ilgili alıntı gösteriliyor. Bu, öğrencinin
 * cevabı doğrulayabilmesi için — ders çalışırken "asistan öyle dedi" yetmez, nereden
 * geldiğini görmesi gerekir.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MateryalSoruCevapScreen(
    baslik: String,
    onGeri: () -> Unit,
    materialId: String? = null,
    courseId: String? = null,
    viewModel: MateryalSoruCevapViewModel = hiltViewModel(),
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
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(baslik, maxLines = 1, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (courseId != null) "Ders materyalleri ve ders kayıtları"
                            else "Bu dokümana soru sor",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onGeri) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding()) {

            if (viewModel.mesajlar.isEmpty()) {
                Baslangic(dersKapsami = courseId != null, modifier = Modifier.weight(1f))
            } else {
                LazyColumn(
                    state = liste,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(viewModel.mesajlar) { m ->
                        Baloncuk(m) { acikKaynak = it }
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

            GirdiSatiri(viewModel)
        }
    }

    acikKaynak?.let { k ->
        AlertDialog(
            onDismissRequest = { acikKaynak = null },
            confirmButton = { TextButton(onClick = { acikKaynak = null }) { Text("Kapat") } },
            title = {
                Text(when {
                    k.tur == "ders_ozeti" -> k.dersTarihi?.let { "${gunAy(it)} tarihli ders" } ?: "Ders kaydı"
                    k.sayfa != null -> "Sayfa ${k.sayfa}"
                    else -> "Dokümandan"
                })
            },
            text = { Text(k.alinti, style = MaterialTheme.typography.bodyMedium) },
        )
    }
}

@Composable
private fun Baslangic(dersKapsami: Boolean, modifier: Modifier = Modifier) {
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

@Composable
private fun Baloncuk(m: MateryalMesaji, onKaynak: (KaynakDto) -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (m.benden) Alignment.End else Alignment.Start,
    ) {
        Box(
            Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (m.benden) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(m.metin, color = MaterialTheme.colorScheme.onSurface)
        }

        if (m.kaynaklar.isNotEmpty()) {
            Spacer(Modifier.size(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                m.kaynaklar.forEach { k ->
                    KaynakRozeti(k) { onKaynak(k) }
                }
            }
        }
    }
}

@Composable
private fun KaynakRozeti(k: KaynakDto, onTikla: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable(onClick = onTikla)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (k.tur == "ders_ozeti") Icons.Filled.Videocam else Icons.Filled.MenuBook,
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Spacer(Modifier.size(4.dp))
        Text(
            // Üç durum: ders kaydı → tarih · doküman → sayfa · sayfası olmayan biçim
            // (DOCX) → düz "Kaynak". "s. null" göstermek hatadan beter olurdu.
            when {
                k.tur == "ders_ozeti" -> k.dersTarihi?.let { "${gunAy(it)} dersi" } ?: "Ders kaydı"
                k.sayfa != null -> "s. ${k.sayfa}"
                else -> "Kaynak"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun GirdiSatiri(viewModel: MateryalSoruCevapViewModel) {
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = viewModel.girdi,
            onValueChange = viewModel::girdiDegisti,
            modifier = Modifier.weight(1f),
            placeholder = { Text("Sorunu yaz…") },
            shape = RoundedCornerShape(22.dp),
            maxLines = 4,
            enabled = !viewModel.yukleniyor,
        )
        Spacer(Modifier.size(8.dp))
        if (viewModel.yukleniyor) {
            // Buton yerine spinner: RAG cevabı arama + rerank + model demek, 3-8 sn sürebilir.
            CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
        } else {
            IconButton(
                onClick = viewModel::sor,
                enabled = viewModel.girdi.isNotBlank(),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send, contentDescription = "Gönder",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** ISO tarihten "12 Mart" üretir. Ekstra bağımlılık yok — substring tabanlı,
 *  projedeki diğer tarih yardımcılarıyla aynı kalıp. */
private fun gunAy(iso: String): String {
    val aylar = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
                       "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
    return runCatching {
        val gun = iso.substring(8, 10).trimStart('0')
        val ay = aylar[iso.substring(5, 7).toInt() - 1]
        "$gun $ay"
    }.getOrDefault("Ders kaydı")
}
