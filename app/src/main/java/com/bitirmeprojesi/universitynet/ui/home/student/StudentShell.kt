package com.bitirmeprojesi.universitynet.ui.home.student

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PeopleAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Groups2
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.bitirmeprojesi.universitynet.ui.common.AppBottomBar
import com.bitirmeprojesi.universitynet.ui.common.BottomTab
import com.bitirmeprojesi.universitynet.ui.common.TabPlaceholder
import com.bitirmeprojesi.universitynet.ui.messages.MessagesScreen

// Eski UniNet ile aynı 5 sekme: Ana Sayfa · Sohbetler · Arkadaşlarım · Derslerim · Ayarlar.
private val STUDENT_TABS = listOf(
    BottomTab("Ana Sayfa", Icons.Filled.Home),
    BottomTab("Sohbetler", Icons.AutoMirrored.Filled.Chat),
    BottomTab("Arkadaşlarım", Icons.Filled.PeopleAlt),
    BottomTab("Derslerim", Icons.AutoMirrored.Filled.MenuBook),
    BottomTab("Ayarlar", Icons.Filled.Settings),
)

/**
 * Öğrenci kabuğu — alt gezinme çubuğu (eski proje deseni). İçerik state (selectedIndex + when).
 * Sekmeler aynı NavBackStackEntry'de → içerideki ViewModel'ler (sohbet) sekme değişince korunur.
 * Şimdilik yalnız Sohbetler dolu; diğerleri yer tutucu (sonraki dilimlerde: Derslerim=/courses/my).
 */
@Composable
fun StudentShell(onLoggedOut: () -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(1) }   // açılışta Sohbetler

    Scaffold(
        bottomBar = { AppBottomBar(STUDENT_TABS, selected) { selected = it } },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (selected) {
                0 -> TabPlaceholder("Ana Sayfa", "Özet ve hızlı erişim yakında", Icons.Outlined.Home)
                1 -> MessagesScreen(onLoggedOut = onLoggedOut, showLogout = false)
                2 -> TabPlaceholder("Arkadaşlarım", "Arkadaş listesi yakında", Icons.Outlined.Groups2)
                3 -> TabPlaceholder("Derslerim", "Kayıtlı derslerin yakında", Icons.AutoMirrored.Outlined.MenuBook)
                4 -> AyarlarScreen(onLoggedOut)
            }
        }
    }
}
