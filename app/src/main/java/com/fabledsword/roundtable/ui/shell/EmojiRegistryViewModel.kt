package com.fabledsword.roundtable.ui.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.emoji.EmojiRepository
import com.fabledsword.roundtable.emoji.QuickReactionStore
import com.fabledsword.roundtable.feed.GoldStarStore
import com.fabledsword.roundtable.feed.GoldStars
import com.fabledsword.roundtable.models.wire.CustomEmoji
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The two emoji facts the whole signed-in tree needs, loaded once and provided
 * from the shell: what this instance's custom emoji ARE (`LocalEmojiRegistry`)
 * and which six the quick row should offer (`LocalQuickReactions`).
 *
 * Small on purpose — the cache, the failure policy and the recency rule all
 * live behind it, in the repository and the store.
 */
@HiltViewModel
class EmojiRegistryViewModel @Inject constructor(
    repository: EmojiRepository,
    private val quick: QuickReactionStore,
    goldStarStore: GoldStarStore,
) : ViewModel() {

    val registry: StateFlow<Map<String, CustomEmoji>> = repository.byShortcode

    /** Newest-first history. The shell runs it through `quickReactions` to get
     *  the padded row — the raw list is also what the picker's "Recent" shows,
     *  and that one is not capped at six. */
    val recent: StateFlow<List<String>> = quick.recent

    /** The gold star's switch and your hand. Here rather than in a model of its
     *  own because it is read exactly where these are — wherever a reaction
     *  can start — and is provided alongside them. */
    val goldStars: StateFlow<GoldStars> = goldStarStore.stars

    init {
        viewModelScope.launch { repository.refresh() }
        viewModelScope.launch { goldStarStore.refresh() }
    }

    fun record(token: String) = quick.record(token)
}
