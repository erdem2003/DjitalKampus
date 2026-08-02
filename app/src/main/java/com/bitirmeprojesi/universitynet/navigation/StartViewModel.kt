package com.bitirmeprojesi.universitynet.navigation

import androidx.lifecycle.ViewModel
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * Açılış (auto-login) kararı: daha önce giriş yapıldıysa doğrudan rolün home'u, yoksa login.
 *
 * Senkron (SharedPreferences) → anında karar, splash/flicker yok.
 * NOT: Token'ın GEÇERLİLİĞİNİ ağdan doğrulamaz (basit auto-login). Home ekranları veri çekmeye
 * başlayınca token süresi/iptali proaktif refresh + 401 akışıyla zaten yönetilecek. İleride
 * istersek me() ile doğrulayan gerçek bir Splash ekranına yükseltiriz.
 */
@HiltViewModel
class StartViewModel @Inject constructor(
    repo: AuthRepository,
) : ViewModel() {

    val startRoute: String = run {
        val role = repo.currentRole()
        if (repo.isLoggedIn() && role != null) homeRouteForRole(role) else Routes.LOGIN
    }
}
