package com.fabledsword.roundtable.emoji

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fabledsword.roundtable.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What this member has reached for, newest first — the memory behind the quick
 * reaction row.
 *
 * Per DEVICE, not per account, and never sent anywhere. It is a convenience
 * about a thumb, not a fact about a person: the server has no business knowing
 * it and no other client would be improved by it.
 *
 * Write-through to the preferences DataStore behind an in-memory facade, the
 * same shape [com.fabledsword.roundtable.chat.CollapsedSpacesStore] uses — the
 * row redraws from memory and never waits on disk.
 */
@Singleton
class QuickReactionStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val recentState = MutableStateFlow<List<String>>(emptyList())

    /** Raw history, newest first. Pass through [quickReactions] for the row. */
    val recent: StateFlow<List<String>> = recentState.asStateFlow()

    init {
        scope.launch {
            dataStore.data.collect { prefs ->
                recentState.value = prefs[KEY]?.split(SEPARATOR)?.filter { it.isNotBlank() } ?: emptyList()
            }
        }
    }

    fun record(token: String) {
        val next = withUse(recentState.value, token)
        recentState.value = next
        scope.launch { dataStore.edit { it[KEY] = next.joinToString(SEPARATOR) } }
    }

    private companion object {
        val KEY = stringPreferencesKey("quick_reactions")

        /** A newline, because the tokens are emoji glyphs and `:shortcode:`
         *  strings — neither can contain one, and a JSON round trip for a list
         *  of short strings would be ceremony. */
        const val SEPARATOR = "\n"
    }
}
