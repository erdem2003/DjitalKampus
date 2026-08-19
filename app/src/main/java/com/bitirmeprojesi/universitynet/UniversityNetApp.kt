package com.bitirmeprojesi.universitynet

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.bitirmeprojesi.universitynet.data.meeting.GelenAramaMerkezi
import com.bitirmeprojesi.universitynet.data.push.PushNotifications
import com.bitirmeprojesi.universitynet.data.socket.AppSocketManager
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Uygulama açılırken ilk oluşturulan yapı.
 *
 * ImageLoaderFactory: Coil'in app-genel varsayılan ImageLoader'ını sağlar → AsyncImage her yerde
 * AUTH'lu loader'ı kullanır (medya /media/{id}/raw girişli). Loader Hilt'ten inject edilir (NetworkModule).
 */
@HiltAndroidApp
class UniversityNetApp : Application(), ImageLoaderFactory {

    @Inject
    lateinit var imageLoader: ImageLoader

    @Inject
    lateinit var socket: AppSocketManager

    /**
     * NEDEN BURADA ENJEKTE EDİLİYOR: Hilt singleton'ları TEMBEL — kimse istemezse hiç
     * oluşmaz. Merkez bir ekran tarafından ilk kez istendiğinde kurulsaydı, o ana kadarki
     * `call.started` olaylarını kaçırırdı (SharedFlow, replay YOK). `AppSocketManager`
     * da aynı sebeple burada duruyor.
     */
    @Inject
    lateinit var gelenArama: GelenAramaMerkezi

    override fun onCreate() {
        super.onCreate()
        PushNotifications.createChannel(this)   // FCM bildirimleri için kanal (API 26+ zorunlu)
        // Soketi AÇMADAN ÖNCE: toplayıcı hazır olmadan gelen olay kaybolur.
        gelenArama.baslat()
        bagliligiOnPlanaBagla()
    }

    /**
     * WS'in ömrünü UYGULAMANIN ön planda olmasına bağlar.
     *
     * NEDEN: realtime-gateway soket açık kaldığı sürece `presence:user:<id>`'i tazeliyor,
     * notification-service de presence varsa "zaten canlı görüyor" deyip **push'u atlıyor**.
     * Soket yalnızca MessagesViewModel.onCleared()'da kapandığı için, kullanıcı home tuşuna basıp
     * uygulamadan çıktığında ViewModel ölmüyor → soket yaşıyor → sunucu için hâlâ "aktif" →
     * telefon cebindeyken bile bildirim GELMİYORDU. (Soket ayrıca pingInterval ile bilerek
     * canlı tutuluyor, yani kendiliğinden de kopmuyor.)
     *
     * ProcessLifecycleOwner tüm Activity'lerin toplamına bakar: ekran döndürmede ya da
     * Activity'ler arası geçişte TETİKLENMEZ, yalnız gerçekten arka plana geçilince.
     * ON_STOP → soket kapanır → presence en geç 60 sn (TTL) içinde düşer → push akar.
     * ON_START → soket yeniden açılır → canlı mesajlar geri gelir.
     */
    private fun bagliligiOnPlanaBagla() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = socket.connect()
            override fun onStop(owner: LifecycleOwner) = socket.disconnect()
        })
    }

    override fun newImageLoader(): ImageLoader = imageLoader
}
