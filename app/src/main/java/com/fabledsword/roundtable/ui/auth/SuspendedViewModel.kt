package com.fabledsword.roundtable.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.models.wire.Achievements
import com.fabledsword.roundtable.models.wire.SelfUser
import com.fabledsword.roundtable.users.MemberRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/**
 * The one screen a suspended member gets.
 *
 * Their identity needs no request at all — it is already persisted from the
 * `/me` that established the session, which is what lets this screen render
 * fully even when every other call would be refused. Only the achievements are
 * fetched, and that endpoint is allowlisted for the caller's own id.
 */
@HiltViewModel
class SuspendedViewModel @Inject constructor(
    private val auth: AuthController,
    private val members: MemberRepository,
    authStore: AuthStore,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value

    var self by mutableStateOf<SelfUser?>(auth.currentUser())
        private set
    var achievements by mutableStateOf<Achievements?>(null)
        private set

    var appealMessage by mutableStateOf("")
        private set
    var appealing by mutableStateOf(false)
        private set
    var appealError by mutableStateOf<String?>(null)
        private set

    /** True once it is with the moderators — including when one was ALREADY
     *  waiting, because from the member's side those are the same fact. */
    var appealSent by mutableStateOf(false)
        private set

    /** Set when the suspension turns out to be over. Nothing else on this
     *  screen makes sense after that, so it is its own state. */
    var lifted by mutableStateOf(false)
        private set

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            // Re-ask, in case it was lifted while the app was closed. Silent on
            // failure: an unreachable server is not a reason to tell somebody
            // their suspension changed.
            auth.refreshSelf()?.let { fresh ->
                self = fresh
                if (fresh.suspension == null) lifted = true
            }
            val id = self?.id ?: return@launch
            runCatching { members.achievements(id) }.onSuccess { achievements = it }
        }
    }

    fun onAppealMessageChange(value: String) {
        appealMessage = value.take(APPEAL_MAX)
        appealError = null
    }

    fun submitAppeal() {
        if (appealMessage.isBlank() || appealing) return
        viewModelScope.launch {
            appealing = true
            appealError = null
            runCatching { auth.appeal(appealMessage.trim()) }
                .onSuccess { appealSent = true }
                .onFailure { appealError = appealFailure(it) }
            appealing = false
        }
    }

    /** A 400 here means the suspension is already over — worth saying, because
     *  it is the best news this screen can deliver. */
    private fun appealFailure(cause: Throwable): String =
        if ((cause as? HttpException)?.code() == HTTP_BAD_REQUEST) {
            "This suspension has been lifted. Sign in again to get back in."
        } else {
            "Couldn't send that. Try again."
        }

    /**
     * Sign out, then leave.
     *
     * Ordered rather than fired together: navigating first would tear this
     * screen down mid-request, and a half-cleared session on a shared device is
     * the one outcome worth being careful about here.
     */
    fun signOutAndLeave(onDone: () -> Unit) {
        viewModelScope.launch {
            auth.signOut()
            onDone()
        }
    }

    private companion object {
        const val HTTP_BAD_REQUEST = 400

        /** Matches the server's cap, so a long appeal is stopped while it is
         *  being written rather than refused after it is finished. */
        const val APPEAL_MAX = 2000
    }
}
