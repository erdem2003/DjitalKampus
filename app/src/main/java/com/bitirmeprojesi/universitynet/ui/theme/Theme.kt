package com.bitirmeprojesi.universitynet.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Marka renk şeması — dynamicColor KAPALI: kimlik her cihazda AYNI (indigo), ekranlarla tutarlı.
private val LightColors = lightColorScheme(
    primary = Brand, onPrimary = Color.White,
    primaryContainer = BrandContainer, onPrimaryContainer = OnBrandContainer,
    secondary = Teal, onSecondary = Color.White,
    secondaryContainer = TealContainer, onSecondaryContainer = OnTealContainer,
    tertiary = Coral, onTertiary = Color.White,
    tertiaryContainer = CoralContainer, onTertiaryContainer = OnCoralContainer,
    background = LightBackground, onBackground = LightOnSurface,
    surface = LightSurface, onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant, onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline, outlineVariant = LightOutlineVariant,
    error = Color(0xFFD3453B), onError = Color.White,
    errorContainer = Color(0xFFFFDAD5), onErrorContainer = Color(0xFF410001),
)

private val DarkColors = darkColorScheme(
    primary = BrandOnDark, onPrimary = Color(0xFF23134F),
    primaryContainer = Color(0xFF453796), onPrimaryContainer = BrandContainer,
    secondary = Color(0xFF66D9C9), onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF11594F), onSecondaryContainer = TealContainer,
    tertiary = Color(0xFFFF8C6B), onTertiary = Color(0xFF5A1500),
    tertiaryContainer = Color(0xFF9A3418), onTertiaryContainer = CoralContainer,
    background = DarkBackground, onBackground = DarkOnSurface,
    surface = DarkSurface, onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant, onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline, outlineVariant = DarkOutlineVariant,
    error = Color(0xFFFFB4AB), onError = Color(0xFF690003),
    errorContainer = Color(0xFF930006), onErrorContainer = Color(0xFFFFDAD5),
)

// FEAT-B-MODERN — 2026-08-24: tasarım yönü C (koyu) → B (Modern, açık) değişti; kullanıcı
// koyu temayı beklediği gibi bulmadı. Varsayılan artık AÇIK (sabit false, isSystemInDarkTheme
// DEĞİL — marka kimliği her cihazda aynı kalsın). Koyu şema hâlâ tanımlı duruyor (ileride
// ayarlardan tema seçimi eklenirse parametre zaten hazır).
@Composable
fun UniversityNetTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
