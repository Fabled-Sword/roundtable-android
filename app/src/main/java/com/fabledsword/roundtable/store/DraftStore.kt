package com.fabledsword.roundtable.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * An unsent message, kept per room on this device.
 *
 * Local on purpose: a draft is not content. Syncing one would need a round trip
 * per keystroke, or a rule for what happens when the same room is open on a
 * phone and a laptop at once — and nobody has asked for either. What people ask
 * for is that leaving a room doesn't throw away the sentence they were partway
 * through.
 *
 * A key per room rather than one map: a draft is written on a debounce while
 * someone types, and rewriting every room's drafts on each of those is work for
 * nothing. Blank CLEARS rather than storing an empty string, or every room ever
 * opened keeps an entry forever.
 */
@Singleton
class DraftStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    suspend fun load(roomId: String): String = runCatching {
        dataStore.data.first()[key(roomId)].orEmpty()
    }.getOrDefault("")

    suspend fun save(roomId: String, text: String) {
        runCatching {
            dataStore.edit { prefs ->
                if (text.isBlank()) prefs.remove(key(roomId)) else prefs[key(roomId)] = text
            }
        }
    }

    suspend fun clear(roomId: String) = save(roomId, "")

    private fun key(roomId: String) = stringPreferencesKey("$PREFIX$roomId")

    private companion object {
        const val PREFIX = "draft."
    }
}
