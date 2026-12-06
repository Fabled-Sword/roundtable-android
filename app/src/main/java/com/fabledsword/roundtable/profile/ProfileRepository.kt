package com.fabledsword.roundtable.profile

import android.content.Context
import android.net.Uri
import com.fabledsword.roundtable.api.UsersApi
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.models.wire.NotificationPrefs
import com.fabledsword.roundtable.models.wire.ProfileUpdate
import com.fabledsword.roundtable.models.wire.SelfUser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.create
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Edits the signed-in user's profile + avatar and persists the fresh self view
 *  to [AuthStore] so the app-wide current user stays in sync. */
@Singleton
class ProfileRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    retrofit: Retrofit,
    private val authStore: AuthStore,
    private val json: Json,
) {
    private val api: UsersApi = retrofit.create()

    suspend fun updateProfile(update: ProfileUpdate): SelfUser = persist(api.updateMe(update))

    /** The notification preferences, on their own. Goes through [persist] like
     *  a profile edit, so the app-wide current user reflects the change without
     *  a refetch — the settings rows read their values from it. */
    suspend fun updatePrefs(prefs: NotificationPrefs): SelfUser = persist(api.updatePrefs(prefs))

    suspend fun uploadAvatar(uri: Uri): SelfUser {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("Couldn't read the selected image")
        val mime = context.contentResolver.getType(uri) ?: FALLBACK_MIME
        val body = bytes.toRequestBody(mime.toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("file", "avatar", body)
        return persist(api.uploadAvatar(part))
    }

    private fun persist(user: SelfUser): SelfUser {
        authStore.setUserJson(json.encodeToString(SelfUser.serializer(), user))
        return user
    }

    private companion object {
        const val FALLBACK_MIME = "application/octet-stream"
    }
}
