package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Where a photo was posted, as the server is willing to tell THIS viewer.
 *
 * A room's name is information in its own right — private groups are hidden
 * from the directory and a DM is a named person — so the server omits this
 * entirely for a room the viewer isn't in. Null means "not being told", and the
 * UI must render nothing at all: a "hidden channel" placeholder would confirm
 * the room exists, which is the thing being withheld.
 *
 * Server: media/gallery.origins_for.
 */
@Serializable
data class PhotoOrigin(
    @SerialName("room_id") val roomId: String,
    val kind: String = "standing",
    val label: String? = null,
    // Several spaces each have a `general`; without this they're indistinguishable.
    @SerialName("group_name") val groupName: String? = null,
)

/**
 * One photo in a gallery. Server: models/media_asset.MediaAsset.gallery_dict.
 *
 * [owner] rides along only in a channel gallery, where the photos aren't all
 * one person's.
 */
@Serializable
data class Photo(
    val id: String,
    val width: Int = 0,
    val height: Int = 0,
    val renditions: Map<String, String> = emptyMap(),
    // direct = uploaded straight to a profile; shared = swept up from a message.
    val source: String = "shared",
    // members = anyone signed in; private = the owner alone. Governs the GALLERY,
    // never the message — hiding a photo does not retract it from the room it
    // was shared into, and no control here may imply otherwise.
    val visibility: String = "private",
    @SerialName("created_at") val createdAt: String? = null,
    val origin: PhotoOrigin? = null,
    // The filter key this photo sorts under: a room id, "uploads" if it was
    // never shared, or null if withheld. Distinct from [origin] precisely so
    // "never shared" and "you can't be told" aren't confused — a client can't
    // decrement the right filter chip from the ambiguous version.
    val bucket: String? = null,
    val owner: Author? = null,
)

/**
 * One filter option.
 *
 * [key] is the value to send back as `?bucket=` — always use it rather than
 * deriving one from [roomId], which stopped being enough the moment there were
 * two reserved words: `uploads` and `tagged` both have a null room id and would
 * otherwise collapse into each other.
 */
@Serializable
data class PhotoBucket(
    val key: String = "",
    @SerialName("room_id") val roomId: String? = null,
    val label: String? = null,
    @SerialName("group_name") val groupName: String? = null,
    val count: Int = 0,
)

/**
 * Someone who is in a photo. Server: media/people.person_dict.
 *
 * Deliberately not called a tag: `tags` already means the purpose labels on
 * threads, and this names a PERSON.
 *
 * [canRemove] is the server's answer for THIS viewer — the person themselves,
 * the photo's owner, or a moderator. Not derived on the client: working it out
 * here would need the photo's owner and the viewer's capabilities, and three
 * clients deriving one permission rule is how they come to disagree about it.
 */
@Serializable
data class PhotoPerson(
    val user: Author? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("can_remove") val canRemove: Boolean = false,
)

/** Who's in one photo. */
@Serializable
data class PhotoPeoplePage(val items: List<PhotoPerson> = emptyList())

/** People this photo can be shown to — the picker's only source of names.
 *  Filtered server-side, and never substitutable with the general member
 *  search: offering the whole directory and failing on submit would report
 *  private-room membership one name at a time. */
@Serializable
data class PhotoCandidates(val items: List<Author> = emptyList())

/** Body of POST /api/media/<id>/people. */
@Serializable
data class AddPersonRequest(@SerialName("user_id") val userId: String)

/**
 * A page of someone's photos.
 *
 * [total] and [buckets] arrive on the FIRST PAGE ONLY and are null afterwards —
 * they don't change as you scroll, so later pages don't recount. Both must stay
 * nullable: the Json config sets `coerceInputValues = true`, so a non-nullable
 * `Int` would decode an explicit null to 0 and quietly blank the filter the
 * moment someone loaded more.
 *
 * [total] is authoritative and the buckets need NOT sum to it: a photo from a
 * room this viewer can't be told about is still in the stream if its owner made
 * it visible, but has no bucket to belong to.
 */
@Serializable
data class PhotoPage(
    val items: List<Photo> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
    val total: Int? = null,
    val buckets: List<PhotoBucket>? = null,
)

/** A page of one channel's photos. No buckets — the channel IS the bucket. */
@Serializable
data class RoomPhotoPage(
    val items: List<Photo> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
)

/** Body of PATCH /api/media/<id>. */
@Serializable
data class VisibilityRequest(val visibility: String)
