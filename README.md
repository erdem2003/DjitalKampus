# UniversityNet — Mobil (Android)

Üniversiteye özel kapalı-ağ iletişim + öğrenim platformunun **Android istemcisi**. Jetpack Compose ile yazılmış; [UniversityNet backend mikroservislerine](https://github.com/) tek bir API Gateway üzerinden bağlanır.

---

## Özellikler

- **Kimlik & rol yönlendirme** — RS256 JWT ile giriş; role göre Öğrenci / Öğretmen / Admin ekranı.
- **Ana Sayfa (Feed)** — duyuru, anket (canlı oy), etkinlik akışı; rol/sınıf/bölüm/fakülte hedeflemesi; öğretmen/admin içerik oluşturur.
- **Sohbet** — ders odaları + birebir DM + Keşfet (rehber); **canlı mesajlaşma** (WebSocket) ve **medya** (fotoğraf/video/ses/belge).
- **Derslerim / Verdiğim Dersler** — materyaller, ödevler, teslimler; **QR yoklama** (kamera ile okuma).
- **Bildirimler** — uygulama-içi zil listesi + **FCM push** (çevrimdışıyken de gelir; data-only/KVKK).
- **Avatar & Ayarlar** — profil fotoğrafı, çıkış.

## Teknoloji

Kotlin · **Jetpack Compose** (Material 3) · **Hilt** (DI) · Retrofit + OkHttp + Gson · **Coil** (auth'lu görsel) · **Media3/ExoPlayer** (video/ses) · **Firebase Cloud Messaging** (push) · CameraX + ML Kit (QR) · Navigation Compose.

- `minSdk 30` · `targetSdk 35` · JVM 17 · paket `com.bitirmeprojesi.universitynet`

## Mimari kararlar

- **Hilt DI** — tek OkHttp/Retrofit; API arayüzleri `@Provides` ile üretilir.
- **ViewModel'ler `mutableStateOf`** ile (sade; StateFlow yerine).
- **Manuel auth** — token interceptor yerine `@Header` + `AuthRepository.freshBearer()` (tek yerde proaktif token yenileme).
- **Tek uygulama-geneli WebSocket** (`AppSocketManager`) — canlı mesaj/feed alımı; gönderme REST üzerinden.
- **Auth'lu Coil ImageLoader** — korumalı medya uçları (`/media/{id}/raw`) için token ekler.

---

## Kurulum

### 1) Firebase (push için) — git'e dahil DEĞİL
Kendi Firebase projenin **`google-services.json`** dosyasını indir ve `app/` altına koy:
```
app/google-services.json      # .gitignore'da — repoya girmez
```

### 2) Backend adresi
`di/NetworkModule.kt` içindeki `BASE_URL`'i kendi backend'ine göre ayarla:
```kotlin
// Emülatör:            "http://10.0.2.2:8000/"
// Fiziksel telefon:    "http://<PC-LAN-IP>:8000/"   (aynı Wi-Fi)
// Prod (K8s ingress):  "https://api.<domain>/"       (WS otomatik wss:// olur)
const val BASE_URL = "http://10.0.2.2:8000/"
```
> Backend'in ayakta olması gerekir — bkz. UniversityNet backend reposu (`docker compose up -d`).

### 3) Derle & çalıştır
Android Studio ile aç ve **Run**, ya da:
```bash
./gradlew assembleDebug
```

---

## Klasör yapısı
```
app/src/main/java/com/bitirmeprojesi/universitynet/
  data/network/     # Retrofit API'leri + DTO'lar
  data/repository/  # AuthRepository, FeedRepository, ... (Result sarmalı)
  data/socket/      # AppSocketManager (tek WS)
  data/push/        # PushRegistrar + FirebaseMessagingService (FCM)
  data/local/       # TokenStore (SharedPreferences)
  di/               # Hilt modülleri (NetworkModule, StorageModule)
  ui/               # Compose ekranları (auth, home/feed, messages, courses, notifications, settings)
  navigation/       # AppNavHost + rol yönlendirme
```

## Notlar
- `google-services.json` ve `local.properties` `.gitignore`'dadır — kendi değerlerinle oluşturmalısın.
- Prod'da `AndroidManifest`'teki `usesCleartextTraffic` kapatılmalı (HTTPS).
