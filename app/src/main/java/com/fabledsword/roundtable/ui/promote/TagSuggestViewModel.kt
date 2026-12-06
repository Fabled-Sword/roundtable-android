package com.fabledsword.roundtable.ui.promote

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.models.wire.TagSuggestion
import com.fabledsword.roundtable.promotions.chosenTags
import com.fabledsword.roundtable.promotions.typingFragment
import com.fabledsword.roundtable.tags.TagsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * What to offer while a label is being typed.
 *
 * Its own view model rather than more state on [PromoteViewModel], which sits
 * one function below detekt's eleven — but the split is honest anyway: this
 * owns a debounce and a cancellable request, which is a lifecycle of its own,
 * and the promote sheet does not need to know about either.
 *
 * Why it exists at all: the field was a raw comma-separated string with no
 * suggestions, so `boardgames` and `board-games` became two filter axes nobody
 * could search across, and neither was wrong enough for anyone to report. Tags
 * are one of the stream's two axes, and the phone is where most promoting
 * happens — so the fragmentation accrued fastest exactly where the guard was
 * missing.
 */
@HiltViewModel
class TagSuggestViewModel @Inject constructor(
    private val repository: TagsRepository,
) : ViewModel() {

    var suggestions by mutableStateOf<List<TagSuggestion>>(emptyList())
        private set

    private var pending: Job? = null

    /**
     * React to the whole field, not just the fragment.
     *
     * Both halves are needed: the fragment is what to search for, and the
     * settled tags are what to drop from the answer — offering somebody a label
     * they have already added is offering them a no-op.
     */
    fun onFieldChange(raw: String) {
        val typing = typingFragment(raw)
        // Cancel first, always: a slow response for "pla" must not land after a
        // fast one for "plans" and put the older answer on screen.
        pending?.cancel()
        if (typing.isEmpty()) {
            suggestions = emptyList()
            return
        }
        val already = chosenTags(raw).toSet()
        pending = viewModelScope.launch {
            // A request per keystroke would be a request per keystroke. Long
            // enough to cover ordinary typing, short enough that the list is
            // there by the time somebody looks up from the keyboard.
            delay(DEBOUNCE_MS)
            runCatching { repository.suggest(typing) }
                // Failing soft: no suggestions is the state this field was in
                // before, and an error banner over a typing aid would be worse
                // than the aid not appearing.
                .onSuccess { found -> suggestions = found.filterNot { it.label in already } }
                .onFailure { suggestions = emptyList() }
        }
    }

    /** After a pick, or on submit — the field has no fragment left to
     *  complete, and a stale row under it would invite a second tap. */
    fun clear() {
        pending?.cancel()
        suggestions = emptyList()
    }

    private companion object {
        const val DEBOUNCE_MS = 200L
    }
}
