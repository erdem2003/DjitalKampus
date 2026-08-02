package com.bitirmeprojesi.universitynet.ui.messages

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.network.dto.MessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.RoomDto
import com.bitirmeprojesi.universitynet.data.repository.AuthRepository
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

    init {
        loadRooms()
        socket.connect()          // kabuk açılınca WS (idempotent). Çıkışta onCleared → disconnect.
        observeSocket()
    }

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
