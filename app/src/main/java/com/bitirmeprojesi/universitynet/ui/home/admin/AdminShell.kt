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
import androidx.compose.material3.Scaffold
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
import com.bitirmeprojesi.universitynet.ui.common.FloatingNavBar
import com.bitirmeprojesi.universitynet.ui.common.NavItem
import com.bitirmeprojesi.universitynet.ui.home.HomeScreen
import com.bitirmeprojesi.universitynet.ui.home.admin.dersler.CoursesScreen
import com.bitirmeprojesi.universitynet.ui.home.admin.kullanicilar.UsersScreen
import com.bitirmeprojesi.universitynet.ui.home.admin.sistem.SystemScreen
import com.bitirmeprojesi.universitynet.ui.home.admin.yapi.YapiScreen
import com.bitirmeprojesi.universitynet.ui.market.MarketScreen

/** Bir bottom-bar sekmesi (rota + etiket + ikon). */
private data class AdminTab(val route: String, val label: String, val icon: ImageVector)

private val adminTabs = listOf(
    AdminTab("feed", "Akış", Icons.Outlined.Campaign),
    AdminTab("dashboard", "Pano", Icons.Outlined.SpaceDashboard),
    AdminTab("yapi", "Fakülteler", Icons.Outlined.AccountBalance),
    AdminTab("courses", "Dersler", Icons.AutoMirrored.Outlined.MenuBook),
    AdminTab("users", "Kullanıcılar", Icons.Outlined.Group),
    AdminTab("market", "Pazar", Icons.Outlined.Storefront),
    AdminTab("system", "Sistem", Icons.Outlined.MonitorHeart),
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
            val backStack by nav.currentBackStackEntryAsState()
            val current = backStack?.destination
            FloatingNavBar(
                adminTabs.map { tab ->
                    val selected = current?.hierarchy?.any { it.route == tab.route } == true
                    NavItem(tab.label, tab.icon, selected) {
                        nav.navigate(tab.route) {
                            // Sekmeler arası geçişte tek örnek + durum koru (yeniden yükleme yok).
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
            )
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "feed",
            modifier = Modifier.padding(padding),
        ) {
            composable("feed") { HomeScreen() }   // feed: duyuru/anket/etkinlik + "İçerik" (admin canPost)
            composable("dashboard") {
                // FEAT-FIGMA-C — Pano'daki "Hızlı erişim" satırları ilgili sekmeye atlar
                // (İndeksleme kuyruğu → Sistem, Şikâyet edilen ilanlar → Pazar, Numarası
                // atanmamış öğrenci → Kullanıcılar). Aynı NavController → sekme durumu korunur.
                AdminHomeScreen(
                    onLoggedOut = onLoggedOut,
                    onNavigateTab = { route ->
                        nav.navigate(route) { launchSingleTop = true }
                    },
                )
            }
            composable("yapi") { YapiScreen() }
            composable("courses") { CoursesScreen() }
            composable("users") { UsersScreen() }
            // Admin ilan veremez; şikâyet edilen ilanı detaydan kaldırır.
            composable("market") { MarketScreen() }
            // Sistem: asistan maliyeti + indeksleme kuyruğu + depolama (üç ayrı servisten).
            composable("system") { SystemScreen() }
        }
    }
}
