package com.fabledsword.roundtable.ui.rules

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.models.wire.Rule
import com.fabledsword.roundtable.rules.RulesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RulesUiState(
    val rules: List<Rule> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
)

/** The community rules list. Opening the screen also acknowledges the current
 *  version (matching the web), so the feed's "rules updated" banner stands down. */
@HiltViewModel
class RulesViewModel @Inject constructor(
    private val repository: RulesRepository,
) : ViewModel() {

    var state by mutableStateOf(RulesUiState())
        private set

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            runCatching { repository.list() }
                .onSuccess { page ->
                    state = RulesUiState(rules = page.items, loading = false)
                    if (page.needsAck) runCatching { repository.ack() }
                }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load the rules. Try again."
    }
}
