package com.bitirmeprojesi.universitynet.data.socket

import com.bitirmeprojesi.universitynet.data.network.dto.FeedItemDto
import com.bitirmeprojesi.universitynet.data.network.dto.CallEndedDto
import com.bitirmeprojesi.universitynet.data.network.dto.CallStartedDto
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingEndedDto
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingStartedDto
import com.bitirmeprojesi.universitynet.data.network.dto.ElOlayiDto
import com.bitirmeprojesi.universitynet.data.network.dto.PulseDto
import com.bitirmeprojesi.universitynet.data.network.dto.MessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.ReactionDto
import com.bitirmeprojesi.universitynet.data.network.dto.RoomDto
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
 * Faz 7'den beri kişiye özel olaylar da geliyor (`rt:user:*` → `meeting.started`); realtime-gateway
 * o kanalda tanımadığı her türü ilgili kullanıcının soketine aynen aktarıyor.
 *
 * Bağlanış: kabuk (öğrenci/öğretmen home) açılınca connect(); çıkışta disconnect(). Admin kullanmaz.
 * EK (bildirim düzeltmesi): soketin ömrü artık asıl olarak UYGULAMANIN ön planda olmasına bağlı —
 * UniversityNetApp, ProcessLifecycleOwner ile ON_START'ta connect / ON_STOP'ta disconnect eder.
 * Sebebi: açık soket = sunucuda "çevrimiçi" = push bastırılır (bkz. UniversityNetApp).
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

    // F14: mesaj "herkesten silindi" → (room_id, message_id). Baloncuk yerinde kalır,
    // içeriği "Bu mesaj silindi" ile değişir (satır durmalı, alıntı zinciri kopmasın).
    private val _deleted = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 32)
    val deleted: SharedFlow<Pair<String, String>> = _deleted.asSharedFlow()

    // F11: tepki değişti → (message_id, güncel özet). Yayındaki özette `mine` YOKTUR
    // (tepkiyi verene göre hesaplanmıştı; başkasının soketinde yanlış olurdu) → istemci
    // yalnız emoji+sayıyı günceller, kendi `mine` durumunu korur.
    private val _reactions = MutableSharedFlow<Pair<String, List<ReactionDto>>>(extraBufferCapacity = 32)
    val reactions: SharedFlow<Pair<String, List<ReactionDto>>> = _reactions.asSharedFlow()

    // Faz 7: canlı ders başladı. Bu olay `rt:user:<id>` kanalından gelir — yani ODAYA değil
    // KİŞİYE özeldir. Sunucu tarafında bilerek böyle: sohbet odasının id'si messaging'in
    // verisi, meeting-service onu bilmiyor. Kaçarsa sorun değil; kullanıcı zaten telefon
    // bildirimini alıyor (bu yalnız uygulama AÇIKKEN görünen anlık şerit).
    private val _meetingStarted = MutableSharedFlow<MeetingStartedDto>(extraBufferCapacity = 16)
    val meetingStarted: SharedFlow<MeetingStartedDto> = _meetingStarted.asSharedFlow()

    /** Canlı ders BİTTİ — "şu an canlı" şeridi anında kalksın. */
    private val _meetingEnded = MutableSharedFlow<MeetingEndedDto>(extraBufferCapacity = 16)
    val meetingEnded: SharedFlow<MeetingEndedDto> = _meetingEnded.asSharedFlow()

    // F13: grup adı/fotoğrafı değişti → güncel oda. Diğer üyelerin başlığı anında güncellensin.
    private val _roomUpdated = MutableSharedFlow<RoomDto>(extraBufferCapacity = 16)
    val roomUpdated: SharedFlow<RoomDto> = _roomUpdated.asSharedFlow()

    /** DM/grup araması başladı (`rt:user:<id>`). Arayan bunu ALMAZ — sunucu onu eler. */
    private val _callStarted = MutableSharedFlow<CallStartedDto>(extraBufferCapacity = 16)
    val callStarted: SharedFlow<CallStartedDto> = _callStarted.asSharedFlow()

    /** Arama bitti (`rt:user:<id>`). Şeridi kaldıran ekranlar ve zili susturan
     *  `GelenAramaMerkezi` bunu dinler. */
    private val _callEnded = MutableSharedFlow<CallEndedDto>(extraBufferCapacity = 16)
    val callEnded: SharedFlow<CallEndedDto> = _callEnded.asSharedFlow()

    /**
     * GRUP aramasını BAŞKA cihazımdan reddettim → bu cihazdaki zil de sussun.
     * Yalnız reddedene gelir; arama diğer üyeler için sürdüğü için `call.ended` değil.
     * Zarf `call.ended` ile aynı şekilde (`meeting_id` + `room_id`), o yüzden DTO paylaşılıyor.
     */
    private val _callRejected = MutableSharedFlow<CallEndedDto>(extraBufferCapacity = 16)
    val callRejected: SharedFlow<CallEndedDto> = _callRejected.asSharedFlow()

    /**
     * Asistan "şu an şu araca bakıyorum" diyor (araç ADI, örn. "ders_programim").
     * Cevap REST'ten tek parça dönüyor; bu akış yalnızca beklerken ne olup bittiğini
     * göstermek için — kaçırılırsa hiçbir şey bozulmaz.
     */
    // Blok 6 — ders içi etkileşim. Sunucu bunları `rt:user:<id>` zarfında yolluyor;
    // realtime-gateway'e DOKUNULMADI (yeni `type` koymak yetti).
    private val _handRaised = MutableSharedFlow<ElOlayiDto>(extraBufferCapacity = 32)
    private val _handLowered = MutableSharedFlow<ElOlayiDto>(extraBufferCapacity = 32)
    private val _pulse = MutableSharedFlow<PulseDto>(extraBufferCapacity = 16)

    private val _assistantStep = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val handRaised: SharedFlow<ElOlayiDto> = _handRaised.asSharedFlow()
    val handLowered: SharedFlow<ElOlayiDto> = _handLowered.asSharedFlow()
    val pulse: SharedFlow<PulseDto> = _pulse.asSharedFlow()
    val assistantStep: SharedFlow<String> = _assistantStep.asSharedFlow()

    /** Taze token al → WS aç. Zaten aktifse hiçbir şey yapmaz.
     *  Girişli değilken (login ekranı) hiç denemez — yoksa her ön plana gelişte boşuna
     *  refresh çağrısı giderdi. */
    fun connect() {
        if (active) return
        if (!auth.isLoggedIn()) return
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

            val ws = wsClient.newWebSocket(Request.Builder().url(wsUrl).build(), listener)
            // Token alınırken (ağ işi) arka plana geçilmiş olabilir → disconnect() bizden ÖNCE
            // koştuysa bu soket kimsenin tutmadığı, kapanmayan bir soket olarak kalırdı ve
            // kullanıcı sonsuza dek "çevrimiçi" görünüp hiç push alamazdı.
            if (!active) { ws.close(1000, "bye"); return@launch }
            webSocket = ws
        }
    }

    /** "Yazıyor" sinyali gönder (soketten). Mesaj GÖNDERME hâlâ REST — bu yalnız efemer sinyal.
     *  Sunucu odanın üyesi olup olmadığını doğrular; değilsen sessizce yok sayar. */
    fun sendTyping(roomId: String) {
        webSocket?.send("""{"type":"typing","room_id":"$roomId"}""")
    }

    /** Soketi kapat. Çıkışta VE uygulama arka plana geçince çağrılır (UniversityNetApp) —
     *  açık kalırsa sunucu bizi "çevrimiçi" sayıp push'u bastırır. */
    fun disconnect() {
        active = false
        webSocket?.close(1000, "bye")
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
                    // Aşağıdaki üçü messaging'in YENİ `_event` türleri. realtime-gateway'e
                    // hiç dokunulmadı: rt:room:* kanalı zarfı olduğu gibi aktarıyor.
                    "message.deleted" -> env.data?.let {
                        val o = it.asJsonObject
                        _deleted.tryEmit(o["room_id"].asString to o["message_id"].asString)
                    }
                    "reaction.updated" -> env.data?.let {
                        val o = it.asJsonObject
                        // DİZİ sınıfıyla çözülüyor, TypeToken'la değil: `fromJson(json, Type)`
                        // jenerik (<T> T fromJson) ve `Type` derleyiciye tip bilgisi TAŞIMAZ →
                        // Kotlin T'yi çıkaramaz ("not enough information to infer T").
                        // `Array<ReactionDto>::class.java` gerçek bir Class<Array<ReactionDto>>
                        // olduğu için T kendiliğinden belli olur.
                        val liste = gson.fromJson(o["reactions"], Array<ReactionDto>::class.java)
                            ?.toList().orEmpty()
                        _reactions.tryEmit(o["message_id"].asString to liste)
                    }
                    "room.updated" -> env.data?.let {
                        _roomUpdated.tryEmit(gson.fromJson(it, RoomDto::class.java))
                    }
                    "hand.raised" -> env.data?.let {
                        _handRaised.tryEmit(gson.fromJson(it, ElOlayiDto::class.java))
                    }
                    "hand.lowered" -> env.data?.let {
                        _handLowered.tryEmit(gson.fromJson(it, ElOlayiDto::class.java))
                    }
                    // Anketin üç hâli (açıldı/oy geldi/kapandı) TEK akışta: hepsi aynı
                    // nesnenin güncel hâlini taşıyor, ekran son gelene bakıyor.
                    "pulse.opened", "pulse.updated", "pulse.closed" -> env.data?.let {
                        _pulse.tryEmit(gson.fromJson(it, PulseDto::class.java))
                    }
                    "meeting.started" -> env.data?.let {
                        _meetingStarted.tryEmit(gson.fromJson(it, MeetingStartedDto::class.java))
                    }
                    "meeting.ended" -> env.data?.let {
                        _meetingEnded.tryEmit(gson.fromJson(it, MeetingEndedDto::class.java))
                    }
                    "call.started" -> env.data?.let {
                        _callStarted.tryEmit(gson.fromJson(it, CallStartedDto::class.java))
                    }
                    // Zilin susturulması ve bildirimin iptali burada DEĞİL
                    // `GelenAramaMerkezi`de: bu sınıf saf taşıyıcı olarak kalsın, zilin
                    // tüm yaşam döngüsü (aç / sustur / iptal et) tek yerde toplansın.
                    "call.ended" -> env.data?.let {
                        _callEnded.tryEmit(gson.fromJson(it, CallEndedDto::class.java))
                    }
                    "call.rejected" -> env.data?.let {
                        _callRejected.tryEmit(gson.fromJson(it, CallEndedDto::class.java))
                    }
                    // Asistan adım bildirimi. realtime-gateway DEĞİŞMEDİ: `rt:user:<id>`
                    // zarfı olduğu gibi aktarıldığı için sunucu tarafında yalnız yeni bir
                    // `type` eklemek yetti (F5 ve Faz 4'te kullanılan yolun aynısı).
                    "assistant.step" -> env.data?.let {
                        val o = it.asJsonObject
                        o.get("tool")?.asString?.let { ad -> _assistantStep.tryEmit(ad) }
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
