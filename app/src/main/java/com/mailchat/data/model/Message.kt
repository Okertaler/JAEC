package com.mailchat.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "messages",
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
        )
    ],
    indices = [
        Index(value = ["chatId"]),
        Index(value = ["accountId"]),
        Index(value = ["timestamp"]),
        Index(value = ["messageId"])
    ]
)
data class Message(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val chatId: Long = 0,
    val accountId: Long = 0,
    val from: String,
    val subject: String,
    val body: String,
    val bodyFull: String,
    val timestamp: Long,
    val isRead: Boolean = false,
    val isIncoming: Boolean = true,
    val messageId: String = "",
    val isSpam: Boolean = false,
    val spamCategory: String = "",
    val summary: String = "",
    val summaryLanguage: String = "",
    val isProcessed: Boolean = false,
    val isTodo: Boolean = false,
    val isStarred: Boolean = false,
    val cc: String = "",
    val bcc: String = "",
    val customTag: String = "",
    val isEncrypted: Boolean = false,
    val signatureStatus: String = "",
    /**
     * Email authentication status (incoming mail only). Message-supplied Authentication-Results /
     * Received-SPF headers are untrusted and produce "unverified"; only an explicitly
     * server-verified status may produce a positive badge. Empty = unknown/outgoing/sticky note.
     * Legacy compact values are treated as unverified. See [com.mailchat.util.EmailAuth].
     */
    val authStatus: String = "",
    /** The poll ID when this message is a poll or a poll answer ("" otherwise). */
    val pollId: String = "",
    /** True when this message is a poll answer (hidden in the chat, counted in the poll). */
    val isPollAnswer: Boolean = false,
    /**
     * True when this message is a local sticky note (Notizzettel): written in the chat but
     * never sent as an email. Shown with a colored bubble and the "nicht gesendet" label.
     */
    val isStickyNote: Boolean = false,
    /**
     * The color of a sticky note (only meaningful when [isStickyNote] is true). One of
     * "yellow" (default), "pink", "orange", "purple" — see [com.mailchat.util.StickyNoteColors].
     */
    val stickyNoteColor: String = "yellow",
    /**
     * User rating of this message as a smiley ("" = not rated): one of 😄 😂 😭 👍 🚀 💩 😉 ❤️
     * 👎 😢 😋 😮 🤯 (see [com.mailchat.util.EmailRating]). Shown below the message in the chat. For emails the
     * rating is forwarded as a system email to the chat participant(s), encrypted according to the
     * chat's encryption policy; sticky notes are rated locally only (no email).
     *
     * Kept for backward compatibility (legacy single-rating display paths, e.g. sticky notes).
     * The authoritative source for the chat UI is the message_ratings table (multiple ratings per
     * message, e.g. in group chats), delivered as a flow by the ViewModel.
     */
    val rating: String = "",
    /**
     * Mailing list detection: the first entry of the List-Unsubscribe header ("" = not a mailing
     * list email). Either a "mailto:..." address or an "https://..." URL. Shown in the full email
     * view with an "Abmelden" (unsubscribe) action.
     */
    val listUnsubscribe: String = "",
    /** The List-Id header (the mailing list's identifier, "" = unknown). */
    val listId: String = "",
    /** True when this message asked the recipient for a read receipt. */
    val readReceiptRequested: Boolean = false,
    /** "requested", "read", "declined", "failed" or "" when no receipt was requested. */
    val readReceiptStatus: String = "",
    /** Timestamp of the received read receipt, or 0 when none has arrived. */
    val readReceiptAt: Long = 0,
    /** Address that returned the read receipt. */
    val readReceiptBy: String = "",
    /** Timestamp of an automatically sent read receipt, or 0 when none was sent. */
    val readReceiptSentAt: Long = 0,
    /** Optional AI transcription of an audio attachment, in [transcriptionLanguage]. */
    val transcription: String = "",
    val transcriptionLanguage: String = ""
)