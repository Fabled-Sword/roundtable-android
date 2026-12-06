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
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Holds the entered server base URL, the session cookie, and the signed-in user
 * JSON. A MutableStateFlow facade gives interceptor threads synchronous reads;
 * writes persist write-through to DataStore, and a collect on init rehydrates the
 * in-memory state after process death. (DataStore stand-in for Minstrel's Room
 * AuthStore.)
 *
 * The session cookie is the exception: it is a bearer credential, so
 * [SessionCookieStore] keeps it sealed under a Keystore key rather than in this
 * DataStore file in plain text.
 */
@Singleton
class AuthStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val cookies: SessionCookieStore,
    @ApplicationScope private val scope: CoroutineScope,
) {

    private val baseUrlState = MutableStateFlow<String?>(null)
    val baseUrl: StateFlow<String?> = baseUrlState.asStateFlow()

    val sessionCookie: StateFlow<String?> = cookies.cookie

    private val userJsonState = MutableStateFlow<String?>(null)
    val userJson: StateFlow<String?> = userJsonState.asStateFlow()

    // A tapped invite token awaiting the Join flow. Persisted so a cold start via
    // the invite deep link still routes to Join; cleared when the flow ends.
    private val pendingInviteState = MutableStateFlow<String?>(null)
    val pendingInvite: StateFlow<String?> = pendingInviteState.asStateFlow()

    // UI theme preference: "system" (default), "light", or "dark".
    private val themeModeState = MutableStateFlow(DEFAULT_THEME_MODE)
    val themeMode: StateFlow<String> = themeModeState.asStateFlow()

    // Per-instance brand colors from /api/config (hex, e.g. "#4A5D7E"); null → the
    // built-in palette. Persisted so the brand applies before the first config fetch.
    private val brandAccentState = MutableStateFlow<String?>(null)
    val brandAccent: StateFlow<String?> = brandAccentState.asStateFlow()

    // What this community calls itself. Persisted for the same reason the colors
    // are: a cold start should open wearing the instance's name, not ours and
    // then a flicker to theirs once /api/config answers.
    private val siteNameState = MutableStateFlow(DEFAULT_SITE_NAME)
    val siteName: StateFlow<String> = siteNameState.asStateFlow()

    // Whether to keep a connection open with the app closed. On by default: an
    // app whose notifications only arrive while you're looking at it isn't
    // notifying you. Off means the ongoing shade entry goes and so does
    // background delivery — the honest trade, stated as such in Settings.
    private val backgroundDeliveryState = MutableStateFlow(true)
    val backgroundDelivery: StateFlow<Boolean> = backgroundDeliveryState.asStateFlow()

    // The `created_at` of the newest notification already shown in the shade.
    // Persisted so a reboot doesn't re-announce everything still unread.
    private val lastNotifiedAtState = MutableStateFlow<String?>(null)
    val lastNotifiedAt: StateFlow<String?> = lastNotifiedAtState.asStateFlow()

    private val brandSecondaryState = MutableStateFlow<String?>(null)
    val brandSecondary: StateFlow<String?> = brandSecondaryState.asStateFlow()

    init {
        scope.launch {
            dataStore.data.collect { prefs ->
                baseUrlState.value = prefs[BASE_URL]
                userJsonState.value = prefs[USER_JSON]
                pendingInviteState.value = prefs[PENDING_INVITE]
                themeModeState.value = prefs[THEME_MODE] ?: DEFAULT_THEME_MODE
                backgroundDeliveryState.value = prefs[BACKGROUND_DELIVERY] != OFF
                lastNotifiedAtState.value = prefs[LAST_NOTIFIED_AT]
                brandAccentState.value = prefs[BRAND_ACCENT]
                brandSecondaryState.value = prefs[BRAND_SECONDARY]
                siteNameState.value = prefs[SITE_NAME] ?: DEFAULT_SITE_NAME
            }
        }
    }

    /**
     * One-shot read of persisted values, priming the in-memory state so the very
     * first authenticated request after a cold start reads correct values (before
     * the init collect has emitted).
     */
    suspend fun persisted(): Snapshot {
        val prefs = dataStore.data.first()
        val snapshot =
            Snapshot(prefs[BASE_URL], cookies.hydrate(), prefs[USER_JSON], prefs[PENDING_INVITE])
        baseUrlState.value = snapshot.baseUrl
        userJsonState.value = snapshot.userJson
        pendingInviteState.value = snapshot.pendingInvite
        // Primed with the rest so a caller that waits on this one read and then
        // acts on `backgroundDelivery` acts on the stored choice, not the default.
        backgroundDeliveryState.value = prefs[BACKGROUND_DELIVERY] != OFF
        return snapshot
    }

    fun setBaseUrl(value: String?) {
        baseUrlState.value = value
        scope.launch { write(BASE_URL, value) }
    }

    fun setSessionCookie(value: String?) = cookies.set(value)

    fun setUserJson(value: String?) {
        userJsonState.value = value
        scope.launch { write(USER_JSON, value) }
    }

    fun setPendingInvite(value: String?) {
        pendingInviteState.value = value
        scope.launch { write(PENDING_INVITE, value) }
    }

    fun setThemeMode(value: String) {
        themeModeState.value = value
        scope.launch { write(THEME_MODE, value) }
    }

    fun setBackgroundDelivery(enabled: Boolean) {
        backgroundDeliveryState.value = enabled
        scope.launch { write(BACKGROUND_DELIVERY, if (enabled) ON else OFF) }
    }

    fun setLastNotifiedAt(value: String?) {
        lastNotifiedAtState.value = value
        scope.launch { write(LAST_NOTIFIED_AT, value) }
    }

    // The name rides with the colors because it IS branding — same admin card,
    // same fetch, same reason to survive a restart.
    fun setBrand(accent: String?, secondary: String?, siteName: String) {
        brandAccentState.value = accent
        brandSecondaryState.value = secondary
        siteNameState.value = siteName.ifBlank { DEFAULT_SITE_NAME }
        scope.launch {
            write(BRAND_ACCENT, accent)
            write(BRAND_SECONDARY, secondary)
            write(SITE_NAME, siteNameState.value)
        }
    }

    private suspend fun write(
        key: Preferences.Key<String>,
        value: String?,
    ) {
        dataStore.edit { prefs ->
            if (value == null) prefs.remove(key) else prefs[key] = value
        }
    }

    data class Snapshot(
        val baseUrl: String?,
        val sessionCookie: String?,
        val userJson: String?,
        val pendingInvite: String?,
    )

    private companion object {
        const val DEFAULT_THEME_MODE = "system"
        // Only ever seen before the first /api/config lands — the column is NOT
        // NULL server-side.
        const val DEFAULT_SITE_NAME = "Roundtable"
        val BASE_URL = stringPreferencesKey("base_url")
        val USER_JSON = stringPreferencesKey("user_json")
        val PENDING_INVITE = stringPreferencesKey("pending_invite")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        // Stored as a string so it shares the one `write` helper; absent means on.
        val BACKGROUND_DELIVERY = stringPreferencesKey("background_delivery")
        val LAST_NOTIFIED_AT = stringPreferencesKey("last_notified_at")
        const val ON = "on"
        const val OFF = "off"
        val BRAND_ACCENT = stringPreferencesKey("brand_accent")
        val BRAND_SECONDARY = stringPreferencesKey("brand_secondary")
        val SITE_NAME = stringPreferencesKey("site_name")
    }
}
