package com.fabledsword.roundtable.media

import android.content.Context
import android.net.Uri
import com.fabledsword.roundtable.api.MediaApi
import com.fabledsword.roundtable.models.wire.MediaAsset
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.create
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Uploads picked files to the server. Images are re-encoded into responsive
 *  renditions; audio clips are validated and stored as they are. Reads the
 *  picked content:// via the resolver; Retrofit + the interceptors handle the
 *  live target + session cookie.
 *
 *  Two callers, and the `source` argument is the whole difference between them:
 *  the chat composer attaches a picture to a message (null), while
 *  [PhotosRepository] puts one straight on a profile (`"direct"`). That choice
 *  decides whether the photo starts visible in a gallery.
 */
@Singleton
class MediaRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    retrofit: Retrofit,
) {
    private val api: MediaApi = retrofit.create()

    /** [source] is `"direct"` for a deliberate profile upload, null for a
     *  composer attachment. Null is the safe default: the server then leaves the
     *  photo private until the message lands somewhere community-wide, so a
     *  picture sent to a DM or a group never surfaces on a profile by itself. */
    suspend fun upload(
        uri: Uri,
        source: String? = null,
        kind: String? = null,
        filename: String? = null,
    ): MediaAsset {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("Couldn't read the selected file")
        val mime = context.contentResolver.getType(uri) ?: FALLBACK_MIME
        val body = bytes.toRequestBody(mime.toMediaTypeOrNull())
        // [filename] matters for `kind=file` and only there: the server reads the
        // extension off it to decide whether this instance carries that kind of
        // file at all, so a name with no extension is refused outright. A
        // picture is re-encoded from the bytes and never consults it.
        val part = MultipartBody.Part.createFormData("file", filename ?: "upload", body)
        return api.upload(
            part,
            source?.toRequestBody(TEXT_MIME.toMediaTypeOrNull()),
            // Selects the validator server-side. Null is image, which is every
            // caller but the soundboard — and both validators are strict, so a
            // wrong claim is refused by the one it selected.
            kind?.toRequestBody(TEXT_MIME.toMediaTypeOrNull()),
        )
    }

    private companion object {
        // The server re-encodes to WebP from the bytes; the content-type is advisory.
        const val FALLBACK_MIME = "application/octet-stream"
        const val TEXT_MIME = "text/plain"
    }
}
