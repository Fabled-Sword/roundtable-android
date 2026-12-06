package com.fabledsword.roundtable.ui.userprofile

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors

/**
 * A profile's top bar. On your own it also carries Edit and Settings.
 *
 * Your avatar opens this view rather than the edit form, so you can see your
 * own profile the way others do — level, badges and progress included. Editing
 * is one tap further in.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MemberTopBar(
    handle: String,
    isSelf: Boolean,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    TopAppBar(
        colors = roundtableTopBarColors(),
        title = { Text("@$handle") },
        navigationIcon = { BackButton(onBack) },
        actions = {
            if (isSelf) {
                IconButton(onClick = onEditProfile) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit profile")
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                }
            }
        },
    )
}

/**
 * What a profile keeps up with while it is open: their photos once the person
 * is known, and — on your own — the profile itself each time you come back to
 * it, so a bio saved on the edit screen shows here without a pull.
 */
@Composable
internal fun MemberEffects(
    authorId: String?,
    isSelf: Boolean,
    reload: () -> Unit,
    startPhotos: (String) -> Unit,
) {
    LaunchedEffect(authorId) { authorId?.let(startPhotos) }
    // isSelf is false until the first load lands, so the first resume does
    // not load twice.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (isSelf) reload() }
}
