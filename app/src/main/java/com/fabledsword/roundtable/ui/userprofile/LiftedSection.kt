package com.fabledsword.roundtable.ui.userprofile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.ui.common.Muted
import com.fabledsword.roundtable.ui.feed.PostBody

/**
 * What the community kept of what somebody said.
 *
 * The profile is the browsable home for a member's contribution, and a post is
 * a promotion of a stretch of conversation — something done TO you, usually by
 * somebody else, rather than something you authored.
 *
 * So the heading does the work the data cannot. "What the community kept" is
 * passive on purpose: it credits the lifting to the people who did it while
 * still being about this member. "What they pebbled" would be a claim nothing
 * in the database supports.
 *
 * Rows go somewhere, same as shared ground — a kept conversation you cannot
 * open is a list of disappointments.
 */
@Composable
internal fun LiftedSection(
    posts: List<Post>,
    loading: Boolean,
    isSelf: Boolean,
    onOpenPost: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = "What the community kept",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
        )
        when {
            loading -> Muted("Looking…")
            // The empty case is ORDINARY and has to read that way. Plenty of
            // members talk every day in channels nobody promotes, and this is
            // silent for all of them — a true fact about what has been lifted,
            // not a verdict on the person. So it names what the section IS
            // rather than reporting a count of zero, which reads as a
            // scoreboard.
            posts.isEmpty() && isSelf -> Muted(
                "Nothing of yours has been lifted into the stream yet. It happens when " +
                    "somebody promotes a conversation you were part of.",
            )
            posts.isEmpty() -> Muted(
                "None of their conversations have been lifted into the stream yet.",
            )
            else -> {
                Muted(
                    if (isSelf) {
                        "Conversations you were part of that somebody lifted into the stream."
                    } else {
                        "Conversations they were part of that somebody lifted into the stream."
                    },
                )
                posts.forEach { post -> LiftedRow(post = post, onOpen = { onOpenPost(post.id) }) }
            }
        }
    }
}

/**
 * One kept conversation: its title, and where it came from.
 *
 * Deliberately NOT the feed's PostCard, which the web's equivalent does reuse.
 * That card wants a full PostCardActions — reactions, overflow, moderation —
 * and three of them would swamp a phone-width profile with controls belonging
 * to a screen the reader is not on. This is a pointer; PostDetailScreen is
 * where the conversation is.
 */
@Composable
private fun LiftedRow(post: Post, onOpen: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // The post's body IS its title — the substance is the transcript — so
        // the feed's renderer is exactly right here and carries the emoji and
        // link handling with it.
        PostBody(html = post.bodyHtml)
        post.promotion?.let { promotion ->
            Muted(
                listOfNotNull(
                    promotion.roomLabel.takeIf { it.isNotBlank() },
                    post.group?.name,
                ).joinToString(" · "),
            )
        }
    }
}
