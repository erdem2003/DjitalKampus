package com.bitirmeprojesi.universitynet.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Alt bardaki tek sekme: etiket + ikon. */
data class BottomTab(val label: String, val icon: ImageVector)

/** Alt gezinme çubuğundaki tek öğe — index tabanlı (AppBottomBar) ya da rota tabanlı (AdminShell) kullanım için ortak. */
data class NavItem(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit,
)

/**
 * FEAT-B-MODERN — düz beyaz alt gezinme çubuğu (B — Modern tasarım yönü, Figma "B · Ana Sayfa"
 * `16:2` altbar referansı). C'nin yüzen/floating pill çubuğunun yerini aldı: artık ekranın
 * tam altına oturan, üstten hafif gölgeli düz beyaz bir yüzey. Etiket HER ZAMAN görünür
 * (yalnız seçilide değil) — seçili sekme ikonun arkasında açık-lavanta pill + mor kalın etiket,
 * seçili olmayan gri ikon+etiket.
 */
@Composable
fun FloatingNavBar(items: List<NavItem>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 22.dp, start = 4.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item -> NavBarItem(item) }
        }
    }
}

@Composable
private fun NavBarItem(item: NavItem) {
    val interaction = remember { MutableInteractionSource() }
    val tint = if (item.selected) MaterialTheme.colorScheme.primary else Color(0xFFA8A8B6)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = item.onClick,
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = if (item.selected) {
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 18.dp, vertical = 6.dp)
            } else {
                Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(item.icon, contentDescription = item.label, tint = tint, modifier = Modifier.size(23.dp))
        }
        Text(
            item.label,
            color = tint,
            fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Normal,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

/**
 * Ortak alt gezinme çubuğu — index tabanlı (StudentShell/TeacherShell'in `when(selected)` deseni).
 * Görsel biçim [FloatingNavBar]'dan gelir; burada yalnız BottomTab→NavItem çevrimi var.
 */
@Composable
fun AppBottomBar(
    tabs: List<BottomTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    FloatingNavBar(
        tabs.mapIndexed { index, tab ->
            NavItem(tab.label, tab.icon, selectedIndex == index) { onSelect(index) }
        },
    )
}
