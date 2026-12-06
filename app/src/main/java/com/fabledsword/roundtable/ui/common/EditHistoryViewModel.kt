package com.fabledsword.roundtable.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.content.HistoryRepository
import com.fabledsword.roundtable.models.wire.ContentVersion
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EditHistoryUiState(
    val versions: List<ContentVersion> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
)

/**
 * Loads one target's version chain.
 *
 * Scoped to whatever screen opened the dialog, so [load] guards on the target
 * having changed — reopening the same post's history reuses what was already
 * fetched, and opening a different one refetches.
 */
@HiltViewModel
class EditHistoryViewModel @Inject constructor(
    private val history: HistoryRepository,
) : ViewModel() {

    var state by mutableStateOf(EditHistoryUiState())
        private set

    private var target: Pair<String, String>? = null

    fun load(targetType: String, targetId: String) {
        val next = targetType to targetId
        if (target == next) return
        target = next
        state = EditHistoryUiState()
        viewModelScope.launch {
            runCatching { history.versions(targetType, targetId) }
                .onSuccess { state = state.copy(versions = it, loading = false) }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load history."
    }
}
