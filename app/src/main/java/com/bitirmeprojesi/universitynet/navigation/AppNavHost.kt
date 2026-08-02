package com.bitirmeprojesi.universitynet.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.bitirmeprojesi.universitynet.ui.auth.LoginScreen
import com.bitirmeprojesi.universitynet.ui.home.admin.AdminHomeScreen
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
 */
@Composable
fun AppNavHost(startViewModel: StartViewModel = hiltViewModel()) {
    val navController = rememberNavController()

    // Çıkışta login'e dön ve TÜM geri yığınını temizle (home'a geri dönülemesin).
    val toLogin: () -> Unit = {
        navController.navigate(Routes.LOGIN) {
            popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
            launchSingleTop = true
        }
    }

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
        composable(Routes.ADMIN_HOME) { AdminHomeScreen(onLoggedOut = toLogin) }
    }
}
