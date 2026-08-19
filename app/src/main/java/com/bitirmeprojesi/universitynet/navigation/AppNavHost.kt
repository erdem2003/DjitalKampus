package com.bitirmeprojesi.universitynet.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.bitirmeprojesi.universitynet.ui.auth.LoginScreen
import com.bitirmeprojesi.universitynet.ui.home.admin.AdminShell
import com.bitirmeprojesi.universitynet.ui.meeting.AramaKatmani
import com.bitirmeprojesi.universitynet.ui.meeting.aramaViewModel
import com.bitirmeprojesi.universitynet.ui.home.student.StudentHomeScreen
import com.bitirmeprojesi.universitynet.ui.home.teacher.TeacherHomeScreen

/** Rota adları tek yerde (yazım hatasına karşı). */
object Routes {
    const val LOGIN = "login"
    const val STUDENT_HOME = "student_home"
    const val TEACHER_HOME = "teacher_home"
    const val ADMIN_HOME = "admin_home"
}

/**
 * Backend rol değeri → hedef ana ekran rotası.
 * Tek yerde tutuyoruz → hem login başarısında hem ileride splash/auto-login'de aynısı kullanılır.
 */
fun homeRouteForRole(role: String): String = when (role) {
    "admin" -> Routes.ADMIN_HOME
    "teacher" -> Routes.TEACHER_HOME
    else -> Routes.STUDENT_HOME   // student (varsayılan)
}

/**
 * Uygulamanın navigasyon iskeleti. Başlangıç: login.
 * Login başarılı olunca role göre doğru Home'a gider ve login'i geri yığından siler.
 *
 * ÇAĞRI KATMANI NAVİGASYONUN ÜSTÜNDE (`Box`'ın İKİNCİ çocuğu): gelen arama hangi
 * sekmede olursak olalım ekranı kaplamalı, çağrı da küçültülüp altta uygulama
 * kullanılabilmeli. Ayrıntı ve bu tercihin bedelleri için bkz. [AramaKatmani].
 * SIRAYA DOKUNMA: geri tuşu üstünlüğü (`OnBackPressedDispatcher` LIFO) katmanın
 * NavHost'tan SONRA bileşilmesine dayanıyor.
 */
@Composable
fun AppNavHost(startViewModel: StartViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val arama = aramaViewModel()

    // Çıkışta login'e dön ve TÜM geri yığınını temizle (home'a geri dönülemesin).
    val toLogin: () -> Unit = {
        // ÇAĞRIYI AÇIKÇA KAPAT. `MeetingViewModel` artık Activity kapsamlı olduğu için
        // back-stack temizlenirken `onCleared()` ÇALIŞMIYOR: eskiden çıkış yapınca çağrı
        // kendiliğinden kapanırdı, şimdi kapanmaz. Bu satır olmadan kullanıcı arama
        // sırasında çıkış yapsa mikrofon açık kalır, "Arama sürüyor" bildirimi ekranda
        // durur ve bir sonraki kullanıcı giriş yaptığında çağrı hâlâ oradadır.
        arama.cikistaTemizle()
        navController.navigate(Routes.LOGIN) {
            popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
            launchSingleTop = true
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Auto-login: girişliyse doğrudan rolün home'u, değilse login.
        NavHost(navController = navController, startDestination = startViewModel.startRoute) {

            composable(Routes.LOGIN) {
                LoginScreen(
                    onLoggedIn = { role ->
                        navController.navigate(homeRouteForRole(role)) {
                            // Geri tuşu login'e dönmesin diye login'i yığından çıkar.
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.STUDENT_HOME) { StudentHomeScreen(onLoggedOut = toLogin) }
            composable(Routes.TEACHER_HOME) { TeacherHomeScreen(onLoggedOut = toLogin) }
            composable(Routes.ADMIN_HOME) { AdminShell(onLoggedOut = toLogin) }
        }

        // SIRA: NavHost'tan SONRA. Bkz. yukarıdaki KDoc.
        AramaKatmani()
    }
}
