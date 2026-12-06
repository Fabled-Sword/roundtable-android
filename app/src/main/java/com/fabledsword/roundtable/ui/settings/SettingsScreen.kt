package com.fabledsword.roundtable.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    account: AccountViewModel = hiltViewModel(),
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val backgroundDelivery by viewModel.backgroundDelivery.collectAsStateWithLifecycle()
    val blockedMembers by viewModel.blocked.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text("Settings") },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SectionHeader("Appearance")
            THEME_MODES.forEach { (value, label) ->
                ThemeModeRow(
                    label = label,
                    selected = themeMode == value,
                    onSelect = { viewModel.setThemeMode(value) },
                )
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("Notifications")
            // Account-level first, then this device. The digest moved here off
            // the PROFILE form, where it sat behind a Save button filed with the
            // display name and bio; it is not identity.
            //
            // The account's BROWSER-push preference is deliberately not here.
            // `webpush` is the only push channel the server has and this app
            // registers none — it delivers its own, with the row below — so a
            // browser setting on a phone reads as a setting about the thing you
            // are holding, and is not.
            // It lives in the web's Settings → Notifications, where the browser
            // it governs actually is.
            PreferenceRow(
                title = "Email me a daily digest",
                detail = "One message a day, only when there is something waiting.",
                enabled = viewModel.emailDigest,
                onChange = viewModel::onEmailDigestChange,
            )
            BackgroundDeliveryRow(
                enabled = backgroundDelivery,
                onChange = viewModel::setBackgroundDelivery,
            )
            BlockedMembersSection(members = blockedMembers, onUnblock = viewModel::unblock)
            // Only draws itself for somebody who may manage emoji — see the
            // section, which is why there is no capability check here.
            CustomEmojiSection()
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            PrivacySection(viewModel)
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("Account")
            // The handle and the linked logins are account machinery, not
            // identity — they sat on the profile form because that is where
            // they were first written, under a Save button that has nothing to
            // do with either. The web made the same move in a9b2029.
            HandleSection(viewModel = account)
            ConnectedAccountsSection(viewModel = account)
            DevicesSection()
            SignOutRow(onClick = { viewModel.signOut(onSignedOut) })
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("About")
            AboutSection(viewModel = hiltViewModel())
        }
    }
}

private val THEME_MODES = listOf(
    "system" to "System default",
    "light" to "Light",
    "dark" to "Dark",
)

@Composable
internal fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun ThemeModeRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** What this phone shows of a message in the notification shade. */
@Composable
private fun PrivacySection(viewModel: SettingsViewModel) {
    val showMessageText by viewModel.showMessageText.collectAsStateWithLifecycle()
    val context = LocalContext.current
    SectionHeader("Privacy")
    PreferenceRow(
        title = "Show message text in notifications",
        detail = "Off shows who wrote and where, but not what. For this phone only.",
        enabled = showMessageText,
        onChange = { viewModel.setShowMessageText(it, context) },
    )
}

/** The one setting whose cost is visible, so it is stated rather than implied.
 *
 *  This community's server delivers notifications itself instead of routing them
 *  through Google, which means the app keeps its own connection open and Android
 *  requires a permanent entry in the shade while it does. Members who would
 *  rather not have that can turn it off and read notifications in the app. */
@Composable
private fun BackgroundDeliveryRow(enabled: Boolean, onChange: (Boolean) -> Unit) {
    PreferenceRow(
        title = "Notify me when the app is closed",
        detail = "Keeps a connection to your community's server, so nothing goes " +
            "through Google. Android shows a permanent \"Watching for notifications\" " +
            "notice while it does.",
        enabled = enabled,
        onChange = onChange,
    )
}

/** A titled switch with a line saying what it costs. Three of these sit under
 *  Notifications now, and three copies of the same Row was two too many. */
@Composable
private fun PreferenceRow(
    title: String,
    detail: String,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!enabled) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = enabled, onCheckedChange = onChange)
    }
}

@Composable
private fun SignOutRow(onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
    ) {
        Text(
            text = "Sign out",
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
