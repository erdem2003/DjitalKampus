package com.bitirmeprojesi.universitynet.ui.common

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** Alt bardaki tek sekme: etiket + ikon. */
data class BottomTab(val label: String, val icon: ImageVector)

// Marka indigo (seçili sekme) — Login/Pano ile aynı.
private val Brand = Color(0xFF6A5AE0)

/**
 * Ortak alt gezinme çubuğu (eski UniNet deseni): seçili sekme indigo, seçili olmayan gri,
 * gösterge (indicator) kapalı. Kabuk ekranlar bunu Scaffold.bottomBar'ına koyar; içeriği
 * kendileri when(selectedIndex) ile çizer.
 */
@Composable
fun AppBottomBar(
    tabs: List<BottomTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        tabs.forEachIndexed { index, tab ->
            NavigationBarItem(
                selected = selectedIndex == index,
                onClick = { onSelect(index) },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Brand,
                    selectedTextColor = Brand,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor = Color.Transparent,
                ),
            )
        }
    }
}
