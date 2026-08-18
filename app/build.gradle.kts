plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.bitirmeprojesi.universitynet"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.bitirmeprojesi.universitynet"
        minSdk = 30
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    kotlinOptions {
        jvmTarget = "17"   // compileOptions (17) ile aynı olmalı → "Inconsistent JVM-target" hatasını önler
    }
    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)   // viewModel() + viewModelScope + factory
    implementation(libs.androidx.lifecycle.runtime.compose)     // collectAsStateWithLifecycle()
    implementation(libs.androidx.lifecycle.process)             // ProcessLifecycleOwner → arka plana geçince WS kapansın
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)


    implementation("androidx.compose.material:material-icons-extended")   // admin panel ikonları (sürüm BOM'dan)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)




    //RETROFİT
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    //COIL — görsel yükleme (medya mesajı: /media/{id}/raw'dan resmi indirip çizer, auth'lu loader)
    implementation("io.coil-kt:coil-compose:2.7.0")

    //LIVEKIT — canlı ders (WebRTC). Sürüm 2.28.0 (Ağu 2026).
    // adaptiveStream + dynacast bu SDK'nın sunduğu iki ölçekleme anahtarı; 60 kişilik
    // sınıfta gereksiz akışları kapatan asıl mekanizma onlar (MeetingViewModel'e bak).
    implementation("io.livekit:livekit-android:2.28.0")

    //MEDIA3 (ExoPlayer) — video + ses oynatma. OkHttp datasource ile auth'lu (/media/{id}/raw girişli).
    val media3 = "1.4.1"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-ui:$media3")
    implementation("androidx.media3:media3-datasource-okhttp:$media3")


    //Navigation Eklentileri
    val nav_version = "2.8.4"
    implementation("androidx.navigation:navigation-compose:$nav_version")
    implementation ("com.google.code.gson:gson:2.13.1") //arguman için bunu kullanıyoruz


    //HILT (DI) — runtime + KSP derleyici + Compose/navigation köprüsü
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)


    //FIREBASE (FCM push) — BoM sürümü yönetir; messaging = token + gelen mesaj. KVKK: data-only.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)


    //QR YOKLAMA
    // Öğretmen: koddan QR ÜRET (ZXing core → BitMatrix → Bitmap; sadece core, hafif)
    implementation("com.google.zxing:core:3.5.3")
    // Öğrenci: QR OKU — ML Kit (offline) + CameraX (canlı önizleme/analiz)
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    val camerax = "1.3.4"
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")


  



}
