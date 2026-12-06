package com.fabledsword.roundtable.update

/**
 * What happened when the APK was handed over.
 *
 * The reason this is not `Unit`: handing an APK to the system has two completely
 * different outcomes, and the caller has to tell them apart. Merely opening a
 * settings page is not an install: reporting it as one would clear the pending
 * APK *and* the whole offer, leaving the member with the permission granted,
 * nothing installed, and no way back to the offer they had just accepted.
 */
enum class InstallLaunch {
    /** The system installer is up. Nothing left for us to do. */
    LAUNCHED,

    /** "Install unknown apps" is off. The member is now on the settings screen
     *  that grants it, and the offer must survive until they come back. */
    NEEDS_PERMISSION,

    /** No activity would take it — nothing to wait for and nothing to retry. */
    FAILED,
}
