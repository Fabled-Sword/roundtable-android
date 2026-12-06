package com.fabledsword.roundtable.ui.userprofile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.Achievements
import com.fabledsword.roundtable.models.wire.Badge
import com.fabledsword.roundtable.models.wire.TrackProgress
import com.fabledsword.roundtable.util.colorFromHex
import com.fabledsword.roundtable.util.isTiered
import com.fabledsword.roundtable.util.tierNumeral
import java.text.NumberFormat

/** The member's engagement: level + progress, streaks, and earned badges. On the
 *  viewer's own profile ([isSelf]) each badge can be pinned/unpinned for display. */
@Composable
fun AchievementsSection(
    achievements: Achievements,
    isSelf: Boolean,
    pinnedIds: Set<String>,
    onTogglePin: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LevelRow(achievements)
        StreakRow(achievements)
        if (achievements.badges.isNotEmpty()) {
            Text(text = "Badges", style = MaterialTheme.typography.titleSmall)
            achievements.badges.forEach { badge ->
                EarnedBadgeRow(
                    badge = badge,
                    pinned = badge.id in pinnedIds,
                    isSelf = isSelf,
                    onToggle = { onTogglePin(badge.id) },
                )
            }
        }
        // Your own place on every track and what's next. The server sends
        // these only for your own profile: your numbers, not a comparison.
        if (achievements.tracks.isNotEmpty()) {
            Text(text = "Your progress", style = MaterialTheme.typography.titleSmall)
            achievements.tracks.forEach { TrackProgressRow(it) }
        }
    }
}

@Composable
private fun TrackProgressRow(track: TrackProgress) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = track.icon, style = MaterialTheme.typography.titleLarge)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val held = track.tierName?.let { "$it (${tierNumeral(track.tier)})" } ?: "not started"
            Text(text = "${track.name} · $held", style = MaterialTheme.typography.bodyMedium)
            val next = track.next
            if (next == null) {
                Text(
                    text = "Top tier reached.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LinearProgressIndicator(
                    progress = { track.pct / PERCENT },
                    modifier = Modifier.fillMaxWidth(),
                    color = colorFromHex(track.color) ?: MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Next: ${next.name} at ${count(next.threshold)} ${track.unit} · " +
                        "you're at ${count(track.value)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun count(value: Double): String = NumberFormat.getIntegerInstance().format(value.toLong())

@Composable
private fun LevelRow(achievements: Achievements) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Level ${achievements.level}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        LinearProgressIndicator(
            progress = { achievements.progress.pct / PERCENT },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = if (achievements.progress.atMax) "Max level" else "${achievements.progress.pct}% to next level",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StreakRow(achievements: Achievements) {
    Text(
        text = "🔥 ${achievements.currentStreak}-day streak · longest ${achievements.longestStreak}",
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun EarnedBadgeRow(badge: Badge, pinned: Boolean, isSelf: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isSelf) Modifier.clickable(onClick = onToggle) else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = badge.icon, style = MaterialTheme.typography.titleLarge)
        Column(modifier = Modifier.weight(1f)) {
            val name = if (isTiered(badge.tier, badge.tierCount)) {
                "${badge.name} ${tierNumeral(badge.tier)}"
            } else {
                badge.name
            }
            Text(text = name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (badge.description.isNotBlank()) {
                Text(
                    text = badge.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (isSelf) {
            Text(
                text = if (pinned) "Pinned" else "Pin",
                style = MaterialTheme.typography.labelMedium,
                color = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val PERCENT = 100f
