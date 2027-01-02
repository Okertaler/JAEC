package com.mailchat.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mailchat.data.dao.AccountDao
import com.mailchat.data.dao.AttachmentDao
import com.mailchat.data.dao.ChatDao
import com.mailchat.data.dao.DraftDao
import com.mailchat.data.dao.MessageDao
import com.mailchat.data.dao.MessageEmbeddingDao
import com.mailchat.data.dao.MessageRatingDao
import com.mailchat.data.dao.OutboxDao
import com.mailchat.data.dao.PollDao
import com.mailchat.data.dao.SyncStateDao
import com.mailchat.data.model.Attachment
import com.mailchat.data.model.Chat
import com.mailchat.data.model.Draft
import com.mailchat.data.model.EmailAccount
import com.mailchat.data.model.Message
import com.mailchat.data.model.MessageEmbedding
import com.mailchat.data.model.MessageRating
import com.mailchat.data.model.OutboxItem
import com.mailchat.data.model.Poll
import com.mailchat.data.model.PollVote
import com.mailchat.data.model.SyncState

@Database(
    entities = [EmailAccount::class, Chat::class, Message::class, Attachment::class, Draft::class, SyncState::class, MessageEmbedding::class, Poll::class, PollVote::class, OutboxItem::class, MessageRating::class],
    version = 40,
    exportSchema = true
)
abstract class MailchatDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun chatDao(): ChatDao
    abstract fun messageDao(): MessageDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun draftDao(): DraftDao
    abstract fun syncStateDao(): SyncStateDao
    abstract fun messageEmbeddingDao(): MessageEmbeddingDao
    abstract fun pollDao(): PollDao
    abstract fun outboxDao(): OutboxDao
    abstract fun messageRatingDao(): MessageRatingDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE email_accounts ADD COLUMN smtpHost TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE email_accounts ADD COLUMN smtpPort INTEGER NOT NULL DEFAULT 587")
                db.execSQL("ALTER TABLE email_accounts ADD COLUMN smtpSsl INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chats ADD COLUMN hidden INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chats ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN messageId TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE email_accounts ADD COLUMN syncFolders TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chats ADD COLUMN lastMessageSubject TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE chats ADD COLUMN important INTEGER NOT NULL DEFAULT 0")
            }
        }

            val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN isSpam INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN summary TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE messages ADD COLUMN summaryLanguage TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN isProcessed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN isTodo INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `drafts` (" +
                        "`chatId` INTEGER NOT NULL, " +
                        "`subject` TEXT NOT NULL DEFAULT '', " +
                        "`body` TEXT NOT NULL DEFAULT '', " +
                        "`updatedAt` INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(`chatId`), " +
                        "FOREIGN KEY(`chatId`) REFERENCES `chats`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_messageId` ON `messages` (`messageId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sync_state` (" +
                        "`accountId` INTEGER NOT NULL, " +
                        "`folder` TEXT NOT NULL, " +
                        "`uidValidity` INTEGER NOT NULL, " +
                        "`lastUid` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`accountId`, `folder`))"
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `attachments` ADD COLUMN `contentId` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `spamCategory` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `cc` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `bcc` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `message_embeddings` (" +
                        "`messageId` INTEGER NOT NULL, " +
                        "`embedding` BLOB NOT NULL, " +
                        "PRIMARY KEY(`messageId`), " +
                        "FOREIGN KEY(`messageId`) REFERENCES `messages`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE" +
                        ")"
                )
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `isStarred` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `chats` ADD COLUMN `noReply` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sync_state` ADD COLUMN `periodStart` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `customTag` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `isEncrypted` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `chats` ADD COLUMN `customTag` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `signatureStatus` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `chats` ADD COLUMN `isEncrypted` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // The default custom tag "Newsletter" was renamed to "Marketing" (to avoid
        // colliding with the spam category "newsletter"). Rename already-applied tag
        // values. customTag can hold up to two comma-separated names, so REPLACE on the
        // whole column is appropriate.
        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE messages SET customTag = REPLACE(customTag, 'Newsletter', 'Marketing') WHERE customTag LIKE '%Newsletter%'")
                db.execSQL("UPDATE chats SET customTag = REPLACE(customTag, 'Newsletter', 'Marketing') WHERE customTag LIKE '%Newsletter%'")
            }
        }

        // Polls (Umfragen): new tables for poll definitions and votes, plus two columns on
        // messages to mark poll / poll-answer messages (answers are hidden in the chat).
        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `polls` (" +
                        "`id` TEXT NOT NULL, " +
                        "`accountId` INTEGER NOT NULL, " +
                        "`chatId` INTEGER NOT NULL, " +
                        "`title` TEXT NOT NULL DEFAULT '', " +
                        "`question` TEXT NOT NULL DEFAULT '', " +
                        "`options` TEXT NOT NULL DEFAULT '[]', " +
                        "`multi` INTEGER NOT NULL DEFAULT 0, " +
                        "`creatorEmail` TEXT NOT NULL DEFAULT '', " +
                        "`pollMessageId` TEXT NOT NULL DEFAULT '', " +
                        "`status` TEXT NOT NULL DEFAULT 'open', " +
                        "`closedBy` TEXT NOT NULL DEFAULT '', " +
                        "`createdAt` INTEGER NOT NULL DEFAULT 0, " +
                        "`closedAt` INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(`id`, `accountId`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_polls_chatId` ON `polls` (`chatId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_polls_accountId` ON `polls` (`accountId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `poll_votes` (" +
                        "`pollId` TEXT NOT NULL, " +
                        "`accountId` INTEGER NOT NULL, " +
                        "`voterEmail` TEXT NOT NULL, " +
                        "`optionIndices` TEXT NOT NULL DEFAULT '[]', " +
                        "`messageId` TEXT NOT NULL DEFAULT '', " +
                        "`answeredAt` INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(`pollId`, `accountId`, `voterEmail`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_poll_votes_pollId` ON `poll_votes` (`pollId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_poll_votes_accountId` ON `poll_votes` (`accountId`)")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `pollId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `isPollAnswer` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Per-recipient poll-IDs: the creator sends one poll email per recipient, each with its
        // own poll-ID, all linked by a shared groupId (the logical poll). recipientEmail records
        // who a per-recipient poll-ID was sent to (creator's records only).
        val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `polls` ADD COLUMN `groupId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `polls` ADD COLUMN `recipientEmail` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_polls_groupId` ON `polls` (`groupId`)")
            }
        }

        // Numeric polls (Zahlen): a poll can be a numeric poll (numberMode) where each respondent
        // enters a number per option and the result is the SUM of those numbers. PollVote.values
        // stores the entered numbers (JSON array aligned to the options).
        val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `polls` ADD COLUMN `numberMode` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `poll_votes` ADD COLUMN `values` TEXT NOT NULL DEFAULT '[]'")
            }
        }

        // Person-related polls (Personenbezogene Umfrage): the result is a table (persons ×
        // options, bottom row = column sums). The answer format is unchanged — only the result
        // view differs, so only the polls table gains a flag.
        val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `polls` ADD COLUMN `personMode` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Appointment (Termin) polls: the polls table gains the appointment details (fixed
        // Ja/Nein/Vielleicht options + date/time/location), and poll_votes gains the optional
        // answer comment (e.g. "Ja, aber erst ab 15 Uhr").
        val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `polls` ADD COLUMN `appointmentMode` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `polls` ADD COLUMN `startDate` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `polls` ADD COLUMN `startTime` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `polls` ADD COLUMN `endDate` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `polls` ADD COLUMN `endTime` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `polls` ADD COLUMN `allDay` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `polls` ADD COLUMN `location` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `poll_votes` ADD COLUMN `comment` TEXT NOT NULL DEFAULT ''")
            }
        }

        // Sticky notes (Notizzettel): local notes written in a chat but never sent as an
        // email. The messages table gains the isStickyNote flag.
        val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `isStickyNote` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Sticky note colors: the messages table gains the stickyNoteColor column
        // ("yellow" default, "pink", "orange", "purple").
        val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `stickyNoteColor` TEXT NOT NULL DEFAULT 'yellow'")
            }
        }

        // Smiley rating: the messages table gains the rating column ("" = not rated, otherwise
        // the smiley emoji itself, e.g. "😄" — see EmailRating).
        val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `rating` TEXT NOT NULL DEFAULT ''")
            }
        }

        // Rating column type fix: an earlier (unreleased) build added the rating column as
        // INTEGER (the old 1–5 scale) at version 30. The 8-smiley rating stores the emoji as
        // TEXT, so the column must be TEXT. SQLite cannot change a column type in place, so the
        // messages table is rebuilt. Legacy integer values (0–5) are kept as text; they are not
        // valid smileys and are therefore treated as "not rated" (see EmailRating.isValid).
        val MIGRATION_30_31 = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("PRAGMA foreign_keys = OFF")
                db.execSQL("PRAGMA legacy_alter_table = ON")
                db.execSQL("ALTER TABLE `messages` RENAME TO `messages_old`")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`chatId` INTEGER NOT NULL, `accountId` INTEGER NOT NULL, `from` TEXT NOT NULL, " +
                        "`subject` TEXT NOT NULL, `body` TEXT NOT NULL, `bodyFull` TEXT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL, `isRead` INTEGER NOT NULL, `isIncoming` INTEGER NOT NULL, " +
                        "`messageId` TEXT NOT NULL, `isSpam` INTEGER NOT NULL, `spamCategory` TEXT NOT NULL, " +
                        "`summary` TEXT NOT NULL, `summaryLanguage` TEXT NOT NULL, `isProcessed` INTEGER NOT NULL, " +
                        "`isTodo` INTEGER NOT NULL, `isStarred` INTEGER NOT NULL, `cc` TEXT NOT NULL, `bcc` TEXT NOT NULL, " +
                        "`customTag` TEXT NOT NULL, `isEncrypted` INTEGER NOT NULL, `signatureStatus` TEXT NOT NULL, " +
                        "`pollId` TEXT NOT NULL DEFAULT '', `isPollAnswer` INTEGER NOT NULL DEFAULT 0, " +
                        "`isStickyNote` INTEGER NOT NULL DEFAULT 0, `stickyNoteColor` TEXT NOT NULL DEFAULT 'yellow', " +
                        "`rating` TEXT NOT NULL DEFAULT '', " +
                        "FOREIGN KEY(`chatId`) REFERENCES `chats`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                        "FOREIGN KEY(`accountId`) REFERENCES `email_accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "INSERT INTO `messages` (`id`, `chatId`, `accountId`, `from`, `subject`, `body`, `bodyFull`, " +
                        "`timestamp`, `isRead`, `isIncoming`, `messageId`, `isSpam`, `spamCategory`, `summary`, " +
                        "`summaryLanguage`, `isProcessed`, `isTodo`, `isStarred`, `cc`, `bcc`, `customTag`, " +
                        "`isEncrypted`, `signatureStatus`, `pollId`, `isPollAnswer`, `isStickyNote`, `stickyNoteColor`, `rating`) " +
                        "SELECT `id`, `chatId`, `accountId`, `from`, `subject`, `body`, `bodyFull`, `timestamp`, `isRead`, " +
                        "`isIncoming`, `messageId`, `isSpam`, `spamCategory`, `summary`, `summaryLanguage`, `isProcessed`, " +
                        "`isTodo`, `isStarred`, `cc`, `bcc`, `customTag`, `isEncrypted`, `signatureStatus`, `pollId`, " +
                        "`isPollAnswer`, `isStickyNote`, `stickyNoteColor`, CAST(`rating` AS TEXT) FROM `messages_old`"
                )
                db.execSQL("DROP TABLE `messages_old`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_chatId` ON `messages` (`chatId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_accountId` ON `messages` (`accountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_timestamp` ON `messages` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_messageId` ON `messages` (`messageId`)")
                db.execSQL("PRAGMA legacy_alter_table = OFF")
                db.execSQL("PRAGMA foreign_keys = ON")
            }
        }

        // Merged chats (Aliases): the chats table gains aliasEmails — a semicolon-separated list
        // of additional sender addresses that were merged into the chat. Incoming mail from any
        // of these addresses is routed to the chat instead of creating a new one.
        val MIGRATION_31_32 = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `chats` ADD COLUMN `aliasEmails` TEXT NOT NULL DEFAULT ''")
            }
        }

        // Email authentication: the messages table gains authStatus. Values written by older
        // versions contain message-supplied header results and are now treated as unverified;
        // only an explicitly server-verified status can produce a positive badge.
        val MIGRATION_32_33 = object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `authStatus` TEXT NOT NULL DEFAULT ''")
            }
        }

        // Merged accounts (pie avatar): the chats table gains mergedAccountIds — a semicolon-separated
        // list of the email-account ids merged into the chat. When a contact's addresses come from
        // different accounts, the overview avatar/ring is drawn as a pie with one segment per account.
        val MIGRATION_33_34 = object : Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `chats` ADD COLUMN `mergedAccountIds` TEXT NOT NULL DEFAULT ''")
            }
        }

        // Offline mode: persistent outbox for emails composed while offline.
        val MIGRATION_34_35 = object : Migration(34, 35) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `outbox` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`chatId` INTEGER NOT NULL, " +
                        "`accountId` INTEGER NOT NULL, " +
                        "`localMessageId` INTEGER NOT NULL, " +
                        "`recipient` TEXT NOT NULL, " +
                        "`subject` TEXT NOT NULL DEFAULT '', " +
                        "`body` TEXT NOT NULL, " +
                        "`cc` TEXT NOT NULL DEFAULT '', " +
                        "`bcc` TEXT NOT NULL DEFAULT '', " +
                        "`bodyFormat` TEXT NOT NULL DEFAULT 'PLAIN', " +
                        "`extraHeaders` TEXT NOT NULL DEFAULT '', " +
                        "`attachmentPaths` TEXT NOT NULL DEFAULT '', " +
                        "`isEncrypted` INTEGER NOT NULL DEFAULT 0, " +
                        "`createdAt` INTEGER NOT NULL DEFAULT 0, " +
                        "`attempts` INTEGER NOT NULL DEFAULT 0, " +
                        "`lastError` TEXT NOT NULL DEFAULT '', " +
                        "FOREIGN KEY(`chatId`) REFERENCES `chats`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(`accountId`) REFERENCES `email_accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(`localMessageId`) REFERENCES `messages`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_outbox_chatId` ON `outbox` (`chatId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_outbox_localMessageId` ON `outbox` (`localMessageId`)")
            }
        }

        // Multiple ratings per message (group chats): a message_ratings table keyed by the rated
        // message's Message-ID + rater email. Existing single ratings (messages.rating) are
        // migrated as rows with an unknown rater ("").
        val MIGRATION_35_36 = object : Migration(35, 36) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `message_ratings` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`messageId` TEXT NOT NULL, " +
                        "`raterEmail` TEXT NOT NULL DEFAULT '', " +
                        "`raterName` TEXT NOT NULL DEFAULT '', " +
                        "`rating` TEXT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL DEFAULT 0 )"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_message_ratings_messageId_raterEmail` " +
                        "ON `message_ratings` (`messageId`, `raterEmail`)"
                )
                // INSERT OR IGNORE: the unique index is (messageId, raterEmail). The same email
                // can exist as several message rows (e.g. synced from two folders — sync only
                // dedups by sender/subject/timestamp when the Message-ID is blank), so two rated
                // rows could share a messageId. Without OR IGNORE the migration would fail with
                // a unique-constraint violation and the app would crash on startup.
                db.execSQL(
                    "INSERT OR IGNORE INTO `message_ratings` (`messageId`, `raterEmail`, `raterName`, `rating`, `timestamp`) " +
                        "SELECT `messageId`, '', '', `rating`, `timestamp` FROM `messages` " +
                        "WHERE `rating` != '' AND `messageId` != ''"
                )
            }
        }

        // Mailing list detection: store the List-Unsubscribe / List-Id headers on the message so
        // the full email view can offer an "Abmelden" (unsubscribe) action.
        val MIGRATION_36_37 = object : Migration(36, 37) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `listUnsubscribe` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `listId` TEXT NOT NULL DEFAULT ''")
            }
        }

        /** Optional Exchange ActiveSync account type; existing IMAP accounts keep their values. */
        val MIGRATION_37_38 = object : Migration(37, 38) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `email_accounts` ADD COLUMN `protocol` TEXT NOT NULL DEFAULT 'IMAP'")
                db.execSQL("ALTER TABLE `email_accounts` ADD COLUMN `easEndpoint` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `email_accounts` ADD COLUMN `easDomain` TEXT NOT NULL DEFAULT ''")
            }
        }

        // Read receipts and optional AI audio transcription. All fields are additive and default
        // to the legacy behavior, so existing messages remain unchanged after migration.
        val MIGRATION_38_39 = object : Migration(38, 39) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `readReceiptRequested` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `readReceiptStatus` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `readReceiptAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `readReceiptBy` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `readReceiptSentAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `transcription` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `messages` ADD COLUMN `transcriptionLanguage` TEXT NOT NULL DEFAULT ''")
            }
        }

        /** Optional poll/appointment/checklist appearance; existing rows keep app defaults. */
        val MIGRATION_39_40 = object : Migration(39, 40) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `polls` ADD COLUMN `appearance` TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var INSTANCE: MailchatDatabase? = null

        fun getInstance(context: Context): MailchatDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    MailchatDatabase::class.java,
                    SqlCipherDatabase.DATABASE_NAME
                )
                .openHelperFactory(SqlCipherDatabase.createOpenHelperFactory(context.applicationContext))
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        db.execSQL("PRAGMA foreign_keys = ON")
                    }
                })
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31, MIGRATION_31_32, MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39, MIGRATION_39_40)
                .build().also { INSTANCE = it }
            }
        }

        fun closeInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }
    }
}