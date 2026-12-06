package com.fabledsword.roundtable.resilience

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.fabledsword.roundtable.BuildConfig

/**
 * Notices a crash loop at launch and holds the app in safe mode.
 *
 * An app cannot carry on after an uncaught exception, and a build that crashes
 * every time it opens never reaches its own update prompt, leaving a reinstall
 * by hand as the only way out. So the guard does not try to stop the crash. It
 * notices, on the NEXT launch, that the last ones never got going, and sends
 * this one to [SafeModeActivity] instead of the app, which can still update
 * itself.
 *
 * **By launch marker, not by exception handler.** Each launch is marked
 * unsettled until it has run for [SETTLE_MILLIS]. A JVM handler sees only JVM
 * exceptions; the marker also catches a native crash (WebRTC), an ANR, and a
 * process Android kills itself (a crash with no app frames
 * at all). On API 30+ the system's own record of how the last process ended
 * decides whether an unsettled launch was a crash, so swiping the app away
 * twice does not land anyone in safe mode.
 *
 * Runs before Hilt (see RoundtableApplication.onCreate), so it uses nothing but
 * SharedPreferences, written with `commit` so a crash a moment later cannot
 * lose the mark.
 */
object LaunchGuard {
    /** How long a launch must run before it counts as having started properly. */
    const val SETTLE_MILLIS = 20_000L

    /** Whether this process is in safe mode. Decided once, at process start. */
    @Volatile var safeMode: Boolean = false
        private set

    fun begin(context: Context) {
        val prefs = prefs(context)
        val (state, safe) = LaunchDecision.onLaunch(
            previous = LaunchState.read(prefs),
            versionCode = BuildConfig.VERSION_CODE,
            previousExitCrashed = { previousExitCrashed(context) },
        )
        state.write(prefs)
        safeMode = safe
    }

    /**
     * Marks this launch as having started properly once it has run
     * [SETTLE_MILLIS], then calls [onSettled].
     */
    fun settleLater(context: Context, onSettled: () -> Unit = {}) {
        val app = context.applicationContext
        Handler(Looper.getMainLooper()).postDelayed({
            val prefs = prefs(app)
            LaunchState.read(prefs)?.let { LaunchDecision.settle(it).write(prefs) }
            onSettled()
        }, SETTLE_MILLIS)
    }

    /** Leaves safe mode for a fresh try; the try itself is watched like any launch. */
    fun leaveSafeMode(context: Context) {
        LaunchDecision.retry(BuildConfig.VERSION_CODE).write(prefs(context))
        safeMode = false
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Whether the previous process died of a crash, a native crash, an ANR or a
     * failed start. Below API 30 the system keeps no such record, and an
     * unsettled launch is taken to be a crash.
     */
    private fun previousExitCrashed(context: Context): Boolean =
        lastExit(context)?.let { it.reason in CRASH_REASONS } ?: true

    /** How the previous process of this app ended, by the system's own record (API 30+). */
    fun lastExit(context: Context): ApplicationExitInfo? =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            null
        } else {
            runCatching {
                context.getSystemService(ActivityManager::class.java)
                    ?.getHistoricalProcessExitReasons(context.packageName, 0, 1)
                    ?.firstOrNull()
            }.getOrNull()
        }

    private val CRASH_REASONS = setOf(
        ApplicationExitInfo.REASON_CRASH,
        ApplicationExitInfo.REASON_CRASH_NATIVE,
        ApplicationExitInfo.REASON_ANR,
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
    )

    private const val PREFS_NAME = "launch_guard"
}

/**
 * What the guard remembers between launches.
 *
 * [unsettled]: the launch that wrote this had not yet run long enough to count.
 * [strikes]: unsettled launches in a row that ended in a crash.
 * [held]: safe mode is holding until the person tries again or a new build
 * arrives, so it does not flicker back to the crashing app on the next open.
 */
internal data class LaunchState(
    val versionCode: Int,
    val unsettled: Boolean,
    val strikes: Int,
    val held: Boolean,
) {
    fun write(prefs: SharedPreferences) {
        prefs.edit()
            .putInt(KEY_VERSION, versionCode)
            .putBoolean(KEY_UNSETTLED, unsettled)
            .putInt(KEY_STRIKES, strikes)
            .putBoolean(KEY_HELD, held)
            .commit()
    }

    companion object {
        fun read(prefs: SharedPreferences): LaunchState? =
            if (!prefs.contains(KEY_VERSION)) {
                null
            } else {
                LaunchState(
                    versionCode = prefs.getInt(KEY_VERSION, 0),
                    unsettled = prefs.getBoolean(KEY_UNSETTLED, false),
                    strikes = prefs.getInt(KEY_STRIKES, 0),
                    held = prefs.getBoolean(KEY_HELD, false),
                )
            }

        private const val KEY_VERSION = "version_code"
        private const val KEY_UNSETTLED = "unsettled"
        private const val KEY_STRIKES = "strikes"
        private const val KEY_HELD = "held"
    }
}

/** The guard's decisions, apart from Android so they can be tested on the JVM. */
internal object LaunchDecision {
    /** Crashed launches in a row before the next one opens in safe mode. */
    const val STRIKES_FOR_SAFE_MODE = 2

    /**
     * The state to store for this launch, and whether it opens in safe mode.
     *
     * A new build starts clean: the build that crashed is not the one running.
     * [previousExitCrashed] is asked only when the answer matters.
     */
    fun onLaunch(
        previous: LaunchState?,
        versionCode: Int,
        previousExitCrashed: () -> Boolean,
    ): Pair<LaunchState, Boolean> {
        val prev = previous?.takeIf { it.versionCode == versionCode }
            ?: LaunchState(versionCode, unsettled = false, strikes = 0, held = false)
        val strikes = when {
            prev.held -> prev.strikes
            !prev.unsettled -> 0
            previousExitCrashed() -> prev.strikes + 1
            // Unsettled but not a crash: swiped away, or reclaimed for memory.
            // Neither evidence of a loop nor evidence against one.
            else -> prev.strikes
        }
        val safe = prev.held || strikes >= STRIKES_FOR_SAFE_MODE
        // A safe-mode launch is not a try of the app, so it is never unsettled.
        val state = LaunchState(versionCode, unsettled = !safe, strikes = strikes, held = safe)
        return state to safe
    }

    fun settle(state: LaunchState): LaunchState = state.copy(unsettled = false, strikes = 0)

    /** Leaving safe mode: a fresh try, watched like any launch. */
    fun retry(versionCode: Int): LaunchState =
        LaunchState(versionCode, unsettled = true, strikes = 0, held = false)
}
