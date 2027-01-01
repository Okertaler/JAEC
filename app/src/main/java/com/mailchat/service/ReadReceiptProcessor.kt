package com.mailchat.service

import android.content.Context
import com.mailchat.data.repository.MessageRepository
import com.mailchat.network.FetchedMessage
import com.mailchat.util.NotificationHelper
import com.mailchat.util.ReadReceipt

/** Applies incoming MDN reports to the original outgoing message and suppresses the report itself. */
object ReadReceiptProcessor {
    suspend fun process(
        context: Context,
        repository: MessageRepository,
        fetchedMsg: FetchedMessage
    ): Boolean {
        val receipt = fetchedMsg.readReceipt ?: return false
        val id = ReadReceipt.normalizeMessageId(receipt.originalMessageId)
        val target = repository.findByMessageId(id)
            ?: repository.findByMessageId("<$id>")
            ?: repository.findByMessageId(receipt.originalMessageId)
        if (target != null && !target.isIncoming) {
            val status = ReadReceipt.statusForDisposition(receipt.disposition)
            val updated = target.copy(
                readReceiptRequested = true,
                readReceiptStatus = status,
                readReceiptAt = fetchedMsg.message.timestamp.takeIf { it > 0 } ?: System.currentTimeMillis(),
                readReceiptBy = receipt.finalRecipient.ifBlank { receipt.sender }
            )
            repository.updateMessage(updated)
            if (status != ReadReceipt.STATUS_UNKNOWN) {
                NotificationHelper.postReadReceipt(
                    context = context,
                    chatId = target.chatId,
                    subject = target.subject,
                    status = status
                )
            }
            com.mailchat.ai.AppLogger.log(
                context,
                "Read receipt applied to '${target.subject.take(40)}': $status"
            )
        } else {
            com.mailchat.ai.AppLogger.log(
                context,
                "Read receipt ignored: original message not found (${receipt.originalMessageId.take(60)})"
            )
        }
        // A receipt is metadata, never a normal chat message or a new-email notification.
        return true
    }
}
