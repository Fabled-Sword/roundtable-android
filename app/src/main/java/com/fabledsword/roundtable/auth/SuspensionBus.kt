package com.fabledsword.roundtable.auth

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The server saying this session is confined now.
 *
 * A suspension can land while the app is open, and until this existed nothing
 * noticed: the start destination was resolved once at cold start, so a member
 * suspended mid-session kept the whole app UI and met a refusal at every tap
 * until they closed and reopened it.
 *
 * **The refusal itself is the signal**, rather than a poll or a lifecycle check.
 * The server is the authority on this — it is the one holding the moderator's
 * decision — and a `403 account_suspended` is that authority speaking, on the
 * very first call the member makes after it becomes true. Nothing else is both
 * instant and correct: a resume check misses a suspension landing while the app
 * is in the foreground, and a poll is a request per interval to learn something
 * that is almost never true.
 *
 * One slot, DROP_OLDEST: every 403 says exactly the same thing, and the root
 * gate only has to act on it once.
 */
@Singleton
class SuspensionBus @Inject constructor() {
    private val mutableExiled =
        MutableSharedFlow<Unit>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )

    /** Emits when a call comes back refused for suspension. */
    val exiled: SharedFlow<Unit> = mutableExiled.asSharedFlow()

    fun publish() {
        mutableExiled.tryEmit(Unit)
    }
}
