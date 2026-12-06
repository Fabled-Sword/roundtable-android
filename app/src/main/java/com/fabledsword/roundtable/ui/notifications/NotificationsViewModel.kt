package com.fabledsword.roundtable.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.models.wire.NotificationItem
import com.fabledsword.roundtable.notifications.NotificationTarget
import com.fabledsword.roundtable.notifications.NotificationsRepository
import com.fabledsword.roundtable.notifications.notificationTarget
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NotificationsUiState(
    val items: List<NotificationItem> = emptyList(),
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val endReached: Boolean = false,
    val error: String? = null,
)

/** Lists notifications (keyset-paginated) and marks them read. */
@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val repository: NotificationsRepository,
    realtime: RealtimeClient,
    authStore: AuthStore,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value

    private val stateFlow = MutableStateFlow(NotificationsUiState())
    val state: StateFlow<NotificationsUiState> = stateFlow.asStateFlow()
    private var cursor: String? = null

    /** Whether the reader has gone past the first page. Guards both automatic
     *  refreshes below — see there for why. */
    private var paged = false

    init {
        load()
        // Two signals, one job: keep this list from being the last place in the
        // app to hear about a notification.
        //
        // `notifications` is the live nudge — one is sent per RECIPIENT, so it
        // is the server saying "this concerns you". Without it the phone could
        // buzz, the shade could show the notification, and this list would still
        // not have it: NotificationSync.catchUp posts to the SHADE and never
        // touches this state. Collecting it also ref-counts the socket open,
        // which is the reason it has to be this flow and not `connected` alone —
        // `connected` is a StateFlow and holds nothing open, so on a tab that
        // subscribes to nothing else it would never see a transition at all.
        viewModelScope.launch {
            realtime.notifications.collect { if (!paged) load() }
        }
        // And the drop case: nothing is cached on this device, so anything that
        // arrived while the socket was down was never folded in.
        viewModelScope.launch {
            realtime.connected.drop(1).distinctUntilChanged().collect { up ->
                if (up && !paged) load()
            }
        }
    }

    fun load() {
        paged = false
        viewModelScope.launch {
            stateFlow.update { it.copy(loading = it.items.isEmpty(), error = null) }
            runCatching { repository.page(null) }
                .onSuccess { page ->
                    cursor = page.nextCursor
                    stateFlow.update {
                        it.copy(items = page.items, loading = false, endReached = page.nextCursor == null)
                    }
                }
                .onFailure { stateFlow.update { it.copy(loading = false, error = LOAD_ERROR) } }
        }
    }

    fun loadMore() {
        val next = cursor
        val current = stateFlow.value
        if (next == null || current.loadingMore || current.endReached) return
        viewModelScope.launch {
            stateFlow.update { it.copy(loadingMore = true) }
            runCatching { repository.page(next) }
                .onSuccess { page ->
                    cursor = page.nextCursor
                    paged = true
                    stateFlow.update {
                        it.copy(
                            items = it.items + page.items,
                            loadingMore = false,
                            endReached = page.nextCursor == null,
                        )
                    }
                }
                .onFailure { stateFlow.update { it.copy(loadingMore = false) } }
        }
    }

    /** Marks [item] read and returns its deep-link target (or null if it doesn't
     *  route to an in-app destination). */
    fun open(item: NotificationItem): NotificationTarget? {
        if (!item.read) markRead(item.id)
        return notificationTarget(item.link)
    }

    fun markAllRead() {
        stateFlow.update { s -> s.copy(items = s.items.map { it.copy(read = true) }) }
        viewModelScope.launch { runCatching { repository.markRead(null) } }
    }

    private fun markRead(id: String) {
        updateItem(id) { it.copy(read = true) }
        viewModelScope.launch { runCatching { repository.markRead(listOf(id)) } }
    }

    private fun updateItem(id: String, transform: (NotificationItem) -> NotificationItem) {
        stateFlow.update { s -> s.copy(items = s.items.map { if (it.id == id) transform(it) else it }) }
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load notifications. Try again."
    }
}
