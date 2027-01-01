package com.mailchat.service

import android.content.Context
import com.mailchat.data.model.EmailAccount
import com.mailchat.data.model.Message
import com.mailchat.network.SmtpService

/** Sends an explicit read receipt for an incoming message that requested one. */
object ReadReceiptService {
    suspend fun sendReadReceipt(
        context: Context,
        smtpService: SmtpService,
        account: EmailAccount,
        original: Message
    ): Boolean {
        if (!original.isIncoming || original.messageId.isBlank() || !original.readReceiptRequested) return false
        if (original.readReceiptSentAt > 0) return true
        val headers = mapOf(
            "X-MailChat-Read-Receipt" to "report",
            "X-MailChat-Original-Message-ID" to original.messageId,
            "In-Reply-To" to original.messageId,
            "References" to original.messageId,
            "Auto-Submitted" to "auto-replied"
        )
        return try {
            smtpService.sendEmail(
                account = account,
                to = original.from,
                subject = context.getString(com.mailchat.R.string.read_receipt_subject, original.subject),
                body = "The email was read.",
                extraHeaders = headers,
                bodyFormat = com.mailchat.network.BodyFormat.PLAIN
            )
            true
        } catch (e: Exception) {
            com.mailchat.ai.AppLogger.log(
                context,
                "Read receipt send failed for '${original.subject.take(40)}': ${e.javaClass.simpleName}: ${e.message}"
            )
            false
        }
    }
}
