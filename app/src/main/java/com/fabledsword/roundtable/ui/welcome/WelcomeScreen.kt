package com.fabledsword.roundtable.ui.welcome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.models.wire.Disclosure
import com.fabledsword.roundtable.models.wire.DisclosureSection
import com.fabledsword.roundtable.models.wire.DisclosureSection.Companion.TONE_CAVEAT
import com.fabledsword.roundtable.models.wire.DisclosureSection.Companion.TONE_THESIS
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.shell.HeaderActions
import com.fabledsword.roundtable.ui.shell.RoundtableTopBar
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.ui.theme.PageBackground
import com.fabledsword.roundtable.ui.theme.glassCardColors

/**
 * What happens to what you post — the permanent page, reachable from the drawer.
 *
 * Every string on screen comes from the server and is drawn as TEXT. This app
 * writes none of the copy: it and the web client would otherwise hold two
 * independently-worded accounts of what the server does to a member's things,
 * and a privacy claim that has drifted from the code is worse than none.
 *
 * Opening this counts as reading it, the same way [com.fabledsword.roundtable.ui.rules.RulesScreen]
 * acks the rules — so somebody who came here deliberately is not then
 * interrupted by the takeover for the page they just finished.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WelcomeScreen(
    header: HeaderActions,
    viewModel: WelcomeViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    val welcome = state.welcome
    Scaffold(
        topBar = { RoundtableTopBar(title = "Your things", actions = header) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            val error = state.error
            when {
                state.loading && welcome == null -> LoadingPlaceholder(PlaceholderLayout.DETAIL)
                error != null && welcome == null -> WelcomeError(error, viewModel::load)
                welcome != null -> {
                    // Coming here deliberately IS reading it, so the takeover
                    // does not then interrupt somebody who has just finished the
                    // page it would show. In an effect rather than inline: a
                    // write during composition runs again on every recomposition.
                    LaunchedEffect(welcome.needsAck) {
                        if (welcome.needsAck) viewModel.acknowledge()
                    }
                    DisclosureBody(
                        disclosure = welcome.disclosure,
                        intro = welcome.intro,
                        onDismiss = null,
                    )
                }
            }
        }
    }
}

/**
 * The first-run takeover, mounted once by the app shell.
 *
 * A full-bleed dialog rather than an AlertDialog: this is a page, not a prompt.
 * An alert would either scroll the copy inside a cramped box or tempt whoever
 * wrote it to trim it down to something dismissible — and the part that would go
 * is the part that takes things back, which is the part the page exists for.
 *
 * Renders nothing at all unless the SERVER says this member is behind.
 */
@Composable
fun WelcomeGate(viewModel: WelcomeViewModel = hiltViewModel()) {
    val welcome = viewModel.state.welcome ?: return
    if (!welcome.needsAck) return
    // A Dialog, not a Surface in the layout: the shell calls this as a sibling
    // of the navigation drawer, and a full-size node there would be placed by
    // whatever container happens to host the shell rather than over it. A
    // dialog is a window, so it covers the app wherever it is mounted — the
    // same reason the update prompt is one.
    Dialog(
        // Neither exit acknowledges anything, so neither is offered. "Got it"
        // is the only way out, because dismissing this by tapping beside it
        // would record consent nobody gave.
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        // A dialog is a window of its own and starts blank, so it draws the
        // page and its light itself; the cards on it are glass like everywhere else.
        PageBackground {
            Surface(
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.fillMaxSize(),
            ) {
                DisclosureBody(
                    disclosure = welcome.disclosure,
                    intro = welcome.intro,
                    onDismiss = viewModel::acknowledge,
                )
            }
        }
    }
}

/**
 * One renderer for the whole page, takeover and permanent page alike.
 *
 * The loop is deliberately generic: a section added server-side needs no change
 * here, which is the only way one text stays true of two clients at once. It
 * switches on `tone` — what a section IS — because the server sends meaning and
 * not styling.
 */
@Composable
private fun DisclosureBody(
    disclosure: Disclosure,
    intro: String?,
    onDismiss: (() -> Unit)?,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = disclosure.title, style = MaterialTheme.typography.headlineSmall)
                Text(text = disclosure.lede, style = MaterialTheme.typography.bodyMedium)
            }
        }
        disclosure.sections.forEach { section ->
            item(key = "section-${section.key}") { SectionBlock(section) }
            // The operator's own words, under the thesis and above the
            // specifics. Placed by key rather than by index so reordering the
            // sections server-side cannot slide it under a heading where it
            // reads as a caption for something the operator did not write.
            if (section.key == INTRO_AFTER && !intro.isNullOrBlank()) {
                item(key = "intro") { IntroCard(intro) }
            }
            items(section.items, key = { "${section.key}-${it.title}" }) { entry ->
                ItemCard(title = entry.title, body = entry.body, tone = section.tone)
            }
        }
        item {
            if (onDismiss != null) {
                Button(shape = ButtonShape, onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Got it") }
            } else {
                Text(text = disclosure.footer, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SectionBlock(section: DisclosureSection) {
    val block = @Composable {
        Column(
            modifier = Modifier.padding(if (section.tone == TONE_THESIS) 16.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = section.heading,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            section.paragraphs.forEach {
                Text(text = it, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    // The thesis is set apart because stating it first is what makes the
    // caveats read as candour rather than as a retraction of what precedes them.
    if (section.tone == TONE_THESIS) {
        OutlinedCard(
            colors = CardDefaults.outlinedCardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) { block() }
    } else {
        Column(modifier = Modifier.fillMaxWidth()) { block() }
    }
}

@Composable
private fun ItemCard(title: String, body: String, tone: String) {
    // A caveat is drawn differently on purpose. This is the half of the page
    // that says where the protections stop, and rendering it as quietly as the
    // list of things we do for you is how a member ends up believing they are
    // protected in ways they are not.
    val colors = if (tone == TONE_CAVEAT) {
        CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        )
    } else {
        glassCardColors()
    }
    OutlinedCard(colors = colors, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (body.isNotBlank()) {
                Text(text = body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun IntroCard(intro: String) {
    OutlinedCard(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
        Text(
            text = intro,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun WelcomeError(message: String, onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(24.dp),
    ) {
        Text(text = message, style = MaterialTheme.typography.bodyMedium)
        Button(shape = ButtonShape, onClick = onRetry) { Text("Retry") }
    }
}

/** The section the operator's own note follows. Matches the web's placement. */
private const val INTRO_AFTER = "why"
