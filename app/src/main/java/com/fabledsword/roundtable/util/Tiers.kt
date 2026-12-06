package com.fabledsword.roundtable.util

/**
 * How a badge's tier reads. A track is one thing measured over time with a
 * ladder of tiers (server: engagement/badges.py); a member is shown their
 * highest tier once, marked with a small numeral rather than a different badge
 * per rung. Mirrors the web's `utils/tiers.ts`.
 */
private enum class Numeral(val value: Int, val glyph: String) {
    TEN(10, "X"),
    NINE(9, "IX"),
    FIVE(5, "V"),
    FOUR(4, "IV"),
    ONE(1, "I"),
}

/** 1 → "I", 4 → "IV", 9 → "IX", 12 → "XII". Empty for anything below 1. */
fun tierNumeral(tier: Int?): String {
    var n = tier ?: 0
    return buildString {
        Numeral.entries.forEach { numeral ->
            while (n >= numeral.value) {
                append(numeral.glyph)
                n -= numeral.value
            }
        }
    }
}

/** Whether a badge carries a tier worth marking — a rung of a ladder, not a
 *  one-off. A one-rung track has nothing to climb, so it is unmarked too. */
fun isTiered(tier: Int?, tierCount: Int?): Boolean = (tier ?: 0) > 0 && (tierCount ?: 0) > 1
