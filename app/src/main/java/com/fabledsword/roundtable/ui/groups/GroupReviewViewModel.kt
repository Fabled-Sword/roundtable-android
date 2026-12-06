package com.fabledsword.roundtable.ui.groups

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.groups.GroupReviewRepository
import com.fabledsword.roundtable.models.wire.PendingGroup
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GroupReviewUiState(
    val pending: List<PendingGroup> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    // The proposal currently being rejected, if any. Rejection is a two-step
    // act because it must carry a reason.
    val rejecting: PendingGroup? = null,
    val deciding: Set<String> = emptySet(),
)

/**
 * The queue of member-proposed spaces awaiting a decision.
 *
 * The job here is comparative — "does this already exist?" rather than "is this
 * person worthy?" — which is why each proposal arrives from the server with the
 * groups it resembles attached, and why this model never fetches them
 * separately. A reviewer who has to go looking is a reviewer who rubber-stamps.
 */
@HiltViewModel
class GroupReviewViewModel @Inject constructor(
    private val review: GroupReviewRepository,
) : ViewModel() {

    var state by mutableStateOf(GroupReviewUiState())
        private set

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            runCatching { review.pending() }
                .onSuccess { state = state.copy(pending = it, loading = false) }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    fun approve(group: PendingGroup) {
        decide(group.id) { review.review(group.id, approve = true) }
    }

    /** Open the reason prompt. Rejecting without one is refused server-side, so
     *  there is no path here that skips it. */
    fun startReject(group: PendingGroup) {
        state = state.copy(rejecting = group)
    }

    fun cancelReject() {
        state = state.copy(rejecting = null)
    }

    fun confirmReject(group: PendingGroup, reason: String) {
        state = state.copy(rejecting = null)
        decide(group.id) { review.review(group.id, approve = false, reason = reason) }
    }

    /** Runs a decision and drops the proposal from the queue on success.
     *
     *  A 409 means someone else decided it first — which is a *correct* outcome
     *  in a shared queue, not an error worth alarming anyone about, so it also
     *  just leaves. Only a real failure surfaces.
     */
    private fun decide(groupId: String, action: suspend () -> Unit) {
        state = state.copy(deciding = state.deciding + groupId)
        viewModelScope.launch {
            runCatching { action() }
                .onSuccess { state = state.copy(pending = state.pending.filterNot { it.id == groupId }) }
                .onFailure { state = state.copy(error = DECIDE_ERROR) }
            state = state.copy(deciding = state.deciding - groupId)
        }
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load the review queue. Try again."
        const val DECIDE_ERROR = "Couldn't record that decision. Try again."
    }
}
