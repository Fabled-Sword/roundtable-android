package com.fabledsword.roundtable.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.fabledsword.roundtable.R

// Brand fonts, bundled as variable TTFs (OFL — licenses in assets/fonts), the same
// two faces the web uses: Space Grotesk for headings and screen titles, Inter for
// body and UI. Two weights only (400 regular / 500 medium), pinned on the weight axis.
@OptIn(ExperimentalTextApi::class)
private fun interFont(weight: Int) = Font(
    resId = R.font.inter_variable,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

@OptIn(ExperimentalTextApi::class)
private fun groteskFont(weight: Int) = Font(
    resId = R.font.space_grotesk_variable,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

private val Inter = FontFamily(interFont(weight = 400), interFont(weight = 500))
private val SpaceGrotesk = FontFamily(groteskFont(weight = 400), groteskFont(weight = 500))

// Space Grotesk on display, headline and titleLarge — titleLarge is what every
// top bar and the drawer's community name are set in, so those read like the web's
// headings. Inter on the smaller titles, body and labels.
//
// Sizes stay close to Material's on purpose: an sp on a phone is physically
// smaller than a CSS pixel on a desktop, so the phone's 16 already reads smaller
// than the web's 14, and copying the web's numbers would shrink everything. What
// does carry over is the setting. The web sets Inter with no added tracking and
// snug lines, where Material adds up to 0.5sp of letter-spacing and tall line
// heights, which is what made the phone's text read loose and "Android". So
// every style here has no added tracking and a tighter line, and the top-bar
// title steps down from 22 to 20 to sit like the web's bar heading.
private val base = Typography()

private fun TextStyle.set(family: FontFamily, weight: FontWeight, size: Int, line: Int) = copy(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = 0.sp,
)

val RoundtableTypography = base.copy(
    displayLarge = base.displayLarge.set(SpaceGrotesk, FontWeight.Medium, size = 57, line = 64),
    displayMedium = base.displayMedium.set(SpaceGrotesk, FontWeight.Medium, size = 45, line = 52),
    displaySmall = base.displaySmall.set(SpaceGrotesk, FontWeight.Medium, size = 36, line = 44),
    headlineLarge = base.headlineLarge.set(SpaceGrotesk, FontWeight.Medium, size = 30, line = 38),
    headlineMedium = base.headlineMedium.set(SpaceGrotesk, FontWeight.Medium, size = 26, line = 32),
    headlineSmall = base.headlineSmall.set(SpaceGrotesk, FontWeight.Medium, size = 22, line = 28),
    titleLarge = base.titleLarge.set(SpaceGrotesk, FontWeight.Medium, size = 20, line = 26),
    titleMedium = base.titleMedium.set(Inter, FontWeight.Medium, size = 16, line = 22),
    titleSmall = base.titleSmall.set(Inter, FontWeight.Medium, size = 14, line = 20),
    bodyLarge = base.bodyLarge.set(Inter, FontWeight.Normal, size = 16, line = 22),
    bodyMedium = base.bodyMedium.set(Inter, FontWeight.Normal, size = 14, line = 20),
    bodySmall = base.bodySmall.set(Inter, FontWeight.Normal, size = 12, line = 16),
    labelLarge = base.labelLarge.set(Inter, FontWeight.Medium, size = 14, line = 20),
    labelMedium = base.labelMedium.set(Inter, FontWeight.Medium, size = 12, line = 16),
    labelSmall = base.labelSmall.set(Inter, FontWeight.Medium, size = 11, line = 14),
)
