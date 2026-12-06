package com.fabledsword.roundtable.welcome

import com.fabledsword.roundtable.api.WelcomeApi
import com.fabledsword.roundtable.models.wire.Welcome
import com.fabledsword.roundtable.models.wire.WelcomeAck
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Reads the privacy disclosure + this member's ack state, and records that they
 *  have seen the current version. Shaped on [com.fabledsword.roundtable.rules.RulesRepository],
 *  which the disclosure was deliberately modelled on server-side. */
@Singleton
class WelcomeRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: WelcomeApi = retrofit.create()

    suspend fun read(): Welcome = api.read()

    suspend fun ack(): WelcomeAck = api.ack()
}
