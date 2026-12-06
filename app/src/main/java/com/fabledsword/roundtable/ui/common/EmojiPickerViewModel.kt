package com.fabledsword.roundtable.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.emoji.COMMON_EMOJI
import com.fabledsword.roundtable.emoji.EmojiCatalog
import com.fabledsword.roundtable.emoji.QuickReactionStore
import com.fabledsword.roundtable.emoji.UnicodeEmoji
import com.fabledsword.roundtable.emoji.searchEmoji
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * What the emoji picker is showing right now.
 *
 * Holds the catalogue because loading it is the one slow thing here — ~90KB of
 * JSON off the main thread, once — and a view model outlives the sheet being
 * dismissed and reopened, which a `remember` inside the sheet would not.
 */
@HiltViewModel
class EmojiPickerViewModel @Inject constructor(
    private val catalog: EmojiCatalog,
    private val quick: QuickReactionStore,
) : ViewModel() {

    var query by mutableStateOf("")
        private set

    private var catalogue by mutableStateOf<List<UnicodeEmoji>>(emptyList())

    /** What this member reaches for, newest first — the top section when nobody
     *  has typed. */
    val recent: StateFlow<List<String>> = quick.recent

    init {
        viewModelScope.launch { catalogue = catalog.all() }
    }

    fun onQueryChange(value: String) {
        query = value
    }

    /**
     * The standard emoji to show: a curated set until somebody types, then
     * matches.
     *
     * Glyphs rather than [UnicodeEmoji], because a picked emoji is a token and
     * the name was only ever a way to find it.
     */
    val glyphs: List<String>
        get() = if (query.isBlank()) COMMON_EMOJI else searchEmoji(catalogue, query).map { it.glyph }

    /** Whether the catalogue is still loading — the difference between "no
     *  emoji matches that" and "we have not read the list yet". */
    val loading: Boolean get() = catalogue.isEmpty()

    fun record(token: String) = quick.record(token)
}
