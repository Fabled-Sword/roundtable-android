package com.fabledsword.roundtable.update

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * How the last install ended, carried from the system's broadcast to whatever is
 * on screen.
 *
 * A singleton because the two ends do not know each other: the answer arrives at
 * a [InstallResultReceiver], which Android builds and throws away, while the
 * thing that wants to hear it is whichever screen is showing the update prompt.
 *
 * `replay = 1` on purpose. A successful install usually ends with the process
 * being killed and restarted, and a failure can land while the prompt is being
 * recomposed — an outcome nobody was collecting at the exact instant it was
 * emitted is still an outcome the member needs to read.
 */
@Singleton
class InstallOutcomes @Inject constructor() {

    private val flow = MutableSharedFlow<InstallOutcome>(
        replay = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    val outcomes: SharedFlow<InstallOutcome> = flow.asSharedFlow()

    fun report(outcome: InstallOutcome) {
        flow.tryEmit(outcome)
    }

    /** Forget the last outcome once it has been shown, so reopening the prompt
     *  does not replay an answer to a question nobody asked again. */
    fun clear() {
        flow.resetReplayCache()
    }
}
