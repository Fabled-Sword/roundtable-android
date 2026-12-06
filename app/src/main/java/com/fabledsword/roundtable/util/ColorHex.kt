package com.fabledsword.roundtable.util

import androidx.compose.ui.graphics.Color

/** Parse a `#RRGGBB` (or `#AARRGGBB`) hex string into a Compose [Color], or null
 *  if it's blank/unparseable — callers fall back to a theme color. */
fun colorFromHex(hex: String?): Color? {
    val value = hex?.takeIf { it.isNotBlank() } ?: return null
    return runCatching { Color(android.graphics.Color.parseColor(value)) }.getOrNull()
}
