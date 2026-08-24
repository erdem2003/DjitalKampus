package com.bitirmeprojesi.universitynet.ui.home.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.data.network.dto.AdminUsageDayDto
import com.bitirmeprojesi.universitynet.data.network.dto.AdminUsageDto
import com.bitirmeprojesi.universitynet.data.network.dto.StorageDto
import com.bitirmeprojesi.universitynet.domain.model.AdminStats
import com.bitirmeprojesi.universitynet.ui.theme.Brand
import com.bitirmeprojesi.universitynet.ui.theme.BrandContainer
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep
import java.util.Locale

/**
 * Pano sekmesi (Figma "B · Admin Pano") — academic /stats + DÖRT AYRI servisten toplanan
 * işletim özeti (asistan maliyeti, indeksleme kuyruğu, depolama, şikâyet, numarasız öğrenci).
 *
 * FEAT-B-MODERN — Figma mockup'ında görünen "Aktif kullanıcı" (canlı bağlı kullanıcı) ve
 * "Bugünkü mesaj" (günlük mesaj sayısı) kartları BİLEREK YOK: backend'de bu ikisi için hiçbir
 * uç bulunmuyor (ne bir "online sayısı" ucu ne de mesaj sayacı) ve görev tanımı yeni backend
 * ucu icat etmeyi yasaklıyor. Yerlerine gerçekten var olan academic sayaçları (toplam kullanıcı,
 * öğrenci kaydı) + depolama kartı kondu — dörtlü ızgaranın görsel dili (renkli nokta + büyük
 * sayı + etiket) korunarak.
 *
 * Bottom bar dıştaki AdminShell'de; bu ekran yalnız sekme içeriğidir.
 */
