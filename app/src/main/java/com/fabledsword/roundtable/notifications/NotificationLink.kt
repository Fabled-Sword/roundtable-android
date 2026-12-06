package com.fabledsword.roundtable.notifications

import com.fabledsword.roundtable.models.wire.NotificationContext
import com.fabledsword.roundtable.models.wire.NotificationItem

/** Phrase per notification kind, with `%s` standing in for the actor's name.
 *
 *  A table rather than a `when` chain: the server keeps adding kinds (seven for
 *  groups alone), and each new branch pushed the function's cyclomatic
 *  complexity up until detekt failed the build. A map grows without getting
 *  harder to read, and mirrors the web's phrase() the same way.
 *
 *  **This table falls silently behind.** Nothing fails when the server adds a
 *  kind: the fallback renders, and "%s sent you a notification" looks like a
 *  deliberate phrase rather than a gap. Five kinds sat missing here for a day
 *  before anybody noticed, and the web made the same mistake once
 *  before that (2521). The server's own guard — tests/test_notify.py — cannot
 *  see this repo, so the only thing keeping the two in step is filing the
 *  follow-up in the turn the API changes. Copy the web's
 *  wording from frontend/src/utils/notifications.ts rather than inventing a
 *  second one; two phrasings for one event is half of what 2521 was about.
 */
private val PHRASES = mapOf(
    "mention" to "%s mentioned you",
    // Nothing sends this kind; rows that already carry it still render, as
    // group_added below does.
    "comment_on_post" to "%s commented on your post",
    // Never sent, by design. Replying notifies nobody: a reply is how a
    // conversation threads, so notifying per
    // reply turns a busy exchange into a notification per message. Promotion is
    // the verb for reaching somebody who is not watching. The row stays because
    // the kind is whitelisted server-side, so reversing that is a change at the
    // emitter and nowhere else.
    "reply" to "%s replied to you",
    "report" to "%s reported content for review",
    "appeal" to "%s appealed their suspension",
    "handle_request" to "%s requested a handle change",
    "handle_approved" to "%s approved your handle change",
    "handle_rejected" to "%s declined your handle change",
    // Historical — nothing emits this since invitations replaced direct adds,
    // but rows written before that change still render.
    "group_added" to "%s added you to a group",
    "group_invite" to "%s invited you to a group",
    "group_join_request" to "%s asked to join your group",
    "group_join_approved" to "%s let you into their group",
    "group_submitted" to "%s proposed a group for review",
    "group_approved" to "%s approved your group",
    "group_rejected" to "%s didn't approve your group",
    // Avoids the word "tag": `tags` already means the purpose labels on
    // threads, and this is a claim about a person, not a label on a thing.
    "photo_tag" to "%s said you're in a photo",
    // What happened is that a stretch of conversation became a thread — so it
    // names the act, not the message, and the link lands on the post rather
    // than on any one thing somebody said.
    "promoted" to "%s promoted a conversation you were in",
    // No emoji in the phrase: the shade shows one line, and WHICH emoji is a
    // detail you get by following it, while WHO reacted is the part that
    // decides whether you bother.
    "reaction" to "%s reacted to what you wrote",
    // Actorless, and a whole sentence: no `%s`, so formatting it with a name
    // leaves it alone. That is what lets notificationPhrase stay a plain lookup.
    "achievement" to "You earned a new badge 🏅",
    "level_up" to "You reached a new level ⭐",
    "gold_star" to "%s gave you a gold star 🌟",
    // Gaining or losing a title, and being named into a room. One notification
    // per CAUSE, never one per room — a role that opens four channels arrives
    // as one line, not four. The server nests WHICH channels in the row's
    // `context`; the shade gets this line, which is the part that decides
    // whether somebody opens the app.
    "role_granted" to "%s gave you a new role",
    "role_revoked" to "%s removed one of your roles",
    // "conversation" rather than "room": the word the rest of the phone uses
    // for the thing you are added to.
    "room_added" to "%s added you to a conversation",
    // A space changing hands. `revoked` only ever arrives when an INSTANCE
    // ADMIN moved it — somebody who handed their own space on is not told what
    // they just did — so it can say plainly that it happened to them.
    "group_owner_granted" to "%s made you the owner of a space",
    "group_owner_revoked" to "%s moved your space to a new owner",
    // Actorless, like "achievement": nobody did it, the pledge did. Which
    // space or role is the detail line.
    "pledge_granted" to "Your Patreon pledge gave you access",
    "pledge_lapsed" to "Your Patreon pledge has ended",
)

private const val FALLBACK_PHRASE = "%s sent you a notification"

/**
 * The phrase for a kind, with `%s` standing in for the actor's name.
 *
 * Exposed by kind rather than only by [NotificationItem] because a notification
 * arriving over the socket is a kind and a name, not a fetched row — and the
 * shade must not grow a second copy of this table. The web has already been
 * bitten by exactly that: two copies of one switch drifted apart.
 *
 * `achievement` is actorless and its phrase carries no `%s`, so formatting it
 * with a name is a harmless no-op — which is why there is no special case here.
 */
