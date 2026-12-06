package com.fabledsword.roundtable.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable

/** The house back-navigation control: an outline back arrow. Used in every screen's
 *  top-bar navigationIcon so back navigation looks the same everywhere (replaces the
 *  old "Back" text buttons). */
@Composable
fun BackButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
    }
}
