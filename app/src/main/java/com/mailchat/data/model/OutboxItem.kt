package com.mailchat.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * An email that was composed while offline (or whose send failed because there was no
 * connection). It is stored persistently — it survives an app restart — and sent
 * automatically once the device is back online ([com.mailchat.util.OutboxManager.flush]).
 *
 * The stored [body]/[subject] are the FINAL send artifacts (already encrypted when the
 * message is encrypted), so flushing is a plain SMTP send. [localMessageId] points at the
 * local chat copy (inserted with an empty messageId); on a successful send the real
 * Message-ID is written back to it. Deleting the local message cancels the queued send
 * (foreign-key cascade).
 */
@Entity(
    tableName = "outbox",
    foreignKeys = [
        ForeignKey(
            entity = Chat::class,
            parentColumns = ["id"],
            childColumns = ["chatId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = EmailAccount::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Message::class,
            parentColumns = ["id"],
            childColumns = ["localMessageId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["chatId"]),
        Index(value = ["localMessageId"])
    ]
)
data class OutboxItem(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val chatId: Long,
    val accountId: Long,
    /** The locally inserted chat copy (messageId is empty until the send succeeds). */
    val localMessageId: Long,
    val recipient: String,
    /** Final subject (encrypted when the message is encrypted). */
    val subject: String,
    /** Final body (encrypted when the message is encrypted). */
    val body: String,
    val cc: String = "",
    val bcc: String = "",
    /** [com.mailchat.network.BodyFormat] name. */
    val bodyFormat: String = "PLAIN",
    /** Serialized as "key=value" lines. */
    val extraHeaders: String = "",
    /** Paths of the final attachment files, newline-separated (copied to a persistent dir). */
    val attachmentPaths: String = "",
    val isEncrypted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val attempts: Int = 0,
    val lastError: String = ""
)