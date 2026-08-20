package com.bitirmeprojesi.universitynet.ui.settings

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
 */
@Composable
fun BildirimTercihleriScreen(
    onBack: () -> Unit,
    viewModel: BildirimTercihleriViewModel = hiltViewModel(),
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
            }
            Column(Modifier.weight(1f)) {
                Text("Bildirimler", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                     color = MaterialTheme.colorScheme.onBackground)
                Text("Hangi bildirimler telefonuna düşsün?", style = MaterialTheme.typography.bodySmall,
                     color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (viewModel.working) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }

        viewModel.error?.let { msg ->
            Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                 modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }

        if (viewModel.loading && viewModel.tercihler.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(viewModel.tercihler, key = { it.tur }) { t ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(t.etiket, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                    Switch(
                        checked = t.acik,
                        onCheckedChange = { viewModel.toggle(t.tur, it) },
                        enabled = !viewModel.working,
                    )
                }
            }
            item {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Kapattığın bildirimler telefonuna düşmez ama zil (bildirim) listesinde " +
                        "görünmeye devam eder — hiçbir şeyi kaçırmazsın.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Gelen aramalar kapatılamaz: kaçırılan bir arama telafi edilemez. " +
                        "Belirli bir sohbetin sesini kapatmak için sohbeti sessize al.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
