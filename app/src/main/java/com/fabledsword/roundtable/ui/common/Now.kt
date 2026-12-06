package com.fabledsword.roundtable.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

/**
 * The current time, as something Compose can watch.
 *
 * `Clock.System.now()` read inside a composable is invisible to Compose: there
 * is no state to depend on, so the result is computed once at composition and
 * then frozen. Every "5m" on screen stayed "5m" for as long as that composition
 * lived — which on a quiet channel list is hours, so minutes since the last
 * activity showed where it should have said hours.
 *
 * Reloading the data does not fix that, and cannot: `StateFlow` conflates equal
 * values, so a refresh that finds nothing new emits nothing, nothing
 * recomposes, and the clock stays where it was. The dependency has to be on
 * TIME, not on the data.
 */
@Composable
fun rememberNow(): Instant {
    var now by remember { mutableStateOf(Clock.System.now()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        // `repeatOnLifecycle(RESUMED)` earns its keep twice. The loop stops when
        // the screen is not being looked at — a timer waking a backgrounded app
        // to re-render text nobody can see is pure battery — and it RESTARTS on
        // resume, which sets the clock immediately. That second half is the
        // whole bug: what somebody sees when they unlock their phone is the
        // first frame after this block starts again.
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now = Clock.System.now()
                delay(TICK_MILLIS)
            }
        }
    }
    return now
}

// A minute. The strings this feeds have minute granularity below an hour and
// hour granularity above it, so anything finer is redraws nobody can perceive.
private const val TICK_MILLIS = 60_000L
