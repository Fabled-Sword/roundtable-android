package com.fabledsword.roundtable.ui.rules

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.rules.RulesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Drives the feed's "rules updated" banner: reflects whether the viewer still
 *  needs to acknowledge the current rules version. Reloaded when the feed resumes
 *  (so acking from the Rules screen dismisses it on return). */
@HiltViewModel
class RulesBannerViewModel @Inject constructor(
    private val repository: RulesRepository,
) : ViewModel() {

    var needsAck by mutableStateOf(false)
        private set

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            runCatching { repository.list() }.onSuccess { needsAck = it.needsAck }
        }
    }

    fun dismiss() {
        needsAck = false // optimistic; the ack POST just records it server-side
        viewModelScope.launch { runCatching { repository.ack() } }
    }
}
