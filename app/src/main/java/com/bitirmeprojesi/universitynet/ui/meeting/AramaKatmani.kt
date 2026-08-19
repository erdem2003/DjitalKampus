package com.bitirmeprojesi.universitynet.ui.meeting

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

/**
 * NEDEN VAR: çağrı arayüzü uygulamanın EN ÜSTÜNDE, `NavHost`'un dışında yaşamalı.
 *
 * Eskiden `CallScreen`, `MessagesScreen` içinde `aktifToplanti?.let { ...; return }` ile
 * çiziliyordu — yani çağrı ekranı SOHBET SEKMESİNİN İÇİNDE yaşıyordu. Üç sonucu vardı:
 *   1. Gelen arama yalnız o sohbet açıkken görülebiliyordu (başka sekmede hiçbir şey yok).
 *   2. "Aramayı küçültüp sohbete dönmek" imkânsızdı: ekran zaten sohbetin yerindeydi.
 *   3. Ders ekranı kendi kopyasını çiziyordu → aynı iş iki yerde.
 * Katman yukarı çıkınca üçü de tek yerde çözülüyor.
 *
 * BUNUN BEDELİ VE ÇÖZÜMLERİ (hepsi burada, çünkü hepsi bu tasarımın sonucu):
 *
 * • DOKUNUŞ SIZINTISI — Compose'da üstteki kardeş, zemin çizse bile *pointer modifier'ı
 *   yoksa* dokunuşu tüketmez; olay alttaki `NavHost`'a düşer. Eski `return`'lü desende
 *   bu sorun yoktu (alt hiç bileşilmiyordu). Tam ekran çizen her dal `dokunusYutucu`
 *   almak ZORUNDA, yoksa kullanıcı "Kapat"a basarken altındaki oda listesinden bir
 *   sohbet açar.
 *
 * • GERİ TUŞU — `AramaKatmani` `Box` içinde HER ZAMAN İKİNCİ (NavHost'tan sonra)
 *   bileşilmeli: `OnBackPressedDispatcher` LIFO çalıştığı için üstünlük bileşim
 *   sırasından geliyor. Sıra değişirse geri tuşu sessizce alttaki ekrana gider.
 *
 * • ViewModel TEK ÖRNEK — `aramaViewModel()` (Activity kapsamlı). Düz `hiltViewModel()`
 *   burada ikinci bir örnek doğurur ve çağrı bir örnekte kurulup diğerinde çizilir.
 */
@Composable
fun AramaKatmani() {
    val vm = aramaViewModel()
    val context = LocalContext.current

    // Bildirimden "Kabul et": uygulama yeni doğmuş olabilir, istek merkezde bekliyordu.
    // Tek seferlik tüketim şart — yoksa her recomposition'da yeniden katılmayı dener.
    val kabul = vm.bekleyenKabul
    LaunchedEffect(kabul) {
        if (kabul != null) {
            vm.kabulIstegiTuketildi()
            vm.aramayaKatil(kabul.meetingId, kabul.roomId)
        }
    }

    val gelen = vm.gelenArama
    val toplanti = vm.aktifToplanti
    val tamEkran = gelen != null || vm.kabulEdiliyor || (toplanti != null && !vm.kucultuldu)

    // Kilit ekranının ÜSTÜNDE yalnız çağrı varken görün. Manifest'e `showWhenLocked`
    // yazmak MainActivity'nin HER açılışını kilit üstüne taşırdı — tek Activity'li bu
    // uygulamada bu, kilitli telefonda herhangi bir bildirime dokunanın tüm sohbetleri
    // okuyabilmesi demek olurdu (KVKK). O yüzden programatik ve yalnız gerektiğinde.
    val aktivite = context.aktiviteBulVeyaNull()
    DisposableEffect(tamEkran, aktivite) {
        aktivite?.setShowWhenLocked(tamEkran)
        aktivite?.setTurnScreenOn(tamEkran)
        onDispose {
            aktivite?.setShowWhenLocked(false)
            aktivite?.setTurnScreenOn(false)
        }
    }

    when {
        gelen != null -> {
            // Mikrofon izni gelen arama yolunda HİÇ istenmiyordu (yalnız ders ekranında
            // isteniyor) → bildirimden kabul eden, hiç ders yapmamış kullanıcı sessiz bir
            // odaya giriyordu. Kabul anında istiyoruz; reddetmek izin gerektirmez.
            val izinIsteyici = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { vm.gelenAramayiKabulEt() }      // reddedilse de katıl: sessiz ama bağlı

            Box(Modifier.fillMaxSize().dokunusYutucu()) {
                BackHandler { vm.gelenAramayiReddet() }   // geri = reddet, alta sızma
                IncomingCallScreen(
                    arama = gelen,
                    onKabul = {
                        if (mikrofonIzniVar(context)) vm.gelenAramayiKabulEt()
                        else izinIsteyici.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onReddet = vm::gelenAramayiReddet,
                )
            }
        }

        vm.kabulEdiliyor -> Box(
            Modifier.fillMaxSize().background(Color(0xFF101216)).dokunusYutucu(),
            contentAlignment = Alignment.Center,
        ) {
            BackHandler { }                     // bağlanma yarıda kesilmesin
            CircularProgressIndicator(color = Color.White)
        }

        toplanti != null && !vm.kucultuldu -> Box(Modifier.fillMaxSize().dokunusYutucu()) {
            CallScreen(viewModel = vm)
        }

        // KÜÇÜLTÜLMÜŞ: altta uygulama normal çalışır, üstte ince şerit durur.
        // Dokunuş YUTULMAZ — burada amaç tam tersi, alttaki ekranın kullanılabilmesi.
        toplanti != null -> KucukAramaSeridi(vm)
    }
}

/**
 * Üstte duran "aramaya dön" şeridi. Süreyi `SureSayaci` çiziyor — çıpa ViewModel'de
 * olduğu için küçültüp geri dönünce sayaç kaldığı yerden devam eder.
 */
@Composable
private fun KucukAramaSeridi(vm: MeetingViewModel) {
    // Küçültülmüşken geri tuşu Activity'yi bitirirse çağrı da ölür (Activity kapsamlı VM).
    // WhatsApp'ta bu durumda uygulama arkaya gider, çağrı sürer.
    val aktivite = LocalContext.current.aktiviteBulVeyaNull()
    BackHandler(enabled = aktivite != null) { aktivite?.moveTaskToBack(true) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .background(Color(0xFF128C7E))
                .clickable { vm.buyut() }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Call, contentDescription = null,
                 tint = Color.White, modifier = Modifier.size(16.dp))
            Text(
                "  Aramaya dön",
                color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            vm.baglanmaAni?.let { SureSayaci(it, Color.White, 13.sp) }
        }
    }
}

/**
 * Alttaki ekranın dokunuş almasını engeller.
 *
 * `background()` rengi olay TÜKETMEZ — Compose'da hit-test için bir pointer modifier
 * gerekir. Sonsuz döngü kasıtlı: her olayı alır, hiçbirini geçirmez.
 */
private fun Modifier.dokunusYutucu(): Modifier =
    pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }

private fun mikrofonIzniVar(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

private tailrec fun Context.aktiviteBulVeyaNull(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.aktiviteBulVeyaNull()
    else -> null
}
