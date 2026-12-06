package com.fabledsword.roundtable.ui.chat

import androidx.lifecycle.ViewModel
import com.fabledsword.roundtable.chat.ChatUnread
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Surfaces the app-global unread chat count to the shell for the Chat tab badge. */
@HiltViewModel
class ChatBadgeViewModel @Inject constructor(unread: ChatUnread) : ViewModel() {
    val count: StateFlow<Int> = unread.count
}
