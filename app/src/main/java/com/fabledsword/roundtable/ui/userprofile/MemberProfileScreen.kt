package com.fabledsword.roundtable.ui.userprofile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.Badge
import com.fabledsword.roundtable.models.wire.Role
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.moderation.SuspendSection
import com.fabledsword.roundtable.media.PhotosRepository.Companion.TAGGED
import com.fabledsword.roundtable.ui.photos.PhotoViewer
import com.fabledsword.roundtable.ui.photos.ProfilePhotosViewModel
import com.fabledsword.roundtable.ui.photos.profilePhotos
import com.fabledsword.roundtable.ui.photos.rememberPhotoPicker
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.util.colorFromHex
import com.fabledsword.roundtable.util.isTiered
import com.fabledsword.roundtable.util.mediaUrl
import com.fabledsword.roundtable.util.tierNumeral

@Composable
@Suppress("LongParameterList")
fun MemberProfileScreen(
    onBack: () -> Unit,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    onOpenPost: (postId: String) -> Unit,
    onEditProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: MemberProfileViewModel = hiltViewModel(),
    // Their photos load and page independently of the profile header — a slow
    // gallery shouldn't hold up a name and a bio.
    photosViewModel: ProfilePhotosViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    var viewing by remember { mutableStateOf<Int?>(null) }
    val pickPhoto = rememberPhotoPicker(photosViewModel::upload)
    MemberEffects(state.author?.id, state.isSelf, viewModel::load, photosViewModel::start)
    Scaffold(
        topBar = {
            MemberTopBar(viewModel.handle, state.isSelf, onBack, onEditProfile, onOpenSettings)
        },
    ) { padding ->
        val author = state.author
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(padding)
        when {
            state.loading && author == null -> LoadingPlaceholder(PlaceholderLayout.DETAIL, contentModifier)
            author == null -> CenteredBox(contentModifier) {
                ProfileError(message = state.error, onRetry = viewModel::load)
            }
            else -> MemberContent(
                author = author,
                state = state,
                actions = MemberActions(
                    onSetBlocked = viewModel::setBlocked,
                    onTogglePin = viewModel::togglePin,
                    onPickPhoto = pickPhoto,
                    onOpenPhoto = { viewing = it },
                    onOpenRoom = onOpenRoom,
                    onOpenPost = onOpenPost,
                ),
                photos = photosViewModel,
                baseUrl = viewModel.baseUrl,
                modifier = contentModifier,
            )
        }
    }
    viewing?.let { start ->
        PhotoViewer(
            photos = photosViewModel.state.photos,
            startIndex = start,
            baseUrl = photosViewModel.baseUrl,
            // Owner controls only on your own profile, and never in "In
            // photos" — a picture you can see on someone else's profile, or one
            // of theirs you happen to be in, is theirs to hide or delete.
            ownerView = state.isSelf && photosViewModel.state.bucket != TAGGED,
            onClose = { viewing = null },
            onSetVisibility = photosViewModel::setVisibility,
            onDelete = { photo ->
                photosViewModel.delete(photo)
                viewing = null
            },
            onLeft = { photo ->
                photosViewModel.leftPhoto(photo)
                viewing = null
            },
        )
    }
}

@Composable
private fun CenteredBox(modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) { content() }
}

/** A LazyColumn rather than a scrolling Column so the photo grid can be lazy
 *  inside it. Two nested lazy scrollers in the same direction isn't allowed, and
 *  a fixed-height grid would either clip photos or leave dead space. */
