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
    private var headerLine: String = ""
    private var headerWritten = false

    private val emailAddress = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+")
    private val coordinates = Regex("(-?\\d{1,3}\\.\\d{4,})\\s*[,/]\\s*(-?\\d{1,3}\\.\\d{4,})")
    private val secretLine = Regex(
        "(?i)\\b(api[_-]?key|authorization|password|passphrase|pin|secret|token)\\s*[:=].*$"
    )
    private val bearerValue = Regex("(?i)\\bbearer\\s+[^\\s]+")
    private val sensitiveLine = Regex(
        "(?i)\\b(subject|body|raw|preview|result|text|messageid|msgid|mid|path|uri|url|to|from|sender|recipient|file|filename|partfilename|fn|cid|contentid|name|label|folder|msg|account|email|id)\\s*[:=].*$"
    )

    /** Removes common sensitive values while preserving line boundaries for log viewing. */
    fun sanitizeForLog(message: String): String =
        message.split('\n').joinToString("\n") { sanitizeLine(it) }

    private fun sanitizeLine(line: String): String {
        var value = line.map { char ->
            if (char.isISOControl() || char == '\u2028' || char == '\u2029') ' ' else char
        }.joinToString("")
        value = secretLine.replace(value) { "${it.groupValues[1]}=[redacted]" }
        value = bearerValue.replace(value, "Bearer [redacted]")
        value = sensitiveLine.replace(value) { "${it.groupValues[1]}=[redacted]" }
        value = emailAddress.replace(value, "[redacted-email]")
        value = coordinates.replace(value, "[redacted-coordinates]")
        return value.take(1_000)
    }

    /** Setzt die Kopfzeile (Version/Build-Info) in die Logdatei. */
    fun init(context: Context, versionLine: String) {
        headerLine = versionLine
        headerWritten = false
        ensureHeader(context)
    }

    private fun ensureHeader(context: Context) {
        if (headerWritten || headerLine.isEmpty()) return
        try {
            val dir = File(context.filesDir, "logs")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "app_log.txt")
            if (!file.exists() || file.length() == 0L) {
                file.appendText("[${format.format(Date())}] $headerLine\n")
            } else {
                val lines = file.readLines()
                if (lines.none { it.contains(headerLine) }) {
                    val safeLines = sanitizeForLog(lines.joinToString("\n"))
                    file.writeText("[${format.format(Date())}] $headerLine\n" + safeLines + "\n")
                }
            }
            headerWritten = true
        } catch (_: Exception) {
        }
    }

    fun log(context: Context, message: String) {
        try {
            val dir = File(context.filesDir, "logs")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "app_log.txt")
            val today = dayFormat.format(Date())
            if (today != lastClearedDay) {
                lastClearedDay = today
                if (file.exists()) file.delete()
                headerWritten = false
            }
            ensureHeader(context)
            val timestamp = format.format(Date())
            // A log entry is one line: prevent log injection and bound attacker-controlled input.
            val safeMessage = sanitizeLine(message).replace('\n', ' ').replace('\r', ' ')
            file.appendText("[$timestamp] $safeMessage\n")
            if (file.length() > MAX_LOG_BYTES) {
                val lines = file.readLines()
                val safeLines = sanitizeForLog(lines.takeLast(500).joinToString("\n"))
                file.writeText(safeLines)
            }
        } catch (_: Exception) {
        }
    }

    fun getLog(context: Context): String {
        return try {
            val file = File(context.filesDir, "logs/app_log.txt")
            if (file.exists()) sanitizeForLog(file.readText()) else "(empty)"
        } catch (_: Exception) {
            "(error reading log)"
        }
    }

    fun getLogFile(context: Context): File? {
        return try {
            val file = File(context.filesDir, "logs/app_log.txt")
            if (file.exists() && file.length() > 0) {
                // Also clean logs written by older versions before they can be exported.
                val original = file.readText()
                val sanitized = sanitizeForLog(original)
                if (sanitized != original) file.writeText(sanitized)
                file
            } else {
                null
            }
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

    private const val MAX_LOG_BYTES = 200 * 1024L
}
