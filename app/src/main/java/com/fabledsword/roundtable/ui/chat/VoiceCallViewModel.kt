package com.fabledsword.roundtable.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.config.ConfigRepository
import com.fabledsword.roundtable.models.wire.VoiceParticipant
import com.fabledsword.roundtable.voice.AudioRoute
import com.fabledsword.roundtable.voice.InputMode
import com.fabledsword.roundtable.voice.VoiceCallState
import com.fabledsword.roundtable.voice.VoiceController
import com.fabledsword.roundtable.voice.VoiceEngine
import com.fabledsword.roundtable.voice.sendVoiceWatch
import com.fabledsword.roundtable.voice.VoicePresence
import com.fabledsword.roundtable.voice.VoiceVolumeStore
import com.fabledsword.roundtable.voice.sendVoiceForceMute
import com.fabledsword.roundtable.voice.sendVoiceKick
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Bridges the app-global [VoiceController] + [VoicePresence] to the in-room call
 *  bar: the live call state, the per-room "call is live" roster, and whether voice
 *  is enabled on this instance, plus join/leave/mute. Injecting the two singletons
 *  here is what brings voice presence online for the signed-in session. */
@HiltViewModel
class VoiceCallViewModel @Inject constructor(
    private val controller: VoiceController,
    private val engine: VoiceEngine,
    private val volumeStore: VoiceVolumeStore,
    private val realtime: RealtimeClient,
    private val authStore: AuthStore,
    presence: VoicePresence,
    configRepository: ConfigRepository,
) : ViewModel() {
    val state: StateFlow<VoiceCallState> = controller.state
    val rosters: StateFlow<Map<String, List<VoiceParticipant>>> = presence.rosters
    val volumes: StateFlow<Map<String, Float>> = volumeStore.volumes

    /** Instance base URL for building avatar image URLs in the call tiles. */
    val baseUrl: String? get() = authStore.baseUrl.value

    /** One-shot voice-error codes to surface to the user (e.g. voice_disabled). */
    val errors: SharedFlow<String> get() = controller.errors

    /** Whether THIS device's camera is on. Properties rather than a second
     *  function: this class has one slot left under detekt's ceiling and
     *  [setCamera] is what deserves it. */
    val cameraOn: StateFlow<Boolean> get() = controller.cameraActive

    /** The shared EGL context every renderer has to draw on — the same one the
     *  codecs were built with. A frame decoded in one GL context cannot be drawn
     *  in another, and the symptom is a black tile rather than an error. */
    val eglContext get() = engine.eglBase.eglBaseContext

    private val videoAllowedState = MutableStateFlow(false)
    /** Whether the instance allows cameras at all. */
    val videoAllowed: StateFlow<Boolean> = videoAllowedState.asStateFlow()

    private val voiceEnabledState = MutableStateFlow(false)
    val voiceEnabled: StateFlow<Boolean> = voiceEnabledState.asStateFlow()

    /** Turn this device's camera on or off for the call in progress. */
    fun setCamera(on: Boolean) = controller.setCamera(on)

    /** Who is sharing their screen in this call, or null. */
    val shareOwner: StateFlow<String?> get() = controller.shareOwner

    private val watchingState = MutableStateFlow(false)
    val watchingShare: StateFlow<Boolean> = watchingState.asStateFlow()

    /**
     * Ask to watch the share, or stop watching.
     *
     * Nothing arrives until this is sent. The presenter uploads a separate copy
     * per viewer, so watching is opt-in by construction rather than by policy —
     * and the ask can be refused when their connection is already full.
     */
    fun watchShare(on: Boolean) {
        val room = state.value.roomId ?: return
        realtime.sendVoiceWatch(room, on)
        watchingState.value = on
    }

    init {
        viewModelScope.launch {
            runCatching { configRepository.fetch() }.getOrNull()?.let {
                voiceEnabledState.value = it.voiceEnabled
                videoAllowedState.value = it.videoEnabled
            }
        }
        // Push stored volumes into the active call — on join (state flips to in-call)
        // and whenever a slider moves; a no-op while not in a call.
        viewModelScope.launch {
            combine(controller.state, volumeStore.volumes) { call, volumes ->
                if (call.inCall) volumes else emptyMap()
            }.distinctUntilChanged().collect(controller::applyVolumes)
        }
    }

    fun join(roomId: String, roomName: String? = null) = controller.join(roomId, roomName)

    fun leave() = controller.leave()

    fun toggleMute() = controller.setMuted(!state.value.muted)

    /** Audio outputs available for the current call (queried once when the menu opens). */
    val audioRoutes: List<AudioRoute> get() = controller.audioRoutes

    fun setRoute(route: AudioRoute) = controller.setRoute(route)

    fun setInputMode(mode: InputMode) = controller.setInputMode(mode)

    /** One function for one concept — the controller has always taken a
     *  boolean, and the two wrappers were the same call twice. */
    fun setPttHeld(held: Boolean) = controller.setPttHeld(held)

    fun setPeerVolume(userId: String, fraction: Float) = volumeStore.setVolume(userId, fraction)

    /** Force-mute a participant (moderators only; the server re-checks the caller). */
    fun forceMute(userId: String) {
        state.value.roomId?.let { realtime.sendVoiceForceMute(it, userId) }
    }

    /** Remove a participant from the call (moderators only; the server re-checks). */
    fun kick(userId: String) {
        state.value.roomId?.let { realtime.sendVoiceKick(it, userId) }
    }
}
