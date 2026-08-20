package com.bitirmeprojesi.universitynet.ui.home.admin

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.bitirmeprojesi.universitynet.ui.home.HomeScreen
import com.bitirmeprojesi.universitynet.ui.home.admin.dersler.DerslerScreen
import com.bitirmeprojesi.universitynet.ui.home.admin.kullanicilar.KullanicilarScreen
import com.bitirmeprojesi.universitynet.ui.home.admin.sistem.SistemScreen
import com.bitirmeprojesi.universitynet.ui.home.admin.yapi.YapiScreen
import com.bitirmeprojesi.universitynet.ui.market.MarketScreen

/** Bir bottom-bar sekmesi (rota + etiket + ikon). */
private data class AdminTab(val route: String, val label: String, val icon: ImageVector)

private val adminTabs = listOf(
    AdminTab("akis", "Akış", Icons.Outlined.Campaign),
    AdminTab("pano", "Pano", Icons.Outlined.SpaceDashboard),
    AdminTab("yapi", "Fakülteler", Icons.Outlined.AccountBalance),
    AdminTab("dersler", "Dersler", Icons.AutoMirrored.Outlined.MenuBook),
    AdminTab("kullanicilar", "Kullanıcılar", Icons.Outlined.Group),
    AdminTab("pazar", "Pazar", Icons.Outlined.Storefront),
    AdminTab("sistem", "Sistem", Icons.Outlined.MonitorHeart),
)

/**
 * Admin panelinin kabuğu: alt gezinme çubuğu + iç NavHost (7 sekme).
 * Her sekme kendi ekranı. onLoggedOut Pano'daki çıkış → dış navigasyona (login) taşınır.
 */
@Composable
fun AdminShell(onLoggedOut: () -> Unit) {
    val nav = rememberNavController()
    Scaffold(
        bottomBar = {
            NavigationBar {
                val backStack by nav.currentBackStackEntryAsState()
                val current = backStack?.destination
                adminTabs.forEach { tab ->
                    val selected = current?.hierarchy?.any { it.route == tab.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            nav.navigate(tab.route) {
                                // Sekmeler arası geçişte tek örnek + durum koru (yeniden yükleme yok).
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "akis",
            modifier = Modifier.padding(padding),
        ) {
            composable("akis") { HomeScreen() }   // feed: duyuru/anket/etkinlik + "İçerik" (admin canPost)
            composable("pano") { AdminHomeScreen(onLoggedOut = onLoggedOut) }
            composable("yapi") { YapiScreen() }
            composable("dersler") { DerslerScreen() }
            composable("kullanicilar") { KullanicilarScreen() }
            // Admin ilan veremez; şikâyet edilen ilanı detaydan kaldırır.
            composable("pazar") { MarketScreen() }
            // Sistem: asistan maliyeti + indeksleme kuyruğu + depolama (üç ayrı servisten).
            composable("sistem") { SistemScreen() }
        }
    }
}
