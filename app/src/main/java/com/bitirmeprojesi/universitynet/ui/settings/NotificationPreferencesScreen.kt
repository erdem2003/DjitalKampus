package com.bitirmeprojesi.universitynet.ui.settings

// FEAT-B-MODERN — 2026-08-24: tasarım yönü C (koyu/floating) → B (Modern, açık) değişti.
// Figma "B · Bildirim Tercihleri" (node 83:2) tasarımına uyarlandı. Eski FEAT-FIGMA-C rozet
// (yuvarlak ikon + renk) kaldırıldı — B tasarımında satır yalnız tür adı + Switch'ten oluşuyor,
// açıklama satırı da yok (sunucu DTO'sunda `PreferenceDto` zaten yalnız tur/etiket/acik taşıyor,
// olmayan bir açıklama alanı İCAT EDİLMEDİ). Renkler yalnızca MaterialTheme.colorScheme.* ya da
// ui/theme/Color.kt token'larından (dynamicColor KAPALI — marka her cihazda aynı). ViewModel'e
// DOKUNULMADI.

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel

/**
 * Ayarlar → Bildirimler (Blok 4.4).
 *
 * Kullanıcı hangi türde PUSH almak istediğini seçer. Ekranın en önemli cümlesi altta duran
 * not: **kapatılan tür yalnız telefonu titretmez, zil listesine yine düşer.** Bu ayrım
 * sunucuda da böyle uygulanıyor (kalıcı `notifications` satırı herkese yazılır) — kullanıcı
 * "bildirim kapattım, demek ki hiçbir şeyi kaçırmayacağım... ya da göremeyeceğim" diye
 * yanlış bir varsayıma kapılmasın.
 *
 * Tür listesi ve Türkçe etiketler SUNUCUDAN geliyor: yeni bir bildirim türü eklendiğinde
 * bu ekran uygulama güncellenmeden büyür.
 *
 * FEAT-B-MODERN — Figma "B · Bildirim Tercihleri" (83:2): başlık altına özet tek satır +
 * satır kartları (yuvarlak köşe, yumuşak gölge, yalnız tür adı + Switch) + en altta ince
 * kenarlıklı "gelen aramalar" bilgi kutusu. İki sabit ürün-kararı metni (kapatılan bildirim
 * zil listesinde kalır / gelen arama kapatılamaz) AYNEN korundu, yalnız Figma'nın iki ayrı
 * yerleşimine (başlık altı özet + alt bilgi kutusu) dağıtıldı.
 */
@Composable
fun NotificationPreferencesScreen(
    onBack: () -> Unit,
    viewModel: NotificationPreferencesViewModel = hiltViewModel(),
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // FEAT-B-MODERN — üst satır: yalnız geri ok (+ working göstergesi sağda, Figma'da
        // yok ama ViewModel'in eşzamanlı işlem sinyalini görünmez bırakmamak için korundu).
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Geri",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
            if (viewModel.working) {
                CircularProgressIndicator(
                    Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // FEAT-B-MODERN — başlık + özet: "Kapattığın bildirim zil listesinde görünmeye devam
        // eder." sabit ürün kararının Figma'daki kısa hâli (eski uzun metnin aynı anlamı).
        Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
            Text(
                "Bildirim Tercihleri",
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.6).sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Kapattığın bildirim zil listesinde görünmeye devam eder.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        viewModel.error?.let { msg ->
            Text(
                msg,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }

        if (viewModel.loading && viewModel.tercihler.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(viewModel.tercihler, key = { it.tur }) { t ->
                // FEAT-B-MODERN — Figma satır kartı: yalnız tür adı (etiket sunucudan) + Switch.
                // Açıklama satırı yok — PreferenceDto'da böyle bir alan hiç yok, uydurulmadı.
                Row(
                    Modifier.fillMaxWidth()
                        .shadow(
                            elevation = 4.dp,
                            shape = RoundedCornerShape(15.dp),
                            ambientColor = Color(0x0F292159),
                            spotColor = Color(0x0F292159),
                        )
                        .clip(RoundedCornerShape(15.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        t.etiket,
                        modifier = Modifier.weight(1f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(
                        checked = t.acik,
                        onCheckedChange = { viewModel.toggle(t.tur, it) },
                        enabled = !viewModel.working,
                        colors = SwitchDefaults.colors(
                            // açık = mor dolu
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = MaterialTheme.colorScheme.primary,
                            // kapalı = gri
                            uncheckedThumbColor = MaterialTheme.colorScheme.surface,
                            uncheckedTrackColor = MaterialTheme.colorScheme.outlineVariant,
                            uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                        ),
                    )
                }
            }
            item {
                Spacer(Modifier.height(4.dp))
                // FEAT-B-MODERN — "gelen aramalar kapatılamaz" sabit ürün kararı, ince
                // kenarlıklı bilgi kutusuna taşındı (Figma: dolu zemin yok, yalnız kenarlık).
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        "Gelen aramalar her zaman bildirilir, kapatılamaz.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
