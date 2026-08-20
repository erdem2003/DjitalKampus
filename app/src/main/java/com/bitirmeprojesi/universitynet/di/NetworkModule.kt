package com.bitirmeprojesi.universitynet.di

import android.content.Context
import coil.ImageLoader
import com.bitirmeprojesi.universitynet.data.local.TokenStore
import com.bitirmeprojesi.universitynet.data.network.AcademicApi
import com.bitirmeprojesi.universitynet.data.network.AssistantApi
import com.bitirmeprojesi.universitynet.data.network.CoursewareApi
import com.bitirmeprojesi.universitynet.data.network.FeedApi
import com.bitirmeprojesi.universitynet.data.network.MarketApi
import com.bitirmeprojesi.universitynet.data.network.IdentityApi
import com.bitirmeprojesi.universitynet.data.network.MediaApi
import com.bitirmeprojesi.universitynet.data.network.MeetingApi
import com.bitirmeprojesi.universitynet.data.network.MessagingApi
import com.bitirmeprojesi.universitynet.data.network.NotificationApi
import com.bitirmeprojesi.universitynet.data.network.SystemApi
import com.bitirmeprojesi.universitynet.data.network.RealtimeApi
import com.google.gson.Gson
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

/** Medya içeriği (/media/{id}/raw) için AUTH'lu OkHttp — ImageLoader + ExoPlayer paylaşır. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MediaAuthClient

/**
 * Asistan için AYRI Retrofit — tek sebebi ZAMAN AŞIMI.
 * Bir asistan cevabı model + araç turlarıyla 3-15 sn (kötü günde daha fazla) sürüyor;
 * ortak istemcinin 30 sn'lik okuma sınırı sınıra çok yakın. Global timeout'u büyütmek
 * yanlış olurdu — o zaman ASILI KALAN her istek de 90 sn boyunca tutulurdu.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AssistantClient

/**
 * Ağ nesnelerini KURAN Hilt modülü.
 * @Provides (Binds değil): OkHttp/Retrofit/Gson kütüphaneden gelir, @Inject constructor'ları yok
 * → Hilt'e "bu nesneyi ben şöyle kuruyorum" deriz. object: hepsi @Provides, abstract gerekmez.
 * Her şey @Singleton → uygulamada tek OkHttp/Retrofit/Api (bağlantı havuzu paylaşılır).
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    // api-gateway = TEK giriş kapısı (REST + WS).
    // Yollar servis prefix'iyle: identity/... , academic/... , messaging/... (gateway yönlendirir).
    // public: WebSocket adresi (AppSocketManager) da bundan türer → tek kaynak, tek yerde düzenlenir.
    //
    // 2026-08-13: LAN IP yerine GKE'deki gerçek alan adı (ingress-nginx TLS'i bitiriyor).
    // https:// olduğu için AppSocketManager'ın http→ws dönüşümü kendiliğinden wss://
    // üretir — soket kodunda değişiklik GEREKMEDİ.
    //
    // 2026-08-18: YEREL GELİŞTİRMEYE DÖNÜLDÜ (docker compose). Canlı ders (LiveKit)
    // yalnız yerel yığında çalışıyor; buluta Faz 11'de çıkacak. O zaman aşağıdaki
    // satırı GKE adresine geri al — başka hiçbir yeri değiştirmen gerekmiyor.
    //
    // DİKKAT — bu IP MAKİNEYE ÖZEL ve DHCP ile DEĞİŞEBİLİR. Değişirse üç yer birlikte
    // güncellenmeli, yoksa arıza sessiz olur:
    //   1) burası                              → REST + WebSocket
    //   2) res/xml/network_security_config.xml → http:// izni (yoksa istek engellenir)
    //   3) backend .env  LIVEKIT_NODE_IP       → medya (yanlışsa çağrı bağlanmaz)
    // Kontrol: ipconfig → "Kablosuz LAN bağdaştırıcısı Wi-Fi" → IPv4 adresi.
    const val BASE_URL = "http://192.168.1.22:8000/"

    /** Medya içeriğinin URL'i (Coil/oynatıcı bunu çeker). gateway 'media' prefix → media-service /{id}/raw. */
    fun mediaRawUrl(mediaId: String): String = BASE_URL + "media/$mediaId/raw"

    // Dev: istek/yanıtı (gövde dahil) loglar. Prod'da BODY → NONE'a çekilmeli (token sızmasın).
    @Provides
    @Singleton
    fun provideLoggingInterceptor(): HttpLoggingInterceptor =
        HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY }

    // Tek OkHttp: log + makul timeout'lar. Auth kancası YOK (token'ı @Header ile elle veriyoruz).
    @Provides
    @Singleton
    fun provideOkHttp(logging: HttpLoggingInterceptor): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

    @Provides
    @Singleton
    fun provideGson(): Gson = Gson()

    // Base URL + OkHttp + Gson dönüştürücü → Retrofit çekirdeği.
    @Provides
    @Singleton
    fun provideRetrofit(okHttp: OkHttpClient, gson: Gson): Retrofit =
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttp)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()

    // IdentityApi arayüzünün ÇALIŞAN implementasyonunu Retrofit üretir.
    @Provides
    @Singleton
    fun provideIdentityApi(retrofit: Retrofit): IdentityApi =
        retrofit.create(IdentityApi::class.java)

    // AcademicApi implementasyonu — aynı Retrofit (aynı gateway base URL) üzerinden.
    @Provides
    @Singleton
    fun provideAcademicApi(retrofit: Retrofit): AcademicApi =
        retrofit.create(AcademicApi::class.java)

    // MessagingApi implementasyonu — aynı Retrofit (aynı gateway base URL) üzerinden.
    @Provides
    @Singleton
    fun provideMessagingApi(retrofit: Retrofit): MessagingApi =
        retrofit.create(MessagingApi::class.java)

    /** realtime-gateway REST (presence). WebSocket ayrı — AppSocketManager. */
    @Provides
    @Singleton
    fun provideRealtimeApi(retrofit: Retrofit): RealtimeApi = retrofit.create(RealtimeApi::class.java)

    // MediaApi — dosya yükleme (multipart), aynı gateway base URL.
    @Provides
    @Singleton
    fun provideMediaApi(retrofit: Retrofit): MediaApi =
        retrofit.create(MediaApi::class.java)

    // FeedApi — duyuru/anket/etkinlik akışı, aynı gateway base URL.
    @Provides
    @Singleton
    fun provideFeedApi(retrofit: Retrofit): FeedApi =
        retrofit.create(FeedApi::class.java)

    // MarketApi — kampüs içi ilan panosu, aynı gateway base URL.
    @Provides
    @Singleton
    fun provideMarketApi(retrofit: Retrofit): MarketApi =
        retrofit.create(MarketApi::class.java)

    // CoursewareApi — materyal/ödev/teslim, aynı gateway base URL.
    @Provides
    @Singleton
    fun provideCoursewareApi(retrofit: Retrofit): CoursewareApi =
        retrofit.create(CoursewareApi::class.java)

    // MeetingApi — canlı ders (toplantı aç/katıl/bitir + yoklama), aynı gateway base URL.
    // Not: LiveKit'e bu Retrofit'ten HİÇ istek gitmez; oraya SDK doğrudan bağlanır ve
    // adresini /join yanıtındaki `url` alanından alır (sunucu söyler, istemci varsaymaz).
    @Provides
    @Singleton
    fun provideMeetingApi(retrofit: Retrofit): MeetingApi =
        retrofit.create(MeetingApi::class.java)

    // SystemApi — Blok 3+ "Sistem" panosu: 11 servisin /health + /ready + /admin/ops.
    // Aynı gateway base URL; yol segmenti @Path ile veriliyor (servis başına metot yok).
    @Provides
    @Singleton
    fun provideSystemApi(retrofit: Retrofit): SystemApi =
        retrofit.create(SystemApi::class.java)

    // NotificationApi — cihaz token kaydı + bildirim listesi, aynı gateway base URL.
    @Provides
    @Singleton
    fun provideNotificationApi(retrofit: Retrofit): NotificationApi =
        retrofit.create(NotificationApi::class.java)

    // AUTH'lu OkHttp: /media/{id}/raw girişli → her medya isteğine access token ekle. Ayrı istemci
    // (log'suz, yalnız auth). Token TokenStore'dan; mesajlar freshBearer ile yüklendiği için render anında
    // taze. (Kenar durum: access uzun süre önce dolduysa medya 401 alır → sonra sıkı yenileme eklenebilir.)
    // ── Asistan: uzun soluklu istekler için ayrı istemci ────────────────────
    @Provides
    @Singleton
    @AssistantClient
    fun provideAssistantOkHttp(logging: HttpLoggingInterceptor): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)   // LLM + araç turları; nginx tarafı 120 sn
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

    @Provides
    @Singleton
    @AssistantClient
    fun provideAssistantRetrofit(@AssistantClient okHttp: OkHttpClient, gson: Gson): Retrofit =
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttp)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()

    @Provides
    @Singleton
    fun provideAssistantApi(@AssistantClient retrofit: Retrofit): AssistantApi =
        retrofit.create(AssistantApi::class.java)

    // Hem Coil (ImageLoader) hem ExoPlayer (video/ses) bunu paylaşır.
    @Provides
    @Singleton
    @MediaAuthClient
    fun provideMediaAuthClient(tokenStore: TokenStore): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                val token = tokenStore.accessToken()
                val request = if (!token.isNullOrBlank()) {
                    chain.request().newBuilder().header("Authorization", "Bearer $token").build()
                } else {
                    chain.request()
                }
                chain.proceed(request)
            }
            .build()

    // Coil app-default ImageLoader (auth). UniversityNetApp bunu newImageLoader() ile döndürür.
    @Provides
    @Singleton
    fun provideImageLoader(
        @ApplicationContext context: Context,
        @MediaAuthClient authClient: OkHttpClient,
    ): ImageLoader =
        ImageLoader.Builder(context)
            .okHttpClient(authClient)
            .build()
    // NOT: ExoPlayer datasource'u VM'de @MediaAuthClient OkHttp'den kurulur (@UnstableApi provider'ı
    // Hilt üretimine sokmamak için) — createPlayer içinde @OptIn(UnstableApi::class).
}
