package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Going to a message, and getting back from it.
 *
 * A jump takes you somewhere you did not scroll to. Without a way back the only
 * route home is to scroll until the conversation looks familiar again, which in
 * a busy room it never quite does — so every jump records where it came from.
 *
 * The return address is an INDEX, which is safe here only because the transcript
 * is newest-first and loading history APPENDS to it: index 0 is always the
 * latest message, and nothing already on screen shifts when older pages arrive.
 * (In a bottom-up list it would have to be an id.)
 */
@Stable
internal class MessageJumpState(
    private val scope: CoroutineScope,
    private val listState: LazyListState,
    private val locate: suspend (String) -> Int,
) {
    /** Where to go back to, or null when there is nowhere worth returning. */
    var returnTo by mutableStateOf<Int?>(null)
        private set

    /** What to say when a jump can't be made. Said out loud rather than by doing
     *  nothing: silence reads as a broken tap target. */
    var note by mutableStateOf<String?>(null)
        private set

    fun jump(messageId: String) {
        scope.launch {
            val from = listState.firstVisibleItemIndex
            val index = locate(messageId)
            if (index < 0) {
                note = "That message is further back than a jump reaches."
            } else {
                listState.scrollToLoaded(index)
                // Not offered when you were already looking at it — a way back
                // to where you still are is a button that does nothing.
                returnTo = from.takeIf { it != index }
            }
        }
    }

    fun goBack() {
        val index = returnTo ?: return
        returnTo = null
        scope.launch { listState.animateScrollToItem(index) }
    }

    /** Back to the newest message. Index 0 because the transcript is newest-first. */
    fun goToLatest() {
        scope.launch { listState.animateScrollToItem(0) }
    }

    fun clearNote() {
        note = null
    }
}

@Composable
internal fun rememberMessageJump(
    listState: LazyListState,
    locate: suspend (String) -> Int,
): MessageJumpState {
    val scope = rememberCoroutineScope()
    return remember(listState) { MessageJumpState(scope, listState, locate) }
}

/**
 * The way back, the way down, and the reason there isn't one — floated over the
 * transcript near the bottom, where a thumb already is.
 *
 * One slot, so the three take turns rather than stack. A refused jump speaks
 * first because it is answering something the reader just did; the way back
 * beats the way down because it is a promise about a trip they chose to take.
 *
 * [missed] is null while the reader is at the end of the conversation, and
 * otherwise how many messages have landed since they left it — 0 meaning
 * nothing has, which still leaves them a way home.
 */
@Composable
internal fun BoxScope.MessageJumpOverlay(jump: MessageJumpState, missed: Int? = null) {
    val note = jump.note
    LaunchedEffect(note) {
        if (note != null) {
            delay(NOTE_MILLIS)
            jump.clearNote()
        }
    }
    Box(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)) {
        if (note != null) {
            JumpPill {
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        } else if (jump.returnTo != null) {
            JumpPill {
                TextButton(onClick = jump::goBack) {
                    Text("Back to where you were")
                }
            }
        } else if (missed != null) {
            JumpPill {
                TextButton(onClick = jump::goToLatest) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                    Text(missedLabel(missed))
                }
            }
        }
    }
}

/** The one shape all three wear, so a third of them didn't become a third
 *  elevation and a third corner radius. */
@Composable
private fun JumpPill(content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        tonalElevation = 3.dp,
        content = content,
    )
}

/** "3 new messages", or the plain way down when nothing has been said. */
private fun missedLabel(missed: Int): String = when (missed) {
    0 -> "Jump to latest"
    1 -> "1 new message"
    else -> "$missed new messages"
}

private const val NOTE_MILLIS = 4000L

/**
 * Scroll to [index], waiting for the list to actually hold it.
 *
 * Finding a message can LOAD it, and what was loaded is not in the LazyColumn
 * until the next composition. Scrolling before that clamps to the end of what is
 * there — which does not fail, it just quietly lands somewhere else, and reads
 * as the jump going to the wrong message.
 *
 * The wait always ends: the index came from the same state that feeds this list,
 * so the count reaches it on the next frame. Cancelled with the composable if
 * the reader leaves first.
 */
internal suspend fun LazyListState.scrollToLoaded(index: Int, animate: Boolean = true) {
    snapshotFlow { layoutInfo.totalItemsCount }.first { it > index }
    if (animate) animateScrollToItem(index) else scrollToItem(index)
}
