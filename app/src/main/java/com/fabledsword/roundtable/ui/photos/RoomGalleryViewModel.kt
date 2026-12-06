package com.fabledsword.roundtable.ui.photos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.media.PhotosRepository
import com.fabledsword.roundtable.models.wire.Photo
import com.fabledsword.roundtable.nav.RoomGallery
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RoomGalleryUiState(
    val photos: List<Photo> = emptyList(),
    val nextCursor: String? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

/**
 * Everything posted in one channel.
 *
 * View-only, and deliberately so: managing a photo belongs on the profile that
 * owns it, not in a room full of other people's. Per-photo gallery visibility
 * isn't consulted here either — that governs profile galleries, and everyone
 * who can read this room already saw these in the transcript.
 */
@HiltViewModel
class RoomGalleryViewModel @Inject constructor(
    private val photos: PhotosRepository,
    authStore: AuthStore,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value
    private val route = savedStateHandle.toRoute<RoomGallery>()
    val roomId: String = route.roomId
    val title: String = route.title

    var state by mutableStateOf(RoomGalleryUiState())
        private set

    init {
        load(reset = true)
    }

    fun retry() = load(reset = true)

    fun loadMore() {
        if (state.loading || state.nextCursor == null) return
        load(reset = false)
    }

    private fun load(reset: Boolean) {
        state = state.copy(loading = true, error = null)
        viewModelScope.launch {
            runCatching { photos.forRoom(roomId, if (reset) null else state.nextCursor) }
                .onSuccess { page ->
                    state = state.copy(
                        photos = if (reset) page.items else state.photos + page.items,
                        nextCursor = page.nextCursor,
                        loading = false,
                    )
                }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load this channel's photos. Try again."
    }
}
