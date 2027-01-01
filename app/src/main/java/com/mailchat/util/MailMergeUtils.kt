package com.mailchat.util

import com.mailchat.data.model.Chat

/** Pure recipient resolution for mail-merge sends. */
object MailMergeUtils {
    fun recipients(chat: Chat, accountEmail: String): List<String> {
        val own = EmailGrouping.normalize(accountEmail)
        val recipients = if (EmailGrouping.isGroupKey(chat.participantEmail)) {
            chat.participantEmail.split(";")
                .map { EmailGrouping.normalize(it.trim()) }
                .filter { it.isNotBlank() && it != own }
        } else {
            listOf(EmailGrouping.normalize(chat.participantEmail))
        }
        return recipients.filter { it.isNotBlank() }.distinct()
    }
}
