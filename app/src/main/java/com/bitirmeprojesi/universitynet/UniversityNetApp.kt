package com.bitirmeprojesi.universitynet

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.bitirmeprojesi.universitynet.data.push.PushNotifications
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

    override fun onCreate() {
        super.onCreate()
        PushNotifications.createChannel(this)   // FCM bildirimleri için kanal (API 26+ zorunlu)
    }

    override fun newImageLoader(): ImageLoader = imageLoader
}
