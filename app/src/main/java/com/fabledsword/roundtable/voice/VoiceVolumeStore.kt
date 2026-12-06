package com.fabledsword.roundtable.voice

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import com.fabledsword.roundtable.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Per-peer playback volume for voice calls, persisted per device (mirrors the web
 * client's per-peer volume). Keyed by user id; a fraction where 1.0 = 100% and the
 * ceiling is [MAX_VOLUME] (150%). Peers absent from the map default to 100%.
 * Write-through to DataStore behind an in-memory [volumes] facade the call layer
 * reads and applies live.
 */
@Singleton
class VoiceVolumeStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val volumesState = MutableStateFlow<Map<String, Float>>(emptyMap())
    val volumes: StateFlow<Map<String, Float>> = volumesState.asStateFlow()

    init {
        scope.launch {
            dataStore.data.collect { prefs ->
                volumesState.value = prefs.asMap()
                    .filterKeys { it.name.startsWith(PREFIX) }
                    .entries
                    .associate { (key, value) ->
                        key.name.removePrefix(PREFIX) to (value as? Float ?: DEFAULT_VOLUME)
                    }
            }
        }
    }

    /** Set [userId]'s playback volume (fraction, clamped to 0..[MAX_VOLUME]). */
    fun setVolume(userId: String, fraction: Float) {
        val clamped = fraction.coerceIn(0f, MAX_VOLUME)
        volumesState.value = volumesState.value + (userId to clamped)
        scope.launch { dataStore.edit { it[floatPreferencesKey(PREFIX + userId)] = clamped } }
    }

    private companion object {
        const val PREFIX = "voice_volume_"
        const val DEFAULT_VOLUME = 1f
        const val MAX_VOLUME = 1.5f
    }
}
