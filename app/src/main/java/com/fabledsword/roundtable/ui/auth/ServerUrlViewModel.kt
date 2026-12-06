package com.fabledsword.roundtable.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.api.ServerCheck
import com.fabledsword.roundtable.api.ServerProbe
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.config.ConfigRepository
import com.fabledsword.roundtable.util.normalizeServerUrl
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ServerUrlViewModel @Inject constructor(
    private val authStore: AuthStore,
    private val probe: ServerProbe,
    private val configRepository: ConfigRepository,
) : ViewModel() {

    var url by mutableStateOf("")
        private set

    var error by mutableStateOf<String?>(null)
        private set

    /** The address is being checked; the button waits rather than moving on. */
    var checking by mutableStateOf(false)
        private set

    /** One-shot: the address answered as a Roundtable server and is now stored. */
    var accepted by mutableStateOf(false)
        private set

    fun onUrlChange(value: String) {
        url = value
        error = null
    }

    /**
     * Check the address, then keep it.
     *
     * The address is not stored until the server on the other end says it is one
     * of ours. Nothing sensitive is sent by the check — it asks the public
     * `/api/config` — and doing it here means a wrong domain fails at this box
     * rather than after a password has been typed into the next one. See
     * [ServerProbe] for what this does and does not protect against.
     */
    fun submit() {
        if (checking) return
        val normalized = normalizeServerUrl(url)
        if (normalized == null) {
            error = malformedHint()
            return
        }
        checking = true
        error = null
        viewModelScope.launch {
            when (probe.check(normalized)) {
                ServerCheck.Reachable -> {
                    authStore.setBaseUrl(normalized)
                    // Learn the community's name and colours before moving on, so
                    // the sign-in screen opens already wearing them rather than
                    // ours (or a previous server's) and then changing under you.
                    // Best-effort: sign-in fetches them again anyway.
                    runCatching { configRepository.fetch() }
                    accepted = true
                }
                ServerCheck.NotRoundtable -> error = NOT_ROUNDTABLE
                ServerCheck.Unreachable -> error = UNREACHABLE
            }
            checking = false
        }
    }

    // A typed http:// scheme is the one common "valid URL, wrong protocol"
    // mistake — call it out specifically rather than the generic hint.
    private fun malformedHint(): String =
        if (url.trim().startsWith("http://", ignoreCase = true)) {
            "Roundtable is served over https — drop the http:// prefix."
        } else {
            "Enter a valid server URL, e.g. your.community"
        }

    private companion object {
        const val NOT_ROUNDTABLE = "That address answered, but it isn't a Roundtable server."
        const val UNREACHABLE = "Couldn't reach that address. Check it and your connection."
    }
}
