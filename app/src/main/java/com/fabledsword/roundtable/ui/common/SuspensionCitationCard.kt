package com.fabledsword.roundtable.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.SuspensionCitation
import com.fabledsword.roundtable.ui.theme.glassCardColors
import com.fabledsword.roundtable.util.htmlToAnnotatedString

/*
 * What a suspension answers, drawn the same way for everybody who reads it.
 *
 * Three readers, one shape: the moderator reviewing another moderator's work,
 * the appeal reviewer weighing both halves at once, and the suspended member
 * trying to understand which of their own words this was about. Writing it once
 * is what keeps the third reader's version from quietly becoming the thin one.
 */

/**
 * The cited report, or a plain sentence saying none was cited.
 *
 * [emptyLabel] is a first-class case, not a fallback. An uncited suspension is
 * allowed, and the absence being STATED is the audit property: a suspension
 * without a reason is obvious.
 * Each surface words it for its own reader, which is why it is a parameter.
 */
@Composable
internal fun SuspensionCitationCard(
    cited: SuspensionCitation?,
    emptyLabel: String,
    modifier: Modifier = Modifier,
) {
    if (cited == null) {
        Text(
            text = emptyLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
        return
    }
    Card(colors = glassCardColors(), modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CitationHeading(cited)
            CitationWords(cited)
        }
    }
}

/** The category, and the community's own words for the standard broken. The
 *  rule title is the most useful sentence in the whole citation. */
@Composable
private fun CitationHeading(cited: SuspensionCitation) {
    Text(
        text = "Reported for " + cited.category.replace('_', ' '),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
    )
    cited.rule?.let { rule ->
        Text(
            text = "Rule cited: ${rule.title}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * The content itself.
 *
 * A missing excerpt and a removed one are different facts and are said
 * differently — a moderator may well have taken the message down before
 * suspending its author, and "we removed what you said" still explains
 * something where a blank space does not.
 */
@Composable
private fun CitationWords(cited: SuspensionCitation) {
    if (cited.removed) {
        Text(
            text = "This content has been removed.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val linkColor = MaterialTheme.colorScheme.primary
    cited.excerpt?.takeIf { it.isNotBlank() }?.let { html ->
        EmojiText(
            text = htmlToAnnotatedString(html, linkColor),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = QUOTED_LINES,
        )
    }
}

/** Enough to recognise what this was about without the card swallowing the
 *  screen. The message itself is still the place to read it all. */
private const val QUOTED_LINES = 8
