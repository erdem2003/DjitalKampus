package com.bitirmeprojesi.universitynet.ui.meeting

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel

/**
 * NEDEN VAR: çağrı durumu uygulamada TEK örnekte yaşamak ZORUNDA. LiveKit odası, ön plan
 * servisi ve "kapat" kararı ikiye bölünürse ekran bir örneği çizerken çağrı diğerinde
 * kurulur — kullanıcı için bu "kapata basıyorum arama kapanmıyor" demek (aynı sınıf hata
 * daha önce `nesil` sayacıyla çözülen yarışta yaşandı).
 *
 * NEDEN AÇIK OWNER GEREKİYOR: `hiltViewModel()` sahibi olarak `LocalViewModelStoreOwner`u
 * alır; `NavHost` İÇİNDE bu bir `NavBackStackEntry`dir. Çağrı katmanı artık NavHost'un
 * DIŞINDA (uygulama kökünde) çizildiği için ikisi farklı sahibe düşer ve sessizce İKİ
 * ayrı ViewModel doğar. Activity'yi sahip seçmek ikisini tekrar birleştirir — ve çağrıyı
 * `login → home` geçişinde ölen back-stack girdisinin ömrünün üstüne çıkarır.
 *
 * DİKKAT — bunun bir bedeli var: Activity kapsamlı ViewModel çıkışta `onCleared()`
 * ALMAZ (back stack temizlense de Activity yaşamaya devam eder). Yani "çıkış yapınca
 * mikrofon kapansın" artık kendiliğinden olmuyor; `AppNavHost.toLogin` bunun için
 * açıkça `cikistaTemizle()` çağırıyor.
 *
 * REDDEDİLEN ALTERNATİFLER:
 *   • `LocalContext.current as ComponentActivity` — araya bir `ContextWrapper` girerse
 *     (tema sarmalayıcısı, Dialog, ileride eklenecek herhangi bir katman) tam arama
 *     gelirken `ClassCastException`. Aşağıdaki özyineli arama bu riski kapatıyor.
 *   • `LocalActivity.current` — activity-compose 1.10+ ile geldi, projede 1.9.3.
 *     Tek bir yardımcı için bağımlılık yükseltmek doğru takas değil.
 *   • Çağrı durumunu bir `@Singleton`a taşımak — LiveKit `Room` uygulama ömrü boyunca
 *     yaşayan bir nesneye dönerdi ve `onCleared` emniyet kemeri tamamen kaybolurdu.
 *     Zil (telefon çalıyor) singleton'da; ODA burada. Sınır: merkez "çalıyor"u bilir,
 *     ViewModel "konuşuyoruz"u bilir.
 *
 * KULLANIM: çağrıya dokunan HER ekran bunu kullanmalı. Düz `hiltViewModel()` yazan tek
 * bir yer, sessizce ikinci bir örnek doğurur ve hata haftalar sonra "arama kapanmıyor"
 * olarak görünür.
 */
@Composable
fun aramaViewModel(): MeetingViewModel = hiltViewModel(LocalContext.current.aktiviteBul())

/** Compose ağacının altındaki Activity'yi bulur (`ContextWrapper` zincirini sökerek). */
private tailrec fun Context.aktiviteBul(): ComponentActivity = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.aktiviteBul()
    else -> error("Compose ağacı bir ComponentActivity altında değil")
}
