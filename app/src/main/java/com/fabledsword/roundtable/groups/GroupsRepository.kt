package com.fabledsword.roundtable.groups

import android.content.Context
import android.net.Uri
import com.fabledsword.roundtable.api.GroupsApi
import com.fabledsword.roundtable.models.wire.Group
import com.fabledsword.roundtable.models.wire.GroupCreate
import com.fabledsword.roundtable.models.wire.GroupUpdate
import com.fabledsword.roundtable.models.wire.MembershipUpdate
import com.fabledsword.roundtable.models.wire.NewOwner
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.create
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Browses spaces and manages the viewer's membership.
 *
 *  Entry negotiation (invitations, join requests) lives in
 *  [GroupOffersRepository], and a space's channels in [GroupChannelsRepository]
 *  — both different jobs from browsing and managing membership.
 */
@Singleton
class GroupsRepository @Inject constructor(
    retrofit: Retrofit,
    @ApplicationContext private val context: Context,
) {
    private val api: GroupsApi = retrofit.create()

    suspend fun list(): List<Group> = api.list().items

    suspend fun create(
        name: String,
        description: String,
        visibility: String,
        joinPolicy: String,
    ): Group = api.create(
        GroupCreate(
            name = name,
            description = description,
            visibility = visibility,
            joinPolicy = joinPolicy,
        ),
    )

    suspend fun get(id: String): Group = api.get(id)

    suspend fun update(
        id: String,
        name: String,
        description: String?,
        visibility: String,
        joinPolicy: String? = null,
    ): Group = api.update(
        id,
        GroupUpdate(
            name = name,
            description = description,
            visibility = visibility,
            joinPolicy = joinPolicy,
        ),
    )

    suspend fun delete(id: String) = api.delete(id)

    suspend fun join(id: String): Group = api.join(id)

    suspend fun leave(id: String) = api.leave(id)

    suspend fun setMuted(id: String, muted: Boolean): Group = api.setMuted(id, MembershipUpdate(muted))

    suspend fun removeMember(id: String, targetId: String) = api.removeMember(id, targetId)

    /** Hand the space on. Without it the only way out of owning a space is
     *  deleting it, which takes every message and post with it, and a
     *  suspended owner would freeze their space for good. */
    suspend fun transferOwnership(id: String, userId: String) =
        api.transferOwnership(id, NewOwner(userId))

    /** The space's picture. Read here rather than in the view model so the Uri
     *  never has to travel — the repository is the only layer that already knows
     *  how to turn one into a multipart body (see ProfileRepository). */
    suspend fun uploadAvatar(id: String, uri: Uri): Group {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("Couldn't read the selected image")
        val mime = context.contentResolver.getType(uri) ?: FALLBACK_MIME
        val part = MultipartBody.Part.createFormData(
            "file",
            "avatar",
            bytes.toRequestBody(mime.toMediaTypeOrNull()),
        )
        return api.uploadAvatar(id, part)
    }

    private companion object {
        const val FALLBACK_MIME = "application/octet-stream"
    }
}
