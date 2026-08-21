package com.bitirmeprojesi.universitynet.ui.messages

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.bitirmeprojesi.universitynet.data.network.dto.DirectoryProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.BoslukDto
import com.bitirmeprojesi.universitynet.data.network.dto.MessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.MessageSearchDto
import com.bitirmeprojesi.universitynet.data.network.dto.PublicProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.ReactionDto
import com.bitirmeprojesi.universitynet.data.network.dto.StudentProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.TeacherProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.RoomDto
import com.bitirmeprojesi.universitynet.data.network.dto.RoomMemberDto
import com.bitirmeprojesi.universitynet.data.network.dto.UserDto
import com.bitirmeprojesi.universitynet.data.repository.MediaScope
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.data.repository.DirectoryRepository
import com.bitirmeprojesi.universitynet.data.repository.MediaRepository
import com.bitirmeprojesi.universitynet.data.repository.MessagingRepository
import com.bitirmeprojesi.universitynet.data.socket.AppSocketManager
import com.bitirmeprojesi.universitynet.di.MediaAuthClient
import com.bitirmeprojesi.universitynet.di.NetworkModule
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.HttpException
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.min

/** Ataçla seçilip henüz gönderilmemiş dosya (önizleme + açıklama için). kind = image|video|audio|file. */
data class PendingAttachment(val uri: Uri, val kind: String, val fileName: String, val mime: String)

/**
 * Sohbet ekranı: iki seviye tek VM'de (Yapı/Dersler deseni). selectedRoom == null → oda listesi;
 * doluysa → o odanın mesajları. Gönderme REST (kendi mesajı hemen listeye eklenir).
 * Canlı ALMA (başkasının mesajı) SONRAKİ adım = WebSocket; şimdilik "Yenile" ile çekilir.
 */
