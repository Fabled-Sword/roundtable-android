package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

/**
 * Bold / italic / strike / code / spoiler, offered while text is selected.
 *
 * It inserts the same delimiters somebody could type — `**like this**` — rather
 * than carrying formatting state of its own. That is the whole reason the text
 * convention was chosen over a rich editor: there is ONE path from what is in
 * the field to the marks the server stores (see util/MarkedRun.kt), and this
 * row is a way of typing into it for people who never learned the shorthand.
 *
 * Shown only with a selection, because every one of these wraps something. With
 * a collapsed caret they would have nothing to act on, and a row of buttons that
 * quietly do nothing is worse than a row that isn't there.
 *
 * A row above the field rather than items in the text-selection popup: Compose's
 * `LocalTextToolbar` takes only copy/paste/cut/selectAll callbacks, so custom
 * entries mean drawing and positioning a popup by hand, screen edges included.
 */
@Composable
internal fun FormattingRow(
    field: TextFieldValue,
    onFieldChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (field.selection.collapsed) return
    Row(
        // Scrollable because a narrow phone in a landscape split should drop
        // the last button off the edge rather than crush all five.
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        MarkButton("B", FontWeight.Bold, null, null) { onFieldChange(field.wrappedIn("**")) }
        MarkButton("I", null, FontStyle.Italic, null) { onFieldChange(field.wrappedIn("*")) }
        MarkButton("S", null, null, TextDecoration.LineThrough) { onFieldChange(field.wrappedIn("~~")) }
        MarkButton("Code", null, null, null) { onFieldChange(field.wrappedIn("`")) }
        MarkButton("Spoiler", null, null, null) { onFieldChange(field.wrappedIn("||")) }
    }
}

/** Each button wears what it does, so the row needs no legend. */
@Composable
private fun MarkButton(
    label: String,
    weight: FontWeight?,
    style: FontStyle?,
    decoration: TextDecoration?,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, contentPadding = PADDING) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = weight,
            fontStyle = style,
            textDecoration = decoration,
        )
    }
}

/**
 * The selection, wrapped in [token], with the selection kept on the same words.
 *
 * Keeping it selected is what makes the row usable more than once: `**bold**`
 * and then Spoiler over the same phrase gives `||**bold**||`. Losing the
 * selection after each tap would mean re-selecting to combine two marks.
 */
private fun TextFieldValue.wrappedIn(token: String): TextFieldValue {
    val start = selection.min
    val end = selection.max
    val wrapped = text.substring(0, start) + token + text.substring(start, end) + token + text.substring(end)
    return TextFieldValue(wrapped, TextRange(start + token.length, end + token.length))
}

private val PADDING = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
