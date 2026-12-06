package com.fabledsword.roundtable.voice

import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.config.ConfigRepository
import com.fabledsword.roundtable.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-global voice-call controller: owns the single active call, its mesh
 * ([VoiceSession]) and the observable [state] the UI renders. Signaling rides the
 * shared chat socket ([RealtimeClient.voiceFrames]); media is peer-to-peer via
 * [VoiceEngine] (the server never sees it). One call at a time — joining a room
 * leaves any current call. All state lives on the main dispatcher so the WebRTC
 * signaling-thread callbacks (which marshal here) and the UI share one timeline.
 */
@Singleton
class VoiceController @Inject constructor(
    private val realtime: RealtimeClient,
    private val engine: VoiceEngine,
    private val camera: CameraCapture,
    private val voiceRepository: VoiceRepository,
    private val configRepository: ConfigRepository,
    private val auth: AuthController,
    private val json: Json,
    @ApplicationScope scope: CoroutineScope,
) {
    private val callState = MutableStateFlow(VoiceCallState())
    // Whether OUR camera is on. Separate from the call state's participant
    // list because it is true the moment the capture opens, before any peer
    // has been re-offered — the button has to answer immediately.
    // Who is sharing here, including a share that predates our join — state no
    // peer can tell us about, because it started before we connected to any of
    // them.
    private val shareOwnerState = MutableStateFlow<String?>(null)
    val shareOwner: StateFlow<String?> = shareOwnerState.asStateFlow()

    private val cameraOn = MutableStateFlow(false)
    val cameraActive: StateFlow<Boolean> = cameraOn.asStateFlow()
    val state: StateFlow<VoiceCallState> = callState.asStateFlow()

    // One-shot voice-error codes (voice_disabled/not_a_member) for the UI to surface;
    // buffered so tryEmit from the frame handler never drops the message.
    private val errorsFlow = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val errors: SharedFlow<String> = errorsFlow.asSharedFlow()

    // Confine call state to the main thread; signaling-thread callbacks marshal here.
    private val ui = CoroutineScope(scope.coroutineContext + Dispatchers.Main.immediate)
    private var session: VoiceSession? = null
    private var micGate: MicGate? = null
    private var frameJob: Job? = null
    private var peerVolumes: Map<String, Float> = emptyMap()

    /** Join (or switch to) the call in [roomId]. No-op without mic permission — the
     *  UI requests it first, mirroring the web's getUserMedia-denied abort.
     *  [roomName] labels the call on surfaces outside the room (shell strip,
     *  ongoing notification) — the joining screen is the one place that knows it. */
    fun join(roomId: String, roomName: String? = null) {
        if (!engine.hasMicPermission() || callState.value.roomId == roomId) return
        ui.launch { startCall(roomId, roomName) }
    }

    /** Leave the current call, telling the server then tearing down locally. */
    fun leave() {
        session?.let { realtime.sendVoiceLeave(it.roomId) }
        teardown()
    }

    /** Mute or unmute the local mic for the current call. */
    fun setMuted(value: Boolean) {
        session?.setMuted(value)
        micGate?.setMuted(value)
        callState.value = callState.value.copy(muted = value)
    }

    /** Switch the local input mode (open-mic / voice-activity / push-to-talk). */
    fun setInputMode(mode: InputMode) {
        micGate?.setMode(mode)
        callState.value = callState.value.copy(inputMode = mode)
    }

    /** Hold/release the push-to-talk button (only meaningful in push-to-talk mode). */
    fun setPttHeld(held: Boolean) {
        micGate?.setPttHeld(held)
    }

    /** Apply per-peer playback volumes to the active call (driven by the VM's store).
     *  Remembered so a call that starts after the volumes load still picks them up. */
    fun applyVolumes(volumes: Map<String, Float>) {
        peerVolumes = volumes
        session?.applyVolumes(volumes)
    }

    /** The audio outputs available for the current call (earpiece/speaker/BT/wired). */
    val audioRoutes: List<AudioRoute> get() = engine.availableRoutes()

    /** Route call audio to [route] (speaker, earpiece, Bluetooth, or wired). */
    fun setRoute(route: AudioRoute) {
        engine.setRoute(route)
        callState.value = callState.value.copy(route = route)
    }

    private suspend fun startCall(roomId: String, roomName: String?) {
        teardown()
        val me = selfParticipant(auth)
        callState.value = VoiceCallState(roomId = roomId, roomName = roomName, connecting = true, self = me)
        val config = runCatching { configRepository.fetch() }.getOrNull()
        if (config?.voiceEnabled != true) {
            teardown()
            return
        }
        val ice = buildIceServers(config, voiceRepository)
        // Building the factory loads the native lib on first use — keep it off Main.
        withContext(Dispatchers.Default) { engine.startLocalAudio() }
        session = VoiceSession(
            roomId = roomId,
            engine = engine,
            camera = camera,
            self = me,
            iceServers = ice,
            uiScope = ui,
            onChanged = ::refreshState,
            send = { target, data -> realtime.sendVoiceSignal(json, roomId, target, data) },
        )
        session?.applyVolumes(peerVolumes)
        micGate = MicGate(engine, ui) { speaking ->
            callState.value = callState.value.copy(self = callState.value.self?.copy(speaking = speaking))
        }.also { it.start() }
        // onSubscription guarantees the collector is registered before we announce
        // the join, so the server's voice-peers reply can't be missed (replay=0).
        frameJob = ui.launch {
            // What applying a frame may need to do to the CALL, as opposed to
            // the session: end it, mute us, or surface an error.
            val hooks = VoiceFrameHooks(
                teardown = ::teardown,
                setMuted = ::setMuted,
                onError = { errorsFlow.tryEmit(it) },
                onShare = { shareOwnerState.value = it },
                // Surfaced through the same channel as a signalling error, since
                // it is the same shape of thing: something the server decided
                // that the member needs told in words.
                onDropped = { errorsFlow.tryEmit(SHARE_DROPPED) },
            )
            realtime.voiceFrames
                .onSubscription { realtime.sendVoiceJoin(roomId) }
                .collect { frame -> applyFrame(frame, session, hooks) }
        }
        callState.value = callState.value.copy(connecting = false)
    }

    private fun teardown() {
        frameJob?.cancel()
        frameJob = null
        micGate?.close()
        micGate = null
        session?.close()
        session = null
        engine.stopLocalAudio()
        // session.close() already stopped the capture; this is the button
        // agreeing with it, so a rejoin doesn't start out claiming the camera
        // is on.
        cameraOn.value = false
        shareOwnerState.value = null
        callState.value = VoiceCallState()
    }

    /** Turn this device's camera on or off for the call in progress. */
    fun setCamera(on: Boolean) {
        session?.setCamera(on)
        cameraOn.value = on && camera.currentTrack() != null
    }

    private fun refreshState() {
        val active = session ?: return
        callState.value = callState.value.copy(participants = active.participants, muted = active.muted)
    }

    private companion object {
        const val SHARE_DROPPED = "share_dropped"
    }
}