@Composable
private fun MemberContent(
    author: Author,
    state: MemberProfileUiState,
    actions: MemberActions,
    photos: ProfilePhotosViewModel,
    baseUrl: String?,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "member-header") {
            MemberHeader(author = author, role = state.role, badges = state.badges, baseUrl = baseUrl)
        }
        // Who they are, then where you overlap, then what the community kept of
        // what they said, then what they've earned, then what you do about
        // them, then what they've shown. Acting on a person comes after
        // recognising them; the web's profile reads the same way.
        if (!state.isSelf) {
            item(key = "member-shared") {
                SharedGroundSection(
                    rooms = state.sharedRooms,
                    total = state.sharedTotal,
                    loading = state.sharedLoading,
                    onOpenRoom = actions.onOpenRoom,
                )
            }
        }
        item(key = "member-lifted") {
            LiftedSection(
                posts = state.lifted,
                loading = state.liftedLoading,
                isSelf = state.isSelf,
                onOpenPost = actions.onOpenPost,
            )
        }
        state.achievements?.let { achievements ->
            item(key = "member-achievements") {
                AchievementsSection(achievements, state.isSelf, state.pinnedIds, actions.onTogglePin)
            }
        }
        if (!state.isSelf) {
            memberActionItems(author, state, actions)
        }
        profilePhotos(
            state = photos.state,
            baseUrl = photos.baseUrl,
            isSelf = state.isSelf,
            onSelectBucket = photos::selectBucket,
            onLoadMore = photos::loadMore,
            onPick = actions.onPickPhoto,
            onOpen = actions.onOpenPhoto,
        )
    }
}

/**
 * Message, block, suspend — the three things you can do about a person, in
 * ascending weight.
 *
 * A LazyListScope extension rather than more `item {}` blocks inline: MemberContent
 * gained two sections this change and the body was heading past detekt's ceiling,
 * and these three belong together anyway.
 */
private fun LazyListScope.memberActionItems(
    author: Author,
    state: MemberProfileUiState,
    actions: MemberActions,
) {
    val name = author.displayName.takeIf { it.isNotBlank() } ?: "this member"
    // Hidden while you have them blocked rather than offered and refused: the
    // server stops a new conversation in EITHER direction, and the panel right
    // below already explains why.
    if (!state.blocked) {
        item(key = "member-message") {
            MessageSection(userId = author.id, displayName = name, onOpenRoom = actions.onOpenRoom)
        }
    }
    item(key = "member-block") {
        BlockSection(
            displayName = name,
            blocked = state.blocked,
            busy = state.blockBusy,
            error = state.blockError,
            onSetBlocked = actions.onSetBlocked,
        )
    }
    // Blocking is personal; suspending is the community acting. Same place
    // because both answer "this person, and what I do about them" — and absent
    // entirely for anyone who cannot suspend.
    item(key = "member-suspend") {
        SuspendSection(userId = author.id, displayName = name, isSelf = state.isSelf)
    }
}

@Composable
private fun MemberHeader(author: Author, role: Role?, badges: List<Badge>, baseUrl: String?) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Avatar(url = mediaUrl(baseUrl, author.avatarPath), initial = author.displayName.trim().firstOrNull())
        Text(
            text = author.displayName.takeIf { it.isNotBlank() } ?: "Unknown",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "@${author.handle}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        role?.let { RoleChip(it) }
        if (badges.isNotEmpty()) BadgeGlyphs(badges)
        author.statusText?.takeIf { it.isNotBlank() }?.let { status ->
            Text(text = status, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
        author.bio?.takeIf { it.isNotBlank() }?.let { bio ->
            Text(
                text = bio,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RoleChip(role: Role) {
    val color = colorFromHex(role.color) ?: MaterialTheme.colorScheme.primary
    Text(
        text = role.name,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = Modifier
            .border(1.dp, color, CircleShape)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
private fun BadgeGlyphs(badges: List<Badge>) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        badges.forEach { badge ->
            // A tier shows as a numeral after the glyph — the strip holds a
            // track's highest tier, once (the server collapses it).
            val numeral = if (isTiered(badge.tier, badge.tierCount)) tierNumeral(badge.tier) else ""
            Text(text = badge.icon + numeral, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun Avatar(url: String?, initial: Char?) {
    Box(
        modifier = Modifier
            .size(96.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = initial?.uppercase() ?: "?",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProfileError(message: String?, onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = message ?: "Something went wrong.", style = MaterialTheme.typography.bodyMedium)
        Button(shape = ButtonShape, onClick = onRetry) { Text("Retry") }
    }
}
