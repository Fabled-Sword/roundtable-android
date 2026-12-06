package com.fabledsword.roundtable.ui.userprofile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.ui.chat.PersonViewModel
import com.fabledsword.roundtable.ui.theme.ButtonShape

/**
 * Starting the conversation — the reason most people arrive on somebody's page.
 *
 * Leans on [PersonViewModel] rather than growing a second copy of open-the-DM on
 * MemberProfileViewModel: that model already owns exactly this one interaction
 * with one person, including the find-or-create call and its busy and error
 * states, and it forgets the person the moment it goes away. Reaching for it
 * here is the same move `SuspendSection` makes with `SuspendViewModel`.
 *
 * Absent while you have them blocked. The server refuses a new conversation in
 * EITHER direction, so the button could only fail — and the block panel
 * immediately below already explains why.
 */
@Composable
internal fun MessageSection(
    userId: String,
    displayName: String,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    viewModel: PersonViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            shape = ButtonShape,
            onClick = { viewModel.message(userId) { roomId -> onOpenRoom(roomId, displayName) } },
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (state.busy) "Opening…" else "Message $displayName")
        }
        state.error?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
