package com.fabledsword.roundtable.ui.promote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.TagSuggestion

/**
 * Labels this community already uses, offered as one is typed.
 *
 * The whole point is convergence. Tags are one of the stream's two filter axes
 * (`?tag=` for purpose, `?room=` for origin), so a field with no suggestions
 * quietly forks the vocabulary — `boardgames` and `board-games` become two axes
 * nobody can search across, and neither is wrong enough for anyone to report it.
 * Offering what exists is the mechanism that keeps them one.
 *
 * Chips rather than a dropdown list: labels are short, several fit on a line,
 * and a list would cover the field that is being typed into.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TagSuggestions(suggestions: List<TagSuggestion>, onPick: (String) -> Unit) {
    if (suggestions.isEmpty()) return
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        suggestions.forEach { suggestion ->
            AssistChip(
                onClick = { onPick(suggestion.label) },
                label = { Text(suggestion.label) },
                // How used it already is. It is what ranks the list, and saying
                // it lets somebody prefer the established label over the one
                // that merely matches what they had started typing.
                trailingIcon = if (suggestion.count > 0) {
                    {
                        Text(
                            text = suggestion.count.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}
