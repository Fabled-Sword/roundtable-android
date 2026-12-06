package com.fabledsword.roundtable.update

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** How often the app asks the server whether there is a newer build: on every
 *  return to the foreground, but no more than once an hour. People rarely
 *  cold-start a phone app, so asking only at launch can go quiet for days. */
internal const val ASK_AGAIN_AFTER_MS = 60L * 60 * 1000

/** How long before the same build is mentioned again, if it has not been
 *  installed. An update is news, not a nag: once a day is enough. */
internal const val SAY_AGAIN_AFTER_MS = 24L * 60 * 60 * 1000

/** Whether it is time to ask the server again. A clock that went backwards
 *  counts as due, so a changed system time can't silence the check. */
internal fun dueToAsk(askedAt: Long, now: Long): Boolean =
    askedAt == 0L || (now - askedAt).let { it < 0 || it >= ASK_AGAIN_AFTER_MS }

/** Whether to mention [version] now: a build never mentioned is news at once;
 *  the same build again only after [SAY_AGAIN_AFTER_MS]. */
internal fun dueToSay(version: String, toldVersion: String?, toldAt: Long, now: Long): Boolean =
    version != toldVersion || (now - toldAt).let { it < 0 || it >= SAY_AGAIN_AFTER_MS }

/**
 * Which build the app last mentioned, and when, kept across restarts.
 *
 * Without it every cold start would say the same thing again, and an update
 * that sits uninstalled for a week would be mentioned on every launch.
 */
@Singleton
class UpdateTold @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Records that [version] is being mentioned now, if it is due; true when it was. */
    fun sayIfDue(version: String, now: Long = System.currentTimeMillis()): Boolean {
        val due = dueToSay(version, prefs.getString(KEY_VERSION, null), prefs.getLong(KEY_AT, 0L), now)
        if (due) prefs.edit().putString(KEY_VERSION, version).putLong(KEY_AT, now).apply()
        return due
    }

    private companion object {
        const val PREFS_NAME = "update_told"
        const val KEY_VERSION = "version"
        const val KEY_AT = "at"
    }
}
