package com.fabledsword.roundtable.ui.shell

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.UriHandler

private val WEB_SCHEMES = setOf("http", "https")

/**
 * Opens in-content links (post/message body links + link/embed cards) in a Custom
 * Tab for an in-app-browser feel, falling back to ACTION_VIEW for non-web schemes
 * (mailto:, tel:, …). Installed app-wide as `LocalUriHandler`, so every clickable
 * `LinkAnnotation` and every link/embed card tap routes through it.
 */
class CustomTabUriHandler(private val context: Context) : UriHandler {
    override fun openUri(uri: String) {
        val parsed = runCatching { Uri.parse(uri) }.getOrNull() ?: return
        runCatching {
            if (parsed.scheme?.lowercase() in WEB_SCHEMES) {
                CustomTabsIntent.Builder().build().launchUrl(context, parsed)
            } else {
                context.startActivity(Intent(Intent.ACTION_VIEW, parsed))
            }
        }
    }
}

/** Remembers a [CustomTabUriHandler] bound to the current context, to install as
 *  `LocalUriHandler` at the app root. */
@Composable
fun rememberCustomTabUriHandler(): UriHandler {
    val context = LocalContext.current
    return remember(context) { CustomTabUriHandler(context) }
}
