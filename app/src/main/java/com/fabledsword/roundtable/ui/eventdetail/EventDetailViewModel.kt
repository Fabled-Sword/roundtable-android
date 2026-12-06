package com.fabledsword.roundtable.ui.eventdetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.events.EventsRepository
import com.fabledsword.roundtable.models.wire.EventDetail
import com.fabledsword.roundtable.nav.EventView
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

data class EventDetailUiState(
    val event: EventDetail? = null,
    val loading: Boolean = true,
    val forbidden: Boolean = false,
    val error: String? = null,
)

/** Loads one event with attendees + capabilities and drives the viewer's RSVP. */
@HiltViewModel
class EventDetailViewModel @Inject constructor(
    private val repository: EventsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val args = savedStateHandle.toRoute<EventView>()

    // The specific occurrence this detail was opened for (a recurring series links
    // per date); null for one-off events or the series itself.
    val occ: String? = args.occ

    private val stateFlow = MutableStateFlow(EventDetailUiState())
    val state: StateFlow<EventDetailUiState> = stateFlow.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            stateFlow.update { it.copy(loading = true, forbidden = false, error = null) }
            runCatching { repository.get(args.eventId) }
                .onSuccess { detail ->
                    stateFlow.update { it.copy(event = detail, loading = false) }
                }
                .onFailure { e ->
                    val forbidden = (e as? HttpException)?.code() == FORBIDDEN
                    stateFlow.update {
                        it.copy(
                            loading = false,
                            forbidden = forbidden,
                            error = if (forbidden) null else LOAD_ERROR,
                        )
                    }
                }
        }
    }

    // Tap the current response to clear it, or another to switch; reload for the
    // authoritative attendee lists + counts.
    fun setRsvp(response: String) {
        val current = stateFlow.value.event ?: return
        if (!current.canParticipate) return
        viewModelScope.launch {
            runCatching {
                if (current.myResponse == response) {
                    repository.clearRsvp(current.id)
                } else {
                    repository.rsvp(current.id, response)
                }
            }.onSuccess { load() }
        }
    }

    fun delete(onDone: () -> Unit) {
        val current = stateFlow.value.event ?: return
        if (!current.canManage) return
        viewModelScope.launch {
            runCatching { repository.delete(current.id) }.onSuccess { onDone() }
        }
    }

    // Cancel just the occurrence this detail was opened for (recurring series).
    fun skip(onDone: () -> Unit) {
        val current = stateFlow.value.event ?: return
        val occurrence = occ
        if (occurrence == null || !current.canManage) return
        viewModelScope.launch {
            runCatching { repository.skip(current.id, occurrence) }.onSuccess { onDone() }
        }
    }

    private companion object {
        const val FORBIDDEN = 403
        const val LOAD_ERROR = "Couldn't load this event."
    }
}
