package com.fabledsword.roundtable.ui.promote

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.PromotionSuggestion
import com.fabledsword.roundtable.ui.theme.glassCardColors
import com.fabledsword.roundtable.util.htmlToPlainText

/**
 * The conversation to promote, as it was said, one tickable line per message.
 * Ticked lines are what the post will hold; the rest are dimmed. The count and
 * the "most talked about" line follow the ticks, so what is agreed to is what
 * is shown.
 */
@Composable
internal fun MessagePicker(
    suggestion: PromotionSuggestion,
    chosen: Set<String>,
    onToggle: (String) -> Unit,
) {
    val picked = suggestion.messages.filter { it.id in chosen }
    OutlinedCard(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Text(
                text = if (picked.isEmpty()) "Tick at least one message." else pickedLine(picked),
                style = MaterialTheme.typography.labelLarge,
                color = if (picked.isEmpty()) MaterialTheme.colorScheme.error else Color.Unspecified,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
            suggestion.messages.forEach { message ->
                PickerLine(message, message.id in chosen) { onToggle(message.id) }
            }
            suggestion.anchor?.takeIf { it.id in chosen }?.let { anchor ->
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "MOST TALKED ABOUT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${authorName(anchor)}: ${htmlToPlainText(anchor.bodyHtml)}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** One message with its tick. The whole line is the control, so the author
 *  and the words are its accessible name. */
@Composable
private fun PickerLine(message: ChatMessage, ticked: Boolean, onToggle: () -> Unit) {
    val highlight = if (ticked) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = HIGHLIGHT_ALPHA)
    } else {
        Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(highlight)
            .toggleable(value = ticked, onValueChange = { onToggle() }, role = Role.Checkbox)
            .padding(end = 12.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Checkbox(checked = ticked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 10.dp)
                .alpha(if (ticked) 1f else DIMMED_ALPHA),
        ) {
            Text(
                text = authorName(message),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = htmlToPlainText(message.bodyHtml).ifBlank { "(no text)" },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun authorName(message: ChatMessage): String =
    message.author?.displayName?.takeIf { it.isNotBlank() } ?: "Unknown"

private fun pickedLine(picked: List<ChatMessage>): String {
    val people = picked.mapNotNull { it.author?.id }.toSet().size
    val messages = if (picked.size == 1) "1 message" else "${picked.size} messages"
    val from = if (people == 1) "1 person" else "$people people"
    return "$messages · $from"
}

private const val HIGHLIGHT_ALPHA = 0.5f
private const val DIMMED_ALPHA = 0.55f
