package com.fabledsword.roundtable.ui.groups

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.groups.GroupChannelsRepository
import com.fabledsword.roundtable.groups.moveBy
import com.fabledsword.roundtable.models.wire.GroupChannel
import com.fabledsword.roundtable.nav.GroupDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/**
 * Adding, renaming, removing and arranging a space's channels.
 *
 * Its own view model rather than more methods on [GroupDetailViewModel], which
 * is already at detekt's eleven — but the split is honest either way: that one
 * is about the viewer's relationship to a space (join, leave, mute, who is in
 * it), and this is about the space's shape, which only its owner can change.
 *
 * It holds no channel list of its own. The group is [GroupDetailViewModel]'s,
 * and a second copy would be a second answer to "what channels are there" —
 * so every change here ends by asking that one to reload.
 */
@HiltViewModel
class GroupChannelsViewModel @Inject constructor(
    private val repository: GroupChannelsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val groupId: String = savedStateHandle.toRoute<GroupDetail>().groupId

    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Which dialog is open, if any. Held HERE rather than in the row that
     *  triggers it: a lazy list disposes an item that scrolls away, and a
     *  half-typed channel name should not vanish because the list moved. */
    var editing by mutableStateOf<ChannelEdit?>(null)
        private set

    fun startAdd() {
        editing = ChannelEdit.Adding
    }

    fun startRename(channel: GroupChannel) {
        editing = ChannelEdit.Renaming(channel)
    }

    fun startDelete(channel: GroupChannel) {
        editing = ChannelEdit.Deleting(channel)
    }

    fun cancel() {
        editing = null
    }

    fun add(name: String, onChanged: () -> Unit) = act(onChanged, LIMIT_REACHED) {
        repository.create(groupId, name.trim())
    }

    fun rename(roomId: String, name: String, onChanged: () -> Unit) = act(onChanged, RENAME_FAILED) {
        repository.rename(roomId, name.trim())
    }

    fun remove(roomId: String, onChanged: () -> Unit) = act(onChanged, LAST_CHANNEL) {
        repository.delete(roomId)
    }

    /**
     * Move one channel a place up or down.
     *
     * Takes the list it is moving within, because the server rewrites the WHOLE
     * order in one write — [moveBy] turns "this one, up" into that list. The
     * list belongs to GroupDetailViewModel; passing it in beats holding a second
     * copy here for the same reason nothing else in this class does.
     */
    fun move(roomId: String, channels: List<GroupChannel>, delta: Int, onChanged: () -> Unit) {
        val next = moveBy(channels.map { it.id }, roomId, delta)
        // Already at the end it was asked to move toward. The menu disables
        // those items, so this is belt-and-braces — but a no-op write would
        // still cost a round trip and a reload.
        if (next == channels.map { it.id }) return
        act(onChanged, REORDER_FAILED) { repository.reorder(groupId, next) }
    }

    fun dismissError() {
        error = null
    }

    /**
     * Run one change, then ask the detail screen to reload.
     *
     * [conflict] is what a 409 means for THIS call — the server uses the same
     * status for "at the channel limit" and "that was the last channel", and
     * which one it is is decided by what was asked, not by parsing the body.
     */
    private fun act(onChanged: () -> Unit, conflict: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        editing = null
        viewModelScope.launch {
            runCatching { action() }
                .onSuccess { onChanged() }
                .onFailure { failure ->
                    val status = (failure as? HttpException)?.code()
                    error = when (status) {
                        HTTP_CONFLICT -> conflict
                        HTTP_FORBIDDEN -> "Only the space's owner can change its channels."
                        HTTP_BAD_REQUEST -> "That name won't work. Try a shorter one."
                        else -> "That didn't work. Try again."
                    }
                }
            busy = false
        }
    }

    private companion object {
        const val LIMIT_REACHED = "This space is at its channel limit."
        const val LAST_CHANNEL = "A space has to keep at least one channel."
        const val RENAME_FAILED = "Couldn't rename that channel."
        const val REORDER_FAILED = "Couldn't save that order. Nothing moved."
        const val HTTP_BAD_REQUEST = 400
        const val HTTP_FORBIDDEN = 403
        const val HTTP_CONFLICT = 409
    }
}

/** What the owner is in the middle of doing to a channel. A sealed set rather
 *  than three booleans, because exactly one of them is true at a time and three
 *  booleans can represent five states that cannot happen. */
sealed interface ChannelEdit {
    data object Adding : ChannelEdit

    data class Renaming(val channel: GroupChannel) : ChannelEdit

    data class Deleting(val channel: GroupChannel) : ChannelEdit
}
