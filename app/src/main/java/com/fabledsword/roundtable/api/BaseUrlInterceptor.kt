package com.fabledsword.roundtable.api

import com.fabledsword.roundtable.auth.AuthStore
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Retargets requests built against the [PLACEHOLDER_HOST] sentinel to the live
 * [AuthStore.baseUrl] (the server the user entered). Retrofit is built once with
 * the placeholder, so the server URL can change without an app relaunch. External
 * URLs (e.g. Coil image fetches) keep their authored host.
 */
@Singleton
class BaseUrlInterceptor @Inject constructor(
    private val authStore: AuthStore,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (original.url.host != PLACEHOLDER_HOST) return chain.proceed(original)
        val base = authStore.baseUrl.value?.toHttpUrlOrNull()
        val rewritten: HttpUrl =
            if (base != null) {
                original.url
                    .newBuilder()
                    .scheme(base.scheme)
                    .host(base.host)
                    .port(base.port)
                    .build()
            } else {
                original.url
            }
        return chain.proceed(original.newBuilder().url(rewritten).build())
    }

    companion object {
        const val PLACEHOLDER_HOST = "placeholder.invalid"
    }
}
