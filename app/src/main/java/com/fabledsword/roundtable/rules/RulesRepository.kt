package com.fabledsword.roundtable.rules

import com.fabledsword.roundtable.api.RulesApi
import com.fabledsword.roundtable.models.wire.RulesAck
import com.fabledsword.roundtable.models.wire.RulesPage
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Reads the community rules + ack state and records that the viewer has seen the
 *  current version. */
@Singleton
class RulesRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: RulesApi = retrofit.create()

    suspend fun list(): RulesPage = api.list()

    suspend fun ack(): RulesAck = api.ack()
}
