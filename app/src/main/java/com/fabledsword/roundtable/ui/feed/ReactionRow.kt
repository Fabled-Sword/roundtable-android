package com.fabledsword.roundtable.ui.feed

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.feed.GOLD_STAR
import com.fabledsword.roundtable.feed.handLine
import com.fabledsword.roundtable.feed.isGoldStar
import com.fabledsword.roundtable.ui.common.EmojiPickerSheet
import com.fabledsword.roundtable.ui.common.EmojiToken
import com.fabledsword.roundtable.ui.common.LocalGoldStars
import com.fabledsword.roundtable.ui.common.LocalQuickReactions

/**
 * One reaction: its emoji and how many people chose it.
 *
 * The emoji goes through [EmojiToken] rather than straight into the text,
 * because a custom one is stored as the bare token `:partyblob:` and nothing
 * server-side turns it into an image — so rendering it as text is how it used
 * to read on screen, shortcode and all.
 *
 * [onLongClick] shows WHO chose it. It has to be the long press because the tap
 * is already spoken for — it adds or removes the reader's own reaction — and
 * because that is how this app already reaches a message's other actions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ReactionChip(
    emoji: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val star = isGoldStar(emoji)
    // A gold star wears gold whoever gave it — it is meant to stand out from
    // the reactions around it. Tinted container plus a gold edge; the count
    // keeps the theme's text colour, so it reads in both modes.
    val container = when {
        star -> StarGold.copy(alpha = STAR_TINT)
        selected -> scheme.primaryContainer
        else -> scheme.surfaceVariant
    }
    val content = if (selected && !star) scheme.onPrimaryContainer else scheme.onSurfaceVariant
    val shape = RoundedCornerShape(percent = 50)
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(shape)
            .background(container)
            .then(if (star) Modifier.border(1.dp, StarGold, shape) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        ProvideTextStyle(MaterialTheme.typography.labelMedium) {
            EmojiToken(token = emoji, color = content)
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = content,
        )
    }
}

/**
 * A plain text chip — the ＋ quick-pick trigger. Reactions use [ReactionChip];
 * this is for chips whose label is only ever text.
 */
@Composable
internal fun ChipText(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val container = if (selected) scheme.primaryContainer else scheme.surfaceVariant
    val content = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = content,
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** The ＋ chip that opens a quick-pick of common emoji to add a reaction, and
 *  from there the whole catalogue. */
@Composable
internal fun AddReactionChip(onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    Box {
        ChipText(text = "＋", selected = false, onClick = { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            QuickEmojiPicker(
                onPick = { emoji ->
                    open = false
                    onPick(emoji)
                },
                // The dropdown closes first: a bottom sheet under an open
                // dropdown is two dismissable layers over the same content.
                onMore = {
                    open = false
                    searching = true
                },
                // Bounded here rather than inside the picker: a dropdown has no
                // width of its own, so it needs one. A bottom sheet already has
                // the screen's.
                modifier = Modifier.widthIn(max = 220.dp),
            )
        }
    }
    if (searching) {
        EmojiPickerSheet(
            onPick = { token ->
                searching = false
                onPick(token)
            },
            onDismiss = { searching = false },
        )
    }
}

/**
 * The quick row: six emoji this member actually uses, then the way to all of
 * them. Shared by the feed's ＋ dropdown and the chat message sheet, so the same
 * faces mean the same thing in both.
 *
 * Six, at a real touch size, ordered by what was reached for last; the rule and its
 * seeding live in emoji/QuickReactionRules.kt.
 *
 * The tokens come from [LocalQuickReactions] and can include `:shortcode:`, so
 * they render through [EmojiToken] rather than as text — a custom emoji used
 * yesterday has to look like an emoji today, not like its own shortcode.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickEmojiPicker(
    onPick: (String) -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    star: StarSlot? = null,
) {
    val quick = LocalQuickReactions.current
    val stars = LocalGoldStars.current
    // Null when this surface offers no star, or the owner has stars off.
    val slot = star?.takeIf { stars.enabled }
    Column(modifier = modifier.padding(8.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // The gold star first and apart from the six: it is the one
            // reaction you have only a few of, so it never enters the recency
            // row and is never recorded as a habit.
            if (slot != null) {
                GoldStarSlot(given = slot.given, spent = stars.spent) { onPick(GOLD_STAR) }
            }
            quick.tokens.forEach { token ->
                // Recorded HERE rather than at each call site, so every surface
                // that shows this row teaches it — a reaction that does not feed
                // the recency rule is one the row will not offer next time.
                EmojiButton(onClick = { quick.onUsed(token); onPick(token) }) {
                    EmojiToken(token = token, size = QUICK_GLYPH)
                }
            }
            // The greyed neutral face: the signal that there are more emoji than
            // these, and the only way on a phone to reach a custom one or search
            // by name.
            EmojiButton(onClick = onMore) {
                Icon(
                    imageVector = Icons.Outlined.AddReaction,
                    contentDescription = "More emoji",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(QUICK_GLYPH),
                )
            }
        }
        // The hand, said out loud before anyone runs into the cap.
        val hand = stars.hand
        if (slot != null && hand != null) {
            Text(
                text = if (slot.given) "Tap 🌟 again to take your gold star back" else handLine(hand),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            )
        }
    }
}

/** Whether the quick row offers the gold star here: absent on your own words,
 *  and [given] when you already starred it (the slot then takes it back). */
@Immutable
data class StarSlot(val given: Boolean)

/** The star's slot: gold-edged when you have given one, dimmed when your hand
 *  is empty — taking back a star you gave always works. */
@Composable
private fun GoldStarSlot(given: Boolean, spent: Boolean, onClick: () -> Unit) {
    val enabled = given || !spent
    Box(
        modifier = Modifier
            .size(QUICK_SLOT)
            .clip(MaterialTheme.shapes.small)
            .then(if (given) Modifier.border(1.dp, StarGold, MaterialTheme.shapes.small) else Modifier)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clickable(enabled = enabled, onClickLabel = "Gold star", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
            EmojiToken(token = GOLD_STAR, size = QUICK_GLYPH)
        }
    }
}

/** One slot on the quick row, sized so a thumb can hit it. */
@Composable
private fun EmojiButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(QUICK_SLOT)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ProvideTextStyle(MaterialTheme.typography.headlineSmall) { content() }
    }
}

private val QUICK_SLOT = 48.dp
private val QUICK_GLYPH = 26.dp

// The gold-star track's colour on the web (#B8860B), so a star reads as the
// same object on both clients and on the badge it feeds.
internal val StarGold = Color(0xFFB8860B)
private const val STAR_TINT = 0.25f
private const val DISABLED_ALPHA = 0.4f
