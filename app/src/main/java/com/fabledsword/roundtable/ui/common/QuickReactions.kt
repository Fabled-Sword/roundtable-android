package com.fabledsword.roundtable.ui.common

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import com.fabledsword.roundtable.emoji.DEFAULT_QUICK
import com.fabledsword.roundtable.feed.GoldStars

/**
 * The six emoji on the quick row, and how to tell the app one was used.
 *
 * A composition local for the same reason [LocalEmojiRegistry] is one: the quick
 * row appears in a message sheet, in the feed's ＋ dropdown, and anywhere else a
 * reaction can be started — all of them several composables deep, and none of
 * them owning the store. Threading a list and a callback through every one would
 * be worse than the drift it prevents.
 *
 * Defaults to the seeded row with a no-op recorder, so a preview or a test tree
 * that never provides it still draws something sensible.
 */
@Immutable
class QuickReactions(
    val tokens: List<String>,
    val onUsed: (String) -> Unit,
)

val LocalQuickReactions = compositionLocalOf { QuickReactions(DEFAULT_QUICK) {} }

/** Whether gold stars are on here, and your hand — read wherever a reaction can
 *  start or a chip is drawn. Defaults to off, so a tree that never provides it
 *  shows no star anywhere rather than a slot that would be refused. */
val LocalGoldStars = compositionLocalOf { GoldStars() }
