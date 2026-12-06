package com.fabledsword.roundtable.ui.moderation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.ui.shell.HeaderActions
import com.fabledsword.roundtable.ui.shell.RoundtableTopBar

/**
 * The moderator's three queues, behind one destination.
 *
 * Without it the phone could only ever FILE a report, never answer one. A
 * moderator away from a desk could do nothing.
 *
 * **Only the tabs the viewer can actually use are drawn**, because the three are
 * gated separately — reports on `moderate_content`, appeals on `moderate_users`,
 * handle changes on being an admin. A delegated moderator with one capability
 * gets one tab and no sign of the others. That follows the walkthrough's
 * standing principle: a surface shows what the viewer can act on,
 * and a control that reaches nothing does not belong on it.
 *
 * A tab row rather than three drawer entries: they are one job, and a drawer
 * listing "Reports / Appeals / Handles" would put three rarely-used rows in
 * front of everybody who cannot open any of them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModerationScreen(header: HeaderActions) {
    // Each queue's own view model answers whether its capability is held. Read
    // here so the tab row can be built from the answer rather than drawing a tab
    // that immediately says "not for you".
    val reports: ReportsViewModel = hiltViewModel()
    val appeals: AppealsViewModel = hiltViewModel()
    val handles: HandleRequestsViewModel = hiltViewModel()
    val tabs = remember(reports.allowed, appeals.allowed, handles.allowed) {
        buildList {
            if (reports.allowed) add(ModerationTab.REPORTS)
            if (appeals.allowed) add(ModerationTab.APPEALS)
            if (handles.allowed) add(ModerationTab.HANDLES)
        }
    }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val index = selected.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    Scaffold(
        topBar = {
            // A drawer destination like the others, so it wears the menu
            // button, not a back arrow — opening it from the drawer replaced
            // the screen you were on, so "back" had nowhere honest to go.
            RoundtableTopBar(title = "Moderation", actions = header)
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // One tab is not a choice, so it isn't drawn as one.
            if (tabs.size > 1) {
                TabRow(selectedTabIndex = index) {
                    tabs.forEachIndexed { i, tab ->
                        // Only the open tab wears the accent; the others are
                        // plain labels. TabRow's default tints every tab.
                        Tab(
                            selected = i == index,
                            onClick = { selected = i },
                            text = { Text(tab.label) },
                            selectedContentColor = MaterialTheme.colorScheme.primary,
                            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            when (tabs.getOrNull(index)) {
                ModerationTab.REPORTS -> ReportsQueue(reports)
                ModerationTab.APPEALS -> AppealsQueue(appeals)
                ModerationTab.HANDLES -> HandleRequestsQueue(handles)
                // Unreachable from the drawer, which only offers this
                // destination to somebody holding one of the three — but a
                // capability can be revoked while the screen is open.
                null -> QueueForbidden("anything here")
            }
        }
    }
}

private enum class ModerationTab(val label: String) {
    REPORTS("Reports"),
    APPEALS("Appeals"),
    HANDLES("Handles"),
}
