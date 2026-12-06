package com.fabledsword.roundtable.nav

import kotlinx.serialization.Serializable

@Serializable data object ServerUrl

@Serializable data object Login

@Serializable data object Join

// The promoted stream: conversations someone thought were worth keeping. A
// DESTINATION, not a channel — it is a view over promotions from all of them.
@Serializable data object Promoted

@Serializable data object Chat

// A single chat room's message view. [title] is the resolved room title (passed so
// the room screen has it before its own load resolves).
// title is blank when a notification opened this room — a link knows the room,
// not what it is called, so the view model fills it in from the room list.
// messageId is the message a mention was about, when there was one.
@Serializable data class ChatRoomView(
    val roomId: String,
    val title: String = "",
    val messageId: String? = null,
)

// Every picture posted in one channel. Its own destination rather than a tab
// inside the room: a phone room is already full screen, and a tab strip there
// would fight the composer for the little space left. Web puts it beside Chat
// for the same reason it can — the room is a column, not the whole window.
@Serializable data class RoomGallery(val roomId: String, val title: String)

// Ask the channel a question. Its own destination rather than an inline bar:
// a poll is a question, 2–10 options and a closing time, which is more than a
// phone composer can hold without becoming a form pretending to be a text field.
@Serializable data class AskPoll(val roomId: String)

// Name a stretch of a room's conversation and give it a home in the stream.
// [messageId] is a PIVOT into its session — the server derives the range — so
// there is nothing else to carry here.
@Serializable data class Promote(val roomId: String, val messageId: String)

// Start a new conversation: search members and open a DM.
@Serializable data object NewChat

// Create a standing room: name it and pick members.
@Serializable data object NewGroup

// Full-text search across the viewer's chat messages.

@Serializable data object Search

// The "See all" focused view: a full, paginated list of one search [type]
// (posts|people|groups|events|messages) for [query].
@Serializable data class SearchResultsView(val query: String, val type: String)

@Serializable data object Profile

/**
 * Where a suspended session lives, and the only place it can go.
 *
 * Outside the shell's tabs on purpose: a suspended member is signed in, but the
 * app is not what they get. The server refuses everything else regardless
 * (`auth/exile.py`) — this destination is what keeps the app from asking.
 */
@Serializable data object Suspended

@Serializable data object Settings

@Serializable data object Notifications

@Serializable data object Rules

// What the software does to a member's things, and where that stops. The
// permanent page; the first-run takeover is mounted by the shell instead.
@Serializable data object Welcome

@Serializable data object Invites

// [groupId] scopes the calendar to one group's events; null = the community calendar.
@Serializable data class Calendar(val groupId: String? = null)

// [groupId] scopes a new event to a group; null = a community event. [eventId]
// non-null → edit that event instead of creating one.
@Serializable data class CreateEvent(val groupId: String? = null, val eventId: String? = null)

// [occ] is the ISO occurrence date when opened from one instance of a recurring
// series (labels/skips that date); null for one-off events. Named EventView to
// avoid clashing with the wire EventDetail DTO.
@Serializable data class EventView(val eventId: String, val occ: String? = null)

// [messageId]: a reply to scroll to, from a notification or a search hit.
@Serializable data class PostDetail(val postId: String, val messageId: String? = null)

// The stream, filtered to one label. Its two axes are PURPOSE ([tag], what a
// thread is about) and ORIGIN ([roomId], which channel it landed from) —
// mutually exclusive, because one active filter keeps the header honest about
// what is being shown. [label] is what to call it in the title bar.
@Serializable data class StreamFilter(
    val tag: String? = null,
    val roomId: String? = null,
    val label: String,
)

/** A member's profile. A blank [handle] means your own — what the avatar in
 *  the top bar opens, so it needs no handle in hand to get there. */
@Serializable data class UserProfile(val handle: String = "")

@Serializable data object Groups

@Serializable data class CreateGroup(val editGroupId: String? = null)

// The queue of member-proposed spaces. Reachable only by holders of
// approve_groups — for anyone else a pending group does not exist.
@Serializable data object GroupReview

@Serializable data class GroupDetail(val groupId: String)

/** The moderator's three queues. One destination, not three — see
 *  ModerationScreen for why, and which tabs a given viewer actually gets. */
@Serializable object Moderation

// A group's stream. Read-only: nothing is authored here, so there is no
// posting capability to gate.
@Serializable data class GroupFeed(
    val groupId: String,
    val groupName: String,
)

@Serializable data class AddMembers(val groupId: String)
