package com.fabledsword.roundtable.ui.eventdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.EventDetail
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.common.ConfirmDialog
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.theme.glassCardColors
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors
import com.fabledsword.roundtable.util.eventWhenLabel
import com.fabledsword.roundtable.util.shiftedEnd

private val RSVP_OPTIONS = listOf(
    "going" to "Going",
    "maybe" to "Maybe",
    "declined" to "Can't",
)

/** One event: when/where/details, RSVP (Going / Maybe / Can't), and who's coming.
 *  Managing (edit / delete / skip) arrives with the create slice. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onDeleted: () -> Unit,
    viewModel: EventDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val event = state.event
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmSkip by remember { mutableStateOf(false) }
    // Reload on return so an edit made on the create form is reflected.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load() }
    Scaffold(
        topBar = {
            EventTopBar(
                event = event,
                canSkip = viewModel.occ != null && event?.recurrence != null,
                onBack = onBack,
                onEdit = { event?.let { onEdit(it.id) } },
                onDelete = { confirmDelete = true },
                onSkip = { confirmSkip = true },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.loading && event == null -> LoadingPlaceholder(PlaceholderLayout.DETAIL)
                state.forbidden -> Hint("This event is in a private group — you need an invite to see it.")
                event == null -> Hint("Event not found.")
                else -> EventBody(event = event, occ = viewModel.occ, onSetRsvp = viewModel::setRsvp)
            }
        }
    }
    ManageDialogs(
        confirmDelete = confirmDelete,
        confirmSkip = confirmSkip,
        onDelete = {
            viewModel.delete(onDeleted)
            confirmDelete = false
        },
        onSkip = {
            viewModel.skip(onDeleted)
            confirmSkip = false
        },
        onDismiss = {
            confirmDelete = false
            confirmSkip = false
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventTopBar(
    event: EventDetail?,
    canSkip: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSkip: () -> Unit,
) {
    TopAppBar(
        colors = roundtableTopBarColors(),
        title = { Text("Event") },
        navigationIcon = { BackButton(onBack) },
        actions = {
            if (event != null && event.canManage) {
                ManageMenu(canSkip = canSkip, onEdit = onEdit, onDelete = onDelete, onSkip = onSkip)
            }
        },
    )
}

@Composable
private fun ManageMenu(canSkip: Boolean, onEdit: () -> Unit, onDelete: () -> Unit, onSkip: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = "Manage")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Edit event") },
                onClick = {
                    open = false
                    onEdit()
                },
            )
            if (canSkip) {
                DropdownMenuItem(
                    text = { Text("Skip this date") },
                    onClick = {
                        open = false
                        onSkip()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("Delete event") },
                onClick = {
                    open = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun ManageDialogs(
    confirmDelete: Boolean,
    confirmSkip: Boolean,
    onDelete: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete event?",
            body = "This removes the event for everyone.",
            confirmLabel = "Delete",
            onConfirm = onDelete,
            onDismiss = onDismiss,
        )
    }
    if (confirmSkip) {
        ConfirmDialog(
            title = "Skip this date?",
            body = "Only this occurrence is cancelled; the rest of the series is unaffected.",
            confirmLabel = "Skip",
            onConfirm = onSkip,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun EventBody(event: EventDetail, occ: String?, onSetRsvp: (String) -> Unit) {
    val start = occ ?: event.startsAt
    val end = if (occ != null) shiftedEnd(event.startsAt, event.endsAt, occ) else event.endsAt
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        EventCard(
            event = event,
            whenLabel = eventWhenLabel(start, end, event.allDay),
            isOccurrence = occ != null && event.recurrence != null,
        )
        if (event.canParticipate) {
            RsvpRow(event = event, onSetRsvp = onSetRsvp)
        }
        AttendeesBlock(event = event)
    }
}

@Composable
private fun EventCard(event: EventDetail, whenLabel: String, isOccurrence: Boolean) {
    OutlinedCard(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = event.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(text = whenLabel, style = MaterialTheme.typography.bodyMedium)
            event.recurrenceSummary?.let { summary ->
                Caption("↻ $summary")
            }
            event.location?.takeIf { it.isNotBlank() }?.let { location ->
                Caption("📍 $location")
            }
            event.description?.takeIf { it.isNotBlank() }?.let { description ->
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (isOccurrence) {
                Caption("This is one occurrence of a repeating event.")
            }
        }
    }
}

@Composable
private fun RsvpRow(event: EventDetail, onSetRsvp: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        RSVP_OPTIONS.forEach { (value, label) ->
            FilterChip(
                selected = event.myResponse == value,
                onClick = { onSetRsvp(value) },
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun AttendeesBlock(event: EventDetail) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        RSVP_OPTIONS.forEach { (value, label) ->
            val (count, users) = bucket(event, value)
            val names = users.joinToString(", ") { it.displayName.ifBlank { "Someone" } }
            Caption(if (names.isBlank()) "$label ($count)" else "$label ($count) — $names")
        }
    }
}

private fun bucket(event: EventDetail, value: String): Pair<Int, List<Author>> = when (value) {
    "going" -> event.rsvpCounts.going to event.attendees.going
    "maybe" -> event.rsvpCounts.maybe to event.attendees.maybe
    else -> event.rsvpCounts.declined to event.attendees.declined
}

@Composable
private fun Caption(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(24.dp),
    )
}
