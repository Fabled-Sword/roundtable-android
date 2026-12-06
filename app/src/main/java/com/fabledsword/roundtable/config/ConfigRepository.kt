package com.fabledsword.roundtable.config

import com.fabledsword.roundtable.api.ConfigApi
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.models.wire.PublicConfig
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Reads the public bootstrap config (`/api/config`) — SSO providers, the
 *  community's name, brand colors, etc. Persists the instance's branding to
 *  [AuthStore] so the app adopts it and keeps it across restarts. */
@Singleton
class ConfigRepository @Inject constructor(
    retrofit: Retrofit,
    private val authStore: AuthStore,
) {
    private val api: ConfigApi = retrofit.create()

    suspend fun fetch(): PublicConfig {
        val config = api.config()
        authStore.setBrand(config.brandAccent, config.brandSecondary, config.siteName)
        return config
    }
}
