package com.bitirmeprojesi.universitynet.ui.home.student

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PeopleAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.ui.common.AppBottomBar
import com.bitirmeprojesi.universitynet.ui.common.BottomTab
import com.bitirmeprojesi.universitynet.ui.courses.MyCoursesScreen
import com.bitirmeprojesi.universitynet.ui.courses.MyCoursesViewModel
import com.bitirmeprojesi.universitynet.ui.home.HomeScreen
import com.bitirmeprojesi.universitynet.ui.messages.MessagesScreen
import com.bitirmeprojesi.universitynet.ui.messages.MessagesViewModel
import com.bitirmeprojesi.universitynet.ui.messages.PeopleScreen
import com.bitirmeprojesi.universitynet.ui.market.MarketScreen
import com.bitirmeprojesi.universitynet.ui.settings.SettingsScreen

// Ana Sayfa · Sohbetler · Arkadaşlarım · Derslerim · Pazar · Ayarlar.
private val STUDENT_TABS = listOf(
    BottomTab("Ana Sayfa", Icons.Filled.Home),
    BottomTab("Sohbetler", Icons.AutoMirrored.Filled.Chat),
    BottomTab("Arkadaşlarım", Icons.Filled.PeopleAlt),
    BottomTab("Derslerim", Icons.AutoMirrored.Filled.MenuBook),
    BottomTab("Pazar", Icons.Filled.Storefront),
    BottomTab("Ayarlar", Icons.Filled.Settings),
)

/**
 * Öğrenci kabuğu — alt gezinme çubuğu (eski proje deseni). İçerik state (selectedIndex + when).
 * Sekmeler aynı NavBackStackEntry'de → Sohbetler ve Arkadaşlarım AYNI MessagesViewModel'i paylaşır
 * (kabukta bir kez alınır) → Arkadaşlarım'da açılan DM Sohbetler sekmesinde açılır.
 */
@Composable
fun StudentShell(onLoggedOut: () -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(0) }   // açılışta Ana Sayfa (feed)
    val messagesVm: MessagesViewModel = hiltViewModel()          // Sohbetler + Arkadaşlarım ortak

    // Sekmeler AYNI NavBackStackEntry'de olduğu için buradaki `hiltViewModel()` ile
    // MyCoursesScreen'inki AYNI örnektir (MessagesViewModel'de olduğu gibi).
    // Gerekçesi: "canlı ders başladı" bildirimine dokununca sekmeyi BURADAN çevirmek
    // gerekiyor — ekranın kendisi görünür değilken kendini öne getiremez.
    val coursesVm: MyCoursesViewModel = hiltViewModel()
    LaunchedEffect(coursesVm.bekleyenHedef) {
        if (coursesVm.bekleyenHedef != null) selected = 3
    }

    Scaffold(
        bottomBar = { AppBottomBar(STUDENT_TABS, selected) { selected = it } },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (selected) {
                0 -> HomeScreen()
                1 -> MessagesScreen(onLoggedOut = onLoggedOut, showLogout = false, viewModel = messagesVm)
                2 -> PeopleScreen("Arkadaşlarım", messagesVm) { selected = 1 }   // DM aç → Sohbetler'e geç
                3 -> MyCoursesScreen(viewModel = coursesVm, title = "Derslerim")
                4 -> MarketScreen(onSaticiyaMesaj = { satici ->
                        messagesVm.openDmWithId(satici) { selected = 1 }
                    })
                5 -> SettingsScreen(onLoggedOut)
            }
        }
    }
}
