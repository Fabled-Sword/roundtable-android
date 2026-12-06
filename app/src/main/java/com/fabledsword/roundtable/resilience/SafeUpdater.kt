package com.fabledsword.roundtable.resilience

import android.content.Context
import com.fabledsword.roundtable.models.wire.ClientVersion
import com.fabledsword.roundtable.update.isUpgrade
import com.fabledsword.roundtable.update.saveVerifiedApk
import com.fabledsword.roundtable.update.updateApkFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * Safe mode's way to a fixed build. Talks to the two update
 * endpoints through [ServerLink], so none of the app's graph is involved, and
 * shares only the download-and-verify and version-compare functions with the
 * ordinary updater.
 */
internal class SafeUpdater(private val context: Context) {

    private val link = ServerLink(context)

    /** A newer build than this one, or why there is none. */
    sealed interface Check {
        data class Available(val version: ClientVersion) : Check
        data object UpToDate : Check
        data object NotSignedIn : Check
        data class Failed(val reason: String) : Check
    }

    suspend fun check(): Check = withContext(Dispatchers.IO) {
        if (link.server() == null || link.cookie() == null) return@withContext Check.NotSignedIn
        runCatching { latest() }
            .map { if (isUpgrade(it.versionCode, it.version)) Check.Available(it) else Check.UpToDate }
            .getOrElse { Check.Failed(it.message ?: "Could not reach the server.") }
    }

    /** Downloads [version]'s APK, verified against its announced SHA-256. */
    suspend fun download(version: ClientVersion): File = withContext(Dispatchers.IO) {
        link.get(version.apkUrl).use { response ->
            val body = response.body ?: throw IOException("The server sent no file.")
            body.byteStream().use { saveVerifiedApk(it, updateApkFile(context, version.version), version.sha256) }
        }
    }

    /** The server's address, for the "get it in the browser" fallback. */
    suspend fun server(): String? = link.server()

    private suspend fun latest(): ClientVersion =
        link.get(VERSION_PATH).use { response ->
            json.decodeFromString(ClientVersion.serializer(), response.body?.string().orEmpty())
        }

    private companion object {
        const val VERSION_PATH = "api/client/version"
        val json = Json { ignoreUnknownKeys = true }
    }
}
