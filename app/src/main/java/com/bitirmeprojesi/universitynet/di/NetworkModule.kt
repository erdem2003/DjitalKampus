package com.bitirmeprojesi.universitynet.di

import com.bitirmeprojesi.universitynet.data.network.AcademicApi
import com.bitirmeprojesi.universitynet.data.network.IdentityApi
import com.bitirmeprojesi.universitynet.data.network.MessagingApi
import com.google.gson.Gson
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/**
 * Ağ nesnelerini KURAN Hilt modülü.
 * @Provides (Binds değil): OkHttp/Retrofit/Gson kütüphaneden gelir, @Inject constructor'ları yok
 * → Hilt'e "bu nesneyi ben şöyle kuruyorum" deriz. object: hepsi @Provides, abstract gerekmez.
 * Her şey @Singleton → uygulamada tek OkHttp/Retrofit/Api (bağlantı havuzu paylaşılır).
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    // api-gateway = TEK giriş kapısı (REST + WS). Fiziksel telefon → PC'nin LAN IP'si:8000.
    // Yollar servis prefix'iyle: identity/... , academic/... , messaging/... (gateway yönlendirir).
    // public: WebSocket adresi (AppSocketManager) da bundan türer → tek kaynak, tek yerde düzenlenir.
    const val BASE_URL = "http://192.168.1.22:8000/"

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
}
