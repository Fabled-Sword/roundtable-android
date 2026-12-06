package com.fabledsword.roundtable.ui.moderation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.Capabilities
import com.fabledsword.roundtable.auth.can
import com.fabledsword.roundtable.models.wire.AppealItem
import com.fabledsword.roundtable.moderation.ModerationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Suspended members asking to be let back in. Gated on `moderate_users`.
 *
 * Two DIFFERENT acts live here and they are deliberately not merged: resolving
 * an appeal closes the conversation, and lifting the suspension lets the person
 * back in. A moderator can do either without the other — an appeal can be
 * answered and refused, and a suspension can be lifted for a reason that has
 * nothing to do with the appeal. `still_suspended` is what says which of the two
 * is still outstanding, and it is computed by the server precisely because it is
 * not derivable from the appeal alone.
 */
@HiltViewModel
class AppealsViewModel @Inject constructor(
    private val repository: ModerationRepository,
    auth: AuthController,
) : ViewModel() {

    val allowed: Boolean = auth.currentUser()?.can(Capabilities.MODERATE_USERS) == true

    var items by mutableStateOf<List<AppealItem>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var showingOpen by mutableStateOf(true)
        private set

    init {
        if (allowed) load()
    }

    fun load() {
        if (!allowed) return
        loading = true
        viewModelScope.launch {
            runCatching { repository.appeals(if (showingOpen) "open" else "resolved") }
                .onSuccess {
                    items = it
                    error = null
                }
                .onFailure { error = moderationError(it, "Couldn't load the appeals.") }
            loading = false
        }
    }

    fun showOpen(open: Boolean) {
        if (showingOpen == open) return
        showingOpen = open
        load()
    }

    /** Close the appeal without changing the suspension. One-way — the server
     *  has no reopen. */
    fun resolve(id: String) = act(id, "Couldn't resolve that appeal.") {
        repository.resolveAppeal(id)
    }

    /** Let them back in. This ALSO resolves their open appeals server-side, so
     *  the reload afterwards is what keeps the list honest. */
    fun reinstate(userId: String) = act(userId, "Couldn't lift that suspension.") {
        repository.unsuspend(userId)
    }

    private fun act(key: String, fallback: String, action: suspend () -> Unit) {
        if (!allowed) return
        val previous = items
        items = items.filterNot { it.id == key || it.userId == key }
        viewModelScope.launch {
            runCatching { action() }
                .onSuccess { load() }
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
