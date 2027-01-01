package com.mailchat.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.mailchat.MainActivity
import com.mailchat.R
import com.mailchat.receiver.QuickReplyReceiver

object NotificationHelper {
    private const val CHANNEL_ID = "new_emails"
    private const val SYNC_CHANNEL_ID = "sync_status"
    private const val POLL_CHANNEL_ID = "poll_reminders"
    private const val READ_RECEIPT_CHANNEL_ID = "read_receipts"
    private const val SYNC_ERROR_NOTIFICATION_ID = 4712
    // Fixed ID for the "N new emails" summary notification, so repeated summaries replace each
    // other instead of stacking up in the notification shade.
    private const val SUMMARY_NOTIFICATION_ID = 9001

    /**
     * A newly received incoming email. Collected during a sync and passed to
     * [postNewEmailNotifications] so the caller can post a single notification (or a summary
     * with a count) at the end instead of one notification per email.
     */
    data class NewEmailInfo(
        val chatId: Long,
        val sender: String,
        val subject: String,
        val preview: String,
        val timestamp: Long
    )

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_desc)
        }
        val syncChannel = NotificationChannel(
            SYNC_CHANNEL_ID,
            context.getString(R.string.sync_error_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        )
        val pollChannel = NotificationChannel(
            POLL_CHANNEL_ID,
            context.getString(R.string.poll_reminder_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        )
        val readReceiptChannel = NotificationChannel(
            READ_RECEIPT_CHANNEL_ID,
            context.getString(R.string.read_receipt_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        )
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
        manager.createNotificationChannel(syncChannel)
        manager.createNotificationChannel(pollChannel)
        manager.createNotificationChannel(readReceiptChannel)
    }

    /**
     * Reminds the user about an open poll that was sent to them and has not been answered yet.
     * Tapping it opens the chat containing the poll. [pollId] is used to derive a stable
     * notification ID (offset so it cannot collide with chat-based notification IDs).
     */
    fun postPollReminder(context: Context, chatId: Long, pollId: String, title: String, question: String) {
        val intent = InternalIntents.protect(
            context,
            Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra("chat_id", chatId)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        )
        val notificationId = 100_000_000 + (pollId.hashCode() and 0x7fffffff) % 1_000_000
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = title.ifBlank { question.take(80) }
        val notification = NotificationCompat.Builder(context, POLL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.poll_reminder_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(question.ifBlank { text }))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }

    fun postSyncError(context: Context, message: String) {
        val intent = InternalIntents.protect(
            context,
            Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        )
        val pendingIntent = PendingIntent.getActivity(
            context,
            SYNC_ERROR_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, SYNC_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.sync_error_title))
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(SYNC_ERROR_NOTIFICATION_ID, notification)
    }

    /** Notifies the sender when an MDN read receipt arrives for one of their outgoing emails. */
    fun postReadReceipt(context: Context, chatId: Long, subject: String, status: String) {
        // Sync can run without MainActivity having created the channels yet.
        createChannel(context)
        val title = when (status) {
            com.mailchat.util.ReadReceipt.STATUS_READ -> context.getString(R.string.read_receipt_read)
            com.mailchat.util.ReadReceipt.STATUS_DECLINED -> context.getString(R.string.read_receipt_declined)
            com.mailchat.util.ReadReceipt.STATUS_FAILED -> context.getString(R.string.read_receipt_failed)
            else -> context.getString(R.string.read_receipt_unknown)
        }
        val intent = InternalIntents.protect(
            context,
            Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra("chat_id", chatId)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        )
        val notificationId = 900_000_000 + (chatId.toInt() and 0x0fffffff)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = if (subject.isBlank()) title else "$title: $subject"
        val notification = NotificationCompat.Builder(context, READ_RECEIPT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }

    fun postNewEmail(
        context: Context,
        chatId: Long,
        sender: String,
        subject: String,
        preview: String
    ) {
        val intent = InternalIntents.protect(
            context,
            Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra("chat_id", chatId)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        )
        val pendingIntent = PendingIntent.getActivity(
            context,
            chatId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
        if (SettingsUtils.isNotificationMaskingEnabled(context)) {
            // Privacy mode: only reveal THAT a mail arrived — no sender, subject or preview.
            builder.setContentTitle(context.getString(R.string.notification_masked_title))
        } else {
            builder.setContentTitle(sender)
                .setContentText(preview.ifBlank { subject })
                .setStyle(NotificationCompat.BigTextStyle().bigText(preview.ifBlank { subject }))
        }
        // Quick-reply action: a standard notification reply (RemoteInput). This is the platform
        // mechanism used by Wear OS and Garmin notification replies — the watch shows the usual
        // reply input / preset suggestions. The typed text is sent in the background by
        // QuickReplyReceiver; replies to chats where replying is prohibited are not sent —
        // a pink sticky note is left in the chat instead.
        builder.addAction(buildQuickReplyAction(context, chatId))
        val notification = builder.build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(chatId.toInt(), notification)
    }

    /**
     * Builds the "Quick reply" notification action with an attached [RemoteInput]. The action's
     * PendingIntent targets [QuickReplyReceiver]; the request code is the chat id so each chat
     * gets its own PendingIntent (the system attaches the typed reply to the intent).
     */
    private fun buildQuickReplyAction(context: Context, chatId: Long): NotificationCompat.Action {
        val replyIntent = InternalIntents.protect(
            context,
            Intent(context, QuickReplyReceiver::class.java).apply {
                action = QuickReplyReceiver.ACTION_QUICK_REPLY
                putExtra(QuickReplyReceiver.EXTRA_CHAT_ID, chatId)
            }
        )
        // FLAG_MUTABLE: the system must be able to attach the RemoteInput result to the intent.
        val replyPendingIntent = PendingIntent.getBroadcast(
            context,
            chatId.toInt(),
            replyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        val remoteInput = RemoteInput.Builder(QuickReplyReceiver.EXTRA_REPLY_TEXT)
            .setLabel(context.getString(R.string.quick_reply_label))
            .build()
        return NotificationCompat.Action.Builder(
            R.drawable.ic_notification,
            context.getString(R.string.quick_reply_action),
            replyPendingIntent
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .build()
    }

    /**
     * Dismisses the single-email notification for [chatId] (the one posted by [postNewEmail]).
     * Called when the user opens the chat and reads the email, so the notification goes away
     * even if the app was opened via the icon instead of by tapping the notification.
     */
    fun cancelChatNotification(context: Context, chatId: Long) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(chatId.toInt())
    }

    /** Whether the "N new emails" summary notification ([SUMMARY_NOTIFICATION_ID]) is currently shown. */
    fun isSummaryActive(context: Context): Boolean {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return manager.activeNotifications.any { it.id == SUMMARY_NOTIFICATION_ID }
    }

    /**
     * Updates the "N new emails" summary notification to reflect the current unread state.
     * If [count] is 0 the summary is dismissed; otherwise it is re-posted with the given count
     * and the most recent unread emails. Used after the user reads an email so the summary
     * stays accurate (or disappears once everything is read).
     */
    fun updateSummaryNotification(context: Context, count: Int, emails: List<NewEmailInfo>) {
        if (count <= 0) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.cancel(SUMMARY_NOTIFICATION_ID)
            return
        }
        postNewEmailsSummary(context, count, emails)
    }

    /**
     * Posts notifications for a batch of newly received incoming emails:
     * - 0 emails: nothing
     * - 1 to 10 emails: ONE notification per email, each with the Quick-Reply action — so the
     *   smartwatch (Wear OS / Garmin) can reply directly to each mail.
     * - more than 10 emails: ONE summary notification with the count and the most recent emails,
     *   so a bulk import (e.g. selecting a new folder) does not flood the notification shade.
     *
     * The threshold (10) keeps individual — replyable — notifications for normal mail volume and
     * only collapses genuinely large batches into a single summary.
     */
    fun postNewEmailNotifications(context: Context, emails: List<NewEmailInfo>) {
        when {
            emails.isEmpty() -> {}
            emails.size <= 10 -> {
                // Individual notifications (each with Quick-Reply) so the watch can answer.
                emails.forEach { e ->
                    postNewEmail(context, e.chatId, e.sender, e.subject, e.preview)
                }
            }
            else -> postNewEmailsSummary(context, emails.size, emails)
        }
    }

    /**
     * A single summary notification for multiple new emails: the title shows the count, the
     * collapsed text shows the most recent email and the expanded view lists the most recent
     * few. Tapping it opens the app (chat list).
     */
    private fun postNewEmailsSummary(context: Context, count: Int, emails: List<NewEmailInfo>) {
        if (emails.isEmpty()) return
        val title = context.getString(R.string.new_emails_count, count)
        // Deep-link target: tapping the summary opens the chat of the most recent unread email
        // (instead of just resuming whatever screen — e.g. settings — was last shown).
        val targetChatId = emails.maxByOrNull { it.timestamp }?.chatId ?: -1L
        val intent = InternalIntents.protect(
            context,
            Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                if (targetChatId > 0) putExtra("chat_id", targetChatId)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        )
        val pendingIntent = PendingIntent.getActivity(
            context,
            SUMMARY_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setNumber(count)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
        if (!SettingsUtils.isNotificationMaskingEnabled(context)) {
            // Privacy mode off: show the most recent senders/subjects in the collapsed + expanded view.
            val sorted = emails.sortedByDescending { it.timestamp }
            val lineFor = { e: NewEmailInfo ->
                val statusText = e.preview.ifBlank { e.subject }.take(60)
                "${e.sender}: $statusText"
            }
            val bigText = sorted.take(5).joinToString("\n") { lineFor(it) }
            builder.setContentText(lineFor(sorted.first()))
                .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
        }
        // Privacy mode on: the title keeps only the COUNT (no content); no sender/subject/preview.
        val notification = builder.build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(SUMMARY_NOTIFICATION_ID, notification)
    }
}
