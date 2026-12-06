package com.fabledsword.roundtable.ui.feed

import androidx.compose.runtime.Composable
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.ui.common.TextInputDialog
import com.fabledsword.roundtable.ui.promote.TITLE_MAX
import com.fabledsword.roundtable.util.htmlToPlainText

/**
 * Retitle your own promotion. The title is the only part the promoter wrote —
 * the transcript is fixed in the room — so this is a rename, not an edit.
 *
 * Lifted out of FeedScreen when the permalink grew the same overflow menu. Two
 * screens offering "Rename" from one dropdown had to mean one dialog; a second
 * copy would be a second place for the title cap and the seeding rule to drift.
 */
@Composable
internal fun RenameDialog(post: Post?, onConfirm: (Post, String) -> Unit, onDismiss: () -> Unit) {
    if (post == null) return
    TextInputDialog(
        title = "Rename",
        label = "Title",
        // Seeded from the rendered title rather than the doc: it is one
        // paragraph of text either way, and this needs no editor.
        initial = htmlToPlainText(post.bodyHtml),
        confirmLabel = "Save",
        maxLength = TITLE_MAX,
        onConfirm = {
            onConfirm(post, it)
            onDismiss()
        },
        onDismiss = onDismiss,
    )
}
