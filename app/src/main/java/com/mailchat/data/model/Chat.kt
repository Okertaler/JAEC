package com.mailchat.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chats",
    foreignKeys = [
        ForeignKey(
            entity = EmailAccount::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["participantEmail", "accountId"], unique = true),
        Index(value = ["accountId"])
    ]
)
data class Chat(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val participantEmail: String,
    val participantName: String,
    val accountId: Long,
    val lastMessageTimestamp: Long = 0,
    val lastMessageBody: String = "",
    val lastMessageSubject: String = "",
    val unreadCount: Int = 0,
    val backgroundImageUri: String? = null,
    val hidden: Boolean = false,
    val favorite: Boolean = false,
    val important: Boolean = false,
    val noReply: Int = 0,
    val customTag: String = "",
    /** For group chats: when true, outgoing emails are encrypted for all members that have a key. */
    val isEncrypted: Boolean = false,
    /**
     * Semicolon-separated list of additional (merged) sender addresses that route to this chat.
     * When chats are merged, the participant addresses of the removed chats are stored here so
     * that incoming mail from any of them keeps landing in this chat instead of creating a new one.
     */
    val aliasEmails: String = "",
    /**
     * Semicolon-separated list of the email-account ids that were merged into this chat. When a
     * contact's addresses come from different accounts, the overview avatar/ring is drawn as a
     * "pie" with one segment (account color) per involved account. Empty for normal (single-account)
     * chats, which fall back to their own [accountId].
     */
    val mergedAccountIds: String = ""
) {
    /** [aliasEmails] as a normalized (trimmed, lowercased) list. */
    val aliasList: List<String>
        get() = aliasEmails.split(";").map { it.trim().lowercase() }.filter { it.isNotBlank() }

    /** [mergedAccountIds] as a list of account ids (empty when the chat was never merged). */
    val accountIdList: List<Long>
        get() = mergedAccountIds.split(";").mapNotNull { it.trim().toLongOrNull() }.distinct()
}