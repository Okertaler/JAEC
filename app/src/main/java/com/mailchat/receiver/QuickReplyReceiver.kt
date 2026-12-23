package com.mailchat.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.mailchat.service.QuickReplyService
import com.mailchat.util.InternalIntents
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives quick replies from notification actions (Wear OS / Garmin notification replies). It
 * extracts the typed text and sends it in the background via [QuickReplyService]. Replies to
 * chats where replying is prohibited (no-reply address, phishing) are not sent by the service —
 * instead a pink sticky note is left in the chat.
 *
 * The receiver is only ever triggered by the app's own notification-action PendingIntent, so it
 * is not exported.
 */
@AndroidEntryPoint
class QuickReplyReceiver : BroadcastReceiver() {

    @Inject lateinit var quickReplyService: QuickReplyService

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_QUICK_REPLY || !InternalIntents.isTrusted(context, intent)) return
        val text = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(EXTRA_REPLY_TEXT)?.toString()?.trim()
        if (text.isNullOrBlank()) return
        val chatId = intent.getLongExtra(EXTRA_CHAT_ID, -1L)
        if (chatId <= 0L) return
        // goAsync() keeps the process alive until the background send finishes — the default
        // onReceive window is ~10s, an SMTP send can take longer.
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            try {
                quickReplyService.sendQuickReply(chatId, text)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_QUICK_REPLY = "com.mailchat.action.QUICK_REPLY"
        const val EXTRA_CHAT_ID = "quick_reply_chat_id"
        const val EXTRA_REPLY_TEXT = "quick_reply_text"
    }
}