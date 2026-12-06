package com.fabledsword.roundtable.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.fabledsword.roundtable.ui.update.UpdateCard
import com.fabledsword.roundtable.ui.update.UpdateInstallEffects
import com.fabledsword.roundtable.ui.update.UpdateViewModel

/**
 * What build this is, and a way to ask for a newer one.
 *
 * Both halves exist because of the same report: the update
 * check ran only when the Promoted screen was first composed, so once the offer
 * was gone — dismissed, or thrown away by tapping Install without the install
 * permission — there was **no surface anywhere in the app** that could ask again.
 * Killing the process was the only way back.
 *
 * Settings is where somebody goes looking for this, and saying which version is
 * installed is what makes the answer "you're up to date" believable.
 */
@Composable
internal fun AboutSection(viewModel: UpdateViewModel) {
    // Opening Settings is a request to know, so it asks the server straight away
    // rather than waiting out the hourly limit the automatic check keeps to.
    LaunchedEffect(viewModel) { viewModel.check() }
    UpdateInstallEffects(viewModel)
    UpdateCard(viewModel)
}
