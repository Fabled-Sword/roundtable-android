package com.fabledsword.roundtable.ui.promote

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.chat.ChatRepository
import com.fabledsword.roundtable.feed.FeedEventBus
import com.fabledsword.roundtable.models.wire.PromotionSuggestion
import com.fabledsword.roundtable.nav.Promote
import com.fabledsword.roundtable.promotions.PromotionsRepository
import com.fabledsword.roundtable.util.htmlToPlainText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

const val TITLE_MAX = 140

data class PromoteUiState(
    val suggestion: PromotionSuggestion? = null,
    // The ids of the messages ticked to promote. Starts as the suggestion.
    val chosen: Set<String> = emptySet(),
    val loading: Boolean = true,
    // Set when the range couldn't be resolved at all — the sheet has nothing to
    // show, so it offers a retry rather than an empty form.
    val loadError: String? = null,
    val title: String = "",
    val tagsRaw: String = "",
    val isAnnouncement: Boolean = false,
    // Whether to offer the announcement toggle at all. Requires BOTH a
    // group-owned room and the capability — a visible control that 403s is
    // worse than no control.
    val canAnnounce: Boolean = false,
    val submitting: Boolean = false,
    val submitError: String? = null,
) {
    val canSubmit: Boolean get() = suggestion != null && chosen.isNotEmpty() && title.isNotBlank() && !submitting
}

/**
 * The promote sheet: pick messages from this room's conversation and make them
 * a post in the stream.
 *
 * Its own destination rather than state on [com.fabledsword.roundtable.ui.chat.ChatRoomViewModel],
 * which sits exactly at detekt's 11-function ceiling — and the sheet has a real
 * load of its own, so it wants its own lifecycle anyway.
 */
@HiltViewModel
class PromoteViewModel @Inject constructor(
    private val promotions: PromotionsRepository,
    private val chat: ChatRepository,
    private val feedEvents: FeedEventBus,
    auth: AuthController,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val route: Promote = savedStateHandle.toRoute<Promote>()
    val roomId: String = route.roomId
    private val messageId: String = route.messageId
    private val self = auth.currentUser()

    var state by mutableStateOf(PromoteUiState())
        private set

    init {
        load()
        resolveAnnouncePermission()
    }

    fun load() {
        viewModelScope.launch {
            state = state.copy(loading = true, loadError = null)
            runCatching { promotions.suggest(roomId, messageId) }
                .onSuccess { suggestion ->
                    state = state.copy(
                        suggestion = suggestion,
                        chosen = suggestion.messageIds.toSet(),
                        loading = false,
                        // Seed from the most talked-about line: usually the
                        // closest thing to a headline the conversation produced
                        // on its own. Trimmed, because a title is a label, not
                        // a quote.
                        title = state.title.ifBlank { seedTitle(suggestion) },
                    )
                }
                .onFailure { state = state.copy(loading = false, loadError = loadMessage(it)) }
        }
    }

    // The announcement arm reaches past membership AND mute, so the server wants
    // instance-level authority plus a group to reach out of. Mirror both here
    // rather than offering a control that fails.
    private fun resolveAnnouncePermission() {
        val privileged = self?.isAdmin == true || self?.capabilities?.contains(MODERATE) == true
        if (!privileged) return
        viewModelScope.launch {
            runCatching { chat.rooms() }.onSuccess { rooms ->
                val inGroup = rooms.firstOrNull { it.id == roomId }?.groupId != null
                state = state.copy(canAnnounce = inGroup)
            }
        }
    }

    fun onTitleChange(value: String) {
        state = state.copy(title = value.take(TITLE_MAX), submitError = null)
    }

    fun onTagsChange(value: String) {
        state = state.copy(tagsRaw = value)
    }

    fun onAnnouncementChange(value: Boolean) {
        state = state.copy(isAnnouncement = value)
    }

    /** Tick or untick one message to promote. */
    fun toggleMessage(id: String) {
        val chosen = if (id in state.chosen) state.chosen - id else state.chosen + id
        state = state.copy(chosen = chosen, submitError = null)
    }

    fun submit(onDone: () -> Unit) {
        val suggestion = state.suggestion
        if (!state.canSubmit || suggestion == null) return
        viewModelScope.launch {
            state = state.copy(submitting = true, submitError = null)
            runCatching {
                promotions.create(
                    roomId = roomId,
                    // In the order they were said, whatever order they were ticked in.
                    messageIds = suggestion.messages.map { it.id }.filter { it in state.chosen },
                    title = state.title.trim(),
                    tags = state.tagsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    isAnnouncement = state.isAnnouncement,
                )
            }
                .onSuccess { post ->
                    // Tell the stream, so it's there when you navigate back
                    // instead of after a manual refresh.
                    feedEvents.postCreated(post)
                    state = state.copy(submitting = false)
                    onDone()
                }
                .onFailure {
                    state = state.copy(submitting = false, submitError = submitMessage(it))
                }
        }
    }

    private fun seedTitle(suggestion: PromotionSuggestion): String {
        val text = suggestion.anchor?.bodyHtml?.let { htmlToPlainText(it) }.orEmpty().trim()
        return if (text.length > SEED_MAX) text.take(SEED_MAX).trimEnd() + "…" else text
    }

    private fun loadMessage(error: Throwable): String = when ((error as? HttpException)?.code()) {
        FORBIDDEN -> "You're not in this channel."
        NOT_FOUND -> "Couldn't work out the range for this message. Try another one."
        else -> "Couldn't load this conversation. Try again."
    }

    private fun submitMessage(error: Throwable): String = when ((error as? HttpException)?.code()) {
        FORBIDDEN -> "You don't have permission to do that."
        else -> "Couldn't promote that. Try again."
    }

    private companion object {
        const val MODERATE = "moderate_content"
        const val SEED_MAX = 60
        const val FORBIDDEN = 403
        const val NOT_FOUND = 404
    }
}
