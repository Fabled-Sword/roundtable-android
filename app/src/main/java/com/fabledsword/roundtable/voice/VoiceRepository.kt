package com.fabledsword.roundtable.voice

import com.fabledsword.roundtable.api.VoiceApi
import com.fabledsword.roundtable.models.wire.TurnCredentials
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Mints ephemeral TURN credentials for a voice call. The server returns 204 (empty
 *  body) when voice is off or no relay is configured; Retrofit surfaces that as a
 *  null body, which we map to null so the caller falls back to the STUN servers from
 *  the public config (STUN-only). Creds are short-lived, so re-mint on each join. */
@Singleton
class VoiceRepository @Inject constructor(retrofit: Retrofit) {
    private val api: VoiceApi = retrofit.create()

    /** TURN creds for this join, or null when the server has no relay (STUN-only). */
    suspend fun turnCredentials(): TurnCredentials? {
        val response = api.turnCredentials()
        return if (response.isSuccessful) response.body() else null
    }
}
