package com.fabledsword.roundtable.blocks

import com.fabledsword.roundtable.api.BlocksApi
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.di.ApplicationScope
import com.fabledsword.roundtable.models.wire.BlockedMember
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Who this member has chosen not to hear from.
 *
 * **The server is the authority and does the real filtering** — every read path
 * consults the block list before it serializes anything, so a cold launch is
 * correct without this existing. What this is for is the two things the server
 * cannot do from over there:
 *
 * 1. **Live frames.** A realtime message is ONE payload broadcast to the whole
 *    room, so it cannot be filtered per recipient. Each client masks arrivals
 *    against its own copy.
 * 2. **Acting immediately.** Blocking someone should quiet the room you are
 *    looking at now, not on your next launch.
 *
 * Held in memory rather than on disk: it is small, the server is authoritative,
 * and a stale copy outliving a session is the one failure worth avoiding — an
 * unblock that didn't stick reads as the app ignoring you.
 */
@Singleton
class BlockRegistry @Inject constructor(
    retrofit: Retrofit,
    authStore: AuthStore,
    @ApplicationScope scope: CoroutineScope,
) {
    private val api: BlocksApi = retrofit.create()

    private val membersState = MutableStateFlow<List<BlockedMember>>(emptyList())

    /** The full rows, for the Settings list. */
    val members: StateFlow<List<BlockedMember>> = membersState.asStateFlow()

    private val idsState = MutableStateFlow<Set<String>>(emptySet())

    /** Just the ids, which is what every filter actually asks. */
    val ids: StateFlow<Set<String>> = idsState.asStateFlow()

    init {
        // Declared after the state it touches on purpose: `scope.launch` can run
        // its body immediately on some dispatchers, and an init block above
        // these would then read properties that do not exist yet.
        //
        // Loaded as soon as a session exists rather than by whichever screen
        // mounts first — the filter is needed by the transcript, and a
        // notification can make the transcript the first screen there is.
        scope.launch {
            authStore.sessionCookie.collect { cookie ->
                if (cookie == null) clear() else refresh()
            }
        }
    }

    fun isBlocked(userId: String?): Boolean = userId != null && userId in idsState.value

    /** Re-read from the server. Failure leaves whatever is already held: a
     *  network blip must not un-hide somebody. */
    suspend fun refresh() {
        runCatching { api.list().items }.onSuccess(::hold)
    }

    suspend fun block(userId: String) {
        api.block(userId)
        // Re-read rather than push a local stub: the row carries a `blocked_at`
        // the server minted, and the Settings list shows it.
        refresh()
    }

    suspend fun unblock(userId: String) {
        api.unblock(userId)
        hold(membersState.value.filterNot { it.id == userId })
    }

    /** Sign-out. The next member on this device must not inherit the last one's
     *  list — it would hide people they have never met. */
    fun clear() = hold(emptyList())

    private fun hold(rows: List<BlockedMember>) {
        membersState.value = rows
        idsState.value = rows.map { it.id }.toSet()
    }
}
