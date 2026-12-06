package com.fabledsword.roundtable.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter

/**
 * Tell the server which room this screen is showing.
 *
 * The mirror of the web client's `useViewingRoom`, and the reason both exist:
 * the server cannot tell "connected" from "looking at this", and that is the
 * difference between a notification worth interrupting somebody with and one
 * about something they are watching happen. See chat/viewing.py.
 *
 * Said on the four occasions the answer changes:
 *
 * 1. the screen arrives, or the room it shows changes,
 * 2. the app is resumed or paused — a room open behind a phone in a pocket is
 *    not a room anybody is looking at,
 * 3. the socket reconnects, because the server forgets on disconnect,
 * 4. the screen goes away.
 *
 * Fire-and-forget on purpose. The frame is a hint about an interruption, and
 * the whole design falls towards notifying when it is not heard, so there is
 * nothing here worth retrying.
 */
@Composable
internal fun ViewingRoomEffect(connected: StateFlow<Boolean>, announce: (Boolean) -> Unit) {
    // ON_PAUSE rather than ON_STOP: a dialog or the recents switcher over the
    // room is already somebody who has looked away.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { announce(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { announce(true) }
    LaunchedEffect(connected) {
        // Every reconnect, not just the first: the server clears the registry
        // when a socket drops, and a stale "they can see it" is the one failure
        // here that loses a notification silently.
        connected.filter { it }.collect { announce(true) }
    }
    DisposableEffect(Unit) {
        announce(true)
        onDispose { announce(false) }
    }
}
