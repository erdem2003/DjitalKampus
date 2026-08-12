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
import com.bitirmeprojesi.universitynet.data.network.dto.MessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.PublicProfileDto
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

    /** DM odasında karşıdakinin avatarı (yoksa null → baş harf). Ders/grupta null (sohbet ikonu). */
    fun roomAvatarMediaId(room: RoomDto): String? =
        if (room.type == "dm") (room.peerAvatarMediaId ?: avatarById[room.peerId]) else null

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
        viewModelScope.launch { onlineByUser = onlineByUser + messaging.presence(peers) }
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
        loadMessages(room.id)
        if (room.unreadCount > 0) markRoomRead(room.id)   // açtın → okundu
    }

    fun backToRooms() {
        selectedRoom = null
        messages = emptyList()
        members = emptyList()
        errorMessage = null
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
        isSending = true; errorMessage = null
        viewModelScope.launch {
            messaging.send(room.id, content = text)
                .onSuccess { appendMessage(it) }          // kendi mesajı anında (WS yankısı dedup'lanır)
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
