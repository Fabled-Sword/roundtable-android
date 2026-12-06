package com.fabledsword.roundtable.ui.photos

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.media.PhotosRepository
import com.fabledsword.roundtable.media.PhotosRepository.Companion.MEMBERS
import com.fabledsword.roundtable.media.PhotosRepository.Companion.PRIVATE
import com.fabledsword.roundtable.media.PhotosRepository.Companion.TAGGED
import com.fabledsword.roundtable.models.wire.Photo
import com.fabledsword.roundtable.models.wire.PhotoBucket
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfilePhotosUiState(
    val photos: List<Photo> = emptyList(),
    // Null until the first page lands — distinct from 0, which would render an
    // empty gallery before anything has been asked for.
    val total: Int? = null,
    val buckets: List<PhotoBucket> = emptyList(),
    // "" is everything; otherwise a room id or a reserved word (UPLOADS, TAGGED).
    val bucket: String = "",
    val nextCursor: String? = null,
    val loading: Boolean = true,
    val uploading: Boolean = false,
    val error: String? = null,
)

/**
 * One member's photos, filtered by where they were posted.
 *
 * The owner-only actions live here too — this is the single place a member
 * manages their own pictures. A channel gallery is view-only by design.
 */
@HiltViewModel
class ProfilePhotosViewModel @Inject constructor(
    private val photos: PhotosRepository,
    authStore: AuthStore,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value

    var state by mutableStateOf(ProfilePhotosUiState())
        private set

    private var userId: String? = null

    /** Called once the profile knows whose photos these are. */
    fun start(ownerId: String) {
        if (userId == ownerId) return
        userId = ownerId
        load(reset = true)
    }

    fun selectBucket(bucket: String) {
        if (state.bucket == bucket) return
        state = state.copy(bucket = bucket)
        load(reset = true)
    }

    fun loadMore() {
        if (state.loading || state.nextCursor == null) return
        load(reset = false)
    }

    private fun load(reset: Boolean) {
        val owner = userId ?: return
        state = state.copy(loading = true, error = null)
        viewModelScope.launch {
            runCatching {
                photos.forUser(
                    userId = owner,
                    bucket = state.bucket.takeIf { it.isNotEmpty() },
                    cursor = if (reset) null else state.nextCursor,
                )
            }.onSuccess { page ->
                state = state.copy(
                    photos = if (reset) page.items else state.photos + page.items,
                    nextCursor = page.nextCursor,
                    // Both arrive on the first page only and are null after, so
                    // a null here means "unchanged", never "none". Overwriting
                    // would blank the filter the moment someone loaded more.
                    total = page.total ?: state.total,
                    buckets = page.buckets ?: state.buckets,
                    loading = false,
                )
            }.onFailure {
                state = state.copy(loading = false, error = LOAD_ERROR)
            }
        }
    }

    /** Put a picture straight on the profile. That deliberate act is what earns
     *  it being visible, so the server starts these at `members`. */
    fun upload(uri: Uri) {
        state = state.copy(uploading = true, error = null)
        viewModelScope.launch {
            runCatching { photos.upload(uri) }
                .onSuccess {
                    state = state.copy(uploading = false)
                    load(reset = true)
                }
                .onFailure { state = state.copy(uploading = false, error = UPLOAD_ERROR) }
        }
    }

    /** [visibility] is the value wanted, not a toggle — the caller already knows
     *  which way it's going, and computing it twice is how you invert it back. */
    fun setVisibility(photo: Photo, visibility: String) {
        val next = if (visibility == MEMBERS) MEMBERS else PRIVATE
        viewModelScope.launch {
            runCatching { photos.setVisibility(photo.id, next) }
                .onSuccess { updated ->
                    state = state.copy(
                        photos = state.photos.map { if (it.id == updated.id) updated else it },
                    )
                }
                .onFailure { state = state.copy(error = VISIBILITY_ERROR) }
        }
    }

    fun delete(photo: Photo) {
        viewModelScope.launch {
            runCatching { photos.delete(photo.id) }
                .onSuccess {
                    state = state.copy(
                        photos = state.photos.filterNot { it.id == photo.id },
                        total = state.total?.let { (it - 1).coerceAtLeast(0) },
                        buckets = photo.bucket?.let(::decrementKey) ?: state.buckets,
                    )
                }
                .onFailure { state = state.copy(error = DELETE_ERROR) }
        }
    }

    /** Drop one from a chip, and drop chips that reach zero.
     *
     *  Callers pass `photo.bucket`, whose null means the server withheld the
     *  room — so there is no chip to adjust, which is distinct from "uploads",
     *  a real bucket. That distinction is the entire reason `bucket` is sent
     *  separately from `origin`. */
    private fun decrementKey(key: String): List<PhotoBucket> = state.buckets
        .map { if (it.key == key) it.copy(count = it.count - 1) else it }
        .filter { it.count > 0 }

    /** Someone took themselves out of a photo. The picture is untouched, so this
     *  only matters in the one bucket that was listing it BECAUSE of the entry —
     *  everywhere else it should stay exactly where it is. */
    fun leftPhoto(photo: Photo) {
        if (state.bucket != TAGGED) return
        state = state.copy(
            photos = state.photos.filterNot { it.id == photo.id },
            buckets = decrementKey(TAGGED),
        )
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load photos. Try again."
        const val UPLOAD_ERROR = "Couldn't upload that. Check it's an image under the size limit."
        const val VISIBILITY_ERROR = "Couldn't change who can see that. Try again."
        const val DELETE_ERROR = "Couldn't delete that. Try again."
    }
}
