package com.fabledsword.roundtable.auth

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One-way channel from the activity (which receives the `roundtable://auth`
 * deep link via onNewIntent) to the LoginViewModel (which holds the PKCE
 * verifier and drives the exchange). A hot [SharedFlow] with a one-slot buffer:
 * the Login screen's collector is already subscribed before any Custom Tab is
 * opened, so the single redirect is always delivered.
 */
@Singleton
class SsoRedirectBus @Inject constructor() {
    private val mutableResults =
        MutableSharedFlow<SsoRedirectResult>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )

    val results: SharedFlow<SsoRedirectResult> = mutableResults.asSharedFlow()

    fun publish(result: SsoRedirectResult) {
        mutableResults.tryEmit(result)
    }
}
