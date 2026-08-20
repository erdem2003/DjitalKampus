package com.bitirmeprojesi.universitynet.ui.home.admin.sistem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.data.network.dto.IndexJobDto
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminCoral
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminIndigo
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminTeal
import com.bitirmeprojesi.universitynet.ui.home.admin.common.PanelTopBar
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SectionError

/**
 * Admin "Sistem" sekmesi (Blok 3.5): asistan maliyeti · indeksleme kuyruğu · depolama.
 *
 * Üç kart üç AYRI servisten besleniyor ve biri düşse diğerleri görünmeye devam ediyor —
 * panonun tamamının tek bir servise bağlı olmaması bilinçli (bkz. SistemViewModel).
 */
@Composable
fun SistemScreen(viewModel: SistemViewModel = hiltViewModel()) {
    LaunchedEffect(Unit) { viewModel.load() }   // sekmeye her girişte taze

    Column(Modifier.fillMaxSize()) {
        PanelTopBar(
            title = "Sistem",
            subtitle = "Maliyet · indeksleme · depolama",
            actions = {
                if (viewModel.loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else IconButton(onClick = viewModel::load) { Icon(Icons.Filled.Refresh, contentDescription = "Yenile") }
            },
        )

        viewModel.error?.let { msg ->
            SectionError(msg) { viewModel.load() }
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── Asistan maliyeti ────────────────────────────────────────────
            item {
                val u = viewModel.usage
                Kart(Icons.Outlined.Payments, AdminIndigo, "Asistan maliyeti",
                     if (u == null) "Yüklenemedi" else "Son ${u.gunSayisi} gün · ${u.model}") {
                    if (u == null) return@Kart
                    Text("$${"%.2f".format(u.maliyetUsd)}", fontSize = 30.sp, fontWeight = FontWeight.Bold,
                         color = MaterialTheme.colorScheme.onSurface)
                    Text("${u.istek} istek · ${u.kullanici} kullanıcı", style = MaterialTheme.typography.bodySmall,
                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text("Girdi ${bin(u.promptTokens)} · Çıktı ${bin(u.completionTokens)} token",
                         style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    // UYARI ekranda DURMALI: fiyat .env'den geliyor, değişirse rakam sessizce
                    // yanlışlanır. Ayrıca yalnız sohbet tokenı sayılıyor (gömme/rerank hariç).
                    Text("${u.fiyatlandirma} · yalnız sohbet tokenı sayılır (alt sınır)",
                         style = MaterialTheme.typography.labelSmall, color = AdminCoral)

                    if (u.enCokKullananlar.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("En çok kullananlar", fontWeight = FontWeight.SemiBold,
                             style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                        u.enCokKullananlar.take(5).forEach { k ->
                            SatirIkili(viewModel.nameFor(k.userId), "$${"%.2f".format(k.maliyetUsd)} · ${k.istek} istek")
                        }
                    }
                }
            }

            // ── İndeksleme kuyruğu (RAG DLQ) ────────────────────────────────
            item {
                val j = viewModel.jobs
                val failed = viewModel.failedJobs
                Kart(
                    if (failed > 0) Icons.Outlined.ErrorOutline else Icons.Outlined.Insights,
                    if (failed > 0) MaterialTheme.colorScheme.error else AdminTeal,
                    "Materyal indeksleme",
                    if (j == null) "Yüklenemedi" else "Asistanın arama indeksi",
                ) {
                    if (j == null) return@Kart
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        listOf("pending" to "Bekleyen", "running" to "Çalışan",
                               "done" to "Tamam", "failed" to "Başarısız").forEach { (k, etiket) ->
                            Column {
                                Text("${j.sayaclar[k] ?: 0}", fontWeight = FontWeight.Bold, fontSize = 18.sp,
                                     color = if (k == "failed" && failed > 0) MaterialTheme.colorScheme.error
                                             else MaterialTheme.colorScheme.onSurface)
                                Text(etiket, style = MaterialTheme.typography.labelSmall,
                                     color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    // Başarısız işler SESSİZCE birikiyordu; artık hatasıyla birlikte görünüyor.
                    val hatalilar = j.isler.filter { it.status == "failed" }
                    if (hatalilar.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        hatalilar.take(5).forEach { HataliIs(it) }
                    }
                }
            }

            // ── Depolama ────────────────────────────────────────────────────
            item {
                val s = viewModel.storage
                Kart(Icons.Outlined.Storage, AdminCoral, "Depolama",
                     if (s == null) "Yüklenemedi" else "${s.dosya} dosya") {
                    if (s == null) return@Kart
                    Text(boyut(s.bayt), fontSize = 30.sp, fontWeight = FontWeight.Bold,
                         color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(8.dp))
                    s.turlereGore.forEach { r ->
                        // Oran çubuğu toplam bayta göre — "yeri ne yiyor" tek bakışta.
                        Column(Modifier.padding(vertical = 3.dp)) {
                            Row {
                                Text(turTr(r.grup), style = MaterialTheme.typography.bodySmall,
                                     modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                                Text("${boyut(r.bayt)} · ${r.dosya}", style = MaterialTheme.typography.bodySmall,
                                     color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            LinearProgressIndicator(
                                progress = { if (s.bayt > 0) (r.bayt.toFloat() / s.bayt) else 0f },
                                color = AdminCoral,
                                modifier = Modifier.fillMaxWidth().height(3.dp),
                            )
                        }
                    }
                    if (s.enCokYukleyenler.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("En çok yükleyenler", fontWeight = FontWeight.SemiBold,
                             style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                        s.enCokYukleyenler.take(5).forEach { o ->
                            SatirIkili(viewModel.nameFor(o.ownerId), "${boyut(o.bayt)} · ${o.dosya} dosya")
                        }
                    }
                }
            }

            // ── Grafana ─────────────────────────────────────────────────────
            item {
                Kart(Icons.Outlined.Insights, AdminIndigo, "Ayrıntılı metrikler", "Grafana panosu") {
                    // Bilinçli olarak LİNK DEĞİL metin: Grafana kampüs ağında ve ClusterIP/port-forward
                    // arkasında; telefondan açılabilir bir adresi yok. Tıklanabilir yapmak "çalışmayan
                    // düğme" olurdu.
                    Text("İstek/sn · p95 · 5xx · olay akışı · WebSocket sayıları için:",
                         style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("http://<sunucu>:3000  (uninet panosu)", fontWeight = FontWeight.SemiBold,
                         color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun Kart(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    baslik: String,
    altBaslik: String,
    icerik: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.size(12.dp))
            Column {
                Text(baslik, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(altBaslik, style = MaterialTheme.typography.labelSmall,
                     color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(12.dp))
        icerik()
    }
}

@Composable
private fun SatirIkili(sol: String, sag: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(sol, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
             color = MaterialTheme.colorScheme.onSurface)
        Text(sag, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HataliIs(job: IndexJobDto) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(job.baslik ?: (if (job.tur == "ders_ozeti") "Ders özeti" else "Materyal"),
             style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
             color = MaterialTheme.colorScheme.onSurface)
        Text(job.lastError ?: "Bilinmeyen hata", style = MaterialTheme.typography.labelSmall,
             color = MaterialTheme.colorScheme.error)
        Text("${job.attempts}/${job.maxAttempts} deneme", style = MaterialTheme.typography.labelSmall,
             color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 1.234.567 bayt → "1,2 MB". Bin ayracı yerine kısaltma: kart dar, rakam okunur olmalı. */
private fun boyut(bayt: Long): String = when {
    bayt >= 1_073_741_824 -> "%.1f GB".format(bayt / 1_073_741_824.0)
    bayt >= 1_048_576 -> "%.1f MB".format(bayt / 1_048_576.0)
    bayt >= 1024 -> "%.0f KB".format(bayt / 1024.0)
    else -> "$bayt B"
}

private fun bin(sayi: Long): String = when {
    sayi >= 1_000_000 -> "%.1fM".format(sayi / 1_000_000.0)
    sayi >= 1_000 -> "%.1fK".format(sayi / 1_000.0)
    else -> "$sayi"
}

private fun turTr(kind: String): String = when (kind) {
    "image" -> "Görsel"
    "video" -> "Video"
    "audio" -> "Ses"
    "file" -> "Belge"
    else -> kind
}
