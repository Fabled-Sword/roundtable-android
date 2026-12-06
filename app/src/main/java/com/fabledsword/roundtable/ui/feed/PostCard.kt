package com.fabledsword.roundtable.ui.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.content.HistoryRepository
import com.fabledsword.roundtable.feed.visibleReactions
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.ui.common.EditHistoryDialog
import com.fabledsword.roundtable.ui.common.EmojiText
import com.fabledsword.roundtable.ui.common.LinkCardRow
import com.fabledsword.roundtable.ui.common.LocalGoldStars
import com.fabledsword.roundtable.ui.common.ReactorsSheet
import com.fabledsword.roundtable.ui.common.rememberNow
import com.fabledsword.roundtable.ui.theme.glassCardColors
import com.fabledsword.roundtable.util.htmlToAnnotatedString
import com.fabledsword.roundtable.util.htmlToPlainText
import com.fabledsword.roundtable.util.linkCards
import com.fabledsword.roundtable.util.mediaUrl
import com.fabledsword.roundtable.util.relativeTime
import com.fabledsword.roundtable.util.stripLinkCards
import kotlinx.datetime.Instant

@Composable
fun PostCard(
    post: Post,
    baseUrl: String?,
    currentUserId: String?,
    actions: PostCardActions,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
    showOverflow: Boolean = true,
    canModerate: Boolean = false,
) {
    val isOwn = currentUserId != null && post.author?.id == currentUserId
    val canRestore = canRestorePost(post, currentUserId, canModerate)
    // Owned here rather than by each screen: every card that shows an "edited"
    // marker needs the same dialog behind it, and threading the state out would
    // make each caller responsible for remembering to.
    var historyOpen by remember(post.id) { mutableStateOf(false) }
    if (historyOpen) {
        EditHistoryDialog(
            targetType = HistoryRepository.POST,
            targetId = post.id,
            onDismiss = { historyOpen = false },
        )
    }
    // Flat, hairline-bordered card (design system): an Iron surface on the Obsidian
    // page framed by a Pewter outline — depth from layering, not shadow. The clickable
    // variant uses the card's own onClick so it gets a proper card ripple.
    if (onOpen != null) {
        OutlinedCard(colors = glassCardColors(), onClick = onOpen, modifier = modifier.fillMaxWidth()) {
            PostCardBody(post, baseUrl, isOwn, actions, showOverflow, canRestore) { historyOpen = true }
        }
    } else {
        // A card that doesn't open anywhere is the post's own page, where every
        // reply follows the card, so the card leaves out its glimpse of them.
        val withoutReplies = post.copy(promotion = post.promotion?.copy(replies = emptyList()))
        OutlinedCard(colors = glassCardColors(), modifier = modifier.fillMaxWidth()) {
            PostCardBody(withoutReplies, baseUrl, isOwn, actions, showOverflow, canRestore) { historyOpen = true }
        }
    }
}

@Composable
private fun PostCardBody(
    post: Post,
    baseUrl: String?,
    isOwn: Boolean,
    actions: PostCardActions,
    showOverflow: Boolean,
    canRestore: Boolean,
    onHistory: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PostHeader(
            post = post,
            baseUrl = baseUrl,
            showOverflow = showOverflow,
            isOwn = isOwn,
            onReport = actions.onReport,
            onRename = actions.onRename,
            onDelete = actions.onDelete,
            onOpenUser = actions.onOpenUser,
            onHistory = onHistory,
        )
        // A removed post keeps its header and nothing else a live one carries:
        // no transcript, no tags, no reactions. There is nothing to join in
        // with on a post that isn't there any more, and offering the controls
        // would suggest otherwise.
        if (post.removed) {
            RemovedPostNotice(
                post = post,
                canRestore = canRestore,
                onRestore = actions.onRestore,
                onHistory = onHistory,
            )
        } else {
            LivePostBody(post = post, baseUrl = baseUrl, actions = actions)
        }
    }
}

@Composable
private fun LivePostBody(post: Post, baseUrl: String?, actions: PostCardActions) {
    // A promotion's pre-filled title is its first message cut short, and the
    // excerpt below prints that message in full — so the clipped copy goes.
    val titleIsEcho = remember(post.bodyHtml, post.promotion) {
        val first = post.promotion?.preview?.firstOrNull()
        first != null && titleEchoes(htmlToPlainText(post.bodyHtml), htmlToPlainText(first.bodyHtml))
    }
    if (post.bodyHtml.isNotBlank() && !titleIsEcho) {
        PostBody(html = post.bodyHtml, baseUrl = baseUrl)
    }
    // A post's body is only its title; the substance is the transcript.
    post.promotion?.let { promotion ->
        PromotionSection(
            promotion = promotion,
            onOpenRoom = actions.onOpenRoom,
            onFilterRoom = actions.onFilterRoom,
            onOpenEvent = actions.onOpenEvent,
        )
    }
    if (post.tags.isNotEmpty()) {
        TagRow(tags = post.tags, onOpenTag = actions.onOpenTag)
    }
    PostFooter(post = post, onToggleReaction = actions.onToggleReaction)
}

