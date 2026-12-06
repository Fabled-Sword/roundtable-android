package com.fabledsword.roundtable.auth

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fabledsword.roundtable.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The session cookie, held in memory for the interceptor's synchronous reads
 * and stored sealed in [SessionVault].
 *
 * The `roundtable` DataStore file held it in plain text until then, and still
 * does in two cases: while the Keystore is unusable, so a broken Keystore
 * degrades to the old storage rather than to a sign-out; and on an install from
 * before the vault, until the first read moves it across. Nobody is signed out
 * by the upgrade.
 */
@Singleton
class SessionCookieStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val vault: SessionVault,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val state = MutableStateFlow<String?>(null)
    val cookie: StateFlow<String?> = state.asStateFlow()

    // Serialises reads and writes of the stored cookie. `known` turns true once
    // the stored cookie has been read or a new one set; from then on the
    // in-memory value is the truth and storage only follows it.
    private val lock = Mutex()

    @Volatile private var known = false

    init {
        scope.launch { hydrate() }
    }

    /** The stored cookie, read once per process; later calls return the current value. */
    suspend fun hydrate(): String? = lock.withLock {
        if (known) return@withLock state.value
        // A plain cookie in DataStore is the newer one when both exist: it is
        // written only when the vault failed, and an install upgrading from
        // before the vault has nothing in the vault yet. Moving it is
        // best-effort; if that fails the session still loads, and the move is
        // retried on the next launch.
        val legacy = runCatching { dataStore.data.first()[LEGACY_KEY] }.getOrNull()
        val stored = legacy ?: vault.read()
        if (legacy != null) store(legacy)
        state.value = stored
        known = true
        stored
    }

    fun set(value: String?) {
        state.value = value
        known = true
        // Stores whatever is current once the lock is reached, not `value`: two
        // quick calls (sign out, then straight back in) can reach the lock in
        // either order, and the later state is the one that must land.
        scope.launch { lock.withLock { store(state.value) } }
    }

    private suspend fun store(value: String?) {
        val sealed = vault.write(value)
        runCatching {
            dataStore.edit { prefs ->
                if (sealed || value == null) prefs.remove(LEGACY_KEY) else prefs[LEGACY_KEY] = value
            }
        }.onFailure { Timber.w(it, "session cookie: could not update the DataStore copy") }
    }

    private companion object {
        // The key the cookie was stored under in plain text before the vault.
        val LEGACY_KEY = stringPreferencesKey("session_cookie")
    }
}
