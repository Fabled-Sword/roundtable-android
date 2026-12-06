package com.fabledsword.roundtable.ui.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.models.wire.NotificationItem
import com.fabledsword.roundtable.notifications.NotificationTarget
import com.fabledsword.roundtable.notifications.notificationDetail
import com.fabledsword.roundtable.notifications.notificationSummary
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.common.retryAction
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors
import com.fabledsword.roundtable.util.mediaUrl
import com.fabledsword.roundtable.util.relativeTime
import com.fabledsword.roundtable.ui.common.rememberNow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    // One callback for every destination rather than one per kind of place:
    // the list of places a notification can lead keeps growing, and a new one
    // should not mean another parameter here and another branch below.
    onOpen: (NotificationTarget) -> Unit,
    viewModel: NotificationsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text("Notifications") },
                navigationIcon = { BackButton(onBack) },
                actions = { TextButton(onClick = viewModel::markAllRead) { Text("Mark all read") } },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            val error = state.error
            when {
                state.loading && state.items.isEmpty() -> LoadingPlaceholder(PlaceholderLayout.ROWS)
                error != null && state.items.isEmpty() -> EmptyState(
                    icon = Icons.Outlined.CloudOff,
                    title = "Couldn't load notifications",
                    subtitle = error,
                    action = retryAction(viewModel::load),
                )
                state.items.isEmpty() -> EmptyState(
                    icon = Icons.Outlined.NotificationsNone,
                    title = "No notifications yet",
                    subtitle = "Mentions and replies will show up here.",
                )
                else -> NotificationsList(state, viewModel.baseUrl, viewModel::loadMore) { item ->
                    viewModel.open(item)?.let(onOpen)
                }
            }
        }
    }
}

@Composable
private fun NotificationsList(
    state: NotificationsUiState,
    baseUrl: String?,
    onLoadMore: () -> Unit,
    onOpen: (NotificationItem) -> Unit,
) {
    val listState = rememberLazyListState()
    val count = state.items.size
    val shouldLoadMore by remember(count) {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            count > 0 && last >= count - PREFETCH_DISTANCE
        }
    }
    LaunchedEffect(shouldLoadMore) { if (shouldLoadMore) onLoadMore() }
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        items(state.items, key = { it.id }) { item ->
            NotificationRow(item = item, baseUrl = baseUrl, onClick = { onOpen(item) })
            HorizontalDivider()
        }
        if (state.loadingMore) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(item: NotificationItem, baseUrl: String?, onClick: () -> Unit) {
    val now = rememberNow()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NotifAvatar(url = mediaUrl(baseUrl, item.actor?.avatarPath), mark = notificationMark(item))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = notificationSummary(item),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (item.read) FontWeight.Normal else FontWeight.SemiBold,
            )
            notificationDetail(item)?.let { detail ->
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val time = relativeTime(item.createdAt, now)
            if (time.isNotEmpty()) {
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!item.read) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

/**
 * What stands in the avatar's place when nobody did this to you: the badge's
 * own emoji, or a star for a level, so no row shows an empty circle.
 */
private fun notificationMark(item: NotificationItem): String? = when {
    item.actor != null -> null
    item.kind == "achievement" -> item.context?.badge?.icon?.takeIf { it.isNotBlank() } ?: "🏅"
    item.kind == "level_up" -> "⭐"
    else -> null
}

@Composable
private fun NotifAvatar(url: String?, mark: String?) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (mark != null) {
            Text(text = mark, fontSize = MARK_SIZE)
        } else if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

private const val PREFETCH_DISTANCE = 3
private val MARK_SIZE = 20.sp
