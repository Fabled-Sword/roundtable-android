package com.fabledsword.roundtable.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.audio.JavaAudioDeviceModule
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns the process-wide WebRTC stack: the [PeerConnectionFactory] (built once with a
 * [JavaAudioDeviceModule] that uses the device's hardware AEC/NS when available, so
 * we don't double-process) and the local microphone track. Initialization is lazy —
 * the native library loads only when the first call starts. Remote audio is rendered
 * automatically by the audio device module, so there is nothing to attach for
 * playback (unlike the web client's per-peer audio element).
 */
@Singleton
class VoiceEngine @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /**
     * The shared EGL context.
     *
     * One per process, and it has to be the SAME one the factory's codecs were
     * built with and the one every renderer draws on — a frame decoded in one
     * GL context cannot be drawn in another, and the symptom is a black tile
     * rather than an error.
     *
     * A property rather than a function on purpose: this class is at detekt's
     * eleven-function ceiling, and a getter is not a function.
     */
    val eglBase: EglBase by lazy { EglBase.create() }

    /** The factory, for the camera path — it creates video sources and tracks
     *  from the same stack the connections use. */
    val peerFactory: PeerConnectionFactory get() = factory()

    private var cachedFactory: PeerConnectionFactory? = null
    private var audioSource: AudioSource? = null
    private var localTrack: AudioTrack? = null

    // Latest captured-mic RMS (0..1), written from the ADM's recording thread and
    // polled by the mic gate for VAD + the self speaking ring. Volatile: cross-thread.
    @Volatile
    private var latestInputLevel = 0f

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private var savedAudioMode = AudioManager.MODE_NORMAL
    private var savedSpeakerphone = false
    private var focusRequest: AudioFocusRequest? = null

    private fun factory(): PeerConnectionFactory = cachedFactory ?: buildFactory().also { cachedFactory = it }

    private fun buildFactory(): PeerConnectionFactory {
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions(),
        )
        val adm = JavaAudioDeviceModule.builder(context)
            .setUseHardwareAcousticEchoCanceler(true)
            .setUseHardwareNoiseSuppressor(true)
            // Tap the raw captured mic (before track-enabled gating) so VAD/self-meter
            // still "hear" the mic while the sent track is gated off.
            .setSamplesReadyCallback { samples -> latestInputLevel = rms16(samples) }
            .createAudioDeviceModule()
        return PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            // Without these the stack has no video codecs at all, and a call
            // that negotiates video ends up with a connection carrying nothing
            // — which looks like a broken camera rather than a missing codec.
            // Hardware first (a phone encoding 360p in software burns battery
            // for no gain), software as the fallback every device has.
            .setVideoEncoderFactory(
                DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true),
            )
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglBase.eglBaseContext))
            .createPeerConnectionFactory()
    }

    /** Create (or reuse) the local mic track for a call and return it. */
    fun startLocalAudio(): AudioTrack {
        localTrack?.let { return it }
        beginAudioSession()
        val source = factory().createAudioSource(MediaConstraints())
        val track = factory().createAudioTrack(LOCAL_TRACK_ID, source)
        track.setEnabled(true)
        audioSource = source
        localTrack = track
        return track
    }

    /** Whether RECORD_AUDIO is granted — a call can't capture the mic without it. */
    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    /** Latest captured-mic RMS level (0..1) for VAD + speaking meters. */
    fun inputLevel(): Float = latestInputLevel

    /** Gate the local mic on/off (mute + input-mode composed by the mic gate). */
    fun setTransmitting(on: Boolean) {
        localTrack?.setEnabled(on)
    }

    /** Dispose the local mic track + source at the end of a call and restore audio. */
    @Suppress("DEPRECATION") // isSpeakerphoneOn is superseded by setCommunicationDevice (API 31+).
    fun stopLocalAudio() {
        localTrack?.dispose()
        audioSource?.dispose()
        localTrack = null
        audioSource = null
        audioManager?.let { am ->
            focusRequest?.let(am::abandonAudioFocusRequest)
            am.mode = savedAudioMode
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                am.isSpeakerphoneOn = savedSpeakerphone
            }
        }
        focusRequest = null
    }

    /** The audio outputs available for this call. On API 31+ the real device list
     *  (earpiece/speaker/Bluetooth/wired); on older devices just speaker/earpiece
     *  (the pre-31 Bluetooth SCO handoff is unreliable, so we don't offer it). */
    fun availableRoutes(): List<AudioRoute> {
        val am = audioManager ?: return emptyList()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.availableCommunicationDevices.mapNotNull { routeForDeviceType(it.type) }.distinct()
        } else {
            listOf(AudioRoute.Earpiece, AudioRoute.Speaker)
        }
    }

    /** Route call audio (and, for a headset, capture) to [route]. */
    @Suppress("DEPRECATION") // isSpeakerphoneOn is the pre-31 path; 31+ uses setCommunicationDevice.
    fun setRoute(route: AudioRoute) {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val device = am.availableCommunicationDevices.firstOrNull { routeForDeviceType(it.type) == route }
            if (device != null) am.setCommunicationDevice(device) else am.clearCommunicationDevice()
        } else {
            am.isSpeakerphoneOn = route == AudioRoute.Speaker
        }
    }

    // Put the audio system into VoIP mode for the call: MODE_IN_COMMUNICATION routes
    // to the voice-call audio path, take transient audio focus so other apps duck,
    // and default a group call to speakerphone.
    @Suppress("DEPRECATION")
    private fun beginAudioSession() {
        val am = audioManager ?: return
        savedAudioMode = am.mode
        savedSpeakerphone = am.isSpeakerphoneOn
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        setRoute(AudioRoute.Speaker) // group calls default to speakerphone
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .build()
        am.requestAudioFocus(request)
        focusRequest = request
    }

    /** Open a PeerConnection to a peer with the given [iceServers] and [observer]. */
    fun createPeerConnection(
        iceServers: List<PeerConnection.IceServer>,
        observer: PeerConnection.Observer,
    ): PeerConnection? {
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
        }
        return factory().createPeerConnection(config, observer)
    }

    private companion object {
        const val LOCAL_TRACK_ID = "mic0"
    }
}
