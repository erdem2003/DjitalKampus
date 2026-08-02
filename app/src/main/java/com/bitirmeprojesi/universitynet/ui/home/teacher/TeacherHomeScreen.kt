package com.bitirmeprojesi.universitynet.ui.home.teacher

import androidx.compose.runtime.Composable
import com.bitirmeprojesi.universitynet.ui.messages.MessagesScreen

/**
 * Öğretmen ana ekranı — şimdilik sohbet ("Sohbetlerim" oda listesi + sohbet).
 * İleride "Derslerim" + profil eklenip sohbet onların yanına alınabilir.
 */
@Composable
fun TeacherHomeScreen(onLoggedOut: () -> Unit) = MessagesScreen(onLoggedOut = onLoggedOut)
