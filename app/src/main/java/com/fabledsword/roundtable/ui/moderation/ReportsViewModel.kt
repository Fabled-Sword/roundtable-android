package com.fabledsword.roundtable.ui.moderation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.Capabilities
import com.fabledsword.roundtable.auth.can
import com.fabledsword.roundtable.models.wire.ReportItem
import com.fabledsword.roundtable.moderation.ModerationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/**
 * Reported content awaiting a moderator. Gated on `moderate_content`, which is
 * the same capability the server checks.
 *
 * Suspending from here is gated SEPARATELY on `moderate_users` — the two are
 * distinct capabilities and a moderator may hold only the first. Offering a
 * control that could only ever be refused would be worse than not offering it.
 */
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val repository: ModerationRepository,
    auth: AuthController,
) : ViewModel() {

    val allowed: Boolean = auth.currentUser()?.can(Capabilities.MODERATE_CONTENT) == true

    /** Whether this moderator may also act on the PERSON, not just the post. */
    val canSuspend: Boolean = auth.currentUser()?.can(Capabilities.MODERATE_USERS) == true

    /** So the queue never offers to suspend the moderator reading it — the
     *  server refuses, and a control that only refuses is noise. */
    val selfId: String? = auth.currentUser()?.id

    var items by mutableStateOf<List<ReportItem>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Open by default. A moderator opens this queue to find work, not to read
     *  what has already been dealt with — but the settled ones stay reachable,
     *  because "did somebody already handle this?" is a real question. */
    var showingOpen by mutableStateOf(true)
        private set

    init {
        if (allowed) load()
    }

    fun load() {
        if (!allowed) return
        loading = true
        viewModelScope.launch {
            runCatching { repository.reports(if (showingOpen) OPEN else RESOLVED) }
                .onSuccess {
                    items = it
                    error = null
                }
                .onFailure { error = moderationError(it, "Couldn't load the reports.") }
            loading = false
        }
    }

    fun showOpen(open: Boolean) {
        if (showingOpen == open) return
        showingOpen = open
        load()
    }

    /**
     * Resolve or dismiss one.
     *
     * The row leaves the list on success rather than waiting for a refetch —
     * the queue is what is left to do, and a row you have just answered is not
     * that. A failure puts it back by reloading.
     */
    fun decide(id: String, status: String) {
        if (!allowed) return
        val previous = items
        items = items.filterNot { it.id == id }
        viewModelScope.launch {
            runCatching { repository.setReportStatus(id, status) }
                .onFailure {
                    items = previous
                    error = moderationError(it, "Couldn't update that report.")
                }
        }
    }

    /**
     * Suspend the author of a reported message, citing that report.
     *
     * This is the path the whole citation feature exists to make easy: the
     * moderator is already looking at what was said, so the suspension can name
     * it without anybody retyping it. The server resolves the cited report as
     * part of the same act, which is why the row leaves the queue — it has been
     * answered, more thoroughly than "Acted on it" would have.
     */
    fun suspendAuthor(reportId: String, userId: String, reason: String, days: Int?) {
        if (!canSuspend) return
        val previous = items
        items = items.filterNot { it.id == reportId }
        viewModelScope.launch {
            runCatching { repository.suspend(userId, reason.trim(), days, reportId) }
                .onFailure {
                    items = previous
                    error = suspendError(it)
                }
        }
    }

    /** A 400 here is "not this person" — admins and your own account are out of
     *  reach — rather than a malformed request. */
    private fun suspendError(failure: Throwable): String =
        if ((failure as? HttpException)?.code() == HTTP_BAD_REQUEST) {
            "You can't suspend this member — admins and your own account are out of reach."
        } else {
            moderationError(failure, "Couldn't suspend them. Try again.")
        }

    fun dismissError() {
        error = null
    }

    private companion object {
        const val OPEN = ReportItem.STATUS_OPEN
        const val RESOLVED = ReportItem.STATUS_RESOLVED
        const val HTTP_BAD_REQUEST = 400
    }
}
