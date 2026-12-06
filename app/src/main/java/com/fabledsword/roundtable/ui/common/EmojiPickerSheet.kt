package com.fabledsword.roundtable.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabledsword.roundtable.emoji.searchCustom

/**
 * Every emoji this instance can offer, searchable — reached from the greyed
 * face at the end of the quick row.
 *
 * The phone had no such surface at all: it could RENDER a custom emoji anywhere
 * text appears, but there was no way to pick one, and no way past the handful of
 * hardcoded faces. Three sections, in the order they are
 * useful:
 *
 * * **Recent** — what this member actually reaches for, and the reason most
 *   visits end on the first row. Hidden once they type, because a search is a
 *   statement that the answer is not one of these.
 * * **Custom** — this server's own. Listed in full when nobody has typed:
 *   they are the only emoji here that belong to this community, and a member
 *   cannot search for a name they have never seen.
 * * **Emoji** — the standard set, curated until there is a query.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmojiPickerSheet(
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    viewModel: EmojiPickerViewModel = hiltViewModel(),
) {
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val registry = LocalEmojiRegistry.current
    val custom = searchCustom(registry.values, viewModel.query)
    // Picking records the use, so the quick row learns from the picker too —
    // otherwise the one place a member goes to find an unusual emoji would be
    // the one place that never makes it easier to find again.
    val pick: (String) -> Unit = { token ->
        viewModel.record(token)
        onPick(token)
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        OutlinedTextField(
            value = viewModel.query,
            onValueChange = viewModel::onQueryChange,
            singleLine = true,
            label = { Text("Search emoji") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = CELL),
            modifier = Modifier
                .navigationBarsPadding()
                .heightIn(max = GRID_MAX)
                .padding(horizontal = 12.dp),
        ) {
            if (viewModel.query.isBlank() && recent.isNotEmpty()) {
                section("Recent")
                items(recent) { token -> EmojiCell(token, onClick = { pick(token) }) }
            }
            if (custom.isNotEmpty()) {
                section("Custom")
                items(custom, key = { it.id }) { emoji ->
                    EmojiCell(":${emoji.shortcode}:", onClick = { pick(":${emoji.shortcode}:") })
                }
            }
            section(if (viewModel.query.isBlank()) "Emoji" else "Results")
            items(viewModel.glyphs) { glyph -> EmojiCell(glyph, onClick = { pick(glyph) }) }
            if (viewModel.glyphs.isEmpty() && custom.isEmpty()) {
                section(if (viewModel.loading) "Loading…" else "Nothing matches that.")
            }
        }
    }
}

/** A full-width label above a run of cells. */
private fun LazyGridScope.section(label: String) {
    item(span = { GridItemSpan(maxLineSpan) }) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp),
        )
    }
}

/** One emoji, at a size a thumb can actually hit. */
@Composable
private fun EmojiCell(token: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(CELL)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // The style carries the size for a UNICODE glyph — EmojiToken draws
        // those as text and only sizes the custom images itself, so setting one
        // without the other gives a grid of big pictures and tiny faces.
        ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
            EmojiToken(token = token, size = GLYPH)
        }
    }
}

private val CELL = 48.dp
private val GLYPH = 28.dp
private val GRID_MAX = 320.dp
