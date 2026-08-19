package com.bitirmeprojesi.universitynet.ui.notifications

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bitirmeprojesi.universitynet.data.meeting.CanliDersMerkezi
import com.bitirmeprojesi.universitynet.data.network.dto.NotificationDto
import com.bitirmeprojesi.universitynet.data.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Bildirim zili — okunmamış rozeti (hafif) + liste (açılınca). mutableStateOf ([[android]] deseni).
 * unread: HomeScreen rozeti için; load(): ekran açılınca liste + okundu işaretleme.
 */
@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val repo: NotificationRepository,
    private val canliDersMerkezi: CanliDersMerkezi,
) : ViewModel() {

    var items by mutableStateOf<List<NotificationDto>>(emptyList())
        private set
    var unread by mutableStateOf(0)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Rozet için yalnız sayaç (liste açmadan; HomeScreen açılışında + zilden dönünce). */
    fun refreshUnread() {
        viewModelScope.launch {
            repo.unreadCount().onSuccess { unread = it }
        }
    }

    /** Zil ekranı açılınca tam liste. */
    fun load() {
        isLoading = true
        error = null
        viewModelScope.launch {
            repo.list()
                .onSuccess { list -> items = list; unread = list.count { !it.isRead } }
                .onFailure { error = "Bildirimler yüklenemedi." }
            isLoading = false
        }
    }

    fun markAllRead() {
        viewModelScope.launch {
            repo.readAll().onSuccess {
                items = items.map { it.copy(isRead = true) }
                unread = 0
            }
        }
    }

    /** Bir bildirime dokununca okundu yap (yerelde de güncelle → anında geri bildirim). */
    fun onOpen(n: NotificationDto) {
        // CANLI DERS: satıra dokunmak doğrudan o dersin sayfasını açsın (push'la aynı yol).
        // Okundu işaretlemesinden ÖNCE: zaten okunmuş bir bildirime dokunmak da
        // kullanıcıyı derse götürmeli — aşağıdaki `isRead` erken dönüşü onu engellerdi.
        if (n.type == "meeting.started") {
            canliDersMerkezi.derseGit(
                n.data?.get("course_id") as? String,
                n.data?.get("meeting_id") as? String,
            )
        }
        if (n.isRead) return
        viewModelScope.launch {
            repo.readOne(n.id).onSuccess {
                items = items.map { if (it.id == n.id) it.copy(isRead = true) else it }
                unread = (unread - 1).coerceAtLeast(0)
            }
        }
    }
}
