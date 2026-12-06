package com.fabledsword.roundtable.ui.chat

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.chat.RealtimeEvent
import com.fabledsword.roundtable.models.wire.SoundClip
import com.fabledsword.roundtable.soundboard.ClipPlayer
import com.fabledsword.roundtable.soundboard.SoundboardRepository
import com.fabledsword.roundtable.soundboard.SoundboardRepository.Companion.PERSONAL
import com.fabledsword.roundtable.soundboard.SoundboardRepository.Companion.SHARED
import com.fabledsword.roundtable.util.mediaUrl
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.voice.VoiceController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A clip currently sounding, attributed: who fired it and what it was. */
data class FiredClip(val key: Long, val by: String, val label: String)

data class SoundboardUiState(
    val personal: List<SoundClip> = emptyList(),
    val shared: List<SoundClip> = emptyList(),
    val canCurate: Boolean = false,
    val board: String = PERSONAL,
    val loading: Boolean = true,
    val busy: Boolean = false,
    val error: String? = null,
    val fired: List<FiredClip> = emptyList(),
) {
    val clips: List<SoundClip> get() = if (board == SHARED) shared else personal

    /** Your own board is yours; the shared one needs the capability. The same
     *  rule the server applies, asked once and answered by it — so there is
     *  never a control here that comes back 403. */
    val canEdit: Boolean get() = board == PERSONAL || canCurate
}

/**
 * The soundboard panel's state, and the ear that plays what other people fire.
 *
 * Collecting `realtime.events` here is also what keeps the socket up while the
 * panel is open, the same ref-counted mechanism chat and the delivery service
 * use.
 */
@HiltViewModel
class SoundboardViewModel @Inject constructor(
    private val repository: SoundboardRepository,
    private val player: ClipPlayer,
    private val realtime: RealtimeClient,
    private val voice: VoiceController,
    authStore: AuthStore,
) : ViewModel() {

    private val baseUrl: String? = authStore.baseUrl.value

    var state by mutableStateOf(SoundboardUiState())
        private set

    private var roomId: String? = null
    private var firedKey = 0L

    fun start(room: String) {
        if (roomId == room) return
        roomId = room
        load()
        viewModelScope.launch {
            realtime.events.collect { event ->
                // The server scopes the frame to call participants — but per
                // USER, and every device of that user gets it. This ViewModel
                // also outlives the call (it belongs to the screen), so the
                // gate that matters is: is THIS device in THIS room's call,
                // right now. Anything else is a speaker in a quiet room.
                if (event is RealtimeEvent.Soundboard && event.roomId == room &&
                    voice.state.value.roomId == room
                ) {
                    val entry = FiredClip(
                        key = firedKey++,
                        by = event.by?.takeIf { it.isNotBlank() } ?: "Someone",
                        label = event.label.ifBlank { "a clip" },
                    )
                    // Attribution lives exactly as long as the sound: an
                    // anonymous airhorn is a moderation problem, so who fired
                    // what stays on screen while it plays.
                    state = state.copy(fired = state.fired + entry)
                    player.play(mediaUrl(baseUrl, event.url)) {
                        state = state.copy(fired = state.fired - entry)
                    }
                }
            }
        }
    }

    fun selectBoard(board: String) {
        state = state.copy(board = board, error = null)
    }

    fun load() {
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            runCatching { repository.boards() }
                .onSuccess { page ->
                    state = state.copy(
                        personal = page.personal,
                        shared = page.shared,
                        canCurate = page.canCurate,
                        loading = false,
                    )
                }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    /** Fire it. Nothing plays from here — the sound arrives on the frame, which
     *  reaches the person who tapped by the same path as everyone else. Playing
     *  locally as well would double it up for them alone. */
    fun play(clip: SoundClip) {
        val room = roomId ?: return
        viewModelScope.launch {
            runCatching { repository.play(clip.id, room) }
                .onFailure { state = state.copy(error = PLAY_ERROR) }
        }
    }

    fun add(uri: Uri, label: String) {
        if (state.busy) return
        state = state.copy(busy = true, error = null)
        viewModelScope.launch {
            runCatching { repository.add(uri, label.take(LABEL_MAX), state.board) }
                .onSuccess {
                    state = state.copy(busy = false)
                    load()
                }
                .onFailure { state = state.copy(busy = false, error = ADD_ERROR) }
        }
    }

    fun remove(clip: SoundClip) {
        viewModelScope.launch {
            runCatching { repository.remove(clip.id) }
                .onSuccess { load() }
                .onFailure { state = state.copy(error = REMOVE_ERROR) }
        }
    }

    private companion object {
        const val LABEL_MAX = 40
        const val LOAD_ERROR = "Couldn't load the soundboard."
        const val PLAY_ERROR = "That didn't go through."
        const val ADD_ERROR = "Couldn't add that. Audio only, up to 30 seconds."
        const val REMOVE_ERROR = "Couldn't remove that."
    }
}
