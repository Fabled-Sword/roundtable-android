package com.fabledsword.roundtable.voice

import org.webrtc.SdpObserver
import org.webrtc.SessionDescription

/** An [SdpObserver] with no-op defaults (expression bodies, not empty blocks) so
 *  call sites override only the callbacks they care about — the Java interface
 *  otherwise forces all four. */
internal open class SdpCallbacks : SdpObserver {
    override fun onCreateSuccess(description: SessionDescription?) = Unit
    override fun onSetSuccess() = Unit
    override fun onCreateFailure(error: String?) = Unit
    override fun onSetFailure(error: String?) = Unit
}
