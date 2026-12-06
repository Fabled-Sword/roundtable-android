package com.fabledsword.roundtable.ui.chat

import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

/**
 * Keeps a renderer and its track together so either can arrive first.
 *
 * The view is created by [AndroidView]'s factory and the track by a
 * [DisposableEffect]; Compose does not promise an order. Without something
 * holding both, whichever lands second silently has nothing to attach to — and
 * the failure is an empty tile rather than an exception.
 */
internal class RendererHolder {
    private var view: SurfaceViewRenderer? = null
    private var track: VideoTrack? = null

    fun bind(renderer: SurfaceViewRenderer) {
        view = renderer
        track?.let { runCatching { it.addSink(renderer) } }
    }

    fun attach(videoTrack: VideoTrack) {
        track = videoTrack
        view?.let { runCatching { videoTrack.addSink(it) } }
    }

    fun detach() {
        val renderer = view ?: return
        runCatching { track?.removeSink(renderer) }
        track = null
    }

    fun release() {
        detach()
        view?.release()
        view = null
    }
}
