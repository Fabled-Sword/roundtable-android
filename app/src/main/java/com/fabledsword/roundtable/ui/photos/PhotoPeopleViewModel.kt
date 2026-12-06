package com.fabledsword.roundtable.ui.photos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.media.PhotosRepository
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.PhotoPerson
import com.fabledsword.roundtable.util.errorJson
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import javax.inject.Inject

data class PhotoPeopleUiState(
    val people: List<PhotoPerson> = emptyList(),
    val loading: Boolean = true,
    val picking: Boolean = false,
    val query: String = "",
    val candidates: List<Author> = emptyList(),
    val busy: Boolean = false,
    val error: String? = null,
)

/**
 * Who's in one photo, and the two things anyone can do about it.
 *
 * One view model shared by the whole viewer rather than one per photo: [start]
 * swaps the asset as you page, the same way ProfilePhotosViewModel swaps the
 * member. That also means it lives beside the profile or channel gallery that
 * opened the viewer, so a photo browsed twice doesn't re-fetch a third time.
 */
@HiltViewModel
class PhotoPeopleViewModel @Inject constructor(
    private val photos: PhotosRepository,
    private val json: Json,
    auth: AuthController,
) : ViewModel() {

    val currentUserId: String? = auth.currentUser()?.id

    var state by mutableStateOf(PhotoPeopleUiState())
        private set

    private var assetId: String? = null
    private var searchJob: Job? = null

    /** Point at a photo. Everything resets: a picker left open over the previous
     *  one would otherwise add someone to the wrong picture. */
    fun start(id: String) {
        if (assetId == id) return
        assetId = id
        searchJob?.cancel()
        state = PhotoPeopleUiState()
        load()
    }

    private fun load() {
        val id = assetId ?: return
        viewModelScope.launch {
            runCatching { photos.people(id) }
                .onSuccess { state = state.copy(people = it, loading = false) }
                // Not fatal to the viewer — the picture still shows.
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    fun startPicking() {
        state = state.copy(picking = true, error = null, query = "")
        search()
    }

    fun stopPicking() {
        searchJob?.cancel()
        state = state.copy(picking = false, query = "", candidates = emptyList())
    }

    fun setQuery(value: String) {
        state = state.copy(query = value)
        search()
    }

    /** Debounced so typing a name isn't one request per keystroke against a
     *  query that joins members to a photo's room membership. */
    private fun search() {
        val id = assetId ?: return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            runCatching { photos.candidates(id, state.query.trim()) }
                .onSuccess { state = state.copy(candidates = it) }
                .onFailure { state = state.copy(candidates = emptyList()) }
        }
    }

    fun add(person: Author) {
        val id = assetId ?: return
        if (state.busy) return
        state = state.copy(busy = true, error = null)
        viewModelScope.launch {
            runCatching { photos.addPerson(id, person.id) }
                .onSuccess { entry ->
                    state = state.copy(
                        people = state.people + entry,
                        // Drop them from the picker rather than re-searching:
                        // they have been answered for, and the server would no
                        // longer offer them anyway.
                        candidates = state.candidates.filterNot { it.id == person.id },
                        busy = false,
                    )
                }
                .onFailure { state = state.copy(busy = false, error = addPersonMessage(it.errorJson(json))) }
        }
    }

    /** Permanent. [onLeft] fires only when the viewer removed THEMSELVES, so the
     *  photo can leave their "In photos" the instant it happens — a remove that
     *  looks like it didn't work is the one failure this design can't afford. */
    fun remove(person: PhotoPerson, onLeft: () -> Unit) {
        // One guard, not three elvis returns: detekt caps a function at two
        // returns, and `val x = y ?: return` reads as a single statement right
        // up until the third one fails the build.
        val id = assetId
        val userId = person.user?.id
        if (id == null || userId == null || state.busy) return
        state = state.copy(busy = true, error = null)
        viewModelScope.launch {
            runCatching { photos.removePerson(id, userId) }
                .onSuccess {
                    state = state.copy(
                        people = state.people.filterNot { it.user?.id == userId },
                        busy = false,
                    )
                    if (userId == currentUserId) onLeft()
                }
                .onFailure { state = state.copy(busy = false, error = REMOVE_ERROR) }
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 200L
        const val LOAD_ERROR = "Couldn't load who's in this photo."
        const val REMOVE_ERROR = "Couldn't remove that. Try again."
    }
}
