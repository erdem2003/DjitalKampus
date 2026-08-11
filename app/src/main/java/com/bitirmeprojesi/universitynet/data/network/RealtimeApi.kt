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
}
