package com.fabledsword.roundtable.voice

import org.webrtc.RTCStats
import org.webrtc.RTCStatsReport

// Grading a link from a WebRTC stats report. Lifted out of PeerLink when video
// needed room there — and it belongs apart anyway: reading a report is not
// managing a connection, and this half is pure arithmetic over numbers somebody
// else gathered.

/** The running counters a grade is computed against. WebRTC reports totals, so
 *  a rate only exists as the delta between two samples. */
internal data class StatsCursor(val lost: Long = 0, val recv: Long = 0)

/** A grade for this interval, and the cursor to carry into the next one. */
internal data class StatsGrade(val quality: ConnectionQuality, val cursor: StatsCursor)

/**
 * Grade the interval between [previous] and this [report].
 *
 * Loss is measured over the INTERVAL rather than the session: a call that
 * dropped packets for ten seconds an hour ago is not a bad call now, and a
 * cumulative ratio would keep saying it was.
 */
internal fun gradeStats(report: RTCStatsReport, previous: StatsCursor): StatsGrade {
    var lost = previous.lost
    var recv = previous.recv
    var rttMs = 0f
    report.statsMap.values.forEach { stat ->
        when (stat.type) {
            "inbound-rtp" -> {
                lost = longMember(stat, "packetsLost", lost)
                recv = longMember(stat, "packetsReceived", recv)
            }
            "candidate-pair" -> if (stat.members["nominated"] == true) {
                rttMs = floatMember(stat, "currentRoundTripTime", 0f) * MS_PER_SEC
            }
        }
    }
    val dLost = (lost - previous.lost).coerceAtLeast(0)
    val total = dLost + (recv - previous.recv).coerceAtLeast(0)
    val lossPct = if (total > 0) dLost * PERCENT / total else 0f
    return StatsGrade(qualityFrom(lossPct, rttMs), StatsCursor(lost, recv))
}

private fun longMember(stat: RTCStats, key: String, fallback: Long): Long =
    (stat.members[key] as? Number)?.toLong() ?: fallback

private fun floatMember(stat: RTCStats, key: String, fallback: Float): Float =
    (stat.members[key] as? Number)?.toFloat() ?: fallback

private const val MS_PER_SEC = 1000f
private const val PERCENT = 100f
