package com.fabledsword.roundtable.ui.chat

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/*
 * Drag a file onto a conversation to send it.
 *
 * Recorded as web-only ("a phone has no drag-and-drop from a filesystem") and
 * that is not true of this phone: Android has carried cross-app drag since 7,
 * and the places it actually happens — a foldable in split screen, a tablet
 * beside Files, a desktop-windowed session — are exactly the places somebody has
 * a file and a conversation open at once.
 *
 * A dropped file SENDS, rather than becoming a pending attachment. That is not a
 * shortcut, it is this app's existing rule: on a phone you pick a picture in
 * order to send it, and the composer's own image and file pickers already work
 * that way.
 */

/**
 * Wrap a conversation so a file dropped on it is attached.
 *
 * Wraps rather than taking a modifier because the affordance and the target are
 * one thing: a drop zone nothing tells you about is a feature only its author
 * can find, which is what the web's version had been for months.
 */
@Composable
internal fun AttachDropZone(
    onImage: (Uri) -> Unit,
    onFile: (Uri) -> Unit,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    var over by remember { mutableStateOf(false) }
    val target = remember(context, onImage, onFile) {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                over = false
                return deliver(context, event, onImage, onFile)
            }

            override fun onEntered(event: DragAndDropEvent) {
                over = true
            }

            override fun onExited(event: DragAndDropEvent) {
                over = false
            }

            // Fires when the drag ends anywhere, including a release over some
            // other app — without it the overlay outlives the gesture.
            override fun onEnded(event: DragAndDropEvent) {
                over = false
            }
        }
    }
    Box(
        modifier = Modifier.dragAndDropTarget(
            shouldStartDragAndDrop = DragAndDropEvent::carriesFile,
            target = target,
        ),
    ) {
        content()
        if (over) DropOverlay()
    }
}

/**
 * Hand each dropped URI to the right sender, and take the grant that makes them
 * readable.
 *
 * A URI dragged out of another app is unreadable to us until this activity is
 * granted access, and the grant can only be asked for from inside the drop —
 * afterwards the event is gone and every read throws. It is deliberately NOT
 * released here: the senders copy the bytes on a coroutine (PendingUploads.keep),
 * so releasing on the way out of this function would revoke the permission
 * before the copy that needs it. The grant dies with the activity, which is
 * already the lifetime the queued send assumes.
 */
private fun deliver(
    context: Context,
    event: DragAndDropEvent,
    onImage: (Uri) -> Unit,
    onFile: (Uri) -> Unit,
): Boolean {
    val drag = event.toAndroidDragEvent()
    val activity = context.activity()
    val clip = drag.clipData
    if (activity == null || clip == null) return false
    activity.requestDragAndDropPermissions(drag)
    val uris = (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
    uris.forEach { uri ->
        // The provider's word on what this is, not the file name's — a drag
        // carries no name until it is read, and a picture sent as an attachment
        // card instead of a picture is the wrong thing arriving in the room.
        if (context.contentResolver.getType(uri)?.startsWith("image/") == true) {
            onImage(uri)
        } else {
            onFile(uri)
        }
    }
    return uris.isNotEmpty()
}

/**
 * Whether a drag is carrying something attachable.
 *
 * Text dragged from another app is a drag too, and lighting up "Drop to attach"
 * over a dragged sentence promises something this cannot do with it.
 */
private fun DragAndDropEvent.carriesFile(): Boolean {
    val description = toAndroidDragEvent().clipDescription ?: return false
    return (0 until description.mimeTypeCount)
        .any { !description.getMimeType(it).startsWith("text/") }
}

/** The activity behind a composition's context, through however many wrappers. */
private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

@Composable
private fun BoxScope.DropOverlay() {
    Box(
        modifier = Modifier
            .matchParentSize()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = OVERLAY_ALPHA))
            .border(OVERLAY_BORDER, MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Drop to attach",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private const val OVERLAY_ALPHA = 0.85f
private val OVERLAY_BORDER = 2.dp