@Composable
private fun PostHeader(
    post: Post,
    baseUrl: String?,
    showOverflow: Boolean,
    isOwn: Boolean,
    onReport: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onOpenUser: (String) -> Unit,
    onHistory: () -> Unit,
) {
    val handle = post.author?.handle?.takeIf { it.isNotBlank() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(enabled = handle != null) { handle?.let(onOpenUser) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Avatar(author = post.author, baseUrl = baseUrl)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = post.author?.displayName?.takeIf { it.isNotBlank() } ?: "Unknown",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // The whole line is the tap target when there's history to
                // show — a bigger one than the word alone, and on a phone that
                // matters more than matching the web's exact hit area.
                Text(
                    text = subtitle(post, rememberNow()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (post.edited) Modifier.clickable(onClick = onHistory) else Modifier,
                )
            }
        }
        headerLabel(post)?.let { LabelChip(text = it) }
        if (showOverflow) {
            PostOverflowMenu(
                isOwn = isOwn,
                onReport = onReport,
                onRename = onRename,
                onDelete = onDelete,
            )
        }
    }
}

/** "@handle · 3h · edited".
 *
 *  `edited` had been on the wire the whole time with nothing drawing it, so a
 *  retitled promotion looked untouched. It doubles as the way into the edit
 *  history, same as the web. */
private fun subtitle(post: Post, now: Instant): String {
    val handle = post.author?.handle?.takeIf { it.isNotBlank() }?.let { "@$it" }
    val time = relativeTime(post.createdAt, now).takeIf { it.isNotEmpty() }
    val edited = "edited".takeIf { post.edited && !post.removed }
    return listOfNotNull(handle, time, edited).joinToString(" · ")
}

@Composable
private fun Avatar(author: Author?, baseUrl: String?) {
    val url = mediaUrl(baseUrl, author?.avatarPath)
    Box(
        modifier = Modifier
            .size(44.dp)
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
                text = author?.displayName?.trim()?.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Not private: [RemovedPostNotice] renders the same body muted, and Kotlin's
 *  `private` is file-scoped. */
@Composable
fun PostBody(html: String, color: Color = Color.Unspecified, baseUrl: String? = null) {
    val linkColor = MaterialTheme.colorScheme.primary
    // Inline images stay in the text: it is the only copy of them.
    //
    // A link card is the exception, and for the opposite reason — it isn't a
    // second copy, it is markup HtmlCompat cannot read. Flattened, its host,
    // title and description arrive as one run-on line, so it comes
    // out and is drawn as a card. Rare here in practice: a post's body is only
    // its title, and the substance is the transcript.
    val cards = remember(html) { linkCards(html) }
    val rendered = remember(html, linkColor) {
        htmlToAnnotatedString(stripLinkCards(html), linkColor)
    }
    // An empty title leaves no text — don't emit a blank line and its spacing.
    if (rendered.text.isNotBlank()) {
        EmojiText(text = rendered, style = MaterialTheme.typography.bodyMedium, color = color)
    }
    // `baseUrl` is optional because two of the three callers sit in trees that
    // never needed one. Without it a card draws its text and skips its picture,
    // which is the right degradation: the words are the part that was broken.
    cards.forEach { card -> LinkCardRow(card, baseUrl) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagRow(tags: List<String>, onOpenTag: (String) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tags.forEach { tag ->
            LabelChip(text = "#$tag", modifier = Modifier.clickable { onOpenTag(tag) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostFooter(post: Post, onToggleReaction: (String) -> Unit) {
    // Which emoji's people are being asked about, or null. Card-local: a sheet
    // opened from a card belongs to that card, and hoisting it to the pane
    // would thread state through every list that shows one.
    var reactorsFor by remember { mutableStateOf<String?>(null) }
    reactorsFor?.let { emoji ->
        ReactorsSheet(
            // The ANCHOR when there is one, matching the bar above it: a
            // promoted card's reactions live on the message, so the names
            // behind them do too.
            targetType = post.reactionTargetType,
            targetId = post.reactionTargetId,
            emoji = emoji,
            onDismiss = { reactorsFor = null },
        )
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // No comment count. A promotion has no discussion of its own — the
        // talking is in the channel it came from, and the transcript above
        // already shows how much of it there is.
        //
        // cardReactions, not post.reactions: a promoted card's bar belongs to
        // the ANCHOR, so this is the same row of emoji the channel shows.
        visibleReactions(post.cardReactions, LocalGoldStars.current.enabled).forEach { reaction ->
            ReactionChip(
                emoji = reaction.emoji,
                count = reaction.count,
                selected = reaction.you,
                onClick = { onToggleReaction(reaction.emoji) },
                onLongClick = { reactorsFor = reaction.emoji },
            )
        }
        AddReactionChip(onPick = onToggleReaction)
    }
}

@Composable
private fun LabelChip(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .then(modifier)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}
