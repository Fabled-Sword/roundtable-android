package com.fabledsword.roundtable.ui.userprofile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.blocks.BlockRegistry
import com.fabledsword.roundtable.badges.BadgesRepository
import com.fabledsword.roundtable.models.wire.Achievements
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.Badge
import com.fabledsword.roundtable.models.wire.Role
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.models.wire.SharedRoom
import com.fabledsword.roundtable.nav.UserProfile
import com.fabledsword.roundtable.users.MemberRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MemberProfileUiState(
    val author: Author? = null,
    val role: Role? = null,
    val badges: List<Badge> = emptyList(),
    val achievements: Achievements? = null,
    val isSelf: Boolean = false,
    val pinnedIds: Set<String> = emptySet(),
    val loading: Boolean = true,
    val error: String? = null,
    // Whether the viewer has blocked this member. Read from the registry rather
    // than the profile payload: the server never tells anyone they are blocked,
    // so this is knowledge the viewer's own device holds.
    val blocked: Boolean = false,
    val blockBusy: Boolean = false,
    val blockError: String? = null,
    // Where the two of you overlap. [sharedTotal] is the server's true count and
    // [sharedRooms] is its capped page, so the section can say how many more
    // there are without asking for them.
    val sharedRooms: List<SharedRoom> = emptyList(),
    val sharedTotal: Int = 0,
    // Distinguishes "still asking" from "nowhere". Sharing no channels with
    // somebody is ordinary in a community with private spaces, so the empty
    // answer is a real answer and has to be told apart from an unfinished one.
    val sharedLoading: Boolean = false,
    // What the community kept of what they said. Same distinction as
    // [sharedLoading] and for a stronger reason: this section is EMPTY for
    // plenty of members who talk every day in channels nobody promotes, so
    // "none" is the ordinary answer and must never be mistaken for "not asked
    // yet".
    val lifted: List<Post> = emptyList(),
    val liftedLoading: Boolean = false,
)

/** Loads another member's public profile by handle, their role + display badges,
 *  and their achievements. When the profile is the signed-in user's own, badges
 *  can be pinned ([togglePin]). */
@HiltViewModel
class MemberProfileViewModel @Inject constructor(
    private val repository: MemberRepository,
    private val badgesRepo: BadgesRepository,
    private val blocks: BlockRegistry,
    authStore: AuthStore,
    auth: AuthController,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value
    val handle: String = savedStateHandle.toRoute<UserProfile>().handle
        .ifBlank { auth.currentUser()?.handle.orEmpty() }
    private val currentUserId: String? = auth.currentUser()?.id

    var state by mutableStateOf(MemberProfileUiState())
        private set

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            runCatching { repository.byHandle(handle) }
                .onSuccess { author ->
                    state = state.copy(
                        author = author,
                        loading = false,
                        isSelf = author.id == currentUserId,
                        blocked = blocks.isBlocked(author.id),
                    )
                    loadBadges(author.id)
                    loadAchievements(author.id)
                    if (author.id != currentUserId) loadSharedRooms(author.id)
                    loadLifted(author.id)
                }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    /** Pin/unpin a badge (own profile only; capped at [MAX_PINS]). Optimistic, then
     *  reconciled with the server's stored set. */
    fun togglePin(badgeId: String) {
        val current = state.pinnedIds
        val next = when {
            badgeId in current -> current - badgeId
            current.size < MAX_PINS -> current + badgeId
            else -> return
        }
        state = state.copy(pinnedIds = next)
        viewModelScope.launch {
            runCatching { badgesRepo.pins(next.toList()) }
                .onSuccess { state = state.copy(pinnedIds = it.toSet()) }
        }
    }

    // Best-effort — badges just don't render if the registries fail to load.
    private fun loadBadges(userId: String) {
        viewModelScope.launch {
            runCatching {
                val roles = badgesRepo.rolesBadges()
                val display = badgesRepo.displayBadges()
                val role = roles.roles
                    .filter { it.id in roles.assignments[userId].orEmpty() }
                    .maxByOrNull { it.position }
                val userBadges = display.displays[userId].orEmpty().mapNotNull { display.badges[it] }
                role to userBadges
            }.onSuccess { (role, userBadges) ->
                state = state.copy(role = role, badges = userBadges)
            }
        }
    }

    /** Your own profile has no common ground to report — the intersection with
     *  yourself is every room you are in — so this is never asked for it. */
    private fun loadSharedRooms(userId: String) {
        state = state.copy(sharedLoading = true)
        viewModelScope.launch {
            runCatching { repository.sharedRooms(userId) }
                .onSuccess {
                    state = state.copy(
                        sharedRooms = it.items,
                        sharedTotal = it.total,
                        sharedLoading = false,
                    )
                }
                .onFailure { state = state.copy(sharedLoading = false) }
        }
    }

    /** Unlike shared ground, this IS asked for your own profile: what the
     *  community has kept of what you said is as interesting about yourself as
     *  about a stranger. */
    private fun loadLifted(userId: String) {
        state = state.copy(liftedLoading = true)
        viewModelScope.launch {
            runCatching { repository.lifted(userId) }
                .onSuccess { state = state.copy(lifted = it, liftedLoading = false) }
                .onFailure { state = state.copy(liftedLoading = false) }
        }
    }

    private fun loadAchievements(userId: String) {
        viewModelScope.launch {
            runCatching { repository.achievements(userId) }
                .onSuccess { state = state.copy(achievements = it, pinnedIds = it.pinnedBadgeIds.toSet()) }
        }
    }

    /** Block or unblock the member on screen.
     *
     *  The registry is the source of truth and the transcript reads it live, so
     *  the room behind this screen goes quiet the moment this returns — not on
     *  the next launch.
     */
    fun setBlocked(blocked: Boolean) {
        val target = state.author?.id ?: return
        state = state.copy(blockBusy = true, blockError = null)
        viewModelScope.launch {
            runCatching { if (blocked) blocks.block(target) else blocks.unblock(target) }
                .onSuccess { state = state.copy(blocked = blocked, blockBusy = false) }
                .onFailure {
                    state = state.copy(
                        blockBusy = false,
                        blockError = if (blocked) BLOCK_ERROR else UNBLOCK_ERROR,
                    )
                }
        }
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load this profile. Try again."
        const val MAX_PINS = 3
        const val BLOCK_ERROR = "Couldn't block that member. Try again."
        const val UNBLOCK_ERROR = "Couldn't unblock that member. Try again."
    }
}
