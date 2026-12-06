package com.fabledsword.roundtable.auth

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The upgrade must not sign anybody out, and the plain copy must not outlive it.
 *
 * Against a real DataStore in a temp directory, as DraftStoreTest is: what
 * matters is what is left on DISK. The vault is a fake because the Keystore has
 * no JVM implementation; SealedBoxTest covers the sealing itself.
 */
class SessionCookieStoreTest {

    @TempDir
    lateinit var tmp: File

    private lateinit var dataStore: DataStore<Preferences>
    private val vault = FakeSessionVault()
    private val legacyKey = stringPreferencesKey("session_cookie")

    @BeforeEach
    fun setUp() {
        dataStore = PreferenceDataStoreFactory.create(produceFile = { File(tmp, "test.preferences_pb") })
    }

    private suspend fun plainCopy(): String? = dataStore.data.first()[legacyKey]

    @Test
    fun `an install from before the vault keeps its session and loses the plain copy`() = runTest {
        dataStore.edit { it[legacyKey] = "rt_session=1" }
        val store = SessionCookieStore(dataStore, vault, backgroundScope)

        assertEquals("rt_session=1", store.hydrate())
        assertEquals("rt_session=1", vault.stored.value)
        assertNull(plainCopy())
    }

    @Test
    fun `a sealed cookie is read back`() = runTest {
        vault.stored.value = "rt_session=2"
        val store = SessionCookieStore(dataStore, vault, backgroundScope)

        assertEquals("rt_session=2", store.hydrate())
        assertEquals("rt_session=2", store.cookie.value)
    }

    @Test
    fun `an unusable Keystore keeps the plain copy rather than signing out`() = runTest {
        dataStore.edit { it[legacyKey] = "rt_session=1" }
        vault.usable = false
        val store = SessionCookieStore(dataStore, vault, backgroundScope)

        assertEquals("rt_session=1", store.hydrate())
        assertEquals("rt_session=1", plainCopy())
    }

    @Test
    fun `signing in seals it, and signing out clears it`() = runTest {
        val store = SessionCookieStore(dataStore, vault, backgroundScope)
        store.hydrate()

        store.set("rt_session=3")
        vault.stored.first { it == "rt_session=3" }
        assertNull(plainCopy())

        store.set(null)
        vault.stored.first { it == null }
        assertNull(store.cookie.value)
    }

    @Test
    fun `a cookie set before the stored one is read wins`() = runTest {
        // The stored value is older than anything set since launch; reading it
        // late must not put an ended session back.
        vault.stored.value = "rt_session=old"
        val store = SessionCookieStore(dataStore, vault, backgroundScope)

        store.set("rt_session=new")

        assertEquals("rt_session=new", store.hydrate())
    }

    private class FakeSessionVault : SessionVault {
        val stored = MutableStateFlow<String?>(null)
        var usable = true

        override fun read(): String? = stored.value

        override fun write(value: String?): Boolean {
            if (!usable) return false
            stored.value = value
            return true
        }
    }
}
