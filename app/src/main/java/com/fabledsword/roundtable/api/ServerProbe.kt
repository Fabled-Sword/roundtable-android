package com.fabledsword.roundtable.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

/** What asking a server address got us. */
sealed interface ServerCheck {
    /** It answered, and it is running Roundtable. */
    data object Reachable : ServerCheck

    /** Something answered, but it isn't this software. */
    data object NotRoundtable : ServerCheck

    /** Nothing answered — wrong address, no network, or the host is down. */
    data object Unreachable : ServerCheck
}

/**
 * Ask an address whether it is a Roundtable server, before anything is sent to it.
 *
 * **What this is for.** The member types a domain and then types a password. If
 * the domain is wrong, the old order of events meant the password was already on
 * the wire before anything noticed — the error surfaced as "couldn't sign in,
 * check the server address", which is a poor time to learn it. Asking the
 * unauthenticated `/api/config` first moves that failure to the address box,
 * with nothing sensitive sent.
 *
 * **What this is NOT.** It is not a defence against a hostile host: anything that
 * can answer a login POST can answer this too, and serve the marker. Only TLS
 * says you reached the host you named. This catches typos, dead hosts, and
 * addresses that point at something else entirely.
 *
 * Uses the app's shared client on purpose — its interceptors only act on the
 * placeholder host, so a real address passes through them untouched, and this
 * gets the same timeouts everything else does.
 */
@Singleton
class ServerProbe @Inject constructor(
    private val client: OkHttpClient,
    private val json: Json,
) {
    suspend fun check(baseUrl: String): ServerCheck = withContext(Dispatchers.IO) {
        val request = Request.Builder().url("$baseUrl$CONFIG_PATH").get().build()
        runCatching {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful && looksLikeRoundtable(body)) {
                    ServerCheck.Reachable
                } else {
                    ServerCheck.NotRoundtable
                }
            }
        }.getOrElse { ServerCheck.Unreachable }
    }

    /**
     * Two ways to recognise it, and the second one matters.
     *
     * `service` is the explicit marker. A server that predates it is still a
     * Roundtable server, and refusing it would lock members out of their own
     * community until the operator upgraded — so a config-shaped payload
     * (`registration_mode` carrying one of its three values) is accepted too.
     * Neither is a security check; both are about not being fooled by a random
     * 200.
     */
    private fun looksLikeRoundtable(body: String): Boolean = runCatching {
        val obj = json.parseToJsonElement(body).jsonObject
        obj["service"]?.jsonPrimitive?.contentOrNull == SERVICE ||
            obj["registration_mode"]?.jsonPrimitive?.contentOrNull in REGISTRATION_MODES
    }.getOrDefault(false)

    private companion object {
        const val CONFIG_PATH = "/api/config"
        const val SERVICE = "roundtable"
        val REGISTRATION_MODES = setOf("invite", "open", "closed")
    }
}
