package com.fabledsword.roundtable.ui.moderation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.Capabilities
import com.fabledsword.roundtable.auth.can
import com.fabledsword.roundtable.models.wire.ModerationState
import com.fabledsword.roundtable.moderation.ModerationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/**
 * Suspending a member, from their own profile.
 *
 * On the profile rather than in a queue because that is where the decision is
 * actually made — a moderator arrives at a person from something they said, and
 * "suspend from content" is what it does.
 *
 * The state has to be FETCHED: a member's public profile carries no suspension
 * field, deliberately, so the screen cannot know from what it already has. See
 * ModerationState for why the server grew a narrow route rather than the phone
 * reading the admin user list.
 */
@HiltViewModel
class SuspendViewModel @Inject constructor(
    private val repository: ModerationRepository,
    auth: AuthController,
) : ViewModel() {

    val allowed: Boolean = auth.currentUser()?.can(Capabilities.MODERATE_USERS) == true

    var state by mutableStateOf<ModerationState?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Whether the reason dialog is open. Suspending always asks — the server
     *  requires a reason, and so does anybody later reading why. */
    var asking by mutableStateOf(false)
        private set

    /** Silent on failure. Not knowing whether somebody is suspended is a reason
     *  to show no control, not a reason to put an error on their profile. */
    fun load(userId: String) {
        if (!allowed) return
        viewModelScope.launch {
            runCatching { repository.moderationState(userId) }.onSuccess { state = it }
        }
    }

    fun ask() {
        asking = true
    }

    fun cancel() {
        asking = false
    }

    fun suspend(userId: String, reason: String, days: Int?) =
        act(userId) { repository.suspend(userId, reason.trim(), days) }

    fun lift(userId: String) = act(userId) { repository.unsuspend(userId) }

    private fun act(userId: String, action: suspend () -> Unit) {
        if (!allowed) return
        busy = true
        asking = false
        error = null
        viewModelScope.launch {
            runCatching { action() }
                .onFailure { error = reasonFor(it) }
            // Either way: the server is the authority on what the state is now,
            // and a failed suspend may still have changed something (unsuspend
            // also resolves open appeals).
            runCatching { repository.moderationState(userId) }.onSuccess { state = it }
            busy = false
        }
    }

    /** The 400s here are all "you cannot do that to this person", and each is a
     *  different person-shaped reason rather than a bad request. */
    private fun reasonFor(failure: Throwable): String =
        if ((failure as? HttpException)?.code() == HTTP_BAD_REQUEST) {
            "You can't suspend this member — admins and your own account are out of reach."
        } else {
            moderationError(failure, "That didn't work. Try again.")
        }

    fun dismissError() {
        error = null
    }

    private companion object {
        const val HTTP_BAD_REQUEST = 400
    }
}
