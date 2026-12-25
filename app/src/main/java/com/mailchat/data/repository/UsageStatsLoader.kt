package com.mailchat.data.repository

import android.content.Context
import com.mailchat.data.database.MailchatDatabase
import com.mailchat.data.database.SqlCipherDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

data class AccountUsageStats(
    val displayName: String,
    val emailAddress: String,
    val incoming: Int,
    val outgoing: Int,
    val spam: Int,
    val phishing: Int,
    val unwantedAd: Int,
    val newsletter: Int,
    val lastSyncTimestamp: Long
)

data class UsageStats(
    val since: Long,
    val accounts: List<AccountUsageStats>,
    val databaseBytes: Long,
    val appBytes: Long
)

/** Loads usage statistics without keeping message bodies in memory. */
object UsageStatsLoader {
    private const val PERIOD_MILLIS = 10L * 24L * 60L * 60L * 1000L

    suspend fun load(context: Context): UsageStats = withContext(Dispatchers.IO) {
        val db = MailchatDatabase.getInstance(context)
        val since = System.currentTimeMillis() - PERIOD_MILLIS
        val rows = db.messageDao().getUsageStats(since).associateBy { it.accountId }
        val accounts = db.accountDao().getAllAccounts().first().map { account ->
            val row = rows[account.id]
            AccountUsageStats(
                displayName = account.displayName,
                emailAddress = account.emailAddress,
                incoming = row?.incoming ?: 0,
                outgoing = row?.outgoing ?: 0,
                spam = row?.spam ?: 0,
                phishing = row?.phishing ?: 0,
                unwantedAd = row?.unwantedAd ?: 0,
                newsletter = row?.newsletter ?: 0,
                lastSyncTimestamp = account.lastSyncTimestamp
            )
        }
        val databaseFile = context.getDatabasePath(SqlCipherDatabase.DATABASE_NAME)
        val databaseBytes = listOf(
            databaseFile,
            File(databaseFile.path + "-wal"),
            File(databaseFile.path + "-shm")
        ).sumOf { if (it.exists()) it.length() else 0L }
        val appBytes = directorySize(context.filesDir) + directorySize(context.cacheDir) + databaseBytes
        UsageStats(
            since = since,
            accounts = accounts,
            databaseBytes = databaseBytes,
            appBytes = appBytes
        )
    }

    private fun directorySize(file: File): Long {
        if (!file.exists()) return 0L
        if (!file.isDirectory) return file.length()
        return file.listFiles().orEmpty().sumOf { directorySize(it) }
    }
}
