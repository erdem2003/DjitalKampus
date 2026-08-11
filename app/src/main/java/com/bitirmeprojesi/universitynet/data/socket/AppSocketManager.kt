package com.bitirmeprojesi.universitynet.data.socket

import com.bitirmeprojesi.universitynet.data.network.dto.FeedItemDto
import com.bitirmeprojesi.universitynet.data.network.dto.MessageDto
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.di.NetworkModule
import com.google.gson.Gson
import com.google.gson.JsonElement
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Uygulama-geneli tek WebSocket (realtime-gateway). @Singleton → tüm ekranlar aynı soketi paylaşır.
 * Gönderme YOK (o REST); burası yalnız canlı ALMA: `message.created` → `incoming` SharedFlow.
 *
 * Bağlanış: kabuk (öğrenci/öğretmen home) açılınca connect(); çıkışta disconnect(). Admin kullanmaz.
 * Adres: NetworkModule.BASE_URL (http→ws) + "realtime/ws?token=<access>" (gateway ?token'ı taşır).
 * realtime bağlanışta kullanıcının odalarını messaging'den çeker → istemci ayrıca abone olmaz.
 */
@Singleton
class AppSocketManager @Inject constructor(
    private val okHttp: OkHttpClient,
    private val gson: Gson,
    private val auth: AuthRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var webSocket: WebSocket? = null

    @Volatile
    private var active = false   // idempotent connect (çift soket açma)

    private val _incoming = MutableSharedFlow<MessageDto>(extraBufferCapacity = 64)
    val incoming: SharedFlow<MessageDto> = _incoming.asSharedFlow()

    // Canlı feed: yeni içerik (gateway HEDEFLEMEYE UYAN sokete gönderir → geleni doğrudan listeye ekle).
    private val _feedIncoming = MutableSharedFlow<FeedItemDto>(extraBufferCapacity = 32)
    val feedIncoming: SharedFlow<FeedItemDto> = _feedIncoming.asSharedFlow()

    // Çevrimiçi/çevrimdışı: (user_id, online). Yalnız ODA PAYLAŞTIĞIN kişiler için gelir.
    private val _presence = MutableSharedFlow<Pair<String, Boolean>>(extraBufferCapacity = 64)
    val presence: SharedFlow<Pair<String, Boolean>> = _presence.asSharedFlow()

    // "yazıyor": (room_id, user_id). Efemer — kaçarsa sorun değil, 4 sn sonra zaten söner.
    private val _typing = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 64)
    val typing: SharedFlow<Pair<String, String>> = _typing.asSharedFlow()

    /** Taze token al → WS aç. Zaten aktifse hiçbir şey yapmaz. */
    fun connect() {
        if (active) return
        active = true
        scope.launch {
            val token = runCatching { auth.freshBearer() }.getOrNull()
                ?.removePrefix("Bearer ")?.trim()
            if (token.isNullOrBlank()) { active = false; return@launch }

            val wsUrl = NetworkModule.BASE_URL
                .replace("http://", "ws://")
                .replace("https://", "wss://") + "realtime/ws?token=" + token

            // WS için ayrı istemci: ping ile canlı tut (idle read-timeout'a takılmasın).
            val wsClient = okHttp.newBuilder()
                .pingInterval(20, TimeUnit.SECONDS)
                .build()

            webSocket = wsClient.newWebSocket(Request.Builder().url(wsUrl).build(), listener)
        }
    }

    /** "Yazıyor" sinyali gönder (soketten). Mesaj GÖNDERME hâlâ REST — bu yalnız efemer sinyal.
     *  Sunucu odanın üyesi olup olmadığını doğrular; değilsen sessizce yok sayar. */
    fun sendTyping(roomId: String) {
        webSocket?.send("""{"type":"typing","room_id":"$roomId"}""")
    }

    fun disconnect() {
        active = false
        webSocket?.close(1000, "logout")
        webSocket = null
    }

    private val listener = object : WebSocketListener() {
        override fun onMessage(webSocket: WebSocket, text: String) {
            runCatching {
                val env = gson.fromJson(text, Envelope::class.java) ?: return
                when (env.type) {
                    "message.created" -> env.data?.let { _incoming.tryEmit(gson.fromJson(it, MessageDto::class.java)) }
                    "feed.created" -> env.data?.let { _feedIncoming.tryEmit(gson.fromJson(it, FeedItemDto::class.java)) }
                    "presence.changed" -> env.data?.let {
                        val o = it.asJsonObject
                        _presence.tryEmit(o["user_id"].asString to o["online"].asBoolean)
                    }
                    "typing" -> env.data?.let {
                        val o = it.asJsonObject
                        _typing.tryEmit(o["room_id"].asString to o["user_id"].asString)
                    }
                }
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            active = false   // MVP: otomatik reconnect yok; sonraki connect() tekrar dener
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            active = false
        }
    }

    // Zarf: {"type":"message.created","data":{...MessageDto...}} (realtime birebir bunu gönderir).
    private data class Envelope(val type: String?, val data: JsonElement?)
}