@HiltViewModel
class MessagesViewModel @Inject constructor(
    private val messaging: MessagingRepository,
    private val directory: DirectoryRepository,
    private val academic: AcademicRepository,
    private val media: MediaRepository,
    private val auth: AuthRepository,
    private val socket: AppSocketManager,
    @MediaAuthClient private val mediaAuthClient: OkHttpClient,   // ExoPlayer datasource (video/ses, auth)
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    val myUserId: String = auth.currentUserId().orEmpty()   // mesaj hizalaması (kendi mi?)

    var rooms by mutableStateOf<List<RoomDto>>(emptyList())
        private set

    // Sohbet listesi araması — Keşfet'teki gibi MOBİLDE süzülür (oda sayısı küçük, sunucuya gerek yok).
    var roomQuery by mutableStateOf("")
        private set
    var selectedRoom by mutableStateOf<RoomDto?>(null)
        private set
    var messages by mutableStateOf<List<MessageDto>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var isSending by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    // Ataçla seçilip HENÜZ gönderilmemiş dosya (önizleme + açıklama için). null → önizleme kapalı.
    var pendingAttachment by mutableStateOf<PendingAttachment?>(null)
        private set

    // Belge açma: indirilip cache'e yazılan dosyanın FileProvider uri'si (ekran ACTION_VIEW ile açar), MIME'i.
    var fileToOpen by mutableStateOf<Uri?>(null)
        private set
    var fileToOpenMime: String? = null
        private set
    var downloadingMediaId by mutableStateOf<String?>(null)   // indirilen belge chip'inde spinner
        private set

    // Sesli mesaj kaydı (WhatsApp gibi basılı-tut). isRecording → kayıt çubuğu; recordingSeconds → sayaç.
    var isRecording by mutableStateOf(false)
        private set
    var recordingSeconds by mutableStateOf(0)
        private set
    private var recorder: MediaRecorder? = null
    private var recordFile: File? = null
    private var timerJob: Job? = null

    // ── Keşfet (Arkadaşlar/Rehber sekmesi) — Sohbetler ile AYNI VM örneği (kabukta paylaşılır) ──
    var people by mutableStateOf<List<UserDto>>(emptyList())   // identity rehberi: ad/rol (TAM liste)
        private set
    var peopleQuery by mutableStateOf("")
        private set
    var roleFilter by mutableStateOf<String?>(null)            // null=herkes, "student", "teacher"
        private set
    var departmentFilter by mutableStateOf<String?>(null)      // null=tüm bölümler, aksi halde department_id
        private set
    var departmentOptions by mutableStateOf<List<Pair<String, String>>>(emptyList())  // (id, ad)
        private set
    var peopleLoading by mutableStateOf(false)
        private set
    var peopleError by mutableStateOf<String?>(null)
        private set
    var openingDm by mutableStateOf(false)                     // kişiye dokununca DM açılırken
        private set

    // DM oda adını (boş name) çözmek için: peer_id → tam ad. Rehberden bir kez beslenir.
    // user_id → çevrimiçi mi (açılışta REST, sonrası WS presence.changed ile canlı)
    var onlineByUser by mutableStateOf<Map<String, Boolean>>(emptyMap()); private set
    // room_id → o odada "yazıyor" olan kişinin son sinyal zamanı (epoch ms). 4 sn sonra sönmüş sayılır.
    private var typingAt by mutableStateOf<Map<String, Long>>(emptyMap())

    private var namesById by mutableStateOf<Map<String, String>>(emptyMap())
    // peer_id → avatar_media_id (oda listesinde DM avatarı; rehberden beslenir).
    private var avatarById by mutableStateOf<Map<String, String?>>(emptyMap())
    // academic rehberi: user_id → bölüm bilgisi (Keşfet'te alt satır + bölüm filtresi).
    private var profileByUserId by mutableStateOf<Map<String, DirectoryProfileDto>>(emptyMap())

    init {
        loadRooms()
        loadDirectory()           // DM adlarını çözmek + Rehber sekmesini beslemek için
        socket.connect()          // kabuk açılınca WS (idempotent). Çıkışta onCleared → disconnect.
        observeSocket()
    }

    // ── Keşfet ──────────────────────────────────────────────────────────────
    // İki kaynak: identity rehberi (ad/rol) + academic rehberi (bölüm). user_id ile birleşir.
    fun loadDirectory() {
        peopleLoading = true; peopleError = null
        viewModelScope.launch {
            directory.directory()
                .onSuccess { list ->
                    people = list
                    namesById = list.associate { it.id to it.fullName }
                    avatarById = list.associate { it.id to it.avatarMediaId }
                }
                .onFailure { peopleError = it.toMessage() }
            // academic bölüm bilgisi — kritik değil: hata olsa liste yine çalışır (bölüm görünmez).
            academic.directory().onSuccess { profs ->
                profileByUserId = profs.associateBy { it.userId }
                departmentOptions = profs
                    .mapNotNull { p -> p.departmentId?.let { id -> p.departmentName?.let { name -> id to name } } }
                    .distinct()
                    .sortedBy { it.second }
            }
            peopleLoading = false
        }
    }

    fun onPeopleQueryChange(q: String) { peopleQuery = q }
    fun onRoleFilterChange(role: String?) { roleFilter = role }
    fun onDepartmentFilterChange(departmentId: String?) { departmentFilter = departmentId }

    /** Keşfet listesi: admin hariç + rol + bölüm + isim aramasına göre süzülür (hepsi mobilde, veri küçük). */
    val filteredPeople: List<UserDto>
        get() {
            val q = peopleQuery.trim().lowercase()
            return people.filter { u ->
                u.role != "admin" &&
                    (roleFilter == null || u.role == roleFilter) &&
                    (departmentFilter == null || profileByUserId[u.id]?.departmentId == departmentFilter) &&
                    (q.isBlank() || u.fullName.lowercase().contains(q))
            }
        }

    /** Kişinin bölüm adı (Keşfet alt satırı) — academic rehberinden; yoksa null. */
    fun departmentName(userId: String): String? = profileByUserId[userId]?.departmentName

    /** Bir kişiyle DM aç-veya-getir → odayı seç → onOpened() ile kabuk Sohbetler sekmesine geçer. */
    fun openDmWith(user: UserDto, onOpened: () -> Unit) {
        if (openingDm) return
        openingDm = true; errorMessage = null
        viewModelScope.launch {
            messaging.openDm(user.id)
                .onSuccess { room ->
                    namesById = namesById + (user.id to user.fullName)   // adı garantiye al
                    selectedRoom = room
                    loadMessages(room.id)
                    loadRooms()                                          // yeni oda listede görünsün
                    onOpened()
                }
                .onFailure { errorMessage = it.toMessage() }
            openingDm = false
        }
    }

    /** Oda başlığı: DM'de karşıdakinin adı, aksi halde odanın adı.
     *
     * Sıra: (1) sunucudan gelen peer_name — messaging'in users_read projeksiyonu, her zaman
     * güncel ve tam; (2) rehber anlık görüntüsü — eski yöntem, sadece yedek; (3) "Kullanıcı".
     * Eskiden yalnız (2) vardı: rehber uygulama açılışında BİR KEZ çekildiği için sonradan
     * kaydolan biri sana yazdığında adı çözülemiyor ve "Kullanıcı" görünüyordu. */
    fun displayName(room: RoomDto): String = when {
        room.type != "dm" -> room.name
        !room.peerName.isNullOrBlank() -> room.peerName
        else -> namesById[room.peerId] ?: "Kullanıcı"
    }

    fun onRoomQueryChange(q: String) { roomQuery = q }

    /** Sohbet listesi araması: aynı kutu HEM yerel süzmeyi HEM sunucu mesaj aramasını besler.
     *  Yerel süzme oda/kişi adına bakar (anında), sunucu araması mesaj GEÇMİŞİNE (F12) —
     *  mobildeki süzme yalnız yüklü son mesajı görebildiği için tek başına yetmiyordu. */
    fun onRoomSearchChange(q: String) {
        onRoomQueryChange(q)
        onSearchQueryChange(q)      // oda seçili değilken tüm sohbetlerde arar
    }

    /** Sohbet listesi: oda adına/DM'de kişi adına ve son mesaj metnine göre süzülür.
     *  Sıralama bozulmaz (sunucu son mesaja göre sıralı gönderiyor). */
    val filteredRooms: List<RoomDto>
        get() {
            val q = roomQuery.trim().lowercase()
            if (q.isBlank()) return rooms
            return rooms.filter { r ->
                displayName(r).lowercase().contains(q) ||
                    (r.lastMessageContent?.lowercase()?.contains(q) == true)
            }
        }

    /** Sohbet listesi önizleme satırı: "Ali: merhaba" / "📷 Fotoğraf" / "" (hiç mesaj yok).
     *  Medya metnini İSTEMCİ üretir — sunucu yalnız media_kind gönderir (dil/emoji sunucuya sızmaz). */
    fun lastMessagePreview(room: RoomDto): String {
        val govde = when {
            // F14: silinen mesajın içeriği sunucuda boşaltıldı → metni istemci yazar.
            room.lastMessageIsDeleted -> "Bu mesaj silindi"
            !room.lastMessageContent.isNullOrBlank() -> room.lastMessageContent
            room.lastMessageMediaKind == "image" -> "📷 Fotoğraf"
            room.lastMessageMediaKind == "video" -> "🎬 Video"
            room.lastMessageMediaKind == "audio" -> "🎤 Sesli mesaj"
            room.lastMessageMediaKind == "file"  -> "📎 Belge"
            else -> return ""
        }
        // DM'de kimin yazdığı belli → ön ek yok. Ders/grupta "Ali: ..." (kendi mesajında "Sen: ...").
        if (room.type == "dm") return govde
        val kim = if (room.lastMessageSenderId == myUserId) "Sen"
                  else room.lastMessageSenderName ?: namesById[room.lastMessageSenderId]
        return if (kim.isNullOrBlank()) govde else "$kim: $govde"
    }

    /** Oda görseli: DM'de karşıdakinin avatarı, GRUPTA grubun kendi fotoğrafı (F13),
     *  ders odasında null (ikon kalır — görünümünü kullanıcı yönetmiyor). */
    fun roomAvatarMediaId(room: RoomDto): String? = when (room.type) {
        "dm" -> room.peerAvatarMediaId ?: avatarById[room.peerId]
        "group" -> room.avatarMediaId
        else -> null
    }

    // Canlı gelen mesaj iki yeri birden günceller:
    //   • AÇIK oda      → baloncuğa ekle + okundu işaretle (bakıyorsun, sayaç artmasın)
    //   • DİĞER odalar  → sohbet listesinde son mesajı değiştir + okunmamış +1 + odayı başa taşı
    // Sayaç CANLIDA istemcide artar; sunucudaki last_read_at asıl doğruluk kaynağıdır
    // (uygulama yeniden açılınca sunucudan gelen sayı geçerli olur).
    private fun observeSocket() {
        viewModelScope.launch {
            socket.presence.collect { (userId, online) ->
                onlineByUser = onlineByUser + (userId to online)
            }
        }
        viewModelScope.launch {
            socket.typing.collect { (roomId, _) ->
                typingAt = typingAt + (roomId to System.currentTimeMillis())
                // Sönme zamanlayıcısı — İKİ tuzak birden var:
                //  1) collect'in lambda'sı CoroutineScope DEĞİL → içeride düz `launch` DERLENMEZ;
                //     bu yüzden açıkça viewModelScope kullanılır.
                //  2) State'i "tazelemek" (aynı içerikli yeni Map) YETMEZ: mutableStateOf yapısal
                //     eşitliğe bakar, eşit haritada recomposition olmaz → "yazıyor…" ekranda asılı
                //     kalırdı. Bu yüzden kaydı gerçekten SİLİYORUZ.
                viewModelScope.launch {
                    delay(4_100)
                    val son = typingAt[roomId]
                    if (son != null && System.currentTimeMillis() - son >= 4_000) {
                        typingAt = typingAt - roomId
                    }
                }
            }
        }
        viewModelScope.launch {
            socket.incoming.collect { m ->
                if (m.roomId == selectedRoom?.id) {
                    appendMessage(m)
                    if (m.senderId != myUserId) markRoomRead(m.roomId)   // açık odada okundu say
                }
                typingAt = typingAt - m.roomId       // mesaj geldi → "yazıyor" biter
                applyIncomingToRoomList(m)
            }
        }
        // ── Faz 4'ün canlı olayları ──────────────────────────────────────────
        // Üçü de messaging'in YENİ `_event` türleri; realtime-gateway değişmedi.
        viewModelScope.launch {
            socket.deleted.collect { (roomId, messageId) ->
                if (roomId == selectedRoom?.id) markDeletedLocally(messageId)
                // Sohbet listesindeki önizleme de "silindi"ye dönsün (o mesaj son mesajsa).
                rooms = rooms.map { r ->
                    if (r.id == roomId && r.lastMessageContent != null)
                        r.copy(lastMessageContent = null, lastMessageMediaKind = null,
                               lastMessageIsDeleted = true)
                    else r
                }
            }
        }
        viewModelScope.launch {
            socket.reactions.collect { (messageId, ozet) -> applyLiveReactions(messageId, ozet) }
        }
        viewModelScope.launch {
            socket.roomUpdated.collect { room -> applyLiveRoomUpdate(room) }
        }
    }

    /** Gelen mesajı sohbet listesine yansıt: önizleme + rozet + sıralama. */
    private fun applyIncomingToRoomList(m: MessageDto) {
        val idx = rooms.indexOfFirst { it.id == m.roomId }
        if (idx < 0) { loadRooms(); return }        // listede olmayan oda (yeni DM) → tazele
        val room = rooms[idx]
        val benimMi = m.senderId == myUserId
        val acikOda = m.roomId == selectedRoom?.id
        val guncel = room.copy(
            lastMessageContent = m.content,
            lastMessageMediaKind = m.mediaKind,
            lastMessageSenderId = m.senderId,
            lastMessageSenderName = m.senderName,
            lastMessageAt = m.createdAt,
            // kendi mesajın ve açık odadaki mesaj okunmamış sayılmaz
            unreadCount = if (benimMi || acikOda) room.unreadCount else room.unreadCount + 1,
        )
        rooms = listOf(guncel) + rooms.filterIndexed { i, _ -> i != idx }   // en üste taşı
    }

    /** Odayı okundu işaretle: sunucuya bildir + listedeki rozeti anında sıfırla. */
    private fun markRoomRead(roomId: String) {
        rooms = rooms.map { if (it.id == roomId) it.copy(unreadCount = 0) else it }
        viewModelScope.launch { messaging.markRead(roomId) }
    }

    /** DM'lerdeki karşı tarafların çevrimiçi durumunu bir kez sor (sonrası canlı gelir). */
    private fun loadPresence(list: List<RoomDto>) {
        val peers = list.mapNotNull { it.peerId }.distinct()
        if (peers.isEmpty()) return
        viewModelScope.launch {
            onlineByUser = onlineByUser + messaging.presence(peers)
            // F22: çevrimdışı olanların "son görülme"si (çevrimiçi olanınki gösterilmeyecek).
            loadLastSeen(peers.filter { onlineByUser[it] != true })
        }
    }

    // ── Kişi kartı (F4) ──────────────────────────────────────────────────────
    // Açık kart: identity profili + academic bölümü birleşir. selectedProfile null → kart kapalı.
    var selectedProfile by mutableStateOf<PublicProfileDto?>(null); private set
    var profileLoading by mutableStateOf(false); private set

    // Rol-özgü ayrıntı: öğretmende ünvan/hakkında/ofis, öğrencide fakülte/bölüm/sınıf.
    // İkisi de academic'ten gelir; kartta hangisi doluysa o gösterilir.
    var selectedTeacher by mutableStateOf<TeacherProfileDto?>(null); private set
    var selectedStudent by mutableStateOf<StudentProfileDto?>(null); private set

    /** Kişi kartını aç. Ad/rol elde varsa (rehber/oda) hemen gösterilir, ayrıntı arkadan gelir. */
    fun openProfile(userId: String, bilinenAd: String? = null, bilinenRol: String? = null,
                    bilinenAvatar: String? = null) {
        selectedProfile = PublicProfileDto(userId, bilinenAd ?: "", bilinenRol ?: "", bilinenAvatar)
        selectedTeacher = null; selectedStudent = null     // önceki kişinin bilgisi kalmasın
        profileLoading = true
        viewModelScope.launch {
            directory.profile(userId)
                .onSuccess { selectedProfile = it }
                .onFailure { /* elde bilinen bilgi kalsın; kart yine açılır */ }
            // Rol identity'den kesinleşince rol-özgü ayrıntıyı academic'ten çek. Profili hiç
            // oluşmamışsa 404 gelir — hata DEĞİL, kart o bölüm olmadan görünür.
            when (selectedProfile?.role) {
                "teacher" -> academic.getTeacherProfile(userId).onSuccess { selectedTeacher = it }
                "student" -> academic.getStudentProfile(userId).onSuccess { selectedStudent = it }
            }
            profileLoading = false
        }
    }

    fun closeProfile() { selectedProfile = null; selectedTeacher = null; selectedStudent = null }

    /** Kart için bölüm adı (academic rehberinden) ve çevrimiçi durumu. */
    fun profileDepartment(userId: String): String? = profileByUserId[userId]?.departmentName
    fun isUserOnline(userId: String): Boolean = onlineByUser[userId] == true

    /** Kart üzerinden DM aç. */
    fun openDmWithId(userId: String, onOpened: () -> Unit) {
        val kisi = people.firstOrNull { it.id == userId }
        if (kisi != null) { openDmWith(kisi, onOpened); return }
        // rehberde yoksa (ör. ders odasından açıldı) doğrudan oda aç
        viewModelScope.launch {
            messaging.openDm(userId)
                .onSuccess { room -> selectedRoom = room; loadMessages(room.id); loadRooms(); onOpened() }
                .onFailure { errorMessage = it.toMessage() }
        }
    }

    /** Karşı taraf çevrimiçi mi (DM odası için). */
    fun isPeerOnline(room: RoomDto): Boolean =
        room.type == "dm" && room.peerId != null && onlineByUser[room.peerId] == true

    /** Bu odada birileri şu an yazıyor mu (son sinyalden 4 sn içindeyse). */
    fun isTyping(roomId: String): Boolean =
        (typingAt[roomId] ?: 0L) > System.currentTimeMillis() - 4_000

    /** Kullanıcı yazdıkça çağrılır. Sunucuyu boğmamak için 2 sn'de bir sinyal gönderilir. */
    private var sonTypingGonderim = 0L
    fun onTyping(roomId: String) {
        val simdi = System.currentTimeMillis()
        if (simdi - sonTypingGonderim < 2_000) return
        sonTypingGonderim = simdi
        socket.sendTyping(roomId)
    }

    private fun appendMessage(m: MessageDto) {
        if (messages.none { it.id == m.id }) messages = messages + m   // id ile dedup
    }

    fun loadRooms() {
        isLoading = true; errorMessage = null
        viewModelScope.launch {
            messaging.myRooms()
                .onSuccess { rooms = it; loadPresence(it) }
                .onFailure { errorMessage = it.toMessage() }
            isLoading = false
        }
    }

    fun openRoom(room: RoomDto) {
        selectedRoom = room
        members = emptyList()        // önceki grubun üyeleri sızmasın (amGroupAdmin yanlış hesaplanır)
        resetChatEkstralari()
        loadMessages(room.id)
        if (room.unreadCount > 0) markRoomRead(room.id)   // açtın → okundu
        // Üye listesi ÜÇ özelliği birden besliyor: F15 okundu tiki (üyelerin last_read_at'i) ·
        // F20 @bahsetme listesi · silme/sabitleme yetkisi. Bu yüzden oda açılışında sessizce çekilir.
        // DM'de de ŞART: çift tik karşı tarafın last_read_at'inden türetiliyor, üye listesi
        // olmadan tik hiç görünmezdi (DM'de yalnız 2 satır → maliyeti yok denecek kadar az).
        loadMembers(room.id)
        if (room.type == "dm") loadLastSeen(listOfNotNull(room.peerId))   // F22: "son görülme"
    }

    fun backToRooms() {
        selectedRoom = null
        messages = emptyList()
        members = emptyList()
        errorMessage = null
        resetChatEkstralari()
    }

    /** Sohbetten çıkarken/oda değişirken sohbete özgü geçici durumları temizle.
     *  Yapılmazsa önceki odanın alıntısı, arama sonucu ya da seçili mesajı yeni odada görünür. */
    private fun resetChatEkstralari() {
        replyingTo = null
        // Oda açılınca arama kapanır (WhatsApp da öyle): sonuçlar kalsaydı geri dönüldüğünde
        // liste süzülü ama sonuçsuz görünürdü.
        roomQuery = ""
        searchOpen = false; searchQuery = ""; searchResults = emptyList(); searchIndex = 0
        galleryOpen = false
        mentionQuery = null; pickedMentions = emptyMap()
        messageDraft = ""
        scrollToMessageId = null
    }

    // ── Gruplar (F5) ─────────────────────────────────────────────────────────
    // Grup KURMA ekranı: ad + rehberden çoklu kişi seçimi (Keşfet listesi yeniden kullanılır).
    var groupCreating by mutableStateOf(false); private set    // ekran açık mı
    var groupName by mutableStateOf(""); private set
    var groupPicked by mutableStateOf<Set<String>>(emptySet()); private set
    var groupBusy by mutableStateOf(false); private set        // kurma/üye işlemi sürüyor

    // Açık grubun üye listesi (grup ekranı) + benim o gruptaki rolüm.
    var members by mutableStateOf<List<RoomMemberDto>>(emptyList()); private set
    var membersOpen by mutableStateOf(false); private set

    fun startGroupCreate() {
        groupCreating = true; groupName = ""; groupPicked = emptySet()
        errorMessage = null      // sohbetten kalan hata yeni ekranda görünmesin
    }
    fun cancelGroupCreate() { groupCreating = false }
    fun onGroupNameChange(v: String) { groupName = v }
    fun toggleGroupPick(userId: String) {
        groupPicked = if (userId in groupPicked) groupPicked - userId else groupPicked + userId
    }

    /** Grubu kur → odayı aç. Kurucu sunucuda otomatik yönetici olur. */
    fun createGroup(onOpened: () -> Unit = {}) {
        val ad = groupName.trim()
        if (ad.isBlank() || groupBusy) return
        groupBusy = true; errorMessage = null
        viewModelScope.launch {
            messaging.createGroup(ad, groupPicked.toList())
                .onSuccess { room ->
                    groupCreating = false
                    loadRooms()
                    selectedRoom = room
                    members = emptyList()
                    loadMessages(room.id)
                    onOpened()
                }
                .onFailure { errorMessage = it.toMessage() }
            groupBusy = false
        }
    }

    /** Grup başlığına dokununca: üye listesini aç (sunucudan tazele). */
    // ── Blok 5: ortak boş saat ───────────────────────────────────────────────
    // Grup üyelerinin kesişen boşlukları. Sunucu KİMSENİN programını döndürmüyor; burada
    // da yalnız aralıklar tutuluyor — ekranda "kim ne zaman derste" gösterilemez.
    var boslukAcik by mutableStateOf(false); private set
    var bosluklar by mutableStateOf<List<BoslukDto>>(emptyList()); private set
    var boslukProgramsiz by mutableStateOf<List<String>>(emptyList()); private set
    var boslukYukleniyor by mutableStateOf(false); private set
    var boslukKisiSayisi by mutableStateOf(0); private set

    /** Odanın üyeleri için ortak boşlukları çek. Üye listesi zaten oda açılışında geldi. */
    fun ortakBoslukBul(enAzDakika: Int = 60) {
        val uyeler = members.map { it.userId }
        if (uyeler.isEmpty()) return
        boslukAcik = true; boslukYukleniyor = true; bosluklar = emptyList()
        viewModelScope.launch {
            academic.ortakBosluk(uyeler, enAzDakika)
                .onSuccess {
                    bosluklar = it.araliklar
                    boslukProgramsiz = it.programsiz
                    boslukKisiSayisi = it.kisiSayisi
                }
                .onFailure { errorMessage = it.toMessage() }
            boslukYukleniyor = false
        }
    }

    fun boslukKapat() { boslukAcik = false }

    /** Programsız kişilerin adı — uyarı metninde gösterilecek (rehberden çözülüyor). */
    fun boslukProgramsizAdlar(): String =
        boslukProgramsiz.joinToString(", ") { namesById[it] ?: "bir kişi" }

    fun openMembers() {
        val room = selectedRoom ?: return
        membersOpen = true
        viewModelScope.launch {
            messaging.members(room.id)
                .onSuccess { members = it }
                .onFailure { errorMessage = it.toMessage() }
        }
    }

    fun closeMembers() { membersOpen = false }

    /** Açık oda kullanıcı grubu mu? Ders odasında üyelik academic olaylarından gelir →
     *  ekle/çıkar/ayrıl düğmeleri gösterilmez (uçlar zaten 403 döner). */
    val isGroupRoom: Boolean
        get() = selectedRoom?.type == "group"

    /** Bu odada yönetici miyim (üye ekle/çıkar düğmeleri buna göre görünür). */
    val amGroupAdmin: Boolean
        get() = members.firstOrNull { it.userId == myUserId }?.role == "admin"

    /** Rehberde olup gruba HENÜZ eklenmemiş kişiler (üye ekle listesi). */
    val addableUsers: List<UserDto>
        get() {
            val uyeler = members.map { it.userId }.toSet()
            return people.filter { it.role != "admin" && it.id !in uyeler }
        }

    fun addMembers(userIds: List<String>) {
        val room = selectedRoom ?: return
        if (userIds.isEmpty() || groupBusy) return
        groupBusy = true
        viewModelScope.launch {
            messaging.addMembers(room.id, userIds)
                .onSuccess { members = it }
                .onFailure { errorMessage = it.toMessage() }
            groupBusy = false
        }
    }

    fun removeMember(userId: String) {
        val room = selectedRoom ?: return
        viewModelScope.launch {
            messaging.removeMember(room.id, userId)
                .onSuccess { members = members.filterNot { it.userId == userId } }
                .onFailure { errorMessage = it.toMessage() }
        }
    }

    /** Gruptan ayrıl → oda listeden düşer, sohbet kapanır. */
    fun leaveGroup() {
        val room = selectedRoom ?: return
        viewModelScope.launch {
            messaging.leaveRoom(room.id)
                .onSuccess {
                    membersOpen = false
                    backToRooms()
                    loadRooms()
                }
                .onFailure { errorMessage = it.toMessage() }
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Faz 4 — sohbet olgunluğu (F10–F22). Hepsi messaging-service'in yeni uçlarına dayanır.
    // ══════════════════════════════════════════════════════════════════════════

    private val myRole: String = auth.currentRole().orEmpty()

    /** Uzun basılan mesaj — eylem sayfası (yanıtla/tepki/kopyala/ilet/sabitle/sil) bunun üstünde açılır. */
    var actionMessage by mutableStateOf<MessageDto?>(null); private set
    fun openActions(m: MessageDto) { if (!m.isDeleted) actionMessage = m }
    fun closeActions() { actionMessage = null }

    // ── F10: yanıtlama ───────────────────────────────────────────────────────
    /** Yanıtlanmakta olan mesaj (input üstündeki alıntı şeridi). null → normal gönderim. */
    var replyingTo by mutableStateOf<MessageDto?>(null); private set
    /** Ekranın zıplaması istenen mesaj (alıntıya dokununca). Ekran kaydırıp tüketir. */
    var scrollToMessageId by mutableStateOf<String?>(null); private set

    fun startReply(m: MessageDto) { replyingTo = m; actionMessage = null }
    fun cancelReply() { replyingTo = null }

    /** Alıntıya dokunuldu → o mesaja zıpla. Mesaj yüklü listede yoksa (çok eski) sessizce geçilir. */
    fun jumpToMessage(messageId: String?) {
        if (messageId == null) return
        if (messages.any { it.id == messageId }) scrollToMessageId = messageId
        else errorMessage = "Yanıtlanan mesaj bu ekranda yüklü değil."
    }
    fun consumeScrollTarget() { scrollToMessageId = null }

    // ── F20: @bahsetme ───────────────────────────────────────────────────────
    // Metin kutusu VM'de tutuluyor: bahsetme algılaması ve alıntı/gönderim mantığı aynı yerde olsun.
    var messageDraft by mutableStateOf(""); private set
    /** "@" sonrası yazılan önek (null → öneri listesi kapalı). */
    var mentionQuery by mutableStateOf<String?>(null); private set
    // Seçilen bahsetmeler: "@Ad Soyad" metni → user_id. Gönderirken metinde HÂLÂ duranlar taşınır
    // (kullanıcı yazıyı silmişse bahsetme de düşer).
    private var pickedMentions by mutableStateOf<Map<String, String>>(emptyMap())

    fun onDraftChange(text: String, roomId: String) {
        messageDraft = text
        onTyping(roomId)
        // Son "@"den sonra BOŞLUK yoksa öneri listesi açılır. Basit ve yeterli: imleç konumu
        // takip edilmiyor (Compose'da ayrı bir TextFieldValue durumu gerektirirdi).
        val son = text.substringAfterLast('@', missingDelimiterValue = "")
        mentionQuery = if (text.contains('@') && !son.contains(' ') && son.length <= 20) son else null
    }

    /** Bahsetme önerileri: odanın üyeleri (rehberin tamamı DEĞİL — odada olmayan anılamaz). */
    val mentionCandidates: List<RoomMemberDto>
        get() {
            val q = mentionQuery?.trim()?.lowercase() ?: return emptyList()
            if (selectedRoom?.type == "dm") return emptyList()      // DM'de bahsetmenin anlamı yok
            return members
                .filter { it.userId != myUserId && !it.fullName.isNullOrBlank() }
                .filter { q.isBlank() || it.fullName!!.lowercase().contains(q) }
                .take(6)
        }

    /** Öneriden kişi seçildi → metindeki yarım "@xxx" tamamlanır, id kaydedilir. */
    fun pickMention(member: RoomMemberDto) {
        val ad = member.fullName ?: return
        val etiket = "@$ad"
        messageDraft = messageDraft.substringBeforeLast('@') + "$etiket "
        pickedMentions = pickedMentions + (etiket to member.userId)
        mentionQuery = null
    }

    /** Gönderim anında geçerli olan bahsetmeler: etiketi metinde HÂLÂ duranlar. */
    private fun gecerliMentionlar(text: String): List<String> =
        pickedMentions.filterKeys { text.contains(it) }.values.distinct()

    // ── F14: silme ───────────────────────────────────────────────────────────
    /** "Herkesten sil" yetkisi: gönderen · grup yöneticisi · ders öğretmeni · sistem admini.
     *  (Sunucu aynı kuralı uyguluyor; burada yalnız menüde gereksiz seçenek göstermemek için.) */
    fun canDeleteForAll(m: MessageDto): Boolean {
        if (m.isDeleted) return false
        if (m.senderId == myUserId) return true
        val odadakiRolum = members.firstOrNull { it.userId == myUserId }?.role
        return odadakiRolum == "admin" || odadakiRolum == "teacher" || myRole == "admin"
    }

    /** "Benden sil": mesaj yalnız BENİM listemden düşer (karşı taraf görmeye devam eder). */
    fun deleteForMe(messageId: String) {
        actionMessage = null
        viewModelScope.launch {
            messaging.hideMessage(messageId)
                .onSuccess { messages = messages.filterNot { it.id == messageId } }
                .onFailure { errorMessage = it.toMessage() }
        }
    }

    /** "Herkesten sil": içerik herkes için gider. Satır kalır → alıntı zinciri kopmaz. */
    fun deleteForEveryone(messageId: String) {
        actionMessage = null
        viewModelScope.launch {
            messaging.deleteMessageForAll(messageId)
                .onSuccess { markDeletedLocally(messageId) }
                .onFailure { errorMessage = it.toMessage() }
        }
    }

    /** Silinen mesajı yerelde boşalt (kendi işlemim ya da WS'ten gelen `message.deleted`). */
    private fun markDeletedLocally(messageId: String) {
        messages = messages.map {
            if (it.id == messageId)
                it.copy(content = null, mediaId = null, mediaKind = null,
                        isDeleted = true, reactions = emptyList())
            else it
        }
        // Alıntısı bu mesaja bakan baloncuklar da "silindi" görünmeli (sunucu da öyle döndürüyor).
        messages = messages.map {
            if (it.replyToId == messageId)
                it.copy(replyToContent = null, replyToMediaKind = null, replyToIsDeleted = true)
            else it
        }
        if (replyingTo?.id == messageId) replyingTo = null
        if (selectedRoom?.pinnedMessageId == messageId) {
            selectedRoom = selectedRoom?.copy(pinnedMessageId = null, pinnedContent = null)
        }
    }

    // ── F11: emoji tepkisi ───────────────────────────────────────────────────
    /** Tepki koy / değiştir / kaldır. Aynı emojiye tekrar dokunmak kaldırır (WhatsApp deseni). */
    fun toggleReaction(messageId: String, emoji: String) {
        actionMessage = null
        val mevcut = messages.firstOrNull { it.id == messageId }
            ?.reactions.orEmpty().firstOrNull { it.mine }
        viewModelScope.launch {
            val sonuc = if (mevcut?.emoji == emoji) messaging.removeReaction(messageId)
                        else messaging.setReaction(messageId, emoji)
            sonuc
                .onSuccess { ozet -> applyReactions(messageId, ozet) }
                .onFailure { errorMessage = it.toMessage() }
        }
    }

    private fun applyReactions(messageId: String, ozet: List<ReactionDto>) {
        messages = messages.map { if (it.id == messageId) it.copy(reactions = ozet) else it }
    }

    /** WS'ten gelen tepki güncellemesi: `mine` YOK (tepkiyi verene göre hesaplanmıştı) →
     *  kendi durumumu yerelde koruyup yalnız emoji+sayıyı tazeliyorum. */
    private fun applyLiveReactions(messageId: String, gelen: List<ReactionDto>) {
        val benimki = messages.firstOrNull { it.id == messageId }
            ?.reactions.orEmpty().firstOrNull { it.mine }?.emoji
        applyReactions(messageId, gelen.map { it.copy(mine = it.emoji == benimki) })
    }

    // ── F13: grup adı / fotoğrafı ────────────────────────────────────────────
    var groupEditOpen by mutableStateOf(false); private set
    fun openGroupEdit() { groupEditOpen = true }
    fun closeGroupEdit() { groupEditOpen = false }

    fun renameGroup(yeniAd: String) {
        val room = selectedRoom ?: return
        val ad = yeniAd.trim()
        if (ad.isBlank() || groupBusy) return
        groupBusy = true
        viewModelScope.launch {
            messaging.updateRoom(room.id, name = ad)
                .onSuccess { applyRoomUpdate(it) }
                .onFailure { errorMessage = it.toMessage() }
            groupBusy = false
        }
    }

    /** Grup fotoğrafı: seç → küçült → media-service'e yükle → odaya bağla. */
    fun changeGroupPhoto(uri: Uri) {
        val room = selectedRoom ?: return
        if (groupBusy) return
        groupBusy = true; errorMessage = null
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { readAndDownsize(uri, maxDim = 512) }
            if (bytes == null) {
                errorMessage = "Fotoğraf okunamadı."
            } else {
                // Kapsam ODA: fotoğrafı yalnız oda üyeleri indirebilsin (media-service üyeliği
                // messaging'e sorar). Avatar gibi herkese açık DEĞİL — grup gizli olabilir.
                media.upload(bytes, "grup.jpg", "image/jpeg", MediaScope.room(room.id))
                    .onSuccess { m ->
                        messaging.updateRoom(room.id, avatarMediaId = m.id)
                            .onSuccess { applyRoomUpdate(it) }
                            .onFailure { errorMessage = it.toMessage() }
                    }
                    .onFailure { errorMessage = it.toMessage() }
            }
            groupBusy = false
        }
    }

    fun removeGroupPhoto() {
        val room = selectedRoom ?: return
        if (groupBusy) return
        groupBusy = true
        viewModelScope.launch {
            messaging.updateRoom(room.id, clearAvatar = true)
                .onSuccess { applyRoomUpdate(it) }
                .onFailure { errorMessage = it.toMessage() }
            groupBusy = false
        }
    }

    /** Sunucudan dönen güncel odayı hem açık sohbete hem listeye yaz (tek yerden). */
    private fun applyRoomUpdate(room: RoomDto) {
        if (selectedRoom?.id == room.id) selectedRoom = room
        rooms = rooms.map { if (it.id == room.id) room else it }
    }

    /** WS'ten gelen oda güncellemesi — BAŞKASININ yaptığı değişiklik.
     *  Yalnız herkese ait alanlar alınır: `muted_until` KİŞİSELDİR, yayındaki değer
     *  değişikliği yapan kişinindir → kendi sessizlik durumumu ezmemeli. */
    private fun applyLiveRoomUpdate(gelen: RoomDto) {
        fun birlestir(eski: RoomDto) = eski.copy(
            name = gelen.name,
            avatarMediaId = gelen.avatarMediaId,
            pinnedMessageId = gelen.pinnedMessageId,
            pinnedContent = gelen.pinnedContent,
        )
        if (selectedRoom?.id == gelen.id) selectedRoom = birlestir(selectedRoom!!)
        rooms = rooms.map { if (it.id == gelen.id) birlestir(it) else it }
    }

    // ── F15: okundu tiki ─────────────────────────────────────────────────────
    /** Bu mesajı kaç kişi okudu (gönderenin kendisi sayılmaz).
     *  Kural: üyenin last_read_at'i mesajın created_at'inden SONRAYSA okumuştur.
     *
     *  Burada metin karşılaştırması GÜVENLİ (isMuted'ın aksine): iki zaman da AYNI sunucudan,
     *  aynı biçimde (UTC +00:00) geliyor → sözlük sırası zaman sırasıyla örtüşüyor. Tek kusur,
     *  mikrosaniyesi tam 0 olan bir zaman damgasında Python'un kesri hiç yazmaması (aynı saniye
     *  içinde sıralama şaşabilir) — tik göstergesi için önemsiz.
     *  Mesaj başına okundu satırı tutulmadığı için (mesaj×üye kadar satır olurdu) bu
     *  türetme yapılıyor — [[SERVICES]]'teki `read_receipts` tablosu bilerek yazılmadı. */
    fun readCount(m: MessageDto): Int =
        members.count { it.userId != m.senderId && (it.lastReadAt ?: "") > m.createdAt }

    /** DM'de çift tik: karşı taraf okudu mu. Grup/ders odasında readCount kullanılır. */
    fun isReadByPeer(m: MessageDto): Boolean {
        val room = selectedRoom ?: return false
        if (room.type != "dm" || m.senderId != myUserId) return false
        val peer = room.peerId ?: return false
        return (members.firstOrNull { it.userId == peer }?.lastReadAt ?: "") > m.createdAt
    }

    /** Üye listesini sessizce çek (hata gösterilmez: tik/bahsetme olmadan da sohbet çalışır). */
    private fun loadMembers(roomId: String) {
        viewModelScope.launch {
            messaging.members(roomId).onSuccess { if (selectedRoom?.id == roomId) members = it }
        }
    }

    // ── F16: sessize alma ────────────────────────────────────────────────────
    /** Oda sessize alınmış mı (süresi GEÇMEMİŞSE). Sunucu süresi dolmuş kaydı temizlemez.
     *
     *  DİKKAT: ISO metinleri DÜZ KARŞILAŞTIRILAMAZ — sunucu UTC (+00:00), telefon yerel
     *  saat diliminde (+03:00) yazar; metin sıralaması saat dilimini bilmediği için
     *  "sessiz mi" sorusuna yanlış cevap verirdi. Bu yüzden gerçekten ayrıştırılıyor.
     *  Bozuk/beklenmedik biçimde "sessiz değil" kabul edilir (bildirim susmaktansa gelsin). */
    fun isMuted(room: RoomDto): Boolean {
        val until = room.mutedUntil ?: return false
        return runCatching {
            java.time.OffsetDateTime.parse(until).isAfter(java.time.OffsetDateTime.now())
        }.getOrDefault(false)
    }

    /** Sessize al / sessizliği kaldır. until=null → süresiz. */
    fun toggleMute(room: RoomDto, until: String? = null) {
        viewModelScope.launch {
            val sonuc = if (isMuted(room)) messaging.unmute(room.id) else messaging.mute(room.id, until)
            sonuc
                .onSuccess { applyRoomUpdate(it) }        // muted_until KİŞİSEL → doğrudan yazılır
                .onFailure { errorMessage = it.toMessage() }
        }
    }

    // ── F17: sabitleme ───────────────────────────────────────────────────────
    /** Sabitleme yetkisi: DM'de iki taraf da, grupta yönetici, ders odasında öğretmen. */
    val canPin: Boolean
        get() {
            val room = selectedRoom ?: return false
            if (room.type == "dm") return true
            val rol = members.firstOrNull { it.userId == myUserId }?.role
            return rol == "admin" || rol == "teacher"
        }

    fun pinMessage(messageId: String) {
        val room = selectedRoom ?: return
        actionMessage = null
        viewModelScope.launch {
            messaging.pin(room.id, messageId)
                .onSuccess { applyRoomUpdate(it) }
                .onFailure { errorMessage = it.toMessage() }
        }
    }

    fun unpinMessage() {
        val room = selectedRoom ?: return
        viewModelScope.launch {
            messaging.unpin(room.id)
                .onSuccess { applyRoomUpdate(it) }
                .onFailure { errorMessage = it.toMessage() }
        }
    }

    // ── F12: arama ───────────────────────────────────────────────────────────
    var searchOpen by mutableStateOf(false); private set
    var searchQuery by mutableStateOf(""); private set
    var searchResults by mutableStateOf<List<MessageSearchDto>>(emptyList()); private set
    var searchBusy by mutableStateOf(false); private set
    private var searchJob: Job? = null

    // Sohbet İÇİ aramada eşleşmeler arasında gezinme (WhatsApp deseni: liste değil ↑/↓).
    // Sunucu en YENİden eskiye sıralı gönderiyor → index 0 = en yeni eşleşme.
    // "↑" geçmişe gider (index artar), "↓" bugüne gelir (index azalır).
    var searchIndex by mutableStateOf(0); private set
    val searchMatchCount: Int get() = searchResults.size

    fun openSearch() { searchOpen = true }
    fun closeSearch() {
        searchOpen = false; searchQuery = ""; searchResults = emptyList(); searchIndex = 0
    }

    /** ↑ — daha ESKİ eşleşmeye git. */
    fun previousMatch() = gotoMatch(searchIndex + 1)

    /** ↓ — daha YENİ eşleşmeye git. */
    fun nextMatch() = gotoMatch(searchIndex - 1)

    private fun gotoMatch(hedef: Int) {
        if (searchResults.isEmpty()) return
        // Uçlarda döngü YOK: WhatsApp'ta da son eşleşmede ok pasifleşir, başa sarmaz.
        val yeni = hedef.coerceIn(0, searchResults.lastIndex)
        searchIndex = yeni
        scrollToMessageId = searchResults[yeni].id
    }

    /**
     * Arama kutusu değişti. İki mod: oda AÇIKSA o odanın içinde, kapalıysa TÜM sohbetlerde.
     * 300 ms geciktirme (debounce): her harfte istek atılsaydı sunucuya gereksiz yük binerdi.
     * Sunucu 2 karakterden kısasını 422 ile reddediyor → daha kısa yazıda hiç istek atılmıyor.
     */
    fun onSearchQueryChange(q: String) {
        searchQuery = q
        searchJob?.cancel()
        if (q.trim().length < 2) {
            searchResults = emptyList(); searchIndex = 0; searchBusy = false; return
        }
        searchBusy = true
        searchJob = viewModelScope.launch {
            delay(300)
            val oda = selectedRoom
            val sonuc = if (oda != null) messaging.searchInRoom(oda.id, q.trim())
                        else messaging.searchAll(q.trim())
            sonuc
                .onSuccess {
                    searchResults = it
                    searchIndex = 0
                    // Sohbet içindeysek EN YENİ eşleşmeye kendiliğinden zıpla (WhatsApp da öyle):
                    // kullanıcı yazdıktan sonra ayrıca ok'a basmak zorunda kalmasın.
                    if (oda != null && it.isNotEmpty()) scrollToMessageId = it.first().id
                }
                .onFailure { errorMessage = it.toMessage(); searchResults = emptyList() }
            searchBusy = false
        }
    }

    /** Arama sonucuna dokunuldu: gerekiyorsa odayı aç, sonra mesaja zıpla. */
    fun openSearchResult(sonuc: MessageSearchDto) {
        val hedefOda = rooms.firstOrNull { it.id == sonuc.roomId }
        if (hedefOda != null && selectedRoom?.id != hedefOda.id) {
            openRoom(hedefOda)
            // Mesajlar yüklendikten SONRA zıplanmalı; yükleme bitene kadar kısa bekle.
            viewModelScope.launch {
                repeat(20) {
                    delay(100)
                    if (messages.any { m -> m.id == sonuc.id }) { scrollToMessageId = sonuc.id; return@launch }
                }
            }
        } else {
            scrollToMessageId = sonuc.id
        }
        searchOpen = false; searchQuery = ""; searchResults = emptyList()
    }

    // ── Blok 4.1: bana bahsedilenler ─────────────────────────────────────────
    // `mention_ids` Faz 4'ten beri doluydu ama tek kullanımı sessize alınmış odada bildirimi
    // geri açmaktı; kullanıcının "bana nerede seslendiler" diye bakabileceği yer yoktu.
    var mentionsOpen by mutableStateOf(false); private set
    var mentions by mutableStateOf<List<MessageSearchDto>>(emptyList()); private set
    var mentionsLoading by mutableStateOf(false); private set

    fun openMentions() {
        mentionsOpen = true; mentionsLoading = true
        viewModelScope.launch {
            messaging.mentions()
                .onSuccess { mentions = it }
                .onFailure { errorMessage = it.toMessage() }
            mentionsLoading = false
        }
    }

    fun closeMentions() { mentionsOpen = false }

    /** Bahsetme satırına dokunuldu → odayı aç ve mesaja zıpla (arama sonucuyla aynı yol). */
    fun openMention(sonuc: MessageSearchDto) {
        mentionsOpen = false
        openSearchResult(sonuc)
    }

    // ── F18: medya galerisi ──────────────────────────────────────────────────
    var galleryOpen by mutableStateOf(false); private set
    var galleryItems by mutableStateOf<List<MessageDto>>(emptyList()); private set
    var galleryLoading by mutableStateOf(false); private set

    /** "Sohbette paylaşılan medya" — ayrı uç değil, mesaj listesinin süzülmüş hâli. */
    fun openGallery() {
        val room = selectedRoom ?: return
        galleryOpen = true; galleryLoading = true; galleryItems = emptyList()
        viewModelScope.launch {
            messaging.messages(room.id, onlyMedia = true)
                .onSuccess { galleryItems = it.reversed() }     // en yeni önce
                .onFailure { errorMessage = it.toMessage() }
            galleryLoading = false
        }
    }
    fun closeGallery() { galleryOpen = false; galleryItems = emptyList() }

    // ── F17b: iletme (forward) ───────────────────────────────────────────────
    var forwarding by mutableStateOf<MessageDto?>(null); private set
    var forwardBusy by mutableStateOf(false); private set

    fun startForward(m: MessageDto) { forwarding = m; actionMessage = null }
    fun cancelForward() { forwarding = null }

    /**
     * Mesajı seçilen odalara ilet. Yeni uç GEREKMEZ: mevcut gönderme ucu kullanılır ve
     * medyada AYNI media_id paylaşılır — dosya kopyalanmaz (media-service içerik deposu,
     * aynı fiş birden çok mesajda durabilir). Alıntı taşınmaz: alıntının hedefi başka odada.
     */
    fun forwardTo(roomIds: Set<String>) {
        val m = forwarding ?: return
        if (roomIds.isEmpty() || forwardBusy) return
        forwardBusy = true; errorMessage = null
        viewModelScope.launch {
            var hata: String? = null
            roomIds.forEach { hedef ->
                messaging.send(hedef, content = m.content, mediaId = m.mediaId, mediaKind = m.mediaKind)
                    .onFailure { hata = it.toMessage() }
            }
            errorMessage = hata
            forwardBusy = false
            forwarding = null
            loadRooms()               // iletilen odaların önizlemesi güncellensin
        }
    }

    // ── F22: son görülme ─────────────────────────────────────────────────────
    var lastSeenByUser by mutableStateOf<Map<String, String?>>(emptyMap()); private set

    private fun loadLastSeen(userIds: List<String>) {
        if (userIds.isEmpty()) return
        viewModelScope.launch { lastSeenByUser = lastSeenByUser + messaging.lastSeen(userIds) }
    }

    /** DM başlığındaki alt satır: "çevrimiçi" > "son görülme …" > oda türü. Ekran biçimlendirir. */
    fun peerLastSeen(room: RoomDto): String? =
        if (room.type == "dm") lastSeenByUser[room.peerId] else null

    fun loadMessages(roomId: String) {
        isLoading = true; errorMessage = null
        viewModelScope.launch {
            messaging.messages(roomId)
                .onSuccess { messages = it }
                .onFailure { errorMessage = it.toMessage() }
            isLoading = false
        }
    }

    fun send(content: String) {
        val room = selectedRoom ?: return
        val text = content.trim()
        if (text.isBlank() || isSending) return
        // Yanıt ve bahsetmeler gönderim ANINDA dondurulur: istek sürerken kullanıcı alıntıyı
        // iptal ederse yanlış mesaja yanıt verilmiş olmasın.
        val yanit = replyingTo?.id
        val anilanlar = gecerliMentionlar(text)
        isSending = true; errorMessage = null
        viewModelScope.launch {
            messaging.send(room.id, content = text, replyToId = yanit, mentionIds = anilanlar)
                .onSuccess {
                    appendMessage(it)                     // kendi mesajı anında (WS yankısı dedup'lanır)
                    replyingTo = null
                    pickedMentions = emptyMap()
                    messageDraft = ""
                }
                .onFailure { errorMessage = it.toMessage() }
            isSending = false
        }
    }

    /** Ataçtan dosya seçildi (kind = image|video|audio|file) → önizleme aç (henüz gönderme). */
    fun selectAttachment(uri: Uri, kind: String) {
        val (name, mime) = resolveNameAndMime(uri, kind)
        pendingAttachment = PendingAttachment(uri, kind, name, mime)
    }

    /** Önizlemeyi iptal et (gönderim sürerken kapatma). */
    fun clearPendingAttachment() { if (!isSending) pendingAttachment = null }

    /** Bekleyen eki (opsiyonel açıklamayla) gönder: oku (görselse küçült) → yükle → media_id + metin ile mesaj.
     *  Başarıda önizleme kapanır; hata olursa açık kalır (kullanıcı tekrar deneyebilir). */
    fun sendPendingAttachment(caption: String) {
        val room = selectedRoom ?: return
        val att = pendingAttachment ?: return
        if (isSending) return
        isSending = true; errorMessage = null
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                if (att.kind == "image") readAndDownsize(att.uri) else readBytes(att.uri)
            }
            if (bytes == null) {
                errorMessage = "Dosya okunamadı."
                isSending = false
                return@launch
            }
            val text = caption.trim().ifBlank { null }
            media.upload(bytes, att.fileName, att.mime, MediaScope.room(room.id))   // yalnız oda üyeleri
                .onSuccess { m ->
                    messaging.send(room.id, content = text, mediaId = m.id, mediaKind = m.kind)
                        .onSuccess { appendMessage(it); pendingAttachment = null }   // başarı → önizlemeyi kapat
                        .onFailure { errorMessage = it.toMessage() }
                }
                .onFailure { errorMessage = it.toMessage() }
            isSending = false
        }
    }

    // ── Sesli mesaj (WhatsApp gibi basılı-tut) ───────────────────────────────
    /** Basılı tutulunca mikrofon kaydını başlat (izin ekranda alınmış olmalı). */
    fun startRecording() {
        if (isRecording || isSending) return
        val file = File(File(appContext.cacheDir, "audio").apply { mkdirs() }, "rec_${System.currentTimeMillis()}.m4a")
        val rec = try {
            @Suppress("DEPRECATION")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(appContext) else MediaRecorder()
            r.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
        } catch (e: Exception) {
            errorMessage = "Kayıt başlatılamadı."
            runCatching { file.delete() }
            null
        } ?: return
        recorder = rec
        recordFile = file
        isRecording = true
        recordingSeconds = 0
        timerJob = viewModelScope.launch { while (isRecording) { delay(1000); recordingSeconds++ } }
    }

    /** Bırakılınca: kaydı durdur → (yeterince uzunsa) ses olarak yükle + gönder. Çok kısaysa at. */
    fun stopRecordingAndSend() {
        if (!isRecording) return
        val file = recordFile
        val secs = recordingSeconds
        stopRecorderInternal()
        if (file == null || secs < 1 || !file.exists() || file.length() == 0L) {
            runCatching { file?.delete() }   // çok kısa / geçersiz → gönderme
            return
        }
        val room = selectedRoom ?: return
        isSending = true; errorMessage = null
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { runCatching { file.readBytes() }.getOrNull() }
            if (bytes == null) {
                errorMessage = "Kayıt okunamadı."
            } else {
                media.upload(bytes, "ses.m4a", "audio/mp4", MediaScope.room(room.id))   // yalnız oda üyeleri
                    .onSuccess { m ->
                        messaging.send(room.id, mediaId = m.id, mediaKind = m.kind)
                            .onSuccess { appendMessage(it) }
                            .onFailure { errorMessage = it.toMessage() }
                    }
                    .onFailure { errorMessage = it.toMessage() }
            }
            runCatching { file.delete() }
            isSending = false
        }
    }

    /** Kaydı iptal et (parmağı kaydırıp bırakınca / çöp): gönderme, dosyayı sil. */
    fun cancelRecording() {
        if (!isRecording) return
        val file = recordFile
        stopRecorderInternal()
        runCatching { file?.delete() }
    }

    private fun stopRecorderInternal() {
        isRecording = false
        timerJob?.cancel(); timerJob = null
        runCatching { recorder?.stop() }     // çok kısa kayıtta stop fırlatabilir → yut
        runCatching { recorder?.release() }
        recorder = null
        recordFile = null
    }

    /** Video/ses oynatıcı (ExoPlayer, auth'lu OkHttp datasource → /media/{id}/raw). Kapatan release eder. */
    @OptIn(UnstableApi::class)
    fun createPlayer(mediaId: String): ExoPlayer {
        val dsFactory = OkHttpDataSource.Factory(mediaAuthClient)
        return ExoPlayer.Builder(appContext)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dsFactory))
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(NetworkModule.mediaRawUrl(mediaId)))
                prepare()
                playWhenReady = true
            }
    }

    /** Belgeyi indir → cache'e yaz → FileProvider uri'si (ekran ACTION_VIEW ile harici uygulamada açar). */
    fun openDocument(message: MessageDto) {
        val mediaId = message.mediaId ?: return
        if (downloadingMediaId != null) return
        downloadingMediaId = mediaId; errorMessage = null
        viewModelScope.launch {
            val meta = media.metadata(mediaId).getOrElse { errorMessage = it.toMessage(); downloadingMediaId = null; return@launch }
            val data = media.download(mediaId).getOrElse { errorMessage = it.toMessage(); downloadingMediaId = null; return@launch }
            val uri = withContext(Dispatchers.IO) { writeCacheFile(meta.originalName ?: "belge", data) }
            if (uri == null) {
                errorMessage = "Dosya açılamadı."
            } else {
                fileToOpenMime = meta.contentType
                fileToOpen = uri
            }
            downloadingMediaId = null
        }
    }

    /** Ekran belgeyi açtıktan sonra tetiği temizler (tekrar açılmasın). */
    fun consumeFileToOpen() { fileToOpen = null }

    // cache/downloads altına yaz → FileProvider uri döndür (harici uygulama okuyabilsin, grant ile).
    private fun writeCacheFile(name: String, bytes: ByteArray): Uri? = try {
        val dir = File(appContext.cacheDir, "downloads").apply { mkdirs() }
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "belge" }
        val file = File(dir, safe).apply { writeBytes(bytes) }
        FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
    } catch (e: Exception) {
        null
    }

    // Uri → ham bayt (görsel-dışı; video/ses/belge olduğu gibi yüklenir).
    private fun readBytes(uri: Uri): ByteArray? = try {
        appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    } catch (e: Exception) {
        null
    }

    // Dosya adı + MIME çöz: görselde sabit (küçültülüp jpeg olur); diğerlerinde contentResolver'dan.
    private fun resolveNameAndMime(uri: Uri, kind: String): Pair<String, String> {
        if (kind == "image") return "photo.jpg" to "image/jpeg"
        val cr = appContext.contentResolver
        var name: String? = null
        try {
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (i >= 0) name = c.getString(i)
                }
            }
        } catch (_: Exception) { /* ad çözülemedi, varsayılana düş */ }
        val ext = name?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val mime = cr.getType(uri)
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: when (kind) {
                "video" -> "video/mp4"
                "audio" -> "audio/mpeg"
                else -> "application/octet-stream"
            }
        val fallbackName = when (kind) { "video" -> "video.mp4"; "audio" -> "audio.m4a"; else -> "belge" }
        return (name ?: fallbackName) to mime
    }

    // Uri → Bitmap → uzun kenar ~1280'e küçült → JPEG 85 bayt ([[android]] deseni; bant genişliği/boyut).
    private fun readAndDownsize(uri: Uri, maxDim: Int = 1280, quality: Int = 85): ByteArray? {
        return try {
            val bitmap = appContext.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it)
            } ?: return null
            val w = bitmap.width
            val h = bitmap.height
            val scale = min(1f, maxDim.toFloat() / max(w, h))
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(bitmap, (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), true)
            } else {
                bitmap
            }
            ByteArrayOutputStream().also { scaled.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
        } catch (e: Exception) {
            null
        }
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            socket.disconnect()   // onCleared'a bırakma: soket kapanmazsa sunucu bizi
                                  // çevrimiçi sanmaya devam eder ve push'lar bastırılır
            auth.logout()
            onDone()
        }
    }

    override fun onCleared() {
        if (isRecording) cancelRecording()   // yarım kalan kaydı bırak (recorder sızmasın)
        socket.disconnect()                   // kabuk yok olunca (çıkış) soketi kapat
    }
}

private fun Throwable.toMessage(): String = when (this) {
    is HttpException -> when (code()) {
        401 -> "Oturum süresi doldu. Tekrar giriş yap."
        403 -> "Bu sohbete erişimin yok."
        else -> "Sunucu hatası (${code()})."
    }
    is IOException -> "Sunucuya ulaşılamadı. Bağlantını kontrol et."
    else -> "Bir hata oluştu."
}
