package com.fabledsword.roundtable.reports

import com.fabledsword.roundtable.api.ReportsApi
import com.fabledsword.roundtable.models.wire.ReportItem
import com.fabledsword.roundtable.models.wire.ReportRequest
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Target-type discriminators for reports (server _TARGET_MODELS).
 *
 *  "comment" went with the comment subsystem; a promotion's discussion is
 *  reportable as the messages it is made of.
 */
object ReportTarget {
    const val POST = "post"
    const val MESSAGE = "message"
}

/** Files a content report. The server dedupes one open report per (reporter,
 *  target), so re-filing is harmless. */
@Singleton
class ReportsRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: ReportsApi = retrofit.create()

    suspend fun report(
        targetType: String,
        targetId: String,
        category: String,
        note: String?,
    ) = api.report(
        ReportRequest(
            targetType = targetType,
            targetId = targetId,
            category = category,
            note = note?.trim()?.ifEmpty { null },
        ),
    )

    /** The caller's own open report on [targetId], or null.
     *
     *  Fails soft: a menu that cannot reach the server should still offer
     *  "Report", because the worst case is a second filing and the server
     *  dedupes those to the report already open. Refusing to show anything
     *  would be the worse answer.
     */
    suspend fun openReport(targetType: String, targetId: String): ReportItem? =
        runCatching { api.myReport(targetType, targetId).report }.getOrNull()

    /** Take back a report. Throws on 409 — a moderator has already ruled, and
     *  that record is not the reporter's to erase. */
    suspend fun withdraw(reportId: String) = api.withdraw(reportId)
}
