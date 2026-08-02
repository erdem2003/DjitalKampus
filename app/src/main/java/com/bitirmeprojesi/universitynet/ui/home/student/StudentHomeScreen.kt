package com.bitirmeprojesi.universitynet.ui.home.student

import androidx.compose.runtime.Composable

/**
 * Öğrenci ana ekranı — alt gezinme çubuklu kabuk (Ana Sayfa · Sohbetler · Arkadaşlarım · Derslerim · Ayarlar).
 */
@Composable
fun StudentHomeScreen(onLoggedOut: () -> Unit) = StudentShell(onLoggedOut = onLoggedOut)
