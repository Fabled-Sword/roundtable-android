package com.fabledsword.roundtable.ui.auth

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.R
import com.fabledsword.roundtable.ui.theme.ButtonShape

/** A "Continue with <provider>" SSO button. Shared by the Login and Join screens. */
@Composable
internal fun ProviderButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        shape = ButtonShape,
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Continue with $label")
    }
}

/** A horizontal "or" separator between the SSO buttons and the credential form. */
@Composable
internal fun OrDivider() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f))
        Text(
            text = "or",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(modifier = Modifier.weight(1f))
    }
}

/** A small inline "Completing sign-in…" progress row shown while an SSO exchange runs. */
@Composable
internal fun SsoProgressRow() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp))
        Text(
            "Completing sign-in…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Opens [url] in a Custom Tab from the activity context so it lands in the same
 *  task — MainActivity (singleTask) then receives the roundtable://auth redirect. */
internal fun launchCustomTab(
    context: Context,
    url: String,
) {
    CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(url))
}

/**
 * The top of every screen on the way in: the mark and a name in the community's
 * accent, and one line saying what this screen is for.
 *
 * On the sign-in and join screens the name is the community's own, learned from
 * the server before the screen opens, and the accent (and the page's light
 * behind it) are its colours too, so you arrive at that place, not at an app.
 * The address screen comes before any community is known, so there it is the
 * product's.
 */
@Composable
internal fun CommunityGreeting(name: String, line: String) {
    Column(
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_roundtable_mark),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Text(name, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Text(line, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
