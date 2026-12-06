package com.fabledsword.roundtable.moderation

import com.fabledsword.roundtable.api.ModerationApi
import com.fabledsword.roundtable.models.wire.AppealItem
import com.fabledsword.roundtable.models.wire.HandleRejection
import com.fabledsword.roundtable.models.wire.HandleRequestItem
import com.fabledsword.roundtable.models.wire.ModerationState
import com.fabledsword.roundtable.models.wire.ReportItem
import com.fabledsword.roundtable.models.wire.ReportStatusUpdate
import com.fabledsword.roundtable.models.wire.SuspendRequest
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The three moderation queues, and suspension.
 *
 * Built because the phone could FILE a report and never answer one, so a
 * moderator carrying only a phone could not action anything.
 *
 * No caching and no shared state between the queues. Each is a short list a
 * moderator opens, acts on, and leaves; holding them would mean deciding when a
 * queue somebody else is also working goes stale, and the honest answer to that
 * is "refetch when you look at it".
 */
@Singleton
class ModerationRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: ModerationApi = retrofit.create()

    suspend fun reports(status: String): List<ReportItem> = api.reports(status).items

    suspend fun setReportStatus(id: String, status: String) =
        api.updateReport(id, ReportStatusUpdate(status))

    suspend fun appeals(status: String): List<AppealItem> = api.appeals(status).items

    /** Resolving is one-way: the server has no "reopen" for an appeal, and
     *  lifting the suspension resolves any open ones by itself. */
    suspend fun resolveAppeal(id: String) = api.resolveAppeal(id)

    suspend fun handleRequests(status: String): List<HandleRequestItem> =
        api.handleRequests(status).items

    suspend fun approveHandle(id: String) = api.approveHandle(id)

    suspend fun rejectHandle(id: String, note: String?) =
        api.rejectHandle(id, HandleRejection(note?.takeIf { it.isNotBlank() }))

    /** Whether this member is suspended — the narrow route, not the admin user
     *  list, which is admin-only and carries everyone's email. */
    suspend fun moderationState(userId: String): ModerationState = api.moderationState(userId)

    /**
     * [days] null = indefinite. The server requires a reason and refuses to
     * suspend an admin or yourself.
     *
     * [reportId] names the report this answers, when there is one — the server
     * resolves that report as part of the same act. Null is a valid answer and
     * is recorded as one: an uncited suspension stays possible, and stays
     * visibly uncited.
     */
    suspend fun suspend(userId: String, reason: String, days: Int?, reportId: String? = null) =
        api.suspend(userId, SuspendRequest(reason, days, reportId))

    suspend fun unsuspend(userId: String) = api.unsuspend(userId)
}
