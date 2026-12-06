package com.fabledsword.roundtable.chat

import android.os.Handler
import android.os.Looper
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whether a person has the app in front of them: true while any screen of the
 * app is started, false when it is in the background — including when only the
 * notification service is keeping the process alive.
 *
 * The server's idea of "online", and of a day counted towards a member's
 * streak, comes from this and not from the chat socket being open, because
 * the socket stays open around the clock for notifications.
 */
@Singleton
class AppVisibility @Inject constructor() {
    private val state = MutableStateFlow(false)
    val looking: StateFlow<Boolean> = state.asStateFlow()

    init {
        val observe = Runnable {
            // addObserver replays the current state, so a process that is
            // already in the foreground reports true at once.
            ProcessLifecycleOwner.get().lifecycle.addObserver(
                object : DefaultLifecycleObserver {
                    override fun onStart(owner: LifecycleOwner) {
                        state.value = true
                    }

                    override fun onStop(owner: LifecycleOwner) {
                        state.value = false
                    }
                },
            )
        }
        // A lifecycle may only be observed from the main thread.
        val main = Looper.getMainLooper()
        if (Looper.myLooper() == main) observe.run() else Handler(main).post(observe)
    }
}
