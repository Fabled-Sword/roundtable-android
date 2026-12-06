package com.fabledsword.roundtable.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.models.wire.SelfSuspension
import com.fabledsword.roundtable.models.wire.SelfUser
import com.fabledsword.roundtable.ui.common.SuspensionCitationCard
import com.fabledsword.roundtable.ui.userprofile.AchievementsSection
import com.fabledsword.roundtable.util.mediaUrl
import com.fabledsword.roundtable.util.absoluteTime

/*
 * What a suspended member sees, which is everything they are still entitled to.
 *
 * They are signed in — a suspension confines a session rather than refusing
 * one — so this is the whole application as far as they are concerned: the
 * decision, the incident behind it, a way to argue with it, and their own
 * profile, which is the part of the community that is still theirs.
 */

@Composable
fun SuspendedScreen(
    onSignedOut: () -> Unit,
    viewModel: SuspendedViewModel = hiltViewModel(),
) {
    val self = viewModel.self
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (viewModel.lifted) {
            LiftedNotice(onSignedOut = { viewModel.signOutAndLeave(onSignedOut) })
            return@Column
        }
        SuspensionCard(self?.suspension, viewModel, onSignedOut)
        self?.let { SelfProfileCard(it, viewModel.baseUrl) }
        viewModel.achievements?.let { earned ->
            HorizontalDivider()
            // Read-only: pinning is a write, and the server refuses it. A
            // control that can only fail is worse than no control.
            AchievementsSection(
                achievements = earned,
                isSelf = false,
                pinnedIds = earned.pinnedBadgeIds.toSet(),
                onTogglePin = {},
            )
        }
    }
}

/** The best news this screen can carry, so it replaces the screen. */
@Composable
private fun LiftedNotice(onSignedOut: () -> Unit) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Your suspension has been lifted",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Sign in again to get back to the community.",
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onSignedOut) { Text("Sign in") }
        }
    }
}

/** The decision, the incident it cited, and the way to argue with it. */
@Composable
private fun SuspensionCard(
    suspension: SelfSuspension?,
    viewModel: SuspendedViewModel,
    onSignedOut: () -> Unit,
) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Your account is suspended",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                text = suspension?.reason.orEmpty().ifBlank { "No reason was recorded." },
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                // The one date a suspended member most needs to be exact.
                text = suspension?.until?.let { "Ends ${absoluteTime(it)}" }
                    ?: "There is no end date on this suspension.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Which of their own words this was about. Never who reported it.
            SuspensionCitationCard(
                cited = suspension?.cited,
                emptyLabel = "No specific message was cited for this suspension.",
            )
            AppealForm(viewModel, onSignedOut)
        }
    }
}

/**
 * Saying something back.
 *
 * Directly under the decision, because that is what an appeal has to argue
 * with. Nothing to fill in but the argument — the session says who is asking.
 */
@Composable
private fun AppealForm(viewModel: SuspendedViewModel, onSignedOut: () -> Unit) {
    HorizontalDivider()
    if (viewModel.appealSent) {
        Text(
            text = "Your appeal has been submitted. A moderator will review it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    } else {
        OutlinedTextField(
            value = viewModel.appealMessage,
            onValueChange = viewModel::onAppealMessageChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Appeal this decision") },
            minLines = APPEAL_LINES,
            enabled = !viewModel.appealing,
            supportingText = { Text("Moderators read this alongside the report above.") },
        )
        viewModel.appealError?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!viewModel.appealSent) {
            TextButton(
                onClick = viewModel::submitAppeal,
                enabled = viewModel.appealMessage.isNotBlank() && !viewModel.appealing,
            ) {
                Text(if (viewModel.appealing) "Submitting…" else "Submit appeal")
            }
        }
        TextButton(onClick = { viewModel.signOutAndLeave(onSignedOut) }) { Text("Sign out") }
    }
}

/**
 * Their profile, read-only.
 *
 * Not decoration: it is the part of the community that is still theirs, and
 * seeing it is the difference between a suspension and a deletion. Drawn from
 * the persisted session, so it renders with no request at all.
 */
@Composable
private fun SelfProfileCard(self: SelfUser, baseUrl: String?) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SelfIdentity(self, baseUrl)
            self.bio?.takeIf { it.isNotBlank() }?.let { bio ->
                Text(text = bio, style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                text = "Your profile can't be edited while the suspension stands.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SelfIdentity(self: SelfUser, baseUrl: String?) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SuspendedAvatar(
            url = mediaUrl(baseUrl, self.avatarPath),
            initial = self.displayName.firstOrNull(),
        )
        Column {
            Text(
                text = self.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "@${self.handle}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            self.statusText?.takeIf { it.isNotBlank() }?.let { status ->
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SuspendedAvatar(url: String?, initial: Char?) {
    Box(
        modifier = Modifier
            .size(AVATAR)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = initial?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Room to make an argument without the box owning the screen. */
private const val APPEAL_LINES = 3

private val AVATAR = 56.dp
