package com.fabledsword.roundtable.resilience

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fabledsword.roundtable.auth.KeystoreSessionVault
import com.fabledsword.roundtable.di.dataStore
import kotlinx.coroutines.flow.first
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * The fewest parts that can talk to this phone's server: its address and session
 * cookie read straight from storage, and a plain OkHttp client.
 *
 * Safe mode exists because something in the app crashes and nobody knows yet
 * what, so this uses none of the app's dependency graph, Retrofit, interceptors
 * or AuthStore; any of them could be the crash. The crash reporter uses it for
 * the same reason after a healthy launch: the report should not depend on the
 * parts it is reporting on.
 */
internal class ServerLink(private val context: Context) {

    /** The server's address, without a trailing slash, or null before one is entered. */
    suspend fun server(): String? =
        runCatching { context.dataStore.data.first()[BASE_URL] }.getOrNull()?.trimEnd('/')

    // The vault first, then the plain copy SessionCookieStore keeps while the
    // Keystore is unusable or before its first move.
    suspend fun cookie(): String? =
        runCatching { KeystoreSessionVault(context).read() }.getOrNull()
            ?: runCatching { context.dataStore.data.first()[LEGACY_COOKIE] }.getOrNull()

    /** GET [path] on the server, signed in when a cookie is stored. Throws when it fails. */
    suspend fun get(path: String): Response = send(path, null)

    /** POST [json] to [path]. Throws when it fails. */
    suspend fun post(path: String, json: String): Response = send(path, json)

    private suspend fun send(path: String, json: String?): Response {
        val server = server() ?: throw IOException("No server address is stored.")
        val request = Request.Builder()
            .url(server + "/" + path.trimStart('/'))
            .apply { cookie()?.let { header("Cookie", it) } }
            .let { builder -> if (json == null) builder else builder.post(json.toRequestBody(JSON)) }
            .build()
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            response.close()
            throw IOException(failure(response.code))
        }
        return response
    }

    private fun failure(code: Int): String = when (code) {
        HTTP_UNAUTHORIZED -> "The server no longer recognises this sign-in."
        HTTP_NOT_FOUND -> "The server has no app build to offer."
        HTTP_TOO_MANY -> "The server asked to wait a while."
        else -> "The server answered $code."
    }

    private companion object {
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_NOT_FOUND = 404
        const val HTTP_TOO_MANY = 429
        const val TIMEOUT_SECONDS = 30L

        // The keys AuthStore and SessionCookieStore store these under.
        val BASE_URL = stringPreferencesKey("base_url")
        val LEGACY_COOKIE = stringPreferencesKey("session_cookie")

        val JSON = "application/json".toMediaType()

        val client: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build()
        }
    }
}
