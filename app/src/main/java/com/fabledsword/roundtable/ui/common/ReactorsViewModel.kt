package com.fabledsword.roundtable.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.feed.ReactionsRepository
import com.fabledsword.roundtable.models.wire.Author
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReactorsUiState(
    val people: List<Author> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
)

/**
 * Who reacted with one emoji, fetched when somebody asks to see.
 *
 * Asked on a long press, never carried on the reaction summary: a room page
 * holds fifty messages, and names nobody has asked to see would be paid for on
 * every load of every timeline in the app. The web client makes the same trade
 * with a hover.
 *
 * Not tied to chat or to the stream — the same chip appears in both, and the
 * question it answers is the same one.
 */
@HiltViewModel
class ReactorsViewModel @Inject constructor(
    private val reactions: ReactionsRepository,
    authStore: AuthStore,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value

    var state by mutableStateOf(ReactorsUiState())
        private set

    fun load(targetType: String, targetId: String, emoji: String) {
        state = ReactorsUiState()
        viewModelScope.launch {
            runCatching { reactions.reactors(targetType, targetId, emoji) }
                .onSuccess { state = state.copy(people = it, loading = false) }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load who reacted."
    }
}
