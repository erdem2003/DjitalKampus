package com.bitirmeprojesi.universitynet.ui.home.admin.sistem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.data.network.dto.IndexJobDto
import com.bitirmeprojesi.universitynet.data.network.dto.ServisDurumu
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminCoral
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminIndigo
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminTeal
import com.bitirmeprojesi.universitynet.ui.home.admin.common.PanelTopBar
import java.time.Duration
import java.time.OffsetDateTime

/**
 * Admin "Sistem" sekmesi — dört alt sekmede işletim panosu.
 *
 * Panonun amacı rakam göstermek değil, **görünmez arızayı görünür kılmak**: outbox relay'i
 * durduğunda, bir indeksleme işi DLQ'ya düştüğünde ya da webhook worker'ı öldüğünde hiçbir
 * uç hata vermez, `/health` yeşil kalır. Buradaki kartlar tam olarak o sessiz durumları
 * gösteriyor; bir kısmı da tek düğmeyle düzeltiliyor (yeniden indeksleme).
 */
@Composable
fun SistemScreen(viewModel: SistemViewModel = hiltViewModel()) {
    Column(Modifier.fillMaxSize()) {
        PanelTopBar(
            title = "Sistem",
            subtitle = "Servisler · maliyet · indeks · veri",
            actions = {
                if (viewModel.loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else IconButton(onClick = viewModel::refresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Yenile")
                }
            },
        )

        // Sekmeler KAYDIRILABİLİR: dört başlık dar ekranda kesilirdi.
        ScrollableTabRow(selectedTabIndex = viewModel.sekme.ordinal, edgePadding = 12.dp) {
            SekmeBasligi(viewModel, SistemSekmesi.SERVISLER, "Servisler", viewModel.dusukServis)
            SekmeBasligi(viewModel, SistemSekmesi.ASISTAN, "Asistan", 0)
            SekmeBasligi(viewModel, SistemSekmesi.INDEKS, "İndeks", viewModel.failedJobs)
            SekmeBasligi(viewModel, SistemSekmesi.VERI, "Veri", 0)
        }

        // Aksiyon geri bildirimi + hata bandı (kart içeriğini karartmadan).
        (viewModel.mesaj ?: viewModel.error)?.let { metin ->
            val hata = viewModel.error != null
            Surface(
                color = if (hata) MaterialTheme.colorScheme.errorContainer
                        else AdminTeal.copy(alpha = 0.15f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(metin, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
                         color = if (hata) MaterialTheme.colorScheme.onErrorContainer
                                 else MaterialTheme.colorScheme.onSurface)
                    TextButton(onClick = viewModel::clearMessage) { Text("Kapat") }
                }
            }
        }

        when (viewModel.sekme) {
            SistemSekmesi.SERVISLER -> ServislerSekmesi(viewModel)
            SistemSekmesi.ASISTAN -> AsistanSekmesi(viewModel)
            SistemSekmesi.INDEKS -> IndeksSekmesi(viewModel)
            SistemSekmesi.VERI -> VeriSekmesi(viewModel)
        }
    }
}

@Composable
private fun SekmeBasligi(viewModel: SistemViewModel, hedef: SistemSekmesi, etiket: String, rozet: Int) {
    Tab(
        selected = viewModel.sekme == hedef,
        onClick = { viewModel.selectTab(hedef) },
        text = { Text(if (rozet > 0) "$etiket ($rozet)" else etiket) },
    )
}

// ── 1) Servisler: sağlık + olay akışı ────────────────────────────────────────
@Composable
private fun ServislerSekmesi(viewModel: SistemViewModel) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(
                "Her servisin kendi /health + /ready ucundan okunur; olay akışı satırı " +
                    "outbox'ta bekleyen kayıtları gösterir.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (viewModel.servisler.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
        items(viewModel.servisler, key = { it.servis }) { s -> ServisSatiri(s) }
    }
}

