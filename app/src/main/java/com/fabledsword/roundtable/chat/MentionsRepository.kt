package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.api.MentionsApi
import com.fabledsword.roundtable.models.wire.MentionItem
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** What an `@` can name: members, and the roles an operator allows to be
 *  mentioned. Roles come back first — the server orders them that way because
 *  there are few of them and many people. */
@Singleton
class MentionsRepository @Inject constructor(retrofit: Retrofit) {
    private val api: MentionsApi = retrofit.create()

    suspend fun search(query: String): List<MentionItem> = api.search(query).items
}
