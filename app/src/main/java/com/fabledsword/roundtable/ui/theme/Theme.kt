package com.fabledsword.roundtable.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

// Roundtable brand palette, mirroring the web --fs-* tokens exactly. Roundtable's
// signature accent is green (web --fs-accent): 0xFF34A877 on dark, deepened to
// 0xFF15803D on light for WCAG-AA contrast on white. This green is the canonical
// Roundtable brand color across the service. Per-instance branding from /api/config
// overrides [primary]/[secondary]; these are the fallback so the app always looks
// intentional out of the box.
private val Accent = Color(0xFF34A877)
private val AccentLight = Color(0xFF15803D)

private val DarkColors =
    darkColorScheme(
        primary = Accent,
        onPrimary = Color(0xFF00210F),
        primaryContainer = Color(0xFF14764D),
        onPrimaryContainer = Color(0xFFB6F2D0),
        secondary = Color(0xFF80B9A1),
        onSecondary = Color(0xFF003823),
        secondaryContainer = Color(0xFF25463A),
        onSecondaryContainer = Color(0xFFCDEBDC),
        background = Color(0xFF0D1016),
        onBackground = Color(0xFFE9EDF4),
        surface = Color(0xFF1C212C),
        onSurface = Color(0xFFE9EDF4),
        surfaceVariant = Color(0xFF2A303C),
        onSurfaceVariant = Color(0xFFB4BCC9),
        // Every container step is named. Left unset, Material falls back to its
        // own neutral greys — which is why the drawer (surfaceContainerLow) came
        // out grey instead of this palette's blue-black.
        surfaceContainerLowest = Color(0xFF0D1016),
        surfaceContainerLow = Color(0xFF13171F),
        surfaceContainer = Color(0xFF161B24),
        surfaceContainerHigh = Color(0xFF20262F),
        surfaceContainerHighest = Color(0xFF2A303C),
        surfaceBright = Color(0xFF2A303C),
        surfaceDim = Color(0xFF0D1016),
        outline = Color(0xFF48505E),
        outlineVariant = Color(0xFF2E3540),
    )

private val LightColors =
    lightColorScheme(
        primary = AccentLight,
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFB6F2D0),
        onPrimaryContainer = Color(0xFF00210F),
        secondary = Color(0xFF4C6358),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFCDEBDC),
        onSecondaryContainer = Color(0xFF082019),
        background = Color(0xFFF7F9FC),
        onBackground = Color(0xFF181C22),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF181C22),
        surfaceVariant = Color(0xFFDBE4EC),
        onSurfaceVariant = Color(0xFF41474E),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF3F5F9),
        surfaceContainer = Color(0xFFEFF2F7),
        surfaceContainerHigh = Color(0xFFE7ECF2),
        surfaceContainerHighest = Color(0xFFDBE4EC),
        surfaceBright = Color(0xFFFFFFFF),
        surfaceDim = Color(0xFFDBE4EC),
        outline = Color(0xFF71787F),
        outlineVariant = Color(0xFFC1C8D0),
    )

// The web's corner scale (theme.css --fs-radius-*): 4 for chips and fields, 8 for
// buttons and small surfaces, 12 for cards, 16 for sheets and dialogs. Material's
// own defaults run to 28dp, which is most of why the app looked stock.
private val RoundtableShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

/** Buttons are 8dp-cornered, as on the web. Material draws them as pills and
 *  takes that from no theme slot, so every button passes this explicitly. */
val ButtonShape: Shape = RoundedCornerShape(8.dp)

@Composable
fun RoundtableTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    brandAccent: String? = null,
    brandSecondary: String? = null,
    content: @Composable () -> Unit,
) {
    val base = if (darkTheme) DarkColors else LightColors
    // Per-instance branding overrides the accent(s); anything unset keeps the
    // built-in palette, so the app always looks intentional.
    val scheme = base.copy(
        primary = parseBrandColor(brandAccent) ?: base.primary,
        secondary = parseBrandColor(brandSecondary) ?: base.secondary,
        // Screens are see-through: the page colour and its wash are painted
        // once, behind everything, by [PageWash]. A Scaffold fills with
        // `background`, so an opaque one here would hide the wash on every screen.
        background = Color.Transparent,
    )
    MaterialTheme(colorScheme = scheme, typography = RoundtableTypography, shapes = RoundtableShapes) {
        // The wash is lit in the brand's own bright colours in both themes. Light
        // theme deepens `primary` so it reads as text on white, and that deep
        // green laid thinly over a pale page reads as grime rather than light.
        val glow = GlowColors(
            accent = parseBrandColor(brandAccent) ?: Accent,
            secondary = parseBrandColor(brandSecondary) ?: DarkColors.secondary,
        )
        CompositionLocalProvider(LocalPage provides Page(base.background, darkTheme, glow)) {
            PageBackground(content)
        }
    }
}

