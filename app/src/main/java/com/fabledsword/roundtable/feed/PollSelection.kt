package com.fabledsword.roundtable.feed

import com.fabledsword.roundtable.models.wire.PollOptionSummary
import com.fabledsword.roundtable.models.wire.PollSummary
import com.fabledsword.roundtable.util.eventDayLabel
import com.fabledsword.roundtable.util.eventTimeLabel

/**
 * The option-id set to send after tapping [tappedOptionId], given the poll's
 * current voted state. Multiple-choice toggles the option in/out of the set;
 * single-choice replaces the selection (and tapping your current choice clears
 * it). The server replaces the voter's selections with whatever is returned.
 */
fun nextPollSelection(poll: PollSummary, tappedOptionId: String): List<String> {
    val voted = poll.options.filter { it.voted }.map { it.id }
    return if (poll.multipleChoice) {
        if (tappedOptionId in voted) voted - tappedOptionId else voted + tappedOptionId
    } else {
        if (voted == listOf(tappedOptionId)) emptyList() else listOf(tappedOptionId)
    }
}

/**
 * What an option is called. A candidate date is labelled by its date ("Fri,
 * Dec 12 · 7:00 PM", or the day alone when all day), since its text is only an
 * optional note; a plain option is its text.
 */
fun pollOptionLabel(option: PollOptionSummary): String {
    val startsAt = option.startsAt ?: return option.text
    val day = eventDayLabel(startsAt, option.allDay)
    return if (option.allDay) day else "$day · ${eventTimeLabel(startsAt)}"
}

/**
 * The date a closed scheduling poll settled on: the most votes, ties going to
 * the earlier date (the server writes every date as UTC ISO text, so the text
 * sorts in time order), and the first date when nobody voted. Mirrors the server's
 * polls/service.pick_winner, and is only the dialog's starting choice: the
 * asker may pick another, since they know things the vote doesn't.
 */
fun pollWinner(poll: PollSummary): PollOptionSummary? {
    val dated = poll.options.filter { it.startsAt != null }
    return dated
        .filter { it.votes > 0 }
        .sortedWith(compareByDescending<PollOptionSummary> { it.votes }.thenBy { it.startsAt })
        .firstOrNull() ?: dated.firstOrNull()
}
