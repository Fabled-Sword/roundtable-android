package com.fabledsword.roundtable.voice

/** Buffers items that can only be applied once a gate opens — used to hold remote
 *  ICE candidates until the remote description is set (adding them earlier fails,
 *  and unlike the web client we queue defensively rather than assume ordering). */
internal class PendingIce<T> {
    private val queued = ArrayDeque<T>()
    private var isOpen = false

    /** Apply [item] immediately if the gate is open, otherwise queue it. */
    fun submit(item: T, apply: (T) -> Unit) {
        if (isOpen) apply(item) else queued.addLast(item)
    }

    /** Open the gate and flush everything queued so far, in arrival order. */
    fun flush(apply: (T) -> Unit) {
        isOpen = true
        while (queued.isNotEmpty()) apply(queued.removeFirst())
    }
}
