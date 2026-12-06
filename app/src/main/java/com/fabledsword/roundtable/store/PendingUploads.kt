package com.fabledsword.roundtable.store

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Copies anything picked for sending somewhere the app can still read it later.
 *
 * **This is not an optimisation, it is what makes the promise keepable.** The
 * picker hands back a `content://` URI with read access granted to this
 * process — not to the app, and not across a restart. Queueing the URI itself
 * would mean an attachment that sends fine while the app is alive and fails
 * forever after a force-quit, which is precisely the case the outbox exists for.
 *
 * So the bytes are ours before anything is promised, and the copy is deleted
 * when the message lands or is discarded.
 *
 * Was `PendingImages` until files could be attached too; the same copy-first
 * reasoning covers both, so there is one of these rather than two. The on-disk
 * directory keeps its old name deliberately — renaming it would strand anything
 * an existing install still has queued, which is the one thing here that cannot
 * be fetched again.
 */
@Singleton
class PendingUploads @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dir: File get() = File(context.filesDir, DIR).apply { mkdirs() }

    /** Take our own copy of [uri], returning a URI we will still be able to read
     *  tomorrow — or null if the source could not be read at all, which is a
     *  reason to refuse the send now rather than queue something unsendable. */
    fun keep(clientId: String, uri: Uri): Uri? = runCatching {
        val target = File(dir, clientId)
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use(input::copyTo)
        } ?: throw IOException("Couldn't read the selected file")
        target.toUri()
    }.getOrNull()

    /**
     * What the picked file is called, for showing and for uploading.
     *
     * The name is not cosmetic for a file attachment: the server reads the
     * extension off it to decide whether this instance carries that kind of file
     * at all, so a copy stored under our own opaque name has to carry the
     * original along or every send is refused for having no extension.
     *
     * Null when the provider won't say — a picker is not obliged to.
     */
    fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0)?.takeIf(String::isNotBlank) else null
            }
    }.getOrNull()

    /** Done with it — sent, or given up on. Missing is success. */
    fun discard(clientId: String) {
        runCatching { File(dir, clientId).delete() }
    }

    private companion object {
        const val DIR = "outbox-images"
    }
}
