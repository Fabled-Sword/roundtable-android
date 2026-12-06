package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A space in the community (server Group.to_dict).
 *
 *  Access is two independent axes: [visibility] says who can FIND it
 *  (public = listed / private = hidden), [joinPolicy] says who can GET IN.
 *  They were one field until the server split them, which is why a group can
 *  now be listed and still want to be asked first.
 *
 *  [role] is the viewer's role ("owner"/"member") or null; [members] and
 *  [channels] are populated only on the detail fetch.
 */
@Serializable
data class Group(
    val id: String,
    val name: String = "",
    val description: String? = null,
    val visibility: String = "public",
    // The space's picture. Served relative, like every other media path, and
    // resolved with mediaUrl at the point of use.
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("join_policy") val joinPolicy: String = JOIN_OPEN,
    // Review lifecycle. Only a group's own creator is ever shown a non-active
    // one — for everyone else a pending space does not exist.
    val status: String = STATUS_ACTIVE,
    @SerialName("rejection_reason") val rejectionReason: String? = null,
    val role: String? = null,
    @SerialName("is_member") val isMember: Boolean = false,
    @SerialName("feed_muted") val feedMuted: Boolean = false,
    @SerialName("member_count") val memberCount: Int = 0,
    val members: List<GroupMember> = emptyList(),
    val channels: List<GroupChannel> = emptyList(),
) {
    val canJoinDirectly: Boolean get() = joinPolicy == JOIN_OPEN
    val canRequestJoin: Boolean get() = joinPolicy == JOIN_REQUEST
    val isInviteOnly: Boolean get() = joinPolicy == JOIN_INVITE
    val isActive: Boolean get() = status == STATUS_ACTIVE
    val isPending: Boolean get() = status == STATUS_PENDING
    val isRejected: Boolean get() = status == STATUS_REJECTED

    companion object {
        const val JOIN_OPEN = "open"
        const val JOIN_REQUEST = "request"
        const val JOIN_INVITE = "invite"
        const val STATUS_PENDING = "pending"
        const val STATUS_ACTIVE = "active"
        const val STATUS_REJECTED = "rejected"
    }
}

/** A chat channel inside a space. A space holds one or more; the first is
 *  created with the space, and the last one cannot be deleted. */
@Serializable
data class GroupChannel(
    val id: String,
    val name: String? = null,
    // Where it sits in the space's list — the same `rooms.position` the room
    // rail sorts by, so arranging a space here rearranges it everywhere.
    // Defaulted rather than nullable, for the reason ChatRoom.position is:
    // a server predating the column answers without the field.
    val position: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
)

/** A group member: the public user fields + their role in the group. */
@Serializable
data class GroupMember(
    val id: String = "",
    @SerialName("display_name") val displayName: String = "",
    val handle: String = "",
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("group_role") val groupRole: String = "member",
)

/** GET /api/groups → { items }. */
@Serializable
data class GroupPage(
    val items: List<Group> = emptyList(),
)

/** POST /api/groups/{id}/channels and PATCH /api/groups/channels/{id} body —
 *  both take only a name. */
@Serializable
data class ChannelName(
    val name: String,
)

/** POST /api/groups/{id}/owner body. The new owner must ALREADY be a member —
 *  the server refuses an outsider with 404 `not_a_member`, because appointing
 *  one would hand somebody reach into a private space's content. */
@Serializable
data class NewOwner(
    @SerialName("user_id") val userId: String,
)

/** PATCH /api/groups/{id}/channels/order body — the WHOLE list, not one channel
 *  and an index. Two owners rearranging at the same moment with per-channel
 *  writes settle on an order neither of them chose. */
@Serializable
data class ChannelOrderBody(
    @SerialName("room_ids") val roomIds: List<String>,
)

/** PATCH /api/groups/{id}/membership body. */
@Serializable
data class MembershipUpdate(
    @SerialName("feed_muted") val feedMuted: Boolean,
)

/** POST /api/groups body — propose a space (the creator becomes its owner).
 *
 *  [description] is REQUIRED by the server: it's what a reviewer compares
 *  against the spaces that already exist, and what a member reads to decide
 *  whether to join. Sending null 400s with `description_required`.
 */
@Serializable
data class GroupCreate(
    val name: String,
    val description: String,
    val visibility: String,
    @SerialName("join_policy") val joinPolicy: String,
)

/** PATCH /api/groups/{id} body — the owner edits the space's basics. */
@Serializable
data class GroupUpdate(
    val name: String,
    val description: String? = null,
    val visibility: String,
    @SerialName("join_policy") val joinPolicy: String? = null,
)

/** POST /api/groups/{id}/invitations body — an OFFER, not a membership. The
 *  recipient decides; nothing reaches them until they accept. */
@Serializable
data class GroupInviteRequest(
    @SerialName("user_id") val userId: String,
    val message: String? = null,
)

/** An unanswered invitation, from the invitee's side. */
@Serializable
data class GroupInvitation(
    val id: String,
    val group: Group,
    val message: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("invited_by") val invitedBy: Author? = null,
)

/** GET /api/groups/invitations → { items }. */
@Serializable
data class GroupInvitationPage(
    val items: List<GroupInvitation> = emptyList(),
)

/** Someone asking to be let into a `request`-policy space. */
@Serializable
data class GroupJoinRequest(
    val id: String,
    val user: Author,
    val message: String? = null,
    @SerialName("created_at") val createdAt: String = "",
)

/** GET /api/groups/{id}/requests → { items } (owner only). */
@Serializable
data class GroupJoinRequestPage(
    val items: List<GroupJoinRequest> = emptyList(),
)

/** Body for answering an invitation or a join request. */
@Serializable
data class GroupAnswer(
    val accept: Boolean,
)

/** POST /api/groups/{id}/requests body — asking to be let in. */
@Serializable
data class GroupJoinAsk(
    val message: String? = null,
)

/** Generic `{ "status": ... }` ack from the offer endpoints. */
@Serializable
data class GroupStatusAck(
    val status: String = "",
)

/** GET /api/users/search → { items } — matches display_name or handle. */
@Serializable
data class UserSearchPage(
    val items: List<Author> = emptyList(),
)

/** A group that may already cover what someone is about to propose.
 *
 *  [similarity] is the server's 0..1 score. Shown to the CREATOR while they
 *  type, which is the cheap half of duplicate prevention: a group nobody
 *  proposes costs nobody a review.
 */
@Serializable
data class SimilarGroup(
    val id: String,
    val name: String,
    val description: String? = null,
    val similarity: Double = 0.0,
    @SerialName("member_count") val memberCount: Int = 0,
)

/** GET /api/groups/similar — empty for a name under 2 characters. */
@Serializable
data class SimilarGroups(val items: List<SimilarGroup> = emptyList())

/** A proposal awaiting review, with what it resembles.
 *
 *  [similar] rides along per item deliberately: the question a reviewer answers
 *  is "does this already exist", and making them go search for the answer is
 *  how that question turns into a rubber stamp.
 */
@Serializable
data class PendingGroup(
    val id: String,
    val name: String,
    val description: String? = null,
    val visibility: String = "private",
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("created_by") val createdBy: Author? = null,
    val similar: List<SimilarGroup> = emptyList(),
)

/** GET /api/groups/pending — gated on the approve_groups capability. */
@Serializable
data class PendingGroups(val items: List<PendingGroup> = emptyList())

/** POST /api/groups/{id}/review. A rejection MUST carry a reason — the server
 *  400s with `reason_required` otherwise, because the whole point of a
 *  rejection notice is telling someone why. */
@Serializable
data class GroupReview(
    val approve: Boolean,
    val reason: String? = null,
)
