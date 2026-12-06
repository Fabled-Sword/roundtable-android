package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.Serializable

/**
 * The caller's OWN open report on one target, or nothing.
 *
 * Deliberately not part of Moderation.kt, which is the three admin queues. This
 * is the member's side of the same object: it answers "have I already reported
 * this?", asked when a menu that can cancel one opens, and it is scoped
 * server-side to the caller so nobody learns who else reported what.
 */
@Serializable
data class MyReport(val report: ReportItem? = null)
