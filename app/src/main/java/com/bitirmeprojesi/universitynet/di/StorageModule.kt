package com.bitirmeprojesi.universitynet.di

import com.bitirmeprojesi.universitynet.data.local.SharedPrefsTokenStore
import com.bitirmeprojesi.universitynet.data.local.TokenStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt'e "interface → impl" eşlemesini söyleyen modül.
 * @InstallIn(SingletonComponent): eşleme kök (app) grafiğinde yaşar → @Singleton ile uyumlu.
 * abstract class + @Binds: eşleme için gövde gerekmez, Hilt kodu kendi üretir (en verimlisi).
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class StorageModule {

    // TokenStore istenirse = SharedPrefsTokenStore ver. Tek örnek (@Singleton).
    // Bu interface istenirse şu implementasyonu kullan.
    @Binds
    @Singleton
    abstract fun bindTokenStore(impl: SharedPrefsTokenStore): TokenStore
}


/*
@Provides ile ise:
"Bu nesne istenirse şu fonksiyonu çalıştırarak oluştur."
dersin.
 */
