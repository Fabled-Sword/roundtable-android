package com.fabledsword.roundtable.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

/*
 * The way out of a verification link that never came.
 *
 * Registration mints exactly one, good for a day, and nothing could mint a
 * second — so a link in a spam folder, or a day that ran out over a weekend,
 * left the account with an admin as its only exit.
 *
 * Shown on BOTH surfaces where a member meets that state, because which one
 * they are looking at depends only on how long ago they signed up: the notice
 * straight after joining, and the refusal at sign-in.
 */

/**
 * "Didn't get it? Send another", and whatever came back.
 *
 * The confirmation says less than it looks like it does, and has to: the server
 * answers the same way for an address with no account, one already verified,
 * and one that just received a link — so that the endpoint cannot be used to
 * ask who is a member. Hence *if*.
 */
@Composable
internal fun ResendVerificationRow(
    email: String,
    viewModel: ResendVerificationViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (state.sent) {
            Text(
                text = "Another link is on its way, if that address still needs one.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            state.error?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            TextButton(
                onClick = { viewModel.send(email) },
                enabled = !state.busy && email.isNotBlank(),
            ) {
                Text(if (state.busy) "Sending…" else "Didn't get it? Send another")
            }
        }
    }
}
