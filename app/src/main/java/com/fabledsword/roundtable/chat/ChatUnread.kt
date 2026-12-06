package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.di.ApplicationScope
import com.fabledsword.roundtable.models.wire.ChatRoom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-global unread chat count that drives the Chat tab badge. It stays live
 * wherever the user is: while a session exists it loads the rooms and folds
 * realtime message events (bumping unread as they arrive), and it resets to zero —
 * releasing its socket subscription — the moment the session ends on sign-out.
 *
 * Collecting the shared socket here keeps chat connected app-wide (matching the web),
 * so messages that arrive on the Home or Groups tab still light the badge.
 */
@Singleton
class ChatUnread @Inject constructor(
    private val repository: ChatRepository,
    private val realtime: RealtimeClient,
    private val auth: AuthController,
    authStore: AuthStore,
    @ApplicationScope scope: CoroutineScope,
) {
    private val countState = MutableStateFlow(0)
    val count: StateFlow<Int> = countState.asStateFlow()

    // A read the viewer performs isn't echoed back to them, so the room list has to
    // be re-fetched to see its unread cleared — callers nudge that with refresh().
    private val refreshTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    init {
        scope.launch {
            // collectLatest cancels the live-tracking block the instant the cookie
            // changes, so sign-out tears down the socket subscription cleanly.
            authStore.sessionCookie.collectLatest { cookie ->
                if (cookie == null) countState.value = 0 else track()
            }
        }
    }

    /** Request an authoritative recount (e.g. right after the viewer reads a room). */
    fun refresh() {
        refreshTrigger.tryEmit(Unit)
    }

    private suspend fun track() {
        var rooms = load()
        // A null signal means "recount authoritatively"; an event folds in place.
        val reloads: Flow<RealtimeEvent?> = refreshTrigger.map { null }
        // Delivery is fire-and-forget: whatever was sent while the socket was
        // down never arrives, so the count folded from events is stale the moment
        // a drop ends. The transition back up is a recount, not a resume.
        val reconnects: Flow<RealtimeEvent?> = realtime.connected.drop(1).filter { it }.map { null }
        merge(realtime.events, reloads, reconnects).collect { event ->
            rooms = event?.let { applyRealtime(rooms, it, auth.currentUser()?.id) } ?: load()
            countState.value = totalUnread(rooms)
        }
    }

    private suspend fun load(): List<ChatRoom> {
        val rooms = runCatching { repository.rooms() }.getOrDefault(emptyList())
        countState.value = totalUnread(rooms)
        return rooms
    }
}
