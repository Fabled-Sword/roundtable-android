package com.fabledsword.roundtable.ui.common

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Whether this device has asked for less motion.
 *
 * Android has no `prefers-reduced-motion`; the signal is
 * `Settings.Global.ANIMATOR_DURATION_SCALE`, which the system itself uses to
 * turn animation off, and which reaches zero both from Accessibility → Remove
 * animations and from the developer-options slider. Different mechanism from the
 * web's media query, same rule: if the device says stop animating, autoplay is
 * off (see `chat/AutoplayWindow.kt`).
 *
 * Read once and remembered rather than observed. A ContentObserver would catch a
 * mid-session change, but this setting is changed from a settings screen perhaps
 * once in a device's life, and the cost of missing it is that already-visible
 * GIFs keep playing until the transcript is reopened — which is the same thing
 * the web does deliberately when the query flips, because stopping something
 * somebody is watching is the ruder failure.
 *
 * A device that refuses the read (a restricted profile, a stripped ROM) answers
 * the default 1f, i.e. motion allowed — the same answer as a device with the
 * setting untouched.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
}
