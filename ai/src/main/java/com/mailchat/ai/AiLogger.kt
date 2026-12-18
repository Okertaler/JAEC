package com.mailchat.ai

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppLogger {

    private val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    private val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private var lastClearedDay: String = ""

    fun log(context: Context, message: String) {
        try {
            val dir = File(context.filesDir, "logs")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "app_log.txt")
            val today = dayFormat.format(Date())
            if (today != lastClearedDay) {
                lastClearedDay = today
                if (file.exists()) file.delete()
            }
            val timestamp = format.format(Date())
            file.appendText("[$timestamp] $message\n")
            // Trim only when the file grew past a size threshold. The cheap length() check keeps
            // the common path O(1); reading the WHOLE file on every log call (the old behaviour)
            // was O(n) per line and a significant CPU drain when logging frequently (e.g. the
            // IMAP IDLE loop logging on every wake).
            if (file.length() > MAX_LOG_BYTES) {
                val lines = file.readLines()
                file.writeText(lines.takeLast(500).joinToString("\n"))
            }
        } catch (_: Exception) {
        }
    }

    fun getLog(context: Context): String {
        return try {
            val file = File(context.filesDir, "logs/app_log.txt")
            if (file.exists()) file.readText() else "(empty)"
        } catch (_: Exception) {
            "(error reading log)"
        }
    }

    fun getLogFile(context: Context): File? {
        return try {
            val file = File(context.filesDir, "logs/app_log.txt")
            if (file.exists() && file.length() > 0) file else null
        } catch (_: Exception) {
            null
        }
    }

    fun clear(context: Context) {
        try {
            File(context.filesDir, "logs/app_log.txt").delete()
        } catch (_: Exception) {
        }
    }

    /** Trim the log once it grows past this size (keeps the last 500 lines). */
    private const val MAX_LOG_BYTES = 200 * 1024L
}
