package com.bitirmeprojesi.universitynet.data.network

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

/**
 * realtime-gateway'in REST ucu (gateway üzerinden: /realtime/...).
 * WebSocket ayrı ([com.bitirmeprojesi.universitynet.data.socket.AppSocketManager]);
 * burası yalnız AÇILIŞ durumunu sormak için — sonrası `presence.changed` olaylarıyla canlı gelir.
 */
interface RealtimeApi {

    /** Kimler çevrimiçi? Virgülle ayrılmış id listesi → {"<id>": true/false}. */
    @GET("realtime/presence")
    suspend fun presence(
        @Header("Authorization") bearer: String,
        @Query("user_ids") userIds: String,
    ): Map<String, Boolean>

    /**
     * En son ne zaman çevrimiçiydi? → {"<id>": "2026-08-12T..."} (hiç bağlanmamışsa null).
     *
     * Presence'tan AYRI uç olması bilinçli: /presence'ın yanıt biçimi (id → bool) mobilin
     * mevcut sürümünde kullanılıyor; oraya alan eklenseydi yanıt sözleşmesi kırılır, eski
     * uygulama sürümleri çevrimiçi bilgisini okuyamaz hâle gelirdi.
     */
    @GET("realtime/last-seen")
    suspend fun lastSeen(
        @Header("Authorization") bearer: String,
        @Query("user_ids") userIds: String,
    ): Map<String, String?>
}
