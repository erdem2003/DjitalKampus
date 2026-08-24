package com.bitirmeprojesi.universitynet.ui.theme

import androidx.compose.ui.graphics.Color

// ── Marka kimliği (indigo / menekşe) — tutarlı, dynamicColor KAPALI ──────────
val Brand = Color(0xFF6A5AE0)
val BrandDeep = Color(0xFF4B39C4)          // gradient alt uç
val BrandContainer = Color(0xFFE9E6FF)     // açık lavanta yüzey
val OnBrandContainer = Color(0xFF241663)

// Tür aksanları (feed kartları): duyuru=Brand, anket=Teal, etkinlik=Coral
val Teal = Color(0xFF12A594)
val TealContainer = Color(0xFFCFF3EE)
val OnTealContainer = Color(0xFF00382F)
val Coral = Color(0xFFF2643D)
val CoralContainer = Color(0xFFFFE0D6)
val OnCoralContainer = Color(0xFF5A1500)
// FEAT-B-MODERN — etkinlik kartı banner gradyanının açık ucu (Figma: #F2643D → #FF9A5B).
val CoralLight = Color(0xFFFF9A5B)

// FEAT-B-MODERN — Figma "B · Ders Detayı" (19:2) araç ızgarasının dördüncü aksanı (amber);
// önceki üç container'la aynı desende (Brand/Teal/Coral + kendi On* koyu tonu).
val AmberContainer = Color(0xFFFFF0D4)
val OnAmberContainer = Color(0xFF6B4A00)

// ── Açık tema ────────────────────────────────────────────────────────────────
val LightBackground = Color(0xFFF5F5FB)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEDECF5)
val LightOnSurface = Color(0xFF1A1A22)
val LightOnSurfaceVariant = Color(0xFF6C6C7A)
val LightOutline = Color(0xFFD9D9E6)
val LightOutlineVariant = Color(0xFFE9E9F2)

// ── Koyu tema ─────────────────────────────────────────────────────────────────
val BrandOnDark = Color(0xFFC3B9FF)
val DarkBackground = Color(0xFF131218)
val DarkSurface = Color(0xFF1D1C25)
val DarkSurfaceVariant = Color(0xFF2A2934)
val DarkOnSurface = Color(0xFFE7E5F0)
val DarkOnSurfaceVariant = Color(0xFFA9A8B6)
val DarkOutline = Color(0xFF3A3945)
val DarkOutlineVariant = Color(0xFF343340)

// TASARIM-C — canlı ders / arama ekranları (video karo gradyanları + el kaldırma rozeti).
// Yalnız bu üç ekranda kullanılıyor; genel renk şemasına eklenmedi çünkü marka kimliğinin
// parçası değiller (video karosu dekoru + tek bir bildirim rozeti).
val TealDeep = Color(0xFF0B6E62)            // video karosu gradyanı — Teal alt uç
val CoralDeep = Color(0xFFB43F22)           // video karosu gradyanı — Coral alt uç
val HandRaiseAmber = Color(0xFFFFB74D)      // "N kişi söz istiyor" rozeti
