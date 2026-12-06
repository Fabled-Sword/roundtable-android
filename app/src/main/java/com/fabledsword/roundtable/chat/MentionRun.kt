package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.MentionItem

/**
 * A [start, end) range of a draft that names [item].
 *
 * Its own file because detekt's MatchingDeclarationName asks a file with one
 * class-like declaration to wear its name, and MentionText.kt is about the
 * functions rather than this type. Produced by `mentionRuns`, consumed by the
 * body-doc builder.
 */
data class MentionRun(val start: Int, val end: Int, val item: MentionItem)
