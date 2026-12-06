package com.fabledsword.roundtable.ui.moderation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.models.wire.HandleRequestItem
import com.fabledsword.roundtable.moderation.ModerationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Members asking to be renamed.
 *
 * ADMIN ONLY, and deliberately not a capability: the server gates these three
 * routes with `_require_admin` rather than `require_capability`, unlike the
 * other two queues. Mirrored here rather than guessed — a delegated moderator
 * would be shown a tab the server will refuse.
 */
@HiltViewModel
class HandleRequestsViewModel @Inject constructor(
    private val repository: ModerationRepository,
    auth: AuthController,
) : ViewModel() {

    val allowed: Boolean = auth.currentUser()?.isAdmin == true

    var items by mutableStateOf<List<HandleRequestItem>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Which request is being refused, if any — the note is written in a dialog
     *  and the member reads it, so it is worth a moment rather than a tap. */
    var rejecting by mutableStateOf<HandleRequestItem?>(null)
        private set

    init {
        if (allowed) load()
    }

    fun load() {
        if (!allowed) return
        loading = true
        viewModelScope.launch {
            runCatching { repository.handleRequests("pending") }
                .onSuccess {
                    items = it
                    error = null
                }
                .onFailure { error = moderationError(it, "Couldn't load the handle requests.") }
            loading = false
        }
    }

    fun startReject(request: HandleRequestItem) {
        rejecting = request
    }

    fun cancelReject() {
        rejecting = null
    }

    fun approve(id: String) = act(id, "Couldn't approve that handle.") {
        repository.approveHandle(id)
    }

    fun reject(id: String, note: String) = act(id, "Couldn't decline that request.") {
        repository.rejectHandle(id, note)
    }

    /**
     * Both decisions, which differ only in the call.
     *
     * A 409 here means the request stopped being pending while it was on screen
     * — somebody else decided it, or the handle was taken meanwhile — so the
     * row is restored and the message says to refresh rather than pretending the
     * act succeeded.
     */
    private fun act(id: String, fallback: String, action: suspend () -> Unit) {
        if (!allowed) return
        val previous = items
        rejecting = null
        items = items.filterNot { it.id == id }
        viewModelScope.launch {
            runCatching { action() }
                .onFailure {
                    items = previous
                    error = moderationError(it, fallback)
                }
        }
    }

    fun dismissError() {
        error = null
    }
}
