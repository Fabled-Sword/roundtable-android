package com.fabledsword.roundtable.voice

import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.di.ApplicationScope
import com.fabledsword.roundtable.models.wire.VoiceParticipant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-global voice-call presence: which rooms currently have a live call and who is
 * in each. Mirrors the web's livePresence map. It stays live wherever the user is
 * while a session exists — asking the server for a snapshot on (re)start, then
 * folding voice-presence frames off the shared socket — and drops its subscription
 * (clearing the map) the moment the session ends on sign-out.
 *
 * Drives the "call is live here" affordance regardless of whether the viewer is
 * themselves in a call. Collecting [RealtimeClient.voiceFrames] here also keeps the
 * socket connected app-wide for voice, exactly as [com.fabledsword.roundtable.chat.ChatUnread]
 * does for chat.
 */
@Singleton
class VoicePresence @Inject constructor(
    private val realtime: RealtimeClient,
    authStore: AuthStore,
    @ApplicationScope scope: CoroutineScope,
) {
    private val rostersState = MutableStateFlow<Map<String, List<VoiceParticipant>>>(emptyMap())

    /** roomId → participants currently in that room's call (empty rooms are absent). */
    val rosters: StateFlow<Map<String, List<VoiceParticipant>>> = rostersState.asStateFlow()

    init {
        scope.launch {
            // collectLatest cancels tracking the instant the cookie changes, so
            // sign-out tears down the voice subscription cleanly.
            authStore.sessionCookie.collectLatest { cookie ->
                if (cookie == null) rostersState.value = emptyMap() else track()
            }
        }
    }

    private suspend fun track() {
        // A fresh subscription (sign-in / process start) asks the server for the
        // current rosters; live voice-presence frames keep them fresh thereafter.
        realtime.sendVoicePresenceSync()
        realtime.voiceFrames.collect { frame ->
            if (frame is VoiceInbound.Presence) {
                rostersState.value = applyPresence(rostersState.value, frame)
            }
        }
    }
}
