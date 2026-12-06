package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/*
 * The marks a room row wears, and what each one is for.
 *
 * Split out of RoomListPane.kt, which was at detekt's eleven functions — but the
 * line is one worth drawing anyway. Two of these are about what you MISSED and
 * are deliberately ranked against each other; the third is about what is happening right now and is ranked against
 * nothing, because it is a different question.
 *
 *   pip     something happened here
 *   badge   somebody addressed you, and only then
 *   voice   people are talking in here at this moment
 */

/** "Something happened here", with no opinion about how much.
 *
 *  Always laid out and only sometimes painted, so a row's contents sit in the
 *  same place whether or not it has news — otherwise the whole column of names
 *  would shift sideways as messages arrive. */
@Composable
internal fun UnreadPip(show: Boolean) {
    Box(
        modifier = Modifier
            .width(PIP_WIDTH)
            .height(PIP_HEIGHT)
            .then(
                if (show) {
                    Modifier
                        .clip(RoundedCornerShape(PIP_WIDTH))
                        .background(MaterialTheme.colorScheme.onSurface)
                } else {
                    Modifier
                },
            ),
    )
}

/** One badge shape, so a channel's count and its space's total read as the same
 *  kind of fact rather than two conventions in one list. */
@Composable
internal fun UnreadBadge(count: Int) {
    Badge { Text(if (count > MAX_BADGE_COUNT) "99+" else "$count") }
}

/**
 * People are in this room's call, right now.
 *
 * Not part of the unread ranking and not competing with it: those marks say what
 * you have missed and will still be true in an hour, while a call is the one
 * thing in this list that stops being true if you wait. It is drawn even for a
 * silenced room — muting a room is asking not to be interrupted by it, not
 * asking to be misled about it.
 *
 * The accent, which is this app's "live" colour, and never the badge's filled
 * shape: a filled pill already means somebody addressed YOU, and a call is
 * addressed to nobody in particular.
 */
@Composable
internal fun LiveVoiceMark(count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Outlined.Headphones,
            contentDescription = if (count == 1) "1 person in voice" else "$count people in voice",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(MARK_GLYPH),
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * Everything a row wears on its right-hand end, in the one order that ranks
 * them: what is live, whether you asked for quiet, and — only for the rare
 * case — how many messages named you.
 *
 * Together rather than inline in the row, so the ranking is decided in one
 * place and reads as a decision instead of as the order somebody happened to
 * write three `if`s in.
 */
@Composable
internal fun RowScope.RoomRowMarks(inVoice: Int, silenced: Boolean, mentions: Int) {
    if (inVoice > 0) LiveVoiceMark(inVoice)
    if (silenced) Text(text = "🔇", style = MaterialTheme.typography.labelMedium)
    // A number ONLY for the rare thing — somebody addressed you. Everything else
    // is the pip, because nobody decides anything differently between 10 unread
    // and 41.
    if (mentions > 0) UnreadBadge(mentions)
}

private val PIP_WIDTH = 3.dp
private val PIP_HEIGHT = 20.dp
private val MARK_GLYPH = 20.dp
private const val MAX_BADGE_COUNT = 99
