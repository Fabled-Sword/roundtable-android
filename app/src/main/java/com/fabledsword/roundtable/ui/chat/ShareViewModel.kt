package com.fabledsword.roundtable.ui.chat

import androidx.lifecycle.ViewModel
import com.fabledsword.roundtable.share.ShareInbox
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** The share waiting for a conversation, for the "Share to…" sheet (PendingShare). */
@HiltViewModel
class ShareViewModel @Inject constructor(val inbox: ShareInbox) : ViewModel()
