package com.fabledsword.roundtable.users

import com.fabledsword.roundtable.models.wire.Author
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Type-to-find search of the member directory, for a screen that picks people
 * by name. Each keystroke restarts a short pause, so the directory is asked
 * once the member stops typing rather than once per letter, and an answer to
 * an older query never overwrites a newer one.
 */
class MemberSearch(
    private val members: MemberRepository,
    private val scope: CoroutineScope,
    /** The shortest query worth asking about; anything shorter answers empty at once. */
    private val minLength: Int = MIN_QUERY,
) {
    private var job: Job? = null

    /**
     * Search for [value] after the pause. [onSearching] runs as the request goes
     * out; [onResult] gets the members found, an empty list for a query too
     * short to search, or null when the search failed (show [ERROR]).
     */
    fun onQuery(value: String, onSearching: () -> Unit, onResult: (List<Author>?) -> Unit) {
        job?.cancel()
        val query = value.trim()
        if (query.length < minLength) {
            onResult(emptyList())
            return
        }
        job = scope.launch {
            delay(DEBOUNCE_MS)
            onSearching()
            val result = runCatching { members.search(query) }
            // A search cancelled by the next keystroke is not a failed one: let
            // the cancellation through rather than reporting an error for it.
            (result.exceptionOrNull() as? CancellationException)?.let { throw it }
            onResult(result.getOrNull())
        }
    }

    companion object {
        const val ERROR = "Couldn't search. Try again."
        private const val MIN_QUERY = 2
        private const val DEBOUNCE_MS = 300L
    }
}
