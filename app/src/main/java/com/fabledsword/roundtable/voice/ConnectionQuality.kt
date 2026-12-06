package com.fabledsword.roundtable.voice

/** Per-peer connection health for the call UI. Ordered worst-last so `maxOf` picks
 *  the worse of two signals; [Unknown] until the first stats sample arrives. */
enum class ConnectionQuality { Unknown, Good, Fair, Poor }

/** Grade a peer's link from recent packet-loss percent and round-trip time (ms),
 *  taking the worse of the two. Thresholds mirror the web client. */
internal fun qualityFrom(lossPercent: Float, rttMs: Float): ConnectionQuality {
    val byLoss = when {
        lossPercent >= POOR_LOSS -> ConnectionQuality.Poor
        lossPercent >= FAIR_LOSS -> ConnectionQuality.Fair
        else -> ConnectionQuality.Good
    }
    val byRtt = when {
        rttMs >= POOR_RTT -> ConnectionQuality.Poor
        rttMs >= FAIR_RTT -> ConnectionQuality.Fair
        else -> ConnectionQuality.Good
    }
    return maxOf(byLoss, byRtt)
}

private const val FAIR_LOSS = 1.5f
private const val POOR_LOSS = 5f
private const val FAIR_RTT = 150f
private const val POOR_RTT = 300f