fun notificationPhrase(kind: String): String = PHRASES[kind] ?: FALLBACK_PHRASE

/** Human-readable one-liner for a notification, mirroring the web's phrase() copy
 *  across every notification kind. */
fun notificationSummary(item: NotificationItem): String {
    val who = item.actor?.displayName?.takeIf { it.isNotBlank() } ?: "Someone"
    return notificationPhrase(item.kind).format(who)
}

/**
 * The second line: the noun the phrase leaves out. Mirrors the web's
 * notificationDetail (frontend/src/utils/notifications.ts); copy its wording
 * rather than inventing a second one.
 *
 * - For a badge or a level it is the whole point. "You earned a new badge"
 *   with no name left the reader not knowing what they had achieved.
 * - For a role or a room it is the consequence: which channels a title
 *   opened, or which conversation you were named into.
 *
 * Null when there is nothing to add, which is ordinary.
 */
fun notificationDetail(item: NotificationItem): String? {
    val context = item.context ?: return null
    val badge = context.badge
    return when {
        item.kind == "achievement" && badge != null ->
            listOf("${badge.icon} ${badge.name}", badge.description).filter { it.isNotBlank() }.joinToString(" — ")
        // "Now", because it IS now: the server knows the level the member
        // holds, not the one this particular notification was sent for.
        item.kind == "level_up" && context.level != null -> "You're level ${context.level} now"
        item.kind == "pledge_granted" || item.kind == "pledge_lapsed" -> pledgeDetail(item, context)
        else -> membershipDetail(item.kind, context)
    }
}

/** Which space a pledge opened or closed; for a role, the same line a role change gets. */
private fun pledgeDetail(item: NotificationItem, context: NotificationContext): String? {
    val granted = item.kind == "pledge_granted"
    val space = context.space
    return when {
        space != null -> if (granted) space.name else "${space.name} — no longer one of your spaces"
        item.sourceType != "role" -> null
        else -> membershipDetail(if (granted) "role_granted" else "role_revoked", context)
    }
}

private fun membershipDetail(kind: String, context: NotificationContext): String? {
    val role = context.role?.name?.takeIf { it.isNotBlank() } ?: "That role"
    val names = context.rooms.joinToString(", ") { "#${it.name ?: "untitled"}" }
    val room = context.room
    return when {
        kind == "role_granted" -> if (names.isEmpty()) role else "$role — opens $names"
        // About the ROOMS, because what the reader noticed is a channel missing
        // from their list, not a title missing from their profile.
        kind == "role_revoked" -> if (names.isEmpty()) role else "$role — $names no longer in your channels"
        kind == "room_added" && room != null -> "#${room.name ?: "untitled"}"
        else -> null
    }
}

/**
 * Where a notification deep-links, derived from its server-computed web [link]
 * (`/posts/{id}`, `/groups/{id}`, `/rooms/{id}?m={message}`, `/profile`,
 * `/settings`, `/admin?tab=…`). A link the phone has no screen for resolves to
 * null and the tap just marks it read.
 */
sealed interface NotificationTarget {
    data class Post(val id: String, val messageId: String? = null) : NotificationTarget

    data class Group(val id: String) : NotificationTarget

    /** A room, and — for a mention — the message inside it that was the point.
     *  Without [messageId] the tap lands at the bottom of a busy channel and
     *  leaves the member hunting for what they were told about. */
    data class Room(val id: String, val messageId: String? = null) : NotificationTarget

    /** Your own profile: badges, level, and photos you were said to be in. */
    data object OwnProfile : NotificationTarget

    /** Where a handle change is asked for and answered. */
    data object Settings : NotificationTarget

    /** Reports, appeals and handle requests. Only reaches somebody allowed in. */
    data object Moderation : NotificationTarget
}

fun notificationTarget(link: String?): NotificationTarget? {
    val path = link ?: return null
    return POSTS_LINK.find(path)?.let {
        NotificationTarget.Post(it.groupValues[1], MESSAGE_PARAM.find(path)?.groupValues?.get(1))
    }
        ?: GROUPS_LINK.find(path)?.let { NotificationTarget.Group(it.groupValues[1]) }
        ?: ROOMS_LINK.find(path)?.let {
            NotificationTarget.Room(it.groupValues[1], MESSAGE_PARAM.find(path)?.groupValues?.get(1))
        }
        ?: PLACES.firstOrNull { (pattern, _) -> pattern.containsMatchIn(path) }?.second
}

private val POSTS_LINK = Regex("^/posts/([^/#?]+)")
private val GROUPS_LINK = Regex("^/groups/([^/#?]+)")
private val ROOMS_LINK = Regex("^/rooms/([^/#?]+)")
private val MESSAGE_PARAM = Regex("[?&]m=([^&#]+)")

// Whole-path matches, so "/profile" does not also catch "/profiles/…".
private val PLACES = listOf(
    Regex("^/profile(?:[?#]|$)") to NotificationTarget.OwnProfile,
    Regex("^/settings(?:[?#]|$)") to NotificationTarget.Settings,
    Regex("^/admin(?:[?#]|$)") to NotificationTarget.Moderation,
)
