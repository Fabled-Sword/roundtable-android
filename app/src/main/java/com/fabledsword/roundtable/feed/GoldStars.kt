package com.fabledsword.roundtable.feed

import androidx.compose.runtime.Immutable
import com.fabledsword.roundtable.api.ReactionsApi
import com.fabledsword.roundtable.config.ConfigRepository
import com.fabledsword.roundtable.models.wire.GoldStarHand
import com.fabledsword.roundtable.models.wire.ReactionSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import retrofit2.Retrofit
import retrofit2.create
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The gold star — a scarce 🌟 reaction meaning "this was really good"
 * (server: posts/gold_stars.py). It IS a reaction, reserved: chips, the
 * long-press list of who gave it and live frames all ride the ordinary
 * reaction path. What makes it a star is the server's rules — off until the
 * site owner turns it on, a few a week, never on your own words. Twin of the
 * web's utils/goldStar.ts.
 */
const val GOLD_STAR = "🌟"

fun isGoldStar(emoji: String): Boolean = emoji == GOLD_STAR

/** The chips to draw: with stars off, a 🌟 already given stays stored but is
 *  not shown — the owner turned the feature off, not just the button. */
fun visibleReactions(reactions: List<ReactionSummary>, starsEnabled: Boolean): List<ReactionSummary> =
    if (starsEnabled) reactions else reactions.filterNot { isGoldStar(it.emoji) }

/** "in 10m", "in 3h", "in 3d" — when the next star comes back, rounded up. */
fun refillIn(nextRefill: Instant, now: Instant): String {
    val left = Duration.between(now, nextRefill).coerceAtLeast(Duration.ZERO)
    val minutes = ceilIn(left, Duration.ofMinutes(1)).coerceAtLeast(1)
    val hours = ceilIn(left, Duration.ofHours(1))
    return when {
        left < Duration.ofHours(1) -> "in ${minutes}m"
        left < Duration.ofDays(1) -> "in ${hours}h"
        else -> "in ${ceilIn(left, Duration.ofDays(1))}d"
    }
}

private fun ceilIn(span: Duration, unit: Duration): Long =
    (span.toMillis() + unit.toMillis() - 1) / unit.toMillis()

/** What the star slot says: your hand, or when the next one comes back. */
fun handLine(hand: GoldStarHand, now: Instant = Instant.now()): String {
    if (hand.left > 0) return "${hand.left} of ${hand.perWeek} gold stars left this week"
    val refill = hand.nextRefill?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
    return if (refill != null) {
        "No gold stars left — the next one comes back ${refillIn(refill, now)}"
    } else {
        "No gold stars left this week"
    }
}

/** Whether stars are on here, and your hand once it has been asked for. */
@Immutable
data class GoldStars(
    val enabled: Boolean = false,
    val hand: GoldStarHand? = null,
) {
    val spent: Boolean get() = hand != null && hand.left <= 0
}

/**
 * Your gold-star hand, app-wide. Loaded with the shell and kept current from
 * the hand every star toggle returns, so the slot is never a request behind
 * what you just did. Read through `LocalGoldStars`.
 */
@Singleton
class GoldStarStore @Inject constructor(
    retrofit: Retrofit,
    private val config: ConfigRepository,
) {
    private val api: ReactionsApi = retrofit.create()
    private val state = MutableStateFlow(GoldStars())
    val stars: StateFlow<GoldStars> = state.asStateFlow()

    /** Re-read the owner's switch and, when on, your hand. Never throws: a
     *  failed read leaves stars off, which hides the feature rather than
     *  offering a slot that then refuses. */
    suspend fun refresh() {
        val enabled = runCatching { config.fetch().goldStarsEnabled }.getOrDefault(false)
        val hand = if (enabled) runCatching { api.goldStars() }.getOrNull() else null
        state.value = GoldStars(enabled, hand)
    }

    fun apply(hand: GoldStarHand?) {
        if (hand != null) state.value = state.value.copy(hand = hand)
    }
}