@Composable
fun AdminHomeScreen(
    onLoggedOut: () -> Unit,
    onNavigateTab: (String) -> Unit = {},   // Hızlı erişim satırları → ilgili AdminShell sekmesi
    viewModel: AdminHomeViewModel = hiltViewModel(),
) {
    // Sekmeye her girişte taze sayımlar (başka sekmede ders/kullanıcı eklendiyse anında yansısın).
    LaunchedEffect(Unit) { viewModel.loadStats() }

    // FEAT-B-MODERN — Figma (64:287): başlık artık tam genişlikte köşegen gradyan blok, alttaki
    // içerik ise yatay boşluklu. İkisi tek `padding(horizontal=16.dp)` altındayken gradyan kenardan
    // kenara uzanamıyordu → dış Column boşluksuz, iç Column içeriği kendi boşluğunu taşıyor.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        Header(
            userName = viewModel.userName,
            onLogout = { viewModel.logout(onLoggedOut) },
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            when {
                viewModel.isLoading && viewModel.stats == null -> LoadingState()
                viewModel.errorMessage != null && viewModel.stats == null ->
                    ErrorState(message = viewModel.errorMessage!!, onRetry = viewModel::loadStats)
                viewModel.stats != null -> PanoContent(viewModel, onNavigateTab)
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

// ── Başlık ───────────────────────────────────────────────────────────────────
@Composable
private fun Header(userName: String, onLogout: () -> Unit) {   // Yenile yok: sekmeye girişte otomatik
    // FEAT-B-MODERN — Figma: düz zemin yerine köşegen Brand→BrandDeep gradyan blok, yalnız alt
    // köşeler yuvarlak (radius 30) — HomeScreen'deki `HomeHeader` gradyan deseninin aynısı.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
            .background(Brush.linearGradient(listOf(Brand, BrandDeep)))
            .height(130.dp)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Pano",
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
            Text(
                "Sistem geneli · canlı",
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.78f),
            )
        }
        IconButton(onClick = onLogout) {
            Icon(
                Icons.AutoMirrored.Filled.ExitToApp,
                contentDescription = "Çıkış yap",
                tint = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

// ── Veri panosu ────────────────────────────────────────────────────────────
@Composable
private fun PanoContent(viewModel: AdminHomeViewModel, onNavigateTab: (String) -> Unit) {
    val stats = viewModel.stats ?: return

    Spacer(Modifier.height(16.dp))
    IstatistikIzgarasi(stats, viewModel.storage)

    Spacer(Modifier.height(20.dp))
    AsistanMaliyetKarti(viewModel.usage)

    Spacer(Modifier.height(24.dp))
    HizliErisimBasligi()
    Spacer(Modifier.height(10.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val indeks = viewModel.indexJobs
        HizliErisimSatiri(
            baslik = "İndeksleme kuyruğu",
            altMetin = indeks?.let {
                val hata = it.sayaclar["failed"] ?: 0
                val materyal = it.indeks?.materyal ?: 0
                val parca = it.indeks?.parca ?: 0
                "$hata hata · $materyal materyal · $parca parça"
            } ?: "—",
            aksan = MaterialTheme.colorScheme.secondary,
            onClick = { onNavigateTab("system") },
        )
        HizliErisimSatiri(
            baslik = "Şikâyet edilen ilanlar",
            altMetin = viewModel.sikayetSayisi?.let { "$it bekliyor" } ?: "—",
            aksan = MaterialTheme.colorScheme.tertiary,
            onClick = { onNavigateTab("market") },
        )
        HizliErisimSatiri(
            baslik = "Numarası atanmamış öğrenci",
            altMetin = viewModel.numarasizOgrenci?.let { "$it öğrenci" } ?: "—",
            aksan = MaterialTheme.colorScheme.error,
            onClick = { onNavigateTab("users") },
        )
    }
}

// ── 2×2 istatistik ızgarası ──────────────────────────────────────────────────
@Composable
private fun IstatistikIzgarasi(stats: AdminStats, storage: StorageDto?) {
    val toplamKullanici = stats.registeredStudents + stats.registeredTeachers
    val depolamaGb = storage?.let { it.bayt / 1_073_741_824.0 }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            PanoIstatistikKarti(
                Modifier.weight(1f),
                deger = toplamKullanici.toString(),
                etiket = "Toplam kullanıcı",
                nokta = MaterialTheme.colorScheme.secondary,
            )
            PanoIstatistikKarti(
                Modifier.weight(1f),
                deger = stats.courses.toString(),
                etiket = "Toplam ders",
                altNot = "${stats.faculties} fakülte",
                nokta = MaterialTheme.colorScheme.primary,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            PanoIstatistikKarti(
                Modifier.weight(1f),
                deger = stats.enrollments.toString(),
                etiket = "Öğrenci kaydı",
                nokta = MaterialTheme.colorScheme.tertiary,
            )
            PanoIstatistikKarti(
                Modifier.weight(1f),
                deger = depolamaGb?.let { String.format(Locale("tr"), "%.1f GB", it) } ?: "—",
                etiket = "Depolama",
                altNot = storage?.let { "${it.dosya} dosya" },
                nokta = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun PanoIstatistikKarti(
    modifier: Modifier,
    deger: String,
    etiket: String,
    nokta: Color,
    altNot: String? = null,
) {
    // FEAT-B-MODERN — Figma: kenarlıklı kart yerine beyaz zemin + yumuşak gölge
    // (0px 6px 18px rgba(41,33,89,0.08) ≈ Color(0x14292159)) — proje genelindeki gölge deseni
    // (bkz. NotificationsScreen/WeeklyScheduleScreen), `border`/Card elevation kaldırıldı.
    Column(
        modifier = modifier
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(16.dp),
                ambientColor = Color(0x14292159),
                spotColor = Color(0x14292159),
            )
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .background(nokta, RoundedCornerShape(50)),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = deger,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = etiket,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (altNot != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = altNot,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

// ── Asistan maliyeti (30 gün) ─────────────────────────────────────────────────
@Composable
private fun AsistanMaliyetKarti(usage: AdminUsageDto?) {
    // FEAT-B-MODERN — kenarlıktan gölgeye (aynı desen, radius 18).
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = Color(0x14292159),
                spotColor = Color(0x14292159),
            )
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Asistan maliyeti (30 gün)",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = usage?.let { String.format(Locale("tr"), "$%.2f", it.maliyetUsd) } ?: "—",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        Spacer(Modifier.height(14.dp))
        if (usage != null && usage.gunler.isNotEmpty()) {
            MaliyetCubukGrafigi(usage.gunler)
        } else {
            Text(
                "Maliyet verisi henüz yok.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Yatay çubuk grafik: her gün bir çubuk, en pahalı gün tam renkte vurgulanır. */
@Composable
private fun MaliyetCubukGrafigi(gunler: List<AdminUsageDayDto>) {
    val enYuksek = gunler.maxOf { it.maliyetUsd }.coerceAtLeast(0.0001)
    Row(
        modifier = Modifier.fillMaxWidth().height(56.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        gunler.forEach { gun ->
            val oran = (gun.maliyetUsd / enYuksek).coerceIn(0.04, 1.0)
            val enPahali = gun.maliyetUsd == enYuksek
            // FEAT-B-MODERN — pasif/aktif çubuk ayrımı artık gerçek marka token'larıyla
            // (Brand dolu / BrandContainer soluk), alpha kısaltması yerine.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(oran.toFloat())
                    .width(4.dp)
                    .background(
                        color = if (enPahali) Brand else BrandContainer,
                        shape = RoundedCornerShape(2.dp),
                    ),
            )
        }
    }
}

// ── Hızlı erişim ─────────────────────────────────────────────────────────────
@Composable
private fun HizliErisimBasligi() {
    Text(
        text = "HIZLI ERİŞİM",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 1.sp,
    )
}

@Composable
private fun HizliErisimSatiri(baslik: String, altMetin: String, aksan: Color, onClick: () -> Unit) {
    // FEAT-B-MODERN — kenarlıksız beyaz kart + gölge (aynı desen, radius 15) yerine önceki
    // Card(elevation=0.dp); sol aksan çubuğu ve tıklama davranışı KORUNDU.
    Row(
        // IntrinsicSize.Min: sol aksan çubuğu satırın GERÇEK yüksekliğine (metin 1 ya da 2
        // satır sürsün fark etmez) `fillMaxHeight()` ile uzasın diye — sabit dp yerine
        // Row'un kendi içeriğine göre ölçülür.
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(15.dp),
                ambientColor = Color(0x14292159),
                spotColor = Color(0x14292159),
            )
            .clip(RoundedCornerShape(15.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(aksan),
        )
        Column(modifier = Modifier.weight(1f).padding(vertical = 12.dp, horizontal = 14.dp)) {
            Text(baslik, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(altMetin, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp),
        )
    }
}

// ── Durumlar ─────────────────────────────────────────────────────────────────
@Composable
private fun LoadingState() {
    Box(modifier = Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().height(240.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        ) { Text("Tekrar dene") }
    }
}
