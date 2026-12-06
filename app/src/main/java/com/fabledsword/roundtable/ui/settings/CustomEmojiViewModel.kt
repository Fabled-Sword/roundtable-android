package com.fabledsword.roundtable.ui.settings

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.Capabilities
import com.fabledsword.roundtable.auth.can
import com.fabledsword.roundtable.emoji.EmojiRepository
import com.fabledsword.roundtable.models.wire.CustomEmoji
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/**
 * Adding and removing this instance's own emoji.
 *
 * Gated on the `manage_emoji` capability, which the server enforces anyway —
 * [canManage] exists so the section is not OFFERED to somebody who would only
 * be refused. A control that always fails is worse than no control.
 */
@HiltViewModel
class CustomEmojiViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: EmojiRepository,
    auth: AuthController,
) : ViewModel() {

    val emoji: StateFlow<Map<String, CustomEmoji>> = repository.byShortcode

    val canManage: Boolean = auth.currentUser()?.can(Capabilities.MANAGE_EMOJI) == true

    var shortcode by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Lowercased and stripped as you type, because that is what the server
     *  stores — letting somebody type `Party Blob` and then rejecting it is a
     *  rule the field could simply have kept. */
    fun onShortcodeChange(value: String) {
        shortcode = value.lowercase().filter { it.isLetterOrDigit() || it == '_' }.take(SHORTCODE_MAX)
        error = null
    }

    val canSubmit: Boolean get() = !busy && shortcode.length >= SHORTCODE_MIN

    fun add(uri: Uri) {
        if (!canSubmit) return
        busy = true
        error = null
        viewModelScope.launch {
            val read = runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                val mime = context.contentResolver.getType(uri) ?: FALLBACK_MIME
                requireNotNull(bytes) to mime
            }
            read.onFailure { error = "Couldn't read that image." }
                .onSuccess { (bytes, mime) ->
                    runCatching { repository.create(bytes, mime, shortcode, name = null) }
                        .onSuccess { shortcode = "" }
                        .onFailure { error = reasonFor(it) }
                }
            busy = false
        }
    }

    fun remove(id: String) {
        busy = true
        viewModelScope.launch {
            runCatching { repository.delete(id) }.onFailure { error = reasonFor(it) }
            busy = false
        }
    }

    fun dismissError() {
        error = null
    }

    /** The server's own words, translated. It answers with a machine code and a
     *  status, and each one is a different thing for the member to DO. */
    private fun reasonFor(failure: Throwable): String {
        val status = (failure as? HttpException)?.code()
        return when (status) {
            HTTP_CONFLICT -> "Something already uses :$shortcode:."
            HTTP_TOO_LARGE -> "That image is over 2 MB."
            HTTP_BAD_REQUEST -> "That file isn't an image this server can use."
            HTTP_FORBIDDEN -> "You don't have permission to manage emoji."
            else -> "That didn't work. Try again."
        }
    }

    private companion object {
        const val FALLBACK_MIME = "application/octet-stream"
        const val SHORTCODE_MIN = 2
        const val SHORTCODE_MAX = 30
        const val HTTP_BAD_REQUEST = 400
        const val HTTP_FORBIDDEN = 403
        const val HTTP_CONFLICT = 409
        const val HTTP_TOO_LARGE = 413
    }
}