@Composable
private fun ServisSatiri(s: ServisDurumu) {
    val yesil = Color(0xFF2E7D32)
    val renk = if (s.ayakta) yesil else MaterialTheme.colorScheme.error
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(renk))
            Spacer(Modifier.width(10.dp))
            Text(s.etiket, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                 color = MaterialTheme.colorScheme.onSurface)
            Text(if (s.ayakta) "ayakta" else "ULAŞILAMIYOR", style = MaterialTheme.typography.labelSmall,
                 color = renk, fontWeight = if (s.ayakta) FontWeight.Normal else FontWeight.Bold)
        }
        s.ready?.let { r ->
            Text(
                buildList {
                    add(if (r.db) "DB ✓" else "DB ✗")
                    add(if (r.redis) "Redis ✓" else "Redis ✗")
                    r.minio?.let { add(if (it) "MinIO ✓" else "MinIO ✗") }
                    r.fcm?.let { add(if (it) "FCM ✓" else "FCM ✗") }
                }.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = if (r.ready) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.error,
            )
        }
        // Olay akışı: bekleyen sayısı DEĞİL, en eskisinin YAŞI asıl sinyal.
        s.ops?.outbox?.let { o ->
            val yas = yasDakika(o.enEskiBekleyen)
            val takildi = yas != null && yas >= 2
            Text(
                if (o.bekleyen == 0) "Olay akışı: bekleyen yok · ${o.yayinlanan} yayınlandı"
                else "Olay akışı: ${o.bekleyen} bekliyor" +
                    (yas?.let { " · en eskisi $it dk" } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = if (takildi) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (takildi) {
                Text("Relay takılmış olabilir — olaylar tüketicilere ulaşmıyor.",
                     style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

// ── 2) Asistan: maliyet + günlük grafik + araç dağılımı ─────────────────────
@Composable
private fun AsistanSekmesi(viewModel: SistemViewModel) {
    val u = viewModel.usage
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (u == null) {
            item { BosDurum(viewModel.loading, "Asistan verisi yüklenemedi.") }
            return@LazyColumn
        }
        item {
            Kart(Icons.Outlined.Payments, AdminIndigo, "Asistan maliyeti",
                 "Son ${u.gunSayisi} gün · ${u.model}") {
                Text("$${"%.2f".format(u.maliyetUsd)}", fontSize = 30.sp, fontWeight = FontWeight.Bold,
                     color = MaterialTheme.colorScheme.onSurface)
                Text("${u.istek} istek · ${u.kullanici} kullanıcı", style = MaterialTheme.typography.bodySmall,
                     color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Girdi ${bin(u.promptTokens)} · Çıktı ${bin(u.completionTokens)} token",
                     style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Text("${u.fiyatlandirma} · yalnız sohbet tokenı sayılır (alt sınır)",
                     style = MaterialTheme.typography.labelSmall, color = AdminCoral)
            }
        }
        if (u.gunler.isNotEmpty()) {
            item {
                Kart(Icons.Outlined.Insights, AdminTeal, "Günlük kullanım",
                     "En pahalı gün: ${enPahali(u)}") {
                    // Basit bar grafiği: harici kütüphane YOK (tek grafik için bağımlılık
                    // eklemek maliyetli). En yüksek güne göre oranlanmış çubuklar.
                    val enYuksek = u.gunler.maxOf { it.maliyetUsd }.coerceAtLeast(0.0001)
                    Row(Modifier.fillMaxWidth().height(90.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        u.gunler.take(21).reversed().forEach { g ->
                            Box(
                                Modifier.weight(1f)
                                    .fillMaxHeight((g.maliyetUsd / enYuksek).toFloat().coerceIn(0.03f, 1f))
                                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                    .background(AdminTeal),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Son ${minOf(u.gunler.size, 21)} gün (eski → yeni)",
                         style = MaterialTheme.typography.labelSmall,
                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (u.araclar.isNotEmpty()) {
            item {
                Kart(Icons.Outlined.Build, AdminIndigo, "Araç kullanımı",
                     "Asistan hangi aracı kaç kez çağırdı") {
                    val enCok = u.araclar.maxOf { it.adet }.coerceAtLeast(1)
                    u.araclar.forEach { a ->
                        Column(Modifier.padding(vertical = 3.dp)) {
                            Row {
                                Text(a.arac, style = MaterialTheme.typography.bodySmall,
                                     modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                                Text("${a.adet}", style = MaterialTheme.typography.bodySmall,
                                     color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            LinearProgressIndicator(
                                progress = { a.adet.toFloat() / enCok },
                                color = AdminIndigo,
                                modifier = Modifier.fillMaxWidth().height(3.dp),
                            )
                        }
                    }
                }
            }
        }
        if (u.enCokKullananlar.isNotEmpty()) {
            item {
                Kart(Icons.Outlined.Payments, AdminCoral, "En çok kullananlar", "Kişi başına maliyet") {
                    u.enCokKullananlar.take(8).forEach { k ->
                        SatirIkili(viewModel.nameFor(k.userId),
                                   "$${"%.2f".format(k.maliyetUsd)} · ${k.istek} istek")
                    }
                }
            }
        }
    }
}

// ── 3) İndeks: kuyruk + sağlık + aksiyonlar ─────────────────────────────────
@Composable
private fun IndeksSekmesi(viewModel: SistemViewModel) {
    val j = viewModel.jobs
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (j == null) {
            item { BosDurum(viewModel.loading, "İndeksleme verisi yüklenemedi.") }
            return@LazyColumn
        }

        // Durum sayaçları
        item {
            Kart(
                if (viewModel.failedJobs > 0) Icons.Outlined.ErrorOutline else Icons.Outlined.Insights,
                if (viewModel.failedJobs > 0) MaterialTheme.colorScheme.error else AdminTeal,
                "İndeksleme kuyruğu", "Materyal ve ders özetleri",
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    listOf("pending" to "Bekleyen", "running" to "Çalışan",
                           "done" to "Tamam", "failed" to "Başarısız").forEach { (k, etiket) ->
                        Column {
                            Text("${j.sayaclar[k] ?: 0}", fontWeight = FontWeight.Bold, fontSize = 18.sp,
                                 color = if (k == "failed" && viewModel.failedJobs > 0)
                                     MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                            Text(etiket, style = MaterialTheme.typography.labelSmall,
                                 color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // İndeks sağlığı + bayat uyarısı
        j.indeks?.let { ix ->
            item {
                Kart(Icons.Outlined.Insights, AdminIndigo, "İndeks sağlığı",
                     "Asistanın arayabildiği içerik") {
                    Text("${ix.materyal} materyal · ${ix.dersOzeti} ders özeti · ${ix.parca} parça",
                         color = MaterialTheme.colorScheme.onSurface)
                    Text("Gömme modeli: ${ix.guncelModel}", style = MaterialTheme.typography.bodySmall,
                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ix.sonIndeks?.let {
                        Text("Son indeksleme: ${it.take(16).replace('T', ' ')}",
                             style = MaterialTheme.typography.labelSmall,
                             color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (ix.bayat > 0) {
                        Spacer(Modifier.height(8.dp))
                        // Bayat kayıt hata VERMEZ, sessizce yanlış sonuç verir — o yüzden
                        // uyarı metni "ne olur" diye açıkça yazıyor.
                        Text("${ix.bayat} kayıt eski gömme modeliyle indekslenmiş — arama " +
                             "sonuçları sessizce yanlış olabilir.",
                             style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = { viewModel.reindex(null) }, enabled = !viewModel.loading) {
                            Text("Bayatları yeniden indeksle")
                        }
                    }
                }
            }
        }

        // Bekleyen / çalışan işler — kullanıcının asıl istediği liste
        val bekleyenler = j.isler.filter { it.status == "pending" || it.status == "running" }
        item {
            Text(if (bekleyenler.isEmpty()) "Kuyrukta bekleyen belge yok."
                 else "Kuyruktaki belgeler (${bekleyenler.size})",
                 fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        }
        items(bekleyenler, key = { it.id }) { is_ -> KuyrukSatiri(is_, viewModel) }

        val hatalilar = j.isler.filter { it.status == "failed" }
        if (hatalilar.isNotEmpty()) {
            item {
                Text("Başarısız (${hatalilar.size})", fontWeight = FontWeight.SemiBold,
                     color = MaterialTheme.colorScheme.error)
            }
            items(hatalilar, key = { "f-" + it.id }) { is_ -> KuyrukSatiri(is_, viewModel) }
        }
    }
}

@Composable
private fun KuyrukSatiri(job: IndexJobDto, viewModel: SistemViewModel) {
    val hatali = job.status == "failed"
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(job.baslik ?: if (job.tur == "ders_ozeti") "Ders özeti" else "Materyal",
                 fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                 color = MaterialTheme.colorScheme.onSurface)
            Text(durumTr(job.status), style = MaterialTheme.typography.labelSmall,
                 color = if (hatali) MaterialTheme.colorScheme.error else AdminTeal)
        }
        // Ders adı academic'ten çözülüyor (assistant ders adını bilmiyor — bounded context).
        Text("${if (job.tur == "ders_ozeti") "Ders özeti" else "Materyal"} · " +
             viewModel.courseFor(job.courseId),
             style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(buildList {
            add("deneme ${job.attempts}/${job.maxAttempts}")
            job.lockedBy?.let { add("kilit: $it") }
            job.nextAttemptAt?.takeIf { job.status == "pending" }?.let {
                add("sıradaki: ${it.substring(11, 16)}")
            }
        }.joinToString(" · "),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        job.lastError?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
        if (hatali && job.materialId != null) {
            TextButton(onClick = { viewModel.reindex(job.materialId) }, enabled = !viewModel.loading) {
                Text("Yeniden dene")
            }
        }
    }
}

// ── 4) Veri: depolama + bildirim + canlı ders ───────────────────────────────
@Composable
private fun VeriSekmesi(viewModel: SistemViewModel) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Depolama
        item {
            val s = viewModel.storage
            Kart(Icons.Outlined.Storage, AdminCoral, "Depolama",
                 if (s == null) "Yüklenemedi" else "${s.dosya} dosya") {
                if (s == null) return@Kart
                Text(boyut(s.bayt), fontSize = 28.sp, fontWeight = FontWeight.Bold,
                     color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(8.dp))
                s.turlereGore.forEach { r ->
                    Column(Modifier.padding(vertical = 3.dp)) {
                        Row {
                            Text(turTr(r.grup), style = MaterialTheme.typography.bodySmall,
                                 modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                            Text("${boyut(r.bayt)} · ${r.dosya}", style = MaterialTheme.typography.bodySmall,
                                 color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        LinearProgressIndicator(
                            progress = { if (s.bayt > 0) (r.bayt.toFloat() / s.bayt) else 0f },
                            color = AdminCoral, modifier = Modifier.fillMaxWidth().height(3.dp),
                        )
                    }
                }
                if (s.gunlukBuyume.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    val son7 = s.gunlukBuyume.take(7)
                    Text("Son 7 günde ${boyut(son7.sumOf { it.bayt })} eklendi " +
                         "(${son7.sumOf { it.dosya }} dosya)",
                         style = MaterialTheme.typography.bodySmall,
                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (s.enBuyuk.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("En büyük dosyalar", fontWeight = FontWeight.SemiBold,
                         style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    s.enBuyuk.take(5).forEach { d ->
                        SatirIkili(
                            (d.originalName ?: turTr(d.kind)) + " · " + viewModel.nameFor(d.ownerId),
                            boyut(d.sizeBytes),
                        )
                    }
                }
            }
        }

        // Bildirim sağlığı
        item {
            val n = viewModel.notifStats
            Kart(Icons.Outlined.NotificationsActive, AdminTeal, "Bildirim sağlığı",
                 if (n == null) "Yüklenemedi" else "Son ${n.gunSayisi} gün") {
                if (n == null) return@Kart
                Text("${n.toplam} bildirim · ${n.aliciSayisi} kişi", fontWeight = FontWeight.Bold,
                     fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface)
                Text("${n.okunmamis} okunmamış", style = MaterialTheme.typography.bodySmall,
                     color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                // Sistemin en sessiz arızası: cihaz kaydı olmayan kullanıcıya push
                // "başarıyla atlanıyor" ve kimse fark etmiyordu.
                Text("Push alabilen: ${n.cihaz.kullanici} kullanıcı · ${n.cihaz.token} cihaz",
                     fontWeight = FontWeight.SemiBold,
                     color = if (n.cihaz.kullanici == 0) MaterialTheme.colorScheme.error
                             else MaterialTheme.colorScheme.onSurface)
                if (n.turlereGore.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    n.turlereGore.take(6).forEach { t ->
                        SatirIkili(turAdi(t.tur), "${t.adet} · ${t.okunmamis} okunmamış")
                    }
                }
                if (n.kapatilanTurler.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Kapatılan türler", fontWeight = FontWeight.SemiBold,
                         style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    n.kapatilanTurler.forEach { k -> SatirIkili(turAdi(k.tur), "${k.kapatan} kişi kapattı") }
                }
            }
        }

        // Canlı ders sağlığı
        item {
            val m = viewModel.meetingStats
            val sorunlu = (m?.webhook?.islenmemis ?: 0) > 0 || (m?.basarisizIsler?.size ?: 0) > 0
            Kart(if (sorunlu) Icons.Outlined.ErrorOutline else Icons.Outlined.Videocam,
                 if (sorunlu) MaterialTheme.colorScheme.error else AdminIndigo,
                 "Canlı ders", if (m == null) "Yüklenemedi" else "${m.dersToplam} ders") {
                if (m == null) return@Kart
                Text("${m.kayit} kayıt · ${boyut(m.kayitBayt)} · ${sure(m.kayitSureMs)}",
                     color = MaterialTheme.colorScheme.onSurface)
                Text("Özet: ${m.ozetYayinlanan} yayında · ${m.ozetTaslak} taslak",
                     style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (m.dersAcik > 0) {
                    Text("${m.dersAcik} ders hâlâ açık görünüyor",
                         style = MaterialTheme.typography.bodySmall, color = AdminCoral)
                }
                if (m.webhook.islenmemis > 0) {
                    Spacer(Modifier.height(6.dp))
                    // Webhook durursa yoklama ve kayıtlar hiç işlenmez ama hiçbir uç hata vermez.
                    Text("${m.webhook.islenmemis} işlenmemiş LiveKit olayı" +
                         (m.webhook.hatali.takeIf { it > 0 }?.let { " ($it hatalı)" } ?: ""),
                         style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (m.basarisizIsler.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Başarısız işler", fontWeight = FontWeight.SemiBold,
                         style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                    m.basarisizIsler.forEach { b ->
                        Column(Modifier.padding(vertical = 3.dp)) {
                            Text("${isTuru(b.tur)} · ${b.attempts}/${b.maxAttempts} deneme",
                                 style = MaterialTheme.typography.bodySmall,
                                 color = MaterialTheme.colorScheme.onSurface)
                            b.lastError?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall,
                                     color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        item {
            Kart(Icons.Outlined.Insights, AdminIndigo, "Ayrıntılı metrikler", "Grafana panosu") {
                // Bilinçli olarak LİNK DEĞİL: Grafana kampüs ağında ve telefondan açılabilir
                // bir adresi yok; tıklanabilir yapmak "çalışmayan düğme" olurdu.
                Text("İstek/sn · p95 · 5xx · olay akışı · WebSocket sayıları için:",
                     style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("http://<sunucu>:3000  (uninet panosu)", fontWeight = FontWeight.SemiBold,
                     color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

// ── Ortak parçalar ──────────────────────────────────────────────────────────
@Composable
private fun BosDurum(yukleniyor: Boolean, metin: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        if (yukleniyor) CircularProgressIndicator()
        else Text(metin, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Kart(
    icon: ImageVector,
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
            Spacer(Modifier.width(12.dp))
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
             color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        Text(sag, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** ISO zaman → kaç dakika önce (sunucu UTC, telefon yerel → OffsetDateTime ile karşılaştır). */
private fun yasDakika(iso: String?): Long? = iso?.let {
    runCatching { Duration.between(OffsetDateTime.parse(it), OffsetDateTime.now()).toMinutes() }.getOrNull()
}

private fun enPahali(u: com.bitirmeprojesi.universitynet.data.network.dto.AdminUsageDto): String {
    val g = u.gunler.maxByOrNull { it.maliyetUsd } ?: return "—"
    return "${g.gun} ($${"%.2f".format(g.maliyetUsd)})"
}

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

private fun sure(ms: Long): String {
    val dakika = ms / 60_000
    return if (dakika >= 60) "%d sa %d dk".format(dakika / 60, dakika % 60) else "$dakika dk"
}

private fun turTr(kind: String): String = when (kind) {
    "image" -> "Görsel"; "video" -> "Video"; "audio" -> "Ses"; "file" -> "Belge"
    else -> kind
}

private fun durumTr(status: String): String = when (status) {
    "pending" -> "bekliyor"; "running" -> "çalışıyor"; "done" -> "tamam"; "failed" -> "başarısız"
    else -> status
}

private fun isTuru(tur: String): String = when (tur) {
    "transcribe" -> "Transkript"; "summarize" -> "Özet"
    else -> tur
}

private fun turAdi(tur: String): String = when (tur) {
    "feed.published" -> "Duyuru/anket/etkinlik"
    "assignment.created" -> "Ödev"
    "material.created" -> "Materyal"
    "attendance.risk" -> "Devamsızlık uyarısı"
    "meeting.started" -> "Canlı ders"
    "meeting.summarized" -> "Ders özeti"
    "message.sent" -> "Mesaj"
    "call.started" -> "Arama"
    else -> tur
}
