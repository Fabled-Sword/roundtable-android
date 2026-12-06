package com.fabledsword.roundtable.ui.groups

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.GroupChannel
import com.fabledsword.roundtable.models.wire.GroupJoinRequest
import com.fabledsword.roundtable.ui.theme.ButtonShape

// Sections of the space detail screen that stand on their own. Split out of
// GroupDetailScreen.kt, which had outgrown detekt's per-file function ceiling —
// the space surface genuinely grew, so the file was the wrong size, not the
// rule. The channel list left here in turn once its owner controls arrived; it
// lives in GroupChannelsSection.kt with the view model that drives them.

/** People asking to be let into a `request`-policy space, for its owner to
 *  answer. Rendered only when the queue is non-empty — a header over nothing
 *  reads as a broken section. */
@Composable
internal fun JoinRequestsSection(
    requests: List<GroupJoinRequest>,
    busy: Boolean,
    onAnswer: (String, Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = if (requests.size == 1) "1 person asking to join" else "${requests.size} asking to join",
            style = MaterialTheme.typography.titleSmall,
        )
        requests.forEach { request ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${request.user.displayName} @${request.user.handle}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                request.message?.takeIf { it.isNotBlank() }?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(shape = ButtonShape, onClick = { onAnswer(request.id, true) }, enabled = !busy) {
                        Text("Let in")
                    }
                    TextButton(onClick = { onAnswer(request.id, false) }, enabled = !busy) {
                        Text("No")
                    }
                }
            }
        }
    }
}
