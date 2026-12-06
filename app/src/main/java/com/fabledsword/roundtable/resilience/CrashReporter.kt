package com.fabledsword.roundtable.resilience

import android.content.Context
import android.os.Build
import com.fabledsword.roundtable.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Sends a crash to this phone's own server, where it lands in the admin Logs
 * Never to a third party.
 *
 * Sent from safe mode when the person taps Send, and on the next launch that
 * gets going, so a crash is readable without ADB either way. A report is sent
 * once: the recorded file is deleted, and the time of the newest one sent is
 * kept, because the system's record of a native crash or an ANR cannot be
 * deleted and would otherwise go again on every launch.
 */
internal object CrashReporter {

    /** Sends [report] and marks it sent. True when the server took it. Never throws. */
    suspend fun send(context: Context, report: CrashReport): Boolean =
        post(context, report).also { sent -> if (sent) markSent(context, report) }

    /**
     * Reports a failure the app caught and survived: a coroutine on a
     * background scope that threw. Each distinct
     * failure once per process and at most [MAX_BACKGROUND] in all, so a
     * repeating one cannot spend the server's per-device limit that a real
     * crash report needs. Never touches the recorded crash.
     */
    suspend fun reportBackground(context: Context, error: Throwable) {
        val report = CrashReport(
            summary = error.toString(),
            detail = CrashText.clip(error.stackTraceToString()),
            kind = "background",
            atMillis = System.currentTimeMillis(),
            version = BuildConfig.VERSION_NAME,
        )
        val first = synchronized(backgroundSeen) {
            backgroundSeen.size < MAX_BACKGROUND && backgroundSeen.add(report.summary)
        }
        if (first) post(context, report)
    }

    private suspend fun post(context: Context, report: CrashReport): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            ServerLink(context).post(PATH, json.encodeToString(Wire.serializer(), Wire.of(report))).close()
        }.isSuccess
    }

    /** Sends the newest crash if it has not been sent yet. For a launch that settled. */
    suspend fun sendPending(context: Context) {
        val report = CrashRecorder.last(context) ?: return
        if (report.atMillis > lastSent(context)) send(context, report)
    }

    fun alreadySent(context: Context, report: CrashReport): Boolean = report.atMillis <= lastSent(context)

    private fun markSent(context: Context, report: CrashReport) {
        prefs(context).edit().putLong(KEY_LAST_SENT, report.atMillis).apply()
        CrashRecorder.clear(context)
    }

    private fun lastSent(context: Context): Long = prefs(context).getLong(KEY_LAST_SENT, 0L)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** The body `POST /api/client/crash` takes. */
    @Serializable
    private data class Wire(
        val kind: String,
        val summary: String,
        val detail: String,
        val version: String,
        val device: String,
    ) {
        companion object {
            fun of(report: CrashReport) = Wire(
                kind = report.kind,
                summary = report.summary,
                detail = report.detail,
                version = report.version,
                device = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})",
            )
        }
    }

    private const val PATH = "api/client/crash"
    private const val MAX_BACKGROUND = 3
    private val backgroundSeen = mutableSetOf<String>()
    private const val PREFS_NAME = "crash_reports"
    private const val KEY_LAST_SENT = "last_sent_at"
    private val json = Json
}
