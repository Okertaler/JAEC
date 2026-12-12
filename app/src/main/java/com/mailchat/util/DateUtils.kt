package com.mailchat.util

import android.content.Context
import com.mailchat.R
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale

object DateUtils {

    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("d. MMM yyyy", Locale.getDefault())
    // Compact date with a 2-digit year (e.g. "9. Dez 26") — used for the 3–6 day range and for
    // chat bubbles (which append the time), where the full 4-digit year would be too long.
    private val shortDateFormat = SimpleDateFormat("d. MMM yy", Locale.getDefault())
    private val fullFormat = SimpleDateFormat("d. MMMM yyyy, HH:mm", Locale.getDefault())

    fun formatTime(timestamp: Long): String = timeFormat.format(Date(timestamp))

    fun formatDate(timestamp: Long): String = dateFormat.format(Date(timestamp))

    fun formatShortDate(timestamp: Long): String = shortDateFormat.format(Date(timestamp))

    fun formatFull(timestamp: Long): String = fullFormat.format(Date(timestamp))

    /** Whole calendar days between [timestamp] and today (0 = today, 1 = yesterday, …). */
    private fun dayDiff(timestamp: Long): Int {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(System.currentTimeMillis()).atZone(zone).toLocalDate()
        val then = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(then, today).toInt()
    }

    fun formatRelative(context: Context, timestamp: Long): String {
        // Compare calendar dates (not raw milliseconds) so the result is correct
        // regardless of the time of day and daylight-saving transitions. The old
        // implementation divided the millisecond difference by 24 h, which was off
        // by one day near midnight and across DST changes.
        val diffDays = dayDiff(timestamp)
        val time = formatTime(timestamp)

        return when {
            diffDays < 0 -> time
            diffDays == 0 -> "${context.getString(R.string.today)} $time"
            diffDays == 1 -> "${context.getString(R.string.yesterday)} $time"
            diffDays == 2 -> "${context.getString(R.string.day_before_yesterday)} $time"
            // 3–6 days ago: show the date (compact, 2-digit year) instead of "N T".
            diffDays < 7 -> formatShortDate(timestamp)
            else -> formatDate(timestamp)
        }
    }

    /**
     * Date label for a chat bubble: always includes the time of the email (in addition to the
     * relative day / date). Today → "Heute HH:mm", yesterday → "Gestern HH:mm", …, 3+ days →
     * compact date + time (e.g. "9. Dez 26 14:30").
     */
    fun formatChatBubble(context: Context, timestamp: Long): String {
        val diffDays = dayDiff(timestamp)
        val time = formatTime(timestamp)
        return when {
            diffDays < 0 -> time
            diffDays == 0 -> "${context.getString(R.string.today)} $time"
            diffDays == 1 -> "${context.getString(R.string.yesterday)} $time"
            diffDays == 2 -> "${context.getString(R.string.day_before_yesterday)} $time"
            else -> "${formatShortDate(timestamp)} $time"
        }
    }
}
