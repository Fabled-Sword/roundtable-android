package com.fabledsword.roundtable.chat

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.fabledsword.roundtable.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Which spaces the room list is keeping shut, per device.
 *
 * COLLAPSED is what's stored, not expanded — so a space someone joins tomorrow
 * arrives open. Storing the opposite would hide channels a person has never
 * seen, making the control that reveals them the thing they have to find first.
 *
 * Write-through to the shared preferences DataStore behind an in-memory facade,
 * the same shape [com.fabledsword.roundtable.voice.VoiceVolumeStore] uses: the
 * UI reads a StateFlow and never waits on disk to redraw a chevron.
 */
@Singleton
class CollapsedSpacesStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val idsState = MutableStateFlow<Set<String>>(emptySet())
    val collapsed: StateFlow<Set<String>> = idsState.asStateFlow()

    init {
        scope.launch {
            dataStore.data.collect { prefs -> idsState.value = prefs[KEY] ?: emptySet() }
        }
    }

    fun toggle(spaceId: String) {
        val current = idsState.value
        val next = if (spaceId in current) current - spaceId else current + spaceId
        idsState.value = next
        scope.launch { dataStore.edit { it[KEY] = next } }
    }

    private companion object {
        val KEY = stringSetPreferencesKey("collapsed_spaces")
    }
}
