package com.fabledsword.roundtable.chat

/**
 * Which messages in a transcript are allowed to animate on their own.
 *
 * The twin of the web's `utils/autoplayWindow.ts`, kept in step for the same
 * reason [GROUP_WINDOW] is: a GIF that plays by itself on one client and sits
 * still on the other is the same room behaving two ways. Change one, change
 * both — and the tests mirror each other case for case so a divergence shows up
 * as a diff rather than as a bug report.
 *
 * **The one thing that is deliberately NOT identical is the index.** The web's
 * message list is oldest-first, so its window is the TAIL and its function takes
 * `(index, total)`. This list is newest-first and drawn reversed, so the window
 * is the HEAD and position zero is the newest message. Translating between the
 * two at the call site is exactly where an off-by-one would hide, so the
 * parameter here names what it actually is and the call site passes its loop
 * index straight through.
 */

/**
 * How many of the newest messages animate without being asked.
 *
 * Ten. The choice was between a recency time limit and a number of messages. A
 * count is the better of the two axes: what is being bounded is how many
 * animations run at once, and a count says that directly. Ten minutes could be
 * two hundred messages in a busy room, and in a quiet one the newest message
 * could be two days old and a time window would then autoplay nothing at all —
 * the worst case of the two, because somebody looking at a two-day-old GIF has
 * scrolled to it on purpose.
 */
const val AUTOPLAY_WINDOW = 10

/**
 * Whether the message [indexFromNewest] places from the newest plays unasked.
 *
 * Zero is the newest message, so the window is `0 until AUTOPLAY_WINDOW`.
 *
 * [reducedMotion] switches the whole thing off rather than shrinking it.
 * Someone whose device says stop animating has asked, and "we honour that for
 * all but the newest ten" is not honouring it. Every animation then carries its
 * badge and waits to be tapped — the same affordance everyone else gets on older
 * messages, so there is no separate degraded mode to design.
 *
 * A negative position answers false rather than throwing. This is read during
 * composition, and the honest failure for a question about motion is stillness.
 */
fun autoplays(indexFromNewest: Int, reducedMotion: Boolean = false): Boolean =
    !reducedMotion && indexFromNewest >= 0 && indexFromNewest < AUTOPLAY_WINDOW
