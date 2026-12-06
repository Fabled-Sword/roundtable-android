package com.fabledsword.roundtable.update

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.fabledsword.roundtable.BuildConfig
import com.fabledsword.roundtable.api.UpdateApi
import com.fabledsword.roundtable.util.isNewerVersion
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.create
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.DigestInputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/** An available newer build. */
data class UpdateInfo(
    val version: String,
    val sizeBytes: Long,
    val sha256: String? = null,
)

/** The server's answer to "is there a newer build": three, because "nothing
 *  newer" and "couldn't ask" must not read the same on screen. A debug build
 *  never asks, and gets [NoAnswer]. */
sealed interface UpdateAnswer {
    data class Offer(val info: UpdateInfo) : UpdateAnswer
    data object Current : UpdateAnswer
    data object NoAnswer : UpdateAnswer
}

/**
 * Talks to the server's client-update endpoints (S2). The check is gated on
 * release builds: a debug build's versionName is "dev", so it would always look
 * out of date — and there's no meaningful self-update in development anyway.
 */
@Singleton
class UpdateRepository @Inject constructor(
    retrofit: Retrofit,
    @ApplicationContext private val context: Context,
) {
    private val api: UpdateApi = retrofit.create()

    /** What the server says about updates (see [UpdateAnswer]). Never throws. */
    suspend fun check(): UpdateAnswer {
        val remote = if (BuildConfig.DEBUG) null else runCatching { api.version() }.getOrNull()
        val offered = remote?.takeIf { isUpgrade(it.versionCode, it.version) }
        // The server answered and has nothing newer, so any APK still in the
        // cache is the build now running (or an older one): delete it. Only
        // then, not after a failed request, which says nothing about the cache.
        if (remote != null && offered == null) tidy()
        return when {
            offered != null -> UpdateAnswer.Offer(UpdateInfo(offered.version, offered.sizeBytes, offered.sha256))
            remote != null -> UpdateAnswer.Current
            else -> UpdateAnswer.NoAnswer
        }
    }

    /**
     * Whether this device is on a connection an update may help itself to.
     *
     * The APK is ~25MB. Spending that out of somebody's mobile allowance for a
     * background update they never asked for is the kind of thing that gets an
     * app deleted, and Android gives no warning before it happens — so the
     * automatic download waits for an unmetered network and the prompt does the
     * asking otherwise.
     */
    fun onUnmeteredNetwork(): Boolean {
        // Chained rather than guarded: "no connectivity manager", "no active
        // network" and "metered" are one answer — don't spend their data — so
        // they are one expression rather than three exits.
        val caps = context.getSystemService(ConnectivityManager::class.java)
            ?.let { it.getNetworkCapabilities(it.activeNetwork) }
        return caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
    }

    /** The already-downloaded APK for [version], or null.
     *
     *  Named by version rather than a fixed `roundtable.apk`: a file left by an
     *  earlier update would otherwise look like this one, and the member would
     *  be offered an install that changes nothing. */
    fun cached(version: String): File? = apkFile(version).takeIf { it.isFile }

    /**
     * Fetch the APK into the cache and return it.
     *
     * Written to a `.part` file and renamed only once the stream completes, so a
     * download interrupted by a dropped connection or a kill cannot be mistaken
     * for a finished one — the failure mode otherwise is an installer refusing a
     * truncated package, which reads as a corrupt release rather than a lost
     * connection.
     *
     * When the server says what the APK's SHA-256 should be, the bytes are
     * hashed as they arrive and a mismatch throws before the rename — so a
     * damaged download is a failed download, offered again, never a file the
     * installer is handed.
     */
    suspend fun download(version: String, sha256: String? = null): File =
        withContext(Dispatchers.IO) {
            api.downloadApk().byteStream().use { input -> saveVerifiedApk(input, apkFile(version), sha256) }
        }

    /**
     * Deletes any downloaded update. Called when the server offers nothing,
     * which includes the first check after the update installed: the APK has
     * done its job, and 25MB left in the cache is space taken for nothing.
     */
    private fun tidy() {
        File(context.cacheDir, "updates").listFiles()?.forEach { it.delete() }
    }

    private fun apkFile(version: String): File = updateApkFile(context, version)
}

/**
 * Whether the server's build is worth offering: newer, and different.
 *
 * Two questions, one per value:
 * - The CODE decides order. It is minutes-since-2020 stamped at build time, so
 *   it rises across every branch and lane, and it is the value Android itself
 *   compares, so only a strictly higher one can install at all.
 * - The NAME decides whether there is news. It comes from the newest commit
 *   that touched the shipped app, so a rebuild that changed nothing in the app
 *   (a CI edit, a docs commit) carries a higher code and the same name. That is
 *   this app again, and offering it would teach people that the prompt means
 *   nothing. Names are compared for equality only, never ordered.
 *
 * Comparing NAMES is only the fallback, for a server whose sidecar carries no
 * code. It is a worse question to ask: a name is formatted for people, and a
 * parser that refuses a suffix like `-dev` silently stops offering updates.
 */
internal fun isUpgrade(
    remoteCode: Int?,
    remoteName: String,
    localCode: Int = BuildConfig.VERSION_CODE,
    localName: String = BuildConfig.VERSION_NAME,
): Boolean =
    if (remoteCode != null) {
        remoteCode > localCode && remoteName != localName
    } else {
        isNewerVersion(remoteName, localName)
    }

/** Where the APK for [version] is kept. Shared with safe mode's updater, which
 *  runs without the app's dependency graph. */
internal fun updateApkFile(context: Context, version: String): File {
    val dir = File(context.cacheDir, "updates").apply { mkdirs() }
    return File(dir, "roundtable-$version.apk")
}

/**
 * Streams [input] to [target] through a `.part` file, hashing as it goes, and
 * renames only once the stream is complete and the digest is the one announced.
 * Throws on a mismatch, leaving nothing an installer could be handed.
 */
internal fun saveVerifiedApk(input: InputStream, target: File, sha256: String?): File {
    val partial = File(target.parentFile, target.name + ".part")
    val digest = MessageDigest.getInstance("SHA-256")
    DigestInputStream(input, digest).use { hashed ->
        partial.outputStream().use { output -> hashed.copyTo(output) }
    }
    if (!checksumMatches(sha256, digest.digest())) {
        partial.delete()
        throw IOException("Update download did not match its checksum")
    }
    // Anything left by an older version is dead weight in the cache.
    target.parentFile?.listFiles()?.forEach { if (it != partial) it.delete() }
    partial.renameTo(target)
    return target
}

/** Whether [actual] is the digest the server announced. No announcement is a
 *  match: an older server cannot say, and the download is trusted as before. */
internal fun checksumMatches(expected: String?, actual: ByteArray): Boolean =
    expected == null || expected.equals(actual.joinToString("") { "%02x".format(it) }, ignoreCase = true)
