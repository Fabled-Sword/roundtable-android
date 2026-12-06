package com.fabledsword.roundtable.resilience

import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import com.fabledsword.roundtable.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/** What safe mode shows and what a report sends: one crash, in words and in full. */
data class CrashReport(
    /** One line a person can read: the exception and its message, or what Android said. */
    val summary: String,
    /** Everything known: the stack trace, or the system's own trace for an ANR. */
    val detail: String,
    /** "exception", "native", "anr" or "system". */
    val kind: String,
    val atMillis: Long,
    val version: String,
)

/**
 * Writes the last crash down, so it can be shown and sent without ADB.
 *
 * The handler records and then hands the crash on to Android's own handler,
 * so the process still dies the ordinary way: carrying on after an uncaught
 * exception would leave the app running in a state nobody can reason about.
 *
 * What a JVM handler never sees (a native crash, an ANR, a process Android
 * killed for breaking a rule) is read back on API 30+ from the system's record
 * of how the last process ended.
 */
object CrashRecorder {
    fun install(context: Context) {
        val file = file(context)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // Never let recording the crash be what hides it.
            runCatching { write(file, thread.name, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    /** The newest crash this install knows about, or null when there is none. */
    fun last(context: Context): CrashReport? {
        val recorded = runCatching { read(file(context)) }.getOrNull()
        val system = runCatching { fromSystem(context) }.getOrNull()
        // The system's record is newer when the last death was one the JVM
        // handler could not see; a JVM crash also appears there, a moment later.
        return when {
            recorded == null -> system
            system == null -> recorded
            system.atMillis > recorded.atMillis + SAME_DEATH_MILLIS -> system
            else -> recorded
        }
    }

    /** Forgets the recorded crash, once it has been sent or dismissed. */
    fun clear(context: Context) {
        file(context).delete()
    }

    private fun write(file: File, threadName: String, error: Throwable) {
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        file.parentFile?.mkdirs()
        file.writeText(
            CrashText.encode(
                CrashReport(
                    summary = CrashText.summaryOf(trace),
                    detail = "Thread: $threadName\n\n$trace",
                    kind = "exception",
                    atMillis = System.currentTimeMillis(),
                    version = BuildConfig.VERSION_NAME,
                ),
            ),
        )
    }

    private fun read(file: File): CrashReport? =
        if (file.isFile) CrashText.decode(file.readText()) else null

    private fun fromSystem(context: Context): CrashReport? {
        val exit = LaunchGuard.lastExit(context) ?: return null
        return SYSTEM_KINDS[exit.reason]?.let { kind -> describe(exit, kind) }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun describe(exit: ApplicationExitInfo, kind: String): CrashReport {
        // An ANR's trace is the threads' stacks as text. A native crash's is a
        // binary tombstone, which is no use to a person reading it.
        val trace = if (kind == "anr") {
            exit.traceInputStream?.use { it.readBytes().decodeToString() }.orEmpty()
        } else {
            ""
        }
        val said = exit.description ?: "Android ended the app ($kind)."
        return CrashReport(
            summary = said,
            detail = CrashText.clip(listOf(said, trace).filter { it.isNotBlank() }.joinToString("\n\n")),
            kind = kind,
            atMillis = exit.timestamp,
            version = BuildConfig.VERSION_NAME,
        )
    }

    private fun file(context: Context) = File(File(context.filesDir, "crash"), "last.txt")

    private val SYSTEM_KINDS = mapOf(
        ApplicationExitInfo.REASON_CRASH to "exception",
        ApplicationExitInfo.REASON_CRASH_NATIVE to "native",
        ApplicationExitInfo.REASON_ANR to "anr",
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE to "system",
    )

    // A JVM crash is written by the handler, then recorded by the system as the
    // process dies; the two timestamps of one death are well within this.
    private const val SAME_DEATH_MILLIS = 10_000L
}

/** The crash file's format, apart from Android so it can be tested on the JVM. */
internal object CrashText {
    /** A report is a crash, not a log: anything past this is cut from the middle. */
    const val MAX_CHARS = 64_000

    private const val SEPARATOR = "\n---\n"

    fun encode(report: CrashReport): String =
        listOf(report.kind, report.atMillis.toString(), report.version, report.summary)
            .joinToString("\n") { it.replace('\n', ' ') } + SEPARATOR + clip(report.detail)

    fun decode(text: String): CrashReport? {
        val lines = text.substringBefore(SEPARATOR, missingDelimiterValue = "").lines()
        val at = lines.getOrNull(1)?.toLongOrNull()
        return if (lines.size < HEADER_LINES || at == null) {
            null
        } else {
            CrashReport(
                kind = lines[0],
                atMillis = at,
                version = lines[2],
                summary = lines[3],
                detail = text.substringAfter(SEPARATOR),
            )
        }
    }

    /** The first line of a stack trace: the exception's class and message. */
    fun summaryOf(trace: String): String = trace.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()

    /** Keeps the start (what threw) and the end (the root cause), drops the middle. */
    fun clip(text: String): String {
        if (text.length <= MAX_CHARS) return text
        val keep = MAX_CHARS / 2
        val dropped = text.length - 2 * keep
        return text.take(keep) + "\n… $dropped characters cut …\n" + text.takeLast(keep)
    }

    private const val HEADER_LINES = 4
}
