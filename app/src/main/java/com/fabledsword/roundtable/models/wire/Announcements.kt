package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A service announcement — the operator addressing the whole community for a
 * stretch of time.
 *
 * Live for a WINDOW rather than delivered at a moment: nothing is fanned out
 * when it is written, so who sees it is decided by the clock and by each
 * person's own dismissal. That is why the phone polls rather than waiting to be
 * told — a notice whose window opens in ten minutes has to arrive without the
 * app being restarted.
 */
@Serializable
data class Announcement(
    val id: String = "",
    val heading: String = "",
    val body: String = "",
    /** `critical` | `warning` | `info`. A string rather than an enum: an
     *  unrecognised level from a newer server should render as the quiet one,
     *  not fail to decode the whole list. See [announcementTone]. */
    val importance: String = "info",
    @SerialName("starts_at") val startsAt: String = "",
    @SerialName("ends_at") val endsAt: String = "",
)

/** GET /api/announcements — what is live for THIS viewer right now, already
 *  ordered loudest-first by the server. */
@Serializable
data class AnnouncementPage(
    val items: List<Announcement> = emptyList(),
)
