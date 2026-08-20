package com.bitirmeprojesi.universitynet.ui.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.bitirmeprojesi.universitynet.di.NetworkModule
import java.io.File

private val Brand = Color(0xFF6A5AE0)

/** Ayarlar — yuvarlak profil fotoğrafı (değiştir + büyüt) + ad/rol + çıkış. Öğrenci/öğretmen ortak. */
@Composable
fun AyarlarScreen(onLoggedOut: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    // Bildirim tercihleri Ayarlar'ın ALT ekranı (ayrı sekme değil): kabuklar `when(selected)`
    // ile çalışıyor, iç NavHost yok → alt ekran yerel state + BackHandler ile açılıyor
    // (ders detayı / grup üyeleri ekranlarındaki desenin aynısı).
    var bildirimlerAcik by remember { mutableStateOf(false) }
    if (bildirimlerAcik) {
        BackHandler { bildirimlerAcik = false }
        BildirimTercihleriScreen(onBack = { bildirimlerAcik = false })
        return
    }

    val context = LocalContext.current
    var sourceMenu by remember { mutableStateOf(false) }   // Galeri/Kamera menüsü
    var viewerOpen by remember { mutableStateOf(false) }   // avatarı orta pencerede aç
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    // Sekmeye her girişte taze: admin bölümünü değiştirdiyse / avatar başka cihazdan güncellendiyse.
    LaunchedEffect(Unit) { viewModel.refresh() }

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.changeAvatar(uri)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) cameraUri?.let { viewModel.changeAvatar(it) }
    }

    // Öğretmende form uzuyor (özgeçmiş + ofis bilgisi) → ekran kaydırılabilir olmalı.
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Ayarlar", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(20.dp))

        // ── Profil fotoğrafı (yuvarlak) + kamera rozeti ──
        Box(Modifier.align(Alignment.CenterHorizontally)) {
            // Avatar dairesi (varsa görsel → dokununca büyür; yoksa baş harf).
            Box(
                Modifier
                    .size(104.dp)
                    .clip(CircleShape)
                    .background(Brand.copy(alpha = 0.14f))
                    .clickable(enabled = viewModel.avatarMediaId != null) { viewerOpen = true },
                contentAlignment = Alignment.Center,
            ) {
                val mediaId = viewModel.avatarMediaId
                if (mediaId != null) {
                    AsyncImage(
                        model = NetworkModule.mediaRawUrl(mediaId),
                        contentDescription = "Profil fotoğrafı",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(viewModel.name.take(1).uppercase().ifBlank { "?" }, color = Brand, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                }
                if (viewModel.uploading) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                    }
                }
            }
            // Kamera rozeti (sağ alt) → Galeri/Kamera menüsü.
            Box(Modifier.align(Alignment.BottomEnd)) {
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(Brand).clickable(enabled = !viewModel.uploading) { sourceMenu = true },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.PhotoCamera, contentDescription = "Fotoğrafı değiştir", tint = Color.White, modifier = Modifier.size(18.dp)) }
                DropdownMenu(expanded = sourceMenu, onDismissRequest = { sourceMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Galeriden seç") },
                        leadingIcon = { Icon(Icons.Filled.Photo, null, tint = Brand) },
                        onClick = {
                            sourceMenu = false
                            galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Kamera") },
                        leadingIcon = { Icon(Icons.Filled.PhotoCamera, null, tint = Brand) },
                        onClick = {
                            sourceMenu = false
                            val u = createImageUri(context); cameraUri = u; cameraLauncher.launch(u)
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(viewModel.name.ifBlank { "Kullanıcı" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.align(Alignment.CenterHorizontally))
        Text(roleTr(viewModel.role), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally))

        viewModel.errorMessage?.let { msg ->
            Spacer(Modifier.height(8.dp))
            Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.CenterHorizontally))
        }

        // ── Öğretmen: hakkımda + ofis bilgisi (öğrenciler profil kartında görür) ──
        if (viewModel.role == "teacher") {
            Spacer(Modifier.height(24.dp))
            OgretmenProfilBolumu(viewModel)
        }

        Spacer(Modifier.height(24.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .clickable { bildirimlerAcik = true }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Notifications, contentDescription = null, tint = Brand)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Bildirimler", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text("Hangi bildirimler telefonuna düşsün?", style = MaterialTheme.typography.bodySmall,
                     color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null,
                 tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { viewModel.logout(onLoggedOut) },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
        ) {
            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text("Çıkış Yap", fontWeight = FontWeight.SemiBold)
        }
    }

    // Avatarı orta ölçekli pencerede aç (WhatsApp gibi) — dokununca kapanır.
    val mediaId = viewModel.avatarMediaId
    if (viewerOpen && mediaId != null) {
        Dialog(onDismissRequest = { viewerOpen = false }) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(Color.Black).clickable { viewerOpen = false },
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = NetworkModule.mediaRawUrl(mediaId),
                    contentDescription = "Profil fotoğrafı",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/**
 * Öğretmenin kendi hakkındaki bilgisi: ünvan, kısa özgeçmiş, ofis saati, oda.
 * Bunlar profil kartında HERKESE görünür — öğrenci "hocaya ne zaman/nerede uğrayabilirim"
 * sorusunu uygulamadan yanıtlasın diye. Bölümü admin atadığı için burada salt gösterim.
 * Boş bırakılan alan kaydedince TEMİZLENİR (backend'de boş string = sil).
 */
@Composable
private fun OgretmenProfilBolumu(viewModel: SettingsViewModel) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface).padding(16.dp),
    ) {
        Text("Hakkımda ve ofis bilgisi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
             color = MaterialTheme.colorScheme.onSurface)
        Text("Bu bilgiler profilinde herkese görünür.", style = MaterialTheme.typography.bodySmall,
             color = MaterialTheme.colorScheme.onSurfaceVariant)
        viewModel.teacherDepartment?.let {
            Spacer(Modifier.height(2.dp))
            Text("Bölüm: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = viewModel.title, onValueChange = viewModel::onTitleChange,
            label = { Text("Ünvan") }, placeholder = { Text("Dr. Öğr. Üyesi") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = viewModel.bio, onValueChange = viewModel::onBioChange,
            label = { Text("Hakkımda") }, placeholder = { Text("İlgi alanların, dersler, kısa özgeçmiş…") },
            minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = viewModel.officeHours, onValueChange = viewModel::onOfficeHoursChange,
            label = { Text("Ofis saatleri") }, placeholder = { Text("Salı 14:00-16:00, Perşembe 10:00-12:00") },
            leadingIcon = { Icon(Icons.Filled.Schedule, contentDescription = null, tint = Brand) },
            minLines = 1, maxLines = 3, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = viewModel.officeRoom, onValueChange = viewModel::onOfficeRoomChange,
            label = { Text("Ofis / oda") }, placeholder = { Text("A-312") },
            leadingIcon = { Icon(Icons.Filled.MeetingRoom, contentDescription = null, tint = Brand) },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(14.dp))
        Button(
            onClick = viewModel::saveTeacherProfile,
            enabled = !viewModel.savingProfile,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(46.dp),
        ) {
            if (viewModel.savingProfile) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            } else {
                Text(if (viewModel.profileSaved) "Kaydedildi ✓" else "Kaydet", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// Kamera için cache/camera altında geçici jpeg → FileProvider uri (TakePicture buraya yazar).
private fun createImageUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun roleTr(role: String): String = when (role) {
    "student" -> "Öğrenci"
    "teacher" -> "Öğretmen"
    "admin" -> "Admin"
    else -> role
}
