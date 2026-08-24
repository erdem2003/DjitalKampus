package com.bitirmeprojesi.universitynet.ui.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.bitirmeprojesi.universitynet.di.NetworkModule
import com.bitirmeprojesi.universitynet.ui.common.Avatar
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep
import java.io.File

// FEAT-B-MODERN — 2026-08-24: tasarım yönü C (koyu) → B (Modern, açık) değişti. Figma
// "B · Ayarlar" (node 78:2) birebir: beyaz gölgeli profil kartı (radius 22) + beyaz gölgeli
// liste satırları (radius 15, daha hafif gölge) + büyük harf/harf aralıklı bölüm başlıkları.
// SettingsViewModel'e DOKUNULMADI — yalnız bu dosya (UI) değişti. Renkler yalnızca
// MaterialTheme.colorScheme.* ya da ui/theme/Color.kt token'larından (dynamicColor KAPALI).

/** Ayarlar — yuvarlak profil fotoğrafı (değiştir + büyüt) + ad/rol + çıkış. Öğrenci/öğretmen ortak. */
@Composable
fun SettingsScreen(onLoggedOut: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    // Bildirim tercihleri Ayarlar'ın ALT ekranı (ayrı sekme değil): kabuklar `when(selected)`
    // ile çalışıyor, iç NavHost yok → alt ekran yerel state + BackHandler ile açılıyor
    // (ders detayı / grup üyeleri ekranlarındaki desenin aynısı).
    var bildirimlerAcik by remember { mutableStateOf(false) }
    if (bildirimlerAcik) {
        BackHandler { bildirimlerAcik = false }
        NotificationPreferencesScreen(onBack = { bildirimlerAcik = false })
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

    // FEAT-B-MODERN — düz açık zemin (eski C tasarımının sol-üst dekoratif radial gradyan
    // blob'u Figma "B" tasarımında YOK, kaldırıldı).
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Öğretmende form uzuyor (özgeçmiş + ofis bilgisi) → ekran kaydırılabilir olmalı.
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text(
                "Ayarlar",
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(20.dp))

            // ── HESAP ── (yalnız profil kartı; Figma'daki "Profil bilgilerim"/"Şifre değiştir"
            // satırları EKLENMEDİ — bu iki özelliğin ne backend ucu ne ekranı var, icat edilmiş
            // boş tıklama hedefi olmasın.)
            SettingsSectionTitle("HESAP")
            Spacer(Modifier.height(8.dp))

            ProfileCard(
                viewModel = viewModel,
                sourceMenuOpen = sourceMenu,
                onSourceMenuOpen = { sourceMenu = it },
                onAvatarClick = { viewerOpen = true },
                onGallery = { galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onCamera = {
                    val u = createImageUri(context); cameraUri = u; cameraLauncher.launch(u)
                },
            )

            // ── Öğretmen: hakkımda + ofis bilgisi (öğrenciler profil kartında görür) ──
            if (viewModel.role == "teacher") {
                Spacer(Modifier.height(12.dp))
                TeacherProfileSection(viewModel)
            }

            Spacer(Modifier.height(24.dp))
            SettingsSectionTitle("BİLDİRİM")
            Spacer(Modifier.height(8.dp))
            // FEAT-B-MODERN — bilinçli sapma: Figma alt başlığı "N tür açık" gösteriyor ama bu
            // sayı SettingsViewModel'de yok (görev tanımı bu değişkenin var olduğunu varsayıyordu,
            // taramada bulunamadı) — ViewModel'e DOKUNMA kuralı gereği uydurulmadı, mevcut açıklama
            // metni korundu.
            SettingsRow(
                icon = Icons.Outlined.Notifications,
                title = "Bildirim tercihleri",
                subtitle = "Hangi bildirimler telefonuna düşsün?",
                iconBackground = MaterialTheme.colorScheme.primaryContainer,
                iconTint = BrandDeep,
                onClick = { bildirimlerAcik = true },
            )

            Spacer(Modifier.height(24.dp))
            SettingsSectionTitle("HESAP İŞLEMLERİ")
            Spacer(Modifier.height(8.dp))
            SettingsRow(
                icon = Icons.AutoMirrored.Filled.ExitToApp,
                title = "Çıkış yap",
                iconBackground = MaterialTheme.colorScheme.errorContainer,
                iconTint = MaterialTheme.colorScheme.error,
                titleColor = MaterialTheme.colorScheme.error,
                showChevron = false,
                onClick = { viewModel.logout(onLoggedOut) },
            )

            Spacer(Modifier.height(12.dp))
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
 * FEAT-B-MODERN — profil kartı: beyaz zemin, radius 22, yumuşak gölge
 * (`rgba(41,33,89,0.08)` ≈ `Color(0x14292159)` — proje genelinde bu ambient/spot tonu
 * kullanılıyor, bkz. NotificationsScreen; marka rengi DEĞİL, renk sabiti ihlali sayılmaz).
 * 96dp yuvarlak avatar + sağ-altta kamera rozeti (Brand zemin, beyaz kenarlık) + ad + rol/bölüm.
 */
@Composable
private fun ProfileCard(
    viewModel: SettingsViewModel,
    sourceMenuOpen: Boolean,
    onSourceMenuOpen: (Boolean) -> Unit,
    onAvatarClick: () -> Unit,
    onGallery: () -> Unit,
    onCamera: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = Color(0x14292159),
                spotColor = Color(0x14292159),
            )
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // ── Profil fotoğrafı (yuvarlak) + kamera rozeti ──
        Box(Modifier.align(Alignment.CenterHorizontally)) {
            // Avatar dairesi (varsa görsel → dokununca büyür; yoksa baş harf).
            // Ortak bileşen: ui/common/Avatar.kt — sohbet/Keşfet ile aynı çizim, renk sabiti yok.
            Avatar(
                avatarMediaId = viewModel.avatarMediaId,
                name = viewModel.name,
                size = 96.dp,
                modifier = Modifier.clickable(enabled = viewModel.avatarMediaId != null) { onAvatarClick() },
            )
            if (viewModel.uploading) {
                Box(
                    Modifier.size(96.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
            }
            // Kamera rozeti (sağ alt, kart zeminiyle aynı renkte kenarlık) → Galeri/Kamera menüsü.
            Box(Modifier.align(Alignment.BottomEnd)) {
                Box(
                    Modifier.size(32.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        .clickable(enabled = !viewModel.uploading) { onSourceMenuOpen(true) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.PhotoCamera, contentDescription = "Fotoğrafı değiştir",
                        tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp),
                    )
                }
                DropdownMenu(expanded = sourceMenuOpen, onDismissRequest = { onSourceMenuOpen(false) }) {
                    DropdownMenuItem(
                        text = { Text("Galeriden seç") },
                        leadingIcon = { Icon(Icons.Filled.Photo, null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = { onSourceMenuOpen(false); onGallery() },
                    )
                    DropdownMenuItem(
                        text = { Text("Kamera") },
                        leadingIcon = { Icon(Icons.Filled.PhotoCamera, null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = { onSourceMenuOpen(false); onCamera() },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            viewModel.name.ifBlank { "Kullanıcı" },
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Rol + (öğretmende) bölüm — ViewModel'de öğrenci için bölüm/sınıf alanı YOK,
        // uydurulmadı: yalnız var olan `role`/`teacherDepartment` state'i kullanılıyor.
        val altBaslik = buildString {
            append(roleLabel(viewModel.role))
            if (viewModel.role == "teacher") viewModel.teacherDepartment?.let { append(" · $it") }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            altBaslik,
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        viewModel.errorMessage?.let { msg ->
            Spacer(Modifier.height(8.dp))
            Text(msg, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
    }
}

/**
 * FEAT-B-MODERN — bölüm başlığı ("HESAP" / "BİLDİRİM" / "HESAP İŞLEMLERİ"): 11sp Bold,
 * harf aralığı 1sp, büyük harf, soluk gri. Figma'daki liste-bölümü ayracının karşılığı.
 */
@Composable
private fun SettingsSectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp),
    )
}

/**
 * FEAT-B-MODERN — Figma liste satırı: beyaz zemin, radius 15, ince gölge
 * (`rgba(41,33,89,0.05)` ≈ `Color(0x0D292159)` — profil kartındakinden daha hafif),
 * solda 38dp radius-12 renkli ikon rozeti, başlık(+alt başlık) + sağda ok. Bildirim ve Çıkış
 * satırları AYNI kalıbı paylaşıyor; renklerdeki fark (nötr / error) çağıran tarafta veriliyor.
 * Chevron yalnız gezinme hedefi olan satırlarda gösteriliyor (çıkışta yok).
 */
@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    iconBackground: Color,
    iconTint: Color,
    onClick: () -> Unit,
    subtitle: String? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    showChevron: Boolean = true,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(15.dp),
                ambientColor = Color(0x0D292159),
                spotColor = Color(0x0D292159),
            )
            .clip(RoundedCornerShape(15.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(iconBackground),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = titleColor)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
            }
        }
        if (showChevron) {
            Icon(
                Icons.Filled.ChevronRight, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

/**
 * Öğretmenin kendi hakkındaki bilgisi: ünvan, kısa özgeçmiş, ofis saati, oda.
 * Bunlar profil kartında HERKESE görünür — öğrenci "hocaya ne zaman/nerede uğrayabilirim"
 * sorusunu uygulamadan yanıtlasın diye. Bölümü admin atadığı için burada salt gösterim.
 * Boş bırakılan alan kaydedince TEMİZLENİR (backend'de boş string = sil).
 *
 * FEAT-B-MODERN — bu kart Figma "B · Ayarlar"da YOK (gerçek, backend'e bağlı bir özellik —
 * SİLİNMEDİ) ama stili profil kartıyla tutarlı: aynı radius 22 + aynı gölge deseni, kenarlık yok.
 */
@Composable
private fun TeacherProfileSection(viewModel: SettingsViewModel) {
    Column(
        Modifier.fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = Color(0x14292159),
                spotColor = Color(0x14292159),
            )
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
    ) {
        Text("Hakkımda ve ofis bilgisi", fontSize = 15.sp, fontWeight = FontWeight.Bold,
             color = MaterialTheme.colorScheme.onSurface)
        Text("Bu bilgiler profilinde herkese görünür.", fontSize = 12.sp,
             color = MaterialTheme.colorScheme.onSurfaceVariant)
        viewModel.teacherDepartment?.let {
            Spacer(Modifier.height(2.dp))
            Text("Bölüm: $it", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            leadingIcon = { Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            minLines = 1, maxLines = 3, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = viewModel.officeRoom, onValueChange = viewModel::onOfficeRoomChange,
            label = { Text("Ofis / oda") }, placeholder = { Text("A-312") },
            leadingIcon = { Icon(Icons.Filled.MeetingRoom, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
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

private fun roleLabel(role: String): String = when (role) {
    "student" -> "Öğrenci"
    "teacher" -> "Öğretmen"
    "admin" -> "Admin"
    else -> role
}
