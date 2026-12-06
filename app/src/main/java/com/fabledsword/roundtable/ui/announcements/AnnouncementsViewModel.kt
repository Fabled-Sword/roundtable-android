package com.fabledsword.roundtable.ui.announcements

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.announcements.AnnouncementsRepository
import com.fabledsword.roundtable.models.wire.Announcement
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * What the operator is currently telling the community.
 *
 * Held app-wide rather than per screen: "the server restarts in ten minutes" is
 * most useful to the person mid-sentence in a channel, and a notice that only
 * exists on the feed is one most people never see.
 */
@HiltViewModel
class AnnouncementsViewModel @Inject constructor(
    private val repository: AnnouncementsRepository,
) : ViewModel() {

    var items by mutableStateOf<List<Announcement>>(emptyList())
        private set

    fun load() {
        viewModelScope.launch {
            runCatching { repository.live() }
                .onSuccess { items = it }
            // A failure keeps what is on screen rather than blanking it. A
            // notice that vanishes on one failed poll is worse than a slightly
            // stale one — the whole point is that it stays put until its window
            // closes, and the next poll is a minute away.
        }
    }

    fun dismiss(id: String) {
        // Locally first. Dismiss is a gesture about the reader's own screen, and
        // making them watch a round trip to clear a banner they have finished
        // with is the one place latency is genuinely rude. If the call fails the
        // notice returns on the next poll, which is the correct outcome — it was
        // never dismissed.
        items = items.filterNot { it.id == id }
        viewModelScope.launch { runCatching { repository.dismiss(id) } }
    }
}
