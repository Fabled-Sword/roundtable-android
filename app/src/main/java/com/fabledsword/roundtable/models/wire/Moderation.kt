package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * The three moderation queues, as the admin API serves them.
 *
 * Each queue is gated differently server-side, and the difference is the point
 * rather than an inconsistency — see ModerationRepository. Every field here
 * carries a default so a queue keeps rendering when the server grows one.
 */

/** What a report points at, resolved by the server so the queue can show the
 *  content without a second round trip per row. Null when the target has been
 *  hard-deleted since the report was filed. */
@Serializable
data class ReportTarget(
    val author: Author? = null,
    @SerialName("body_html") val bodyHtml: String = "",
    // Already soft-deleted — the moderator's work may already be done.
    val removed: Boolean = false,
)

/** The community rule the reporter cited, if they cited one. */
@Serializable
data class CitedRule(
    val id: String,
    val title: String = "",
)

/**
 * What a suspension answers — the report it cites, resolved.
 *
 * Null everywhere it appears is a real answer rather than missing data: an
 * uncited suspension is allowed, and every surface that
 * shows one is expected to SAY so. That legibility is the whole point — the
 * record is allowed to be uncited, never quietly uncited.
 *
 * Carries the content, the category and the rule cited. Never the reporter:
 * who flagged you is not part of understanding why you were suspended, and
 * telling you would turn every suspension into an invitation to go find them.
 */
@Serializable
data class SuspensionCitation(
    @SerialName("report_id") val reportId: String = "",
    val category: String = "",
    @SerialName("target_type") val targetType: String = "",
    @SerialName("target_id") val targetId: String = "",
    // Null when the content is gone entirely; [removed] and a null excerpt are
    // different facts — "we took down what you said" still explains something.
    val excerpt: String? = null,
    val removed: Boolean = false,
    val rule: CitedRule? = null,
)

@Serializable
data class ReportItem(
    val id: String,
    @SerialName("target_type") val targetType: String = "",
    @SerialName("target_id") val targetId: String = "",
    val category: String = "",
    val note: String? = null,
    val status: String = STATUS_OPEN,
    @SerialName("created_at") val createdAt: String = "",
    val reporter: Author? = null,
    @SerialName("resolved_by") val resolvedBy: Author? = null,
    val target: ReportTarget? = null,
    val rule: CitedRule? = null,
) {
    companion object {
        const val STATUS_OPEN = "open"
        const val STATUS_RESOLVED = "resolved"
        const val STATUS_DISMISSED = "dismissed"

        /** Taken back by the reporter. Not a verdict — a moderator has
         *  `dismissed` for the judgment they are entitled to make. */
        const val STATUS_WITHDRAWN = "withdrawn"
    }
}

@Serializable
data class ReportPage(val items: List<ReportItem> = emptyList())

/** PATCH /api/admin/reports/{id} body. */
@Serializable
data class ReportStatusUpdate(val status: String)

/** Somebody suspended, asking to be let back in. */
@Serializable
data class AppealItem(
    val id: String,
    @SerialName("user_id") val userId: String = "",
    val message: String = "",
    val status: String = "open",
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("resolved_at") val resolvedAt: String? = null,
    val user: Author? = null,
    // Computed by the server, not derivable here: resolving an appeal and
    // lifting a suspension are separate acts, and an appeal can outlive one.
    @SerialName("still_suspended") val stillSuspended: Boolean = false,
    // Reviewing an appeal means weighing it against what was actually done and
    // why, so both halves arrive together rather than sending the reviewer off
    // to find the other one.
    @SerialName("suspension_reason") val suspensionReason: String? = null,
    val cited: SuspensionCitation? = null,
)

@Serializable
data class AppealPage(val items: List<AppealItem> = emptyList())

/**
 * POST /api/appeal body.
 *
 * Just the argument: the session says who is asking. The server checks that the
 * account really is suspended and allows one open appeal at a time.
 */
@Serializable
data class AppealRequest(val message: String)

/** `submitted` or `already_submitted` — re-filing is not an error, it just
 *  returns the appeal already waiting. */
@Serializable
data class AppealResult(val status: String = "")

/**
 * A member's own suspension, as they are shown it — carried on [SelfUser].
 *
 * Null for almost everybody. When it is not null the app is not what this
 * member gets: they sign in and are confined to their own profile, the reason,
 * and the appeal. The server enforces that regardless (`auth/exile.py`); this
 * is what lets the app stop asking for things it will only be refused.
 *
 * Notably absent: who suspended them. Same reason the citation withholds the
 * reporter — knowing the name is no part of understanding why.
 */
@Serializable
data class SelfSuspension(
    val reason: String? = null,
    // Null means indefinite, not unknown. Every surface says which.
    val until: String? = null,
    val cited: SuspensionCitation? = null,
)

/** A member asking to be renamed. Admin-only, not a delegatable capability. */
@Serializable
data class HandleRequestItem(
    val id: String,
    @SerialName("user_id") val userId: String = "",
    @SerialName("requested_handle") val requestedHandle: String = "",
    val status: String = "pending",
    val note: String? = null,
    @SerialName("decision_note") val decisionNote: String? = null,
    @SerialName("decided_at") val decidedAt: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    val requester: Author? = null,
)

@Serializable
data class HandleRequestPage(val items: List<HandleRequestItem> = emptyList())

/** POST /api/admin/handle-requests/{id}/reject body — the note is optional and
 *  is shown to the member. */
@Serializable
data class HandleRejection(val note: String? = null)

/**
 * GET /api/admin/users/{id}/moderation — whether this member is suspended.
 *
 * Deliberately narrow. Suspending is gated on `moderate_users`, but the only
 * other route carrying this state is the admin user LIST, which is admin-only
 * and answers with every member's email — so a delegated moderator could
 * suspend somebody and never see that they already had. The server grew this
 * route rather than widening that one.
 */
@Serializable
data class ModerationState(
    @SerialName("suspended_at") val suspendedAt: String? = null,
    // Null while suspended means indefinite, not "not suspended" — read
    // [suspended] for that.
    @SerialName("suspended_until") val suspendedUntil: String? = null,
    @SerialName("suspension_reason") val suspensionReason: String? = null,
    // Null is the point: a moderator reviewing another moderator's work is
    // exactly who needs to see that no report was cited.
    val cited: SuspensionCitation? = null,
) {
    val suspended: Boolean get() = suspendedAt != null

    /** An indefinite suspension has a start and no end. Worth saying out loud
     *  on screen, because "until" being blank reads as missing data otherwise. */
    val indefinite: Boolean get() = suspended && suspendedUntil == null
}

/**
 * POST /api/admin/users/{id}/suspend body.
 *
 * [reason] is REQUIRED by the server (400 `reason_required`) — a suspension
 * nobody can explain is one nobody can appeal fairly. [days] null means
 * indefinite; the server reads anything ≤ 0 as indefinite too.
 *
 * [reportId] is NOT required, and deliberately so. Suspending straight from
 * the reports queue carries it; suspending from a profile does not have one to
 * carry, and forcing one would push a moderator into filing a report against
 * themselves in order to act on what they saw directly — worse record-keeping
 * wearing the costume of better. The server refuses only a citation about
 * somebody ELSE's content (400 `report_not_about_user`).
 */
@Serializable
data class SuspendRequest(
    val reason: String,
    val days: Int? = null,
    @SerialName("report_id") val reportId: String? = null,
)
