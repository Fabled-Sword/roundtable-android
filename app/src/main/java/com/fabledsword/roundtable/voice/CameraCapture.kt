package com.fabledsword.roundtable.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import javax.inject.Inject
import javax.inject.Singleton

/**
 * This device's camera, as a track the mesh can carry.
 *
 * **360p at 15fps, and that is not a compromise made for phones.** In a mesh
 * every sender uploads once PER VIEWER, so the cost of a tile is paid as many
 * times as there are people in the call. On a tile that size nobody can tell it
 * from 720p30, and it is roughly a quarter of the bitrate — a quarter paid N
 * times over. The web client sends exactly the same profile for exactly the
 * same reason (stores/voiceMedia.ts).
 *
 * The app never SHARES ITS SCREEN:
 * MediaProjection brings a consent flow, a foreground-service type and manifest
 * work, for the one video capability least likely to be used from a phone.
 * Watching somebody else's share needs none of it — that is receiving, and it
 * arrives over the same connection a voice call already has.
 */
@Singleton
class CameraCapture @Inject constructor(
    @ApplicationContext private val context: Context,
    private val engine: VoiceEngine,
) {
    private var capturer: CameraVideoCapturer? = null
    private var source: VideoSource? = null
    private var helper: SurfaceTextureHelper? = null
    private var track: VideoTrack? = null
    private var front = true

    /** The live camera track, or null when the camera is off. */
    fun currentTrack(): VideoTrack? = track

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Start the camera and hand back its track, or null if it cannot be opened.
     *
     * Null rather than an exception: a device with no camera, or a permission
     * just denied, is a normal outcome that should leave the call running with
     * the button off — not a failure that ends a conversation.
     */
    fun start(): VideoTrack? {
        if (track == null) track = openCamera()
        return track
    }

    /** Open the device and wire it to a track, or null if there is no camera to
     *  open. Split from [start] so that one has a single exit — and because
     *  "has this already been started" and "can a camera be opened at all" are
     *  two questions. */
    private fun openCamera(): VideoTrack? {
        val enumerator = Camera2Enumerator(context)
        val created = pickCamera(enumerator)
            ?.takeIf { hasPermission() }
            ?.let { enumerator.createCapturer(it, null) }
            ?: return null
        val factory = engine.peerFactory
        val videoSource = factory.createVideoSource(false)
        val textureHelper =
            SurfaceTextureHelper.create(CAPTURE_THREAD, engine.eglBase.eglBaseContext)
        created.initialize(textureHelper, context, videoSource.capturerObserver)
        created.startCapture(WIDTH, HEIGHT, FPS)
        capturer = created
        source = videoSource
        helper = textureHelper
        return factory.createVideoTrack(TRACK_ID, videoSource).apply { setEnabled(true) }
    }

    /** Stop the camera and release everything it holds.
     *
     *  Order matters: the capturer has to stop before its source is disposed, or
     *  a frame already in flight lands on freed memory. */
    fun stop() {
        runCatching { capturer?.stopCapture() }
        capturer?.dispose()
        track?.dispose()
        source?.dispose()
        helper?.dispose()
        capturer = null
        track = null
        source = null
        helper = null
    }

    /** Swap front/back. A no-op when the camera is off — there is nothing to
     *  switch, and starting one here would be a surprising side effect. */
    fun flip() {
        val active = capturer ?: return
        front = !front
        active.switchCamera(null)
    }

    /** The front camera if there is one. A call is faces by default; somebody
     *  who wants the back camera can flip to it. */
    private fun pickCamera(enumerator: Camera2Enumerator): String? {
        val names = enumerator.deviceNames
        return names.firstOrNull { enumerator.isFrontFacing(it) } ?: names.firstOrNull()
    }

    private companion object {
        const val TRACK_ID = "rt-camera"
        const val CAPTURE_THREAD = "CameraCaptureThread"

        // See the class note: a tile, not a broadcast.
        const val WIDTH = 640
        const val HEIGHT = 360
        const val FPS = 15
    }
}
