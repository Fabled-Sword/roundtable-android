package com.fabledsword.roundtable.ui.common

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.ui.theme.glassColor

/**
 * The first load of a screen: pale shapes where the content will be, gently
 * pulsing, instead of a spinner in an empty page.
 *
 * A spinner says only that something is happening. This says what is coming and
 * where, so the screen already has its shape when the content lands in it and
 * nothing jumps. It is for the first load only. Loading more at the end of a
 * list, and work inside a button, keep their small spinner, which is the right
 * size there.
 *
 * Still, not pulsing, on a device that has asked for less motion. Read aloud as
 * "Loading".
 */
@Composable
fun LoadingPlaceholder(
    layout: PlaceholderLayout,
    modifier: Modifier = Modifier,
    // Zero inside a list that already pads its content, so the placeholder
    // sits exactly where the content will.
    contentPadding: Dp = 16.dp,
) {
    val reduced = rememberReducedMotion()
    val pulse = if (reduced) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "placeholder")
        val value by transition.animateFloat(
            initialValue = PULSE_LOW,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(PULSE_MILLIS), RepeatMode.Reverse),
            label = "placeholder-pulse",
        )
        value
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            .alpha(pulse)
            .semantics { contentDescription = "Loading" },
        verticalArrangement = Arrangement.spacedBy(if (layout == PlaceholderLayout.ROWS) 20.dp else 16.dp),
    ) {
        when (layout) {
            PlaceholderLayout.ROWS -> repeat(ROW_COUNT) { index -> PlaceholderRow(index) }
            PlaceholderLayout.CARDS -> repeat(CARD_COUNT) { PlaceholderCard() }
            PlaceholderLayout.DETAIL -> PlaceholderDetail()
        }
    }
}

@Composable
private fun PlaceholderRow(index: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Block(width = 40.dp, height = 40.dp, shape = CircleShape)
        Column(
            modifier = Modifier.padding(start = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Alternating widths, so the rows read as different entries rather
            // than one shape stamped out.
            Line(fraction = if (index % 2 == 0) 0.5f else 0.35f, height = 14.dp)
            Line(fraction = if (index % 2 == 0) 0.8f else 0.65f, height = 12.dp)
        }
    }
}

@Composable
private fun PlaceholderCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(glassColor())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Block(width = 32.dp, height = 32.dp, shape = CircleShape)
            Box(modifier = Modifier.padding(start = 10.dp)) { Line(fraction = 0.4f, height = 12.dp) }
        }
        Line(fraction = 0.9f, height = 12.dp)
        Line(fraction = 0.75f, height = 12.dp)
        Line(fraction = 0.5f, height = 12.dp)
    }
}

@Composable
private fun PlaceholderDetail() {
    Line(fraction = 0.6f, height = 24.dp)
    Line(fraction = 0.35f, height = 14.dp)
    Box(modifier = Modifier.height(8.dp))
    repeat(DETAIL_LINES) { index ->
        Line(fraction = if (index == DETAIL_LINES - 1) 0.55f else 0.95f, height = 12.dp)
    }
}

@Composable
private fun Line(fraction: Float, height: Dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth(fraction)
            .height(height)
            .clip(MaterialTheme.shapes.extraSmall)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    )
}

@Composable
private fun Block(width: Dp, height: Dp, shape: Shape) {
    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    )
}

// Enough to fill a phone screen; more would only be drawn off the bottom.
private const val ROW_COUNT = 8
private const val CARD_COUNT = 3
private const val DETAIL_LINES = 6

// The pulse: from 55% to full and back, slowly enough to read as breathing
// rather than flashing.
private const val PULSE_LOW = 0.55f
private const val PULSE_MILLIS = 900
