package com.fabledsword.roundtable.media

import android.net.Uri
import com.fabledsword.roundtable.api.PhotosApi
import com.fabledsword.roundtable.models.wire.AddPersonRequest
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.MediaAsset
import com.fabledsword.roundtable.models.wire.Photo
import com.fabledsword.roundtable.models.wire.PhotoPage
import com.fabledsword.roundtable.models.wire.PhotoPerson
import com.fabledsword.roundtable.models.wire.RoomPhotoPage
import com.fabledsword.roundtable.models.wire.VisibilityRequest
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Photo galleries: a member's own stream, and a channel's.
 *
 * Both are views of the same fact — where a picture was posted. Nothing here
 * uploads a photo *into* a conversation; that stays [MediaRepository], which
 * the chat composer calls. This adds only the deliberate "put this on my
 * profile" path, which is the act that earns being visible.
 */
@Singleton
class PhotosRepository @Inject constructor(
    private val media: MediaRepository,
    retrofit: Retrofit,
) {
    private val api: PhotosApi = retrofit.create()

    suspend fun forUser(userId: String, bucket: String? = null, cursor: String? = null): PhotoPage =
        api.forUser(userId, bucket, cursor)

    suspend fun forRoom(roomId: String, cursor: String? = null): RoomPhotoPage =
        api.forRoom(roomId, cursor)

    /** Upload straight to the profile gallery. `direct` is what distinguishes
     *  this from a composer attachment, and it is why the photo starts visible:
     *  putting a picture on your own profile IS the explicit act. */
    suspend fun upload(uri: Uri): MediaAsset = media.upload(uri, source = DIRECT)

    suspend fun setVisibility(assetId: String, visibility: String): Photo =
        api.setVisibility(assetId, VisibilityRequest(visibility))

    suspend fun delete(assetId: String) = api.delete(assetId)

    suspend fun people(assetId: String): List<PhotoPerson> = api.people(assetId).items

    /** Blank [query] lists the first few rather than nothing: the point of the
     *  picker is to answer "who can I add", and making someone guess a name to
     *  find out is a worse version of the same question. */
    suspend fun candidates(assetId: String, query: String): List<Author> =
        api.peopleCandidates(assetId, query.takeIf { it.isNotBlank() }).items

    suspend fun addPerson(assetId: String, userId: String): PhotoPerson =
        api.addPerson(assetId, AddPersonRequest(userId))

    /** Permanent — the entry is tombstoned, not deleted, so nobody can put the
     *  name back. Warn before calling. */
    suspend fun removePerson(assetId: String, userId: String) = api.removePerson(assetId, userId)

    companion object {
        const val DIRECT = "direct"
        const val MEMBERS = "members"
        const val PRIVATE = "private"
        // The reserved bucket key for photos that were never shared anywhere.
        const val UPLOADS = "uploads"
        // Photos OTHER people posted that this member is in. The only bucket
        // that isn't their own pictures, so the owner controls don't apply in it.
        const val TAGGED = "tagged"
    }
}