/** The page colour and theme the wash is drawn for, so a screen in a window of
 *  its own can draw the same page behind itself. */
private class Page(val color: Color, val dark: Boolean, val glow: GlowColors)

/** The two colours the page's light is drawn in. */
private class GlowColors(val accent: Color, val secondary: Color)

private val LocalPage = staticCompositionLocalOf { Page(Color.Black, dark = true, GlowColors(Accent, Accent)) }

/**
 * The page and its light behind [content]. The theme draws it once behind the
 * whole app; a dialog is a separate window that starts blank, so a full-screen
 * dialog draws it again with this.
 */
@Composable
fun PageBackground(content: @Composable () -> Unit) {
    val page = LocalPage.current
    PageWash(page = page, content = content)
}

/**
 * A plate on the page (a card, a panel, a list of settings): the surface colour
 * at 55%, so the page's light shows through it and every plate is part of one
 * lit room rather than a separately painted slab. This is the web's
 * `.bg-iron` rule.
 *
 * Only for plates that sit IN the page. Anything that floats over the app's own
 * content (menus, dialogs, sheets, the drawer, popups) stays opaque, because
 * what would show through it is text, not light.
 */
@Composable
fun glassColor(): Color = MaterialTheme.colorScheme.surface.copy(
    alpha = if (LocalPage.current.dark) GLASS_ALPHA else GLASS_ALPHA_LIGHT,
)

/** [glassColor] as card colours, for an in-page Card or OutlinedCard. */
@Composable
fun glassCardColors(): CardColors = CardDefaults.outlinedCardColors(containerColor = glassColor())

// How much of a plate is paint; the rest is the page's light (theme.css .bg-iron).
// Light theme keeps plates nearly solid: there the page is a cool grey chosen so
// white cards stand out, and at 55% a white plate comes out almost the page's own
// grey. The glass pays off in dark, where there is light behind it to show.
private const val GLASS_ALPHA = 0.55f
private const val GLASS_ALPHA_LIGHT = 0.88f

/**
 * The page and its light, as on the web (theme.css `--fs-page-wash`): one wash
 * of the community's accent from the top-left, its secondary from the top-right,
 * and a low glow so a long empty screen doesn't die at the bottom. It is drawn
 * once and stays put while screens move over it — a single source of light, so
 * nothing repeats. Lit in the brand's bright colours ([GlowColors]), so an
 * instance with its own brand gets its own light. A little weaker in light
 * theme: over a pale page the bright hues tint quickly, and past that they stop
 * reading as light and start reading as paint.
 */
@Composable
private fun PageWash(
    page: Page,
    content: @Composable () -> Unit,
) {
    val accent = page.glow.accent
    val secondary = page.glow.secondary
    val dark = page.dark
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(page.color)
                val longest = maxOf(size.width, size.height)
                Glows.forEach { glow ->
                    val hue = if (glow.secondary) secondary else accent
                    drawRect(
                        Brush.radialGradient(
                            0f to hue.copy(alpha = if (dark) glow.darkAlpha else glow.lightAlpha),
                            WASH_FADE to Color.Transparent,
                            center = Offset(size.width * glow.x, size.height * glow.y),
                            radius = longest * glow.reach,
                        ),
                    )
                }
            },
    ) {
        content()
    }
}

/** One source of light in the wash: where its centre sits (as a fraction of the
 *  screen, so it may sit off the edge), how far it reaches (of the screen's longer
 *  side), and how strong it is in each theme. */
private class Glow(
    val x: Float,
    val y: Float,
    val reach: Float,
    val darkAlpha: Float,
    val lightAlpha: Float,
    val secondary: Boolean = false,
)

private val Glows = listOf(
    Glow(x = 0.06f, y = -0.08f, reach = 0.8f, darkAlpha = 0.24f, lightAlpha = 0.2f),
    Glow(x = 1f, y = 0.02f, reach = 0.65f, darkAlpha = 0.14f, lightAlpha = 0.16f, secondary = true),
    Glow(x = 0.45f, y = 1.1f, reach = 0.7f, darkAlpha = 0.13f, lightAlpha = 0.1f),
)

// Where each glow has faded out, as a fraction of its radius (the web's 64–68%).
private const val WASH_FADE = 0.68f

/** Top bars sit on the page wash rather than on a slab of their own. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun roundtableTopBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = Color.Transparent,
    scrolledContainerColor = Color.Transparent,
)

private fun parseBrandColor(hex: String?): Color? =
    hex?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() }
