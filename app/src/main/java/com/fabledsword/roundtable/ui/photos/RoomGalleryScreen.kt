package com.fabledsword.roundtable.ui.photos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors

/**
 * A channel's own gallery — the other end of the same fact a profile sorts by.
 *
 * Every channel has one, main space included: one consistent rule rather than
 * a special case.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomGalleryScreen(
    onBack: () -> Unit,
    viewModel: RoomGalleryViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    var viewing by remember { mutableStateOf<Int?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text("Photos in ${viewModel.title}") },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        val content = Modifier
            .fillMaxSize()
            .padding(padding)
        when {
            state.loading && state.photos.isEmpty() -> Centered(content) { CircularProgressIndicator() }
            state.error != null && state.photos.isEmpty() -> Centered(content) {
                GalleryError(state.error, viewModel::retry)
            }
            state.photos.isEmpty() -> EmptyState(
                icon = Icons.Outlined.PhotoLibrary,
                title = "No pictures here yet",
                modifier = content,
                subtitle = "Photos shared in this channel collect here.",
            )
            else -> GalleryList(
                state = state,
                baseUrl = viewModel.baseUrl,
                onLoadMore = viewModel::loadMore,
                onOpen = { viewing = it },
                modifier = content,
            )
        }
    }
    viewing?.let { start ->
        PhotoViewer(
            photos = state.photos,
            startIndex = start,
            baseUrl = viewModel.baseUrl,
            ownerView = false,
            onClose = { viewing = null },
        )
    }
}

@Composable
private fun GalleryList(
    state: RoomGalleryUiState,
    baseUrl: String?,
    onLoadMore: () -> Unit,
    onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        photoGridRows(
            photos = state.photos,
            baseUrl = baseUrl,
            // Never the owner view: a channel gallery shows many people's
            // photos, and none of them are yours to manage from here.
            ownerView = false,
            onOpen = onOpen,
        )
        if (state.nextCursor != null) {
            item(key = "room-photos-more") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    TextButton(onClick = onLoadMore, enabled = !state.loading) {
                        Text(if (state.loading) "Loading…" else "Load more")
                    }
                }
            }
        }
    }
}

@Composable
private fun Centered(modifier: Modifier, content: @Composable () -> Unit) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun GalleryError(message: String, onRetry: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text = message, style = MaterialTheme.typography.bodyMedium)
        Button(shape = ButtonShape, onClick = onRetry) { Text("Retry") }
    }
}
