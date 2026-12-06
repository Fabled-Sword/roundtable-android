package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.chat.firstUnreadId
import com.fabledsword.roundtable.models.wire.ChatMessage

/*
 * The "New" line: where it is drawn, and where the room lands because of it.
 *
 * Its own file because ChatRoomScreen.kt sits at detekt's eleven functions and
 * MessageList is at its sixty lines — both of which this feature would have
 * pushed over. The split is honest either way: the screen is the frame, this is
 * one mark drawn inside it and the scrolling that mark implies.
 */

/** The rule across the transcript. */
@Composable
fun UnreadDivider(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
        Text(
            text = "New",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
    }
}

/**
 * Put the room where it should open, and hand back the message the line goes above.
 *
 * Three landings, in priority order:
 *
 * 1. **A named message** ([targetId]) — a notification link. Following "Alice
 *    mentioned you" is asking for that message, so it beats the unread line. It
 *    may be older than the first page; [locate] fetches down to it in one
 *    request and says where it landed, or -1 when it is beyond reach.
 * 2. **The unread line** — first load with unread lands ON it rather than past
 *    it. The complaint being fixed is that the rail said forty unread and the
 *    room dropped you below all forty.
 * 3. **The newest message** — nothing missed, or afterwards. Following new
 *    arrivals happens only from the tail: otherwise the first thing anyone says
 *    drags the reader off the line, or out of history they scrolled back into.
 *
 * [messages] is newest-first, which is also the order the list renders reversed,
 * so index 0 is the newest and the item to land on is the first index matching.
 */
@Composable
@Suppress("LongParameterList")
fun rememberRoomLanding(
    listState: LazyListState,
    messages: List<ChatMessage>,
    unreadAt: String?,
    selfId: String?,
    targetId: String?,
    locate: suspend (String) -> Int,
): String? {
    val unreadId = remember(messages, unreadAt) { firstUnreadId(messages, unreadAt, selfId) }
    var landed by rememberSaveable { mutableStateOf(false) }
    val ready = messages.isNotEmpty()
    // Once: `locate` finds the target in one request, so there is no history
    // arriving a page at a time to watch for.
    LaunchedEffect(ready, targetId) {
        if (ready && !landed) {
            landed = true
            val target = targetId?.let { locate(it) } ?: -1
            val unread = messages.indexOfFirst { it.id == unreadId }
            listState.scrollToLoaded(if (target >= 0) target else unread.coerceAtLeast(0), animate = false)
        }
    }
    // Follow new arrivals, but only for someone already reading at the tail —
    // otherwise the first thing anyone says drags the reader off the unread line
    // or out of history they deliberately scrolled back into.
    LaunchedEffect(messages) {
        if (landed && listState.firstVisibleItemIndex <= TAIL_SLACK) listState.animateScrollToItem(0)
    }
    return unreadId
}

/**
 * How many messages have arrived since the reader scrolled away from the end —
 * or null while they are still at it, which is the signal to offer nothing.
 *
 * The transcript stops following the conversation once someone scrolls back (see
 * above), and this is the other half of that bargain: without it a reader has no
 * route home but dragging, and no sign anything happened while they were away.
 *
 * Counted from an ANCHOR, never from a remembered list size. This list grows at
 * both ends — loading history appends older messages to it — so a size delta
 * would announce a page of new messages for reading backwards. Zero is a real
 * answer: you are away from the end and nothing has been said, which is a way
 * back rather than news.
 *
 * [messages] is newest-first, so the anchor's index IS the number of messages
 * that have landed on top of it.
 */
@Composable
internal fun rememberMissedCount(listState: LazyListState, messages: List<ChatMessage>): Int? {
    val atTail by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex <= TAIL_SLACK }
    }
    var anchor by remember { mutableStateOf<String?>(null) }
    // Leaving fixes the horizon; arriving clears it, so scrolling off again
    // starts counting from where the reader actually is.
    LaunchedEffect(atTail) { anchor = if (atTail) null else messages.firstOrNull()?.id }
    return if (atTail) null else countNewerThan(messages, anchor)
}

/**
 * How many of [messages] sit on top of [anchorId] — the count itself, apart from
 * the composition that watches for it.
 *
 * No anchor, or one that has fallen out of the window, counts nothing rather
 * than everything: a number the reader would believe is worse than none.
 */
internal fun countNewerThan(messages: List<ChatMessage>, anchorId: String?): Int =
    anchorId?.let { id -> messages.indexOfFirst { it.id == id }.coerceAtLeast(0) } ?: 0

// How close to the newest message still counts as being at the end of the
// conversation, in items. One definition, because "follow along" and "you are
// not missing anything" have to mean the same thing or the transcript follows
// arrivals while still offering a way down to them.
private const val TAIL_SLACK = 2
