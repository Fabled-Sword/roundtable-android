package com.fabledsword.roundtable.ui.rules

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.shell.HeaderActions
import com.fabledsword.roundtable.ui.shell.RoundtableTopBar
import com.fabledsword.roundtable.models.wire.Rule
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.ui.theme.glassCardColors

/** The community rules, in order. Highlighted rules get an accent card. Opening
 *  this screen acknowledges the current version (see [RulesViewModel]). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesScreen(
    header: HeaderActions,
    viewModel: RulesViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    Scaffold(
        topBar = {
            // A drawer destination, so it wears the drawer's header. It kept a
            // back arrow long after it stopped being a pushed screen — it used
            // to live in the avatar menu, and moving it into the drawer never
            // revisited its top bar. Reaching it from the stream still pushes,
            // and system Back still returns there.
            RoundtableTopBar(title = "Community rules", actions = header)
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
                state.loading && state.rules.isEmpty() -> LoadingPlaceholder(PlaceholderLayout.DETAIL)
                error != null && state.rules.isEmpty() -> RulesError(error, viewModel::load)
                state.rules.isEmpty() -> EmptyState(
                    icon = Icons.Outlined.Gavel,
                    title = "No rules yet",
                    subtitle = "The community hasn't posted any rules.",
                )
                else -> RulesList(state.rules)
            }
        }
    }
}

@Composable
private fun RulesList(rules: List<Rule>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(rules, key = { _, rule -> rule.id }) { index, rule ->
            RuleCard(number = index + 1, rule = rule)
        }
    }
}

@Composable
private fun RuleCard(number: Int, rule: Rule) {
    // A highlighted rule is marked by its edge, not filled with the accent. The
    // fill turned the whole card green with green text on it — the accent as a
    // surface, which the design system keeps it off.
    val border = if (rule.highlighted) {
        BorderStroke(HIGHLIGHT_EDGE, MaterialTheme.colorScheme.primary)
    } else {
        CardDefaults.outlinedCardBorder()
    }
    OutlinedCard(colors = glassCardColors(), border = border, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "$number. ${rule.title}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (rule.body.isNotBlank()) {
                Text(text = rule.body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun RulesError(message: String, onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(24.dp),
    ) {
        Text(text = message, style = MaterialTheme.typography.bodyMedium)
        Button(shape = ButtonShape, onClick = onRetry) { Text("Retry") }
    }
}

private val HIGHLIGHT_EDGE = 2.dp
