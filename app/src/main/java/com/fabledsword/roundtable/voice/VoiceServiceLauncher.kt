package com.fabledsword.roundtable.voice

import android.content.Context
import com.fabledsword.roundtable.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bridges the app-global call state to the Android foreground service: starts
 * [VoiceCallService] whenever a call becomes active, so the mic keeps running in
 * the background and an ongoing notification is shown. The service stops itself
 * when the call ends.
 * Activated by being injected at app startup ([com.fabledsword.roundtable.RoundtableApplication]).
 */
@Singleton
class VoiceServiceLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
    controller: VoiceController,
    @ApplicationScope scope: CoroutineScope,
) {
    init {
        scope.launch {
            controller.state
                .map { it.inCall }
                .distinctUntilChanged()
                .filter { it }
                .collect { VoiceCallService.start(context) }
        }
    }
}
