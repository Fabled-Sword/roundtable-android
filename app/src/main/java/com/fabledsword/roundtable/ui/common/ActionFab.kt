package com.fabledsword.roundtable.ui.common

import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A screen's one "make a new thing" button.
 *
 * Filled with the same green as every other primary action. The Material
 * default put FABs on primaryContainer — a darker green with mint text — so the
 * app had two greens for "do this", side by side on the same screens. The web's primary button is this green
 * too (theme.css --fs-moss), so the phone and the web agree.
 */
@Composable
fun ActionFab(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Text(label)
    }
}
