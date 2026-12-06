package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Something an `@` can name: a member, or a role.
 *
 * One type for both because the picker offers one list — telling them apart is
 * [type]'s whole job, and it decides which node the message body gets. The
 * server sorts roles first (there are few of them and many people, so a role
 * would otherwise be pushed off the end of the list by the names that matched).
 */
@Serializable
data class MentionItem(
    val type: String = TYPE_USER,
    val id: String,
    val label: String = "",
    // Users only.
    val handle: String? = null,
    // Roles only — the colour the server will render the chip in.
    val color: String? = null,
) {
    val isRole: Boolean get() = type == TYPE_ROLE

    companion object {
        const val TYPE_USER = "user"
        const val TYPE_ROLE = "role"
    }
}

@Serializable
data class MentionSearchPage(
    val items: List<MentionItem> = emptyList(),
)
