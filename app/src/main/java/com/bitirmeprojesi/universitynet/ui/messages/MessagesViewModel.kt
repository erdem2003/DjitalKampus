package com.bitirmeprojesi.universitynet.ui.messages

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.DirectoryProfileDto
import com.bitirmeprojesi.universitynet.data.network.dto.MessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.RoomDto
import com.bitirmeprojesi.universitynet.data.network.dto.UserDto
import com.bitirmeprojesi.universitynet.data.repository.AcademicRepository
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
import com.bitirmeprojesi.universitynet.data.repository.DirectoryRepository
import com.bitirmeprojesi.universitynet.data.repository.MessagingRepository
import com.bitirmeprojesi.universitynet.data.socket.AppSocketManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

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
    private val auth: AuthRepository,
    private val socket: AppSocketManager,
) : ViewModel() {

    val myUserId: String = auth.currentUserId().orEmpty()   // mesaj hizalaması (kendi mi?)

    var rooms by mutableStateOf<List<RoomDto>>(emptyList())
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
    private var namesById by mutableStateOf<Map<String, String>>(emptyMap())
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

    /** Oda başlığı: DM'de karşıdakinin adı (peer_id'den çözülür), aksi halde odanın adı. */
    fun displayName(room: RoomDto): String =
        if (room.type == "dm") namesById[room.peerId] ?: "Kullanıcı" else room.name

    // Canlı gelen mesaj → yalnız AÇIK odaya ve tekrar değilse ekle (kendi mesajı REST'ten zaten geldi).
    private fun observeSocket() {
        viewModelScope.launch {
            socket.incoming.collect { m ->
                if (m.roomId == selectedRoom?.id) appendMessage(m)
            }
        }
    }

    private fun appendMessage(m: MessageDto) {
        if (messages.none { it.id == m.id }) messages = messages + m   // id ile dedup
    }

    fun loadRooms() {
        isLoading = true; errorMessage = null
        viewModelScope.launch {
            messaging.myRooms()
                .onSuccess { rooms = it }
                .onFailure { errorMessage = it.toMessage() }
            isLoading = false
        }
    }

    fun openRoom(room: RoomDto) {
        selectedRoom = room
        loadMessages(room.id)
    }

    fun backToRooms() {
        selectedRoom = null
        messages = emptyList()
        errorMessage = null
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
            messaging.send(room.id, text)
                .onSuccess { appendMessage(it) }          // kendi mesajı anında (WS yankısı dedup'lanır)
                .onFailure { errorMessage = it.toMessage() }
            isSending = false
        }
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            auth.logout()
            onDone()
        }
    }

    override fun onCleared() {
        socket.disconnect()   // kabuk yok olunca (çıkış) soketi kapat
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
