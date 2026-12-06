package com.fabledsword.roundtable.search

import com.fabledsword.roundtable.api.SearchApi
import com.fabledsword.roundtable.models.wire.EventSearchPage
import com.fabledsword.roundtable.models.wire.GroupSearchPage
import com.fabledsword.roundtable.models.wire.MessageSearchPage
import com.fabledsword.roundtable.models.wire.PeopleSearchPage
import com.fabledsword.roundtable.models.wire.PostSearchPage
import com.fabledsword.roundtable.models.wire.SearchResults
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Full-text search: grouped multi-type typeahead + per-type paged "see all". */
@Singleton
class SearchRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: SearchApi = retrofit.create()

    /** Grouped multi-type search for the typeahead: a capped bucket per kind. */
    suspend fun searchAll(query: String, limit: Int): SearchResults =
        api.searchAll(query, SEARCH_TYPES, limit)

    suspend fun searchPostsPage(query: String, offset: Int, limit: Int = PAGE_SIZE): PostSearchPage =
        api.searchPostsPage(query, "posts", offset, limit)

    suspend fun searchPeoplePage(query: String, offset: Int, limit: Int = PAGE_SIZE): PeopleSearchPage =
        api.searchPeoplePage(query, "people", offset, limit)

    suspend fun searchGroupsPage(query: String, offset: Int, limit: Int = PAGE_SIZE): GroupSearchPage =
        api.searchGroupsPage(query, "groups", offset, limit)

    suspend fun searchEventsPage(query: String, offset: Int, limit: Int = PAGE_SIZE): EventSearchPage =
        api.searchEventsPage(query, "events", offset, limit)

    suspend fun searchMessagesPage(query: String, offset: Int, limit: Int = PAGE_SIZE): MessageSearchPage =
        api.searchMessagesPage(query, "messages", offset, limit)

    private companion object {
        const val SEARCH_TYPES = "posts,people,groups,events,messages"
        const val PAGE_SIZE = 30
    }
}
