package com.bitirmeprojesi.universitynet.ui.home.teacher

import androidx.compose.runtime.Composable

/**
 * Öğretmen ana ekranı — alt gezinme çubuklu kabuk (Ana Sayfa · Sohbetler · Rehber · Verdiğim Dersler · Ayarlar).
 */
@Composable
fun TeacherHomeScreen(onLoggedOut: () -> Unit) = TeacherShell(onLoggedOut = onLoggedOut)
