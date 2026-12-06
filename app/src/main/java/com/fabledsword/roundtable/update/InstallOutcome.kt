package com.fabledsword.roundtable.update

/**
 * How an install ended — reported by the system, not guessed.
 *
 * The legacy path could not produce this. It handed the APK to `ACTION_VIEW` and
 * learned nothing afterwards, so a failed install, a cancelled one and a
 * successful one were the same event to us: none. "Nothing happened" was all a
 * member could report, and the app had no way to say anything else.
 */
sealed interface InstallOutcome {
    /** It went in. The process is usually killed moments later by the update. */
    data object Installed : InstallOutcome

    /** The member said no at the system's confirmation. Not an error — an answer. */
    data object Declined : InstallOutcome

    /** The system refused it, with whatever it was willing to say about why. */
    data class Failed(val reason: String) : InstallOutcome
}
