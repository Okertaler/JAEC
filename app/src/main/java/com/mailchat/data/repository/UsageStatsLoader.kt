package com.mailchat.data.repository

import android.content.Context
import com.mailchat.data.database.MailchatDatabase
import com.mailchat.data.database.SqlCipherDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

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

data class DailyUsageStats(
    val accountId: Long,
    val day: String,
    val incoming: Int,
    val outgoing: Int,
    val spam: Int,
    val phishing: Int,
    val unwantedAd: Int,
    val newsletter: Int
)

data class UsageStats(
    val since: Long,
    val accounts: List<AccountUsageStats>,
    val databaseBytes: Long,
    val appBytes: Long,
    val daily: List<DailyUsageStats> = emptyList()
)

/** Loads usage statistics without keeping message bodies in memory. */
object UsageStatsLoader {
    private const val PERIOD_DAYS = 10

    suspend fun load(context: Context): UsageStats = withContext(Dispatchers.IO) {
        val db = MailchatDatabase.getInstance(context)
        val firstDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -(PERIOD_DAYS - 1))
        }
        val since = firstDay.timeInMillis
        val rows = db.messageDao().getUsageStats(since).associateBy { it.accountId }
        val dailyRows = db.messageDao().getUsageDailyStats(since)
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
            appBytes = appBytes,
            daily = dailyRows.map { row ->
                DailyUsageStats(
                    accountId = row.accountId,
                    day = row.day,
                    incoming = row.incoming,
                    outgoing = row.outgoing,
                    spam = row.spam,
                    phishing = row.phishing,
                    unwantedAd = row.unwantedAd,
                    newsletter = row.newsletter
                )
            }
        )
    }

    private fun directorySize(file: File): Long {
        if (!file.exists()) return 0L
        if (!file.isDirectory) return file.length()
        return file.listFiles().orEmpty().sumOf { directorySize(it) }
    }
}
