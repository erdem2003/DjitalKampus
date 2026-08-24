package com.bitirmeprojesi.universitynet.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep

// FEAT-B-MODERN — 2026-08-24: Figma "B — Modern" (açık tema) yönüne geçildi, eski "C — Alternatif"
// (koyu zemin + blob dekorlar) tamamen kaldırıldı. B'nin imzası: üstte köşegen mor gradyan blok
// (durum çubuğunun altına da uzanıyor) + onun üstüne binen beyaz form kartı. Sabit renk sabiti
// YOK — primary/onPrimary/background/surface hep MaterialTheme.colorScheme'den; gradyanın koyu
// ucu için Color.kt'deki marka tokenı BrandDeep kullanılıyor (dynamicColor kapalı → marka her
// cihazda aynı).

@Composable
fun LoginScreen(
    onLoggedIn: (String) -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    // Başarılı giriş → rolü yukarı bildir; "nereye gidilecek" kararını navigasyon verir.
    LaunchedEffect(viewModel.successRole) {
        viewModel.successRole?.let(onLoggedIn)
    }

    val focus = LocalFocusManager.current
    var showPassword by remember { mutableStateOf(false) }
    // FEAT-B-MODERN — "Beni hatırla" yalnız görsel: backend'de akış YOK (bilinçli sapma, C
    // sürümünde de "Şifremi unuttum" için aynı karar verilmişti). Yeni state/uç açılmadı.
    var rememberMe by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()          // klavye açılınca form yukarı kaysın
                .verticalScroll(rememberScrollState()),
        ) {
            // ── Üst gradyan blok — durum çubuğunun ALTINA da uzanıyor (edge-to-edge, düz
            // dikdörtgen — köşe yuvarlaması YOK), bu yüzden systemBarsPadding buraya değil
            // İÇERİK sütununa uygulanıyor.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        // Figma "165°" köşegen gradyanının yaklaşık karşılığı: sol-üstten
                        // sağ-alta doğru varsayılan diyagonal (tam açı birebir değil, marka
                        // renk geçişi doğru — kabul edilebilir sapma).
                        Brush.linearGradient(
                            colors = listOf(MaterialTheme.colorScheme.primary, BrandDeep),
                        ),
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 26.dp, vertical = 28.dp),
                ) {
                    // Kapalı-ağ rozeti — yarı saydam beyaz zemin, "UN" baş harfleri
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
                            .border(1.4.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "UN",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }

                    Spacer(Modifier.height(24.dp))

                    Text(
                        "Tekrar hoş geldin",
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.7).sp,
                        color = Color.White,
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "Kampüs hesabınla giriş yap.",
                        fontSize = 15.sp,
                        color = Color.White.copy(alpha = 0.82f),
                    )

                    // Kart tam olarak aşağıda bindirileceği için gradyan bloğun altında
                    // kartın ilk yarısını "yutacak" kadar boşluk bırakıyoruz.
                    Spacer(Modifier.height(64.dp))
                }
            }

            // ── Form kartı — gradyan bloğun üstüne biniyor (negatif offset ile yukarı
            // kaydırılıyor), altındaki kapanış metni de AYNI kaydırmayı paylaşsın diye ikisi
            // tek bir offset'li Column içinde tutuluyor (yoksa aralarında boşluk kalırdı).
            Column(
                modifier = Modifier
                    .offset(y = (-44).dp)
                    .navigationBarsPadding(),
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .shadow(
                            elevation = 10.dp,
                            shape = RoundedCornerShape(24.dp),
                            ambientColor = Color(0x14292159),
                            spotColor = Color(0x14292159),
                        )
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp))
                        .padding(horizontal = 22.dp, vertical = 26.dp),
                ) {
                    // E-posta
                    LoginField(
                        label = "E-posta",
                        value = viewModel.email,
                        onValueChange = { viewModel.email = it },
                        placeholder = "ogrenci@uninet.edu.tr",
                        visualTransformation = VisualTransformation.None,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                    )

                    Spacer(Modifier.height(16.dp))

                    // Şifre + Göster/Gizle
                    LoginField(
                        label = "Şifre",
                        value = viewModel.password,
                        onValueChange = { viewModel.password = it },
                        placeholder = "••••••••",
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus(); viewModel.login() }),
                        trailing = {
                            Text(
                                if (showPassword) "Gizle" else "Göster",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable { showPassword = !showPassword }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        },
                    )

                    Spacer(Modifier.height(14.dp))

                    // "Beni hatırla" + "Şifremi unuttum"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { rememberMe = !rememberMe },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(
                                        if (rememberMe) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        RoundedCornerShape(5.dp),
                                    )
                                    .border(
                                        1.5.dp,
                                        if (rememberMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(5.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (rememberMe) {
                                    Text("✓", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Beni hatırla",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // FEAT-B-MODERN — yalnız görsel, backend'de akış YOK (C sürümündeki gibi).
                        Text(
                            "Şifremi unuttum",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { },
                        )
                    }

                    // Hata mesajı (varsa)
                    viewModel.errorMessage?.let { msg ->
                        Spacer(Modifier.height(14.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = msg,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    // Giriş yap — gradyan dolgulu buton (Material Button düz renk verdiği için
                    // gradyanlı zemin elle kuruldu: arka planı gradyan olan tıklanabilir Box).
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = 14.dp,
                                shape = RoundedCornerShape(16.dp),
                                ambientColor = Color(0x4D292159),
                                spotColor = Color(0x4D292159),
                            )
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(MaterialTheme.colorScheme.primary, BrandDeep),
                                ),
                                RoundedCornerShape(16.dp),
                            )
                            .clickable(enabled = !viewModel.isLoading) {
                                focus.clearFocus()
                                viewModel.login()
                            }
                            .padding(vertical = 17.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (viewModel.isLoading) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp),
                            )
                        } else {
                            Text(
                                "Giriş yap",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Kart dışı, açık zemin üzerinde kapanış metni
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        "Hesabın yoksa bölüm sekreterliğine başvur.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 32.dp),
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** FEAT-B-MODERN — açık gri (background tonu) zeminli, kenarlıksız, radius-14 form alanı. */
@Composable
private fun LoginField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    visualTransformation: VisualTransformation,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = {
                Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
            },
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            trailingIcon = trailing,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.background,
                unfocusedContainerColor = MaterialTheme.colorScheme.background,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                cursorColor = MaterialTheme.colorScheme.primary,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
