package com.bitirmeprojesi.universitynet.ui.courses

// FEAT-B-MODERN — 2026-08-24: tasarım yönü C (koyu/floating) → B (Modern, açık) değişti.
// Figma "B · Haftalık Program" (node 62:43) tasarımına uyarlandı. Renkler yalnızca
// MaterialTheme.colorScheme.* ya da ui/theme/Color.kt token'larından (Brand/BrandDeep/
// BrandContainer/Teal/Coral) geliyor; yeni hex yok (dynamicColor KAPALI — marka her cihazda aynı).
// Eski TASARIM-C notları (C · 28:2) buradaki karşılıklarıyla güncellendi; ViewModel'e DOKUNULMADI.

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.data.network.dto.MyScheduleDto
import com.bitirmeprojesi.universitynet.ui.theme.Brand
import com.bitirmeprojesi.universitynet.ui.theme.BrandContainer
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep
import com.bitirmeprojesi.universitynet.ui.theme.Coral
import com.bitirmeprojesi.universitynet.ui.theme.Teal

/**
 * Haftalık ders programı — güne göre gruplanmış liste (bugün vurgulu).
 * Öğrenci kayıtlı derslerinin, öğretmen verdiği derslerin saatlerini görür.
 */
@Composable
fun WeeklyScheduleScreen(onBack: () -> Unit, viewModel: WeeklyScheduleViewModel = hiltViewModel()) {
    LaunchedEffect(Unit) { viewModel.load() }        // her açılışta taze program

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // FEAT-B-MODERN — üst blok artık düz BEYAZ zemin (Figma "B" gradyan kullanmıyor,
        // C'nin marka gradyanının aksine); geri + "diğer" ikonları başlığın ÜSTÜNDE ayrı bir
        // satırda, başlık bloğu (ad + alt metin) onun altında kendi satırında.
        Column(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(bottom = 16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Geri",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(26.dp),
                    )
                }
                // "⋯" — Figma'da yer alan sağ üst menü ikonu; bu ekranda bağlı bir aksiyon
                // yok (backend/ViewModel'e dokunulmadı) → görsel tutarlılık için dekoratif.
                IconButton(onClick = {}) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = "Diğer",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                Text(
                    "Haftalık Program",
                    style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = (-0.8).sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(2.dp))
                // NOT: "Bahar 2026" sabit metin — gerçek dönem verisi backend'de yok (dönem
                // kavramı henüz şemada yok, bkz. CURRENT_STATE "Blok 2"); yer tutucu.
                Text(
                    "Bahar 2026 · ${viewModel.slots.size} ders",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Box(Modifier.fillMaxSize()) {
            when {
                viewModel.isLoading && viewModel.slots.isEmpty() ->
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.Center))

                viewModel.errorMessage != null && viewModel.slots.isEmpty() ->
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(viewModel.errorMessage!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                    }

                viewModel.slots.isEmpty() ->
                    Column(
                        Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Programda ders yok.\nDerslerinin saatleri girildiğinde burada görünür.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // gunlere TÜM haftayı (Pzt..Paz) döndürüyor; ders yoksa gün başlığının
                    // altına BosGunSatiri gösteriliyor.
                    viewModel.gunlere.forEach { (gun, oturumlar) ->
                        item(key = "gun-$gun") { GunBasligi(gun, bugunMu = gun == viewModel.bugun) }
                        if (oturumlar.isEmpty()) {
                            item(key = "empty-$gun") { BosGunSatiri() }
                        } else {
                            oturumlar.forEach { s -> item(key = s.id) { OturumKarti(s, barRengi(gun)) } }
                        }
                    }
                }
            }
        }
    }
}

/** Gün başına döngüsel çubuk rengi (Brand/Teal/Coral) — Figma'da net bir eşleme yok, sabit döngü. */
private fun barRengi(gun: Int): Color = when (gun % 3) {
    0 -> Brand
    1 -> Teal
    else -> Coral
}

@Composable
private fun GunBasligi(gun: Int, bugunMu: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            gunKisa(gun).uppercase(),
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 0.8.sp,
            // FEAT-B-MODERN — bugün değilse çok soluk gri (Figma #B0B0BE): onSurfaceVariant'ın
            // sayfa zemini üstünde alpha ile açılmış hali (hardcoded hex yerine token+alpha).
            color = if (bugunMu) BrandDeep else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
        )
        if (bugunMu) {
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.clip(RoundedCornerShape(6.dp))
                    .background(BrandContainer)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    "BUGÜN",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = BrandDeep,
                )
            }
        }
    }
}

@Composable
private fun OturumKarti(s: MyScheduleDto, barRengi: Color) {
    Row(
        // IntrinsicSize.Min: solda tam-yükseklik renk çubuğu, sağdaki Column'un doğal
        // yüksekliğine göre boy alsın diye (fillMaxHeight tek başına sınırsız yükseklik ister).
        // FEAT-B-MODERN — Figma'daki yumuşak kart gölgesi (0px 6px 18px rgba(41,33,89,0.08));
        // aynı gölge rengi LoginScreen'deki kart gölgesiyle birebir (proje genelinde tek ton).
        Modifier.fillMaxWidth().height(IntrinsicSize.Min)
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(15.dp),
                ambientColor = Color(0x14292159),
                spotColor = Color(0x14292159),
            )
            .clip(RoundedCornerShape(15.dp))
            .background(MaterialTheme.colorScheme.surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Sol dikey renk çubuğu — gün bazlı döngüsel (barRengi)
        Box(Modifier.width(4.dp).fillMaxHeight().background(barRengi))
        Column(
            Modifier.weight(1f).padding(start = 14.dp, end = 16.dp, top = 13.dp, bottom = 13.dp),
        ) {
            Text(
                "${s.code} · ${s.name}",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            val altSatir = if (s.classroom.isNullOrBlank()) {
                "${saat(s.startTime)}–${saat(s.endTime)}"
            } else {
                "${saat(s.startTime)}–${saat(s.endTime)} · ${s.classroom}"
            }
            Text(altSatir, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** FEAT-B-MODERN — dersi olmayan gün satırı: ince kenarlıklı, çok soluk metinli boş kutu. */
@Composable
private fun BosGunSatiri() {
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            "Ders yok",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        )
    }
}
