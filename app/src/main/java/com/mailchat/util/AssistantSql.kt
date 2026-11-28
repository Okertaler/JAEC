package com.mailchat.util

import android.content.Context
import com.mailchat.data.database.MailchatDatabase

/**
 * Controlled text-to-SQL for the data assistant ("Chat with your data").
 *
 * The model may answer directly from the provided context OR emit a single read-only
 * SELECT query (prefixed with "SQL: ") against the local MailChat database. This object
 * builds the schema block for the prompt, validates the model-generated query (only
 * SELECT on the allowed tables, row-capped) and executes it read-only.
 */
object AssistantSql {

    /** The only tables the assistant may query (read-only). */
    private val ALLOWED_TABLES = setOf("messages", "chats")

    /** Hard cap on the number of rows returned to the model. */
    const val MAX_ROWS = 100

    /**
     * The data-access block appended to the assistant's system prompt: the schema of the
     * queryable tables, the current timestamp (so the model can compute relative ranges like
     * "letzte 24h") and the rules for emitting a SQL query.
     */
    fun promptBlock(nowMs: Long): String {
        val dayAgo = nowMs - 86_400_000L
        return """
            Datenbank-Schema (nur SELECT auf messages und chats):
            messages: id, chatId, from (Absender-E-Mail), subject (Betreff), body, bodyFull (voller Text), timestamp (ms seit 1970), isRead, isIncoming, isSpam, spamCategory, summary, isTodo, isStarred, cc, bcc, customTag, rating
            chats: id, participantEmail, participantName (Kontaktname), lastMessageTimestamp, lastMessageSubject, unreadCount, favorite, important, customTag
            Jetzt (ms): $nowMs | "letzte 24h" => timestamp > $dayAgo
        """.trimIndent()
    }

    /**
     * Validate a model-generated SQL query. Returns the sanitized, row-capped query, or null
     * if it is rejected. Only a single SELECT statement on the allowed tables is permitted.
     */
    fun sanitize(raw: String): String? {
        var q = raw.trim()
        if (q.startsWith("SQL:", ignoreCase = true)) q = q.substring(4).trim()
        q = q.trimEnd(';').trim()
        if (q.isEmpty()) return null
        if (!q.startsWith("SELECT", ignoreCase = true)) return null
        // Reject multiple statements.
        if (q.contains(';')) return null
        // Strip string literals so keywords inside quotes don't trigger false positives.
        val noStrings = q.replace(Regex("'[^']*'"), "''")
        val dangerous = listOf(
            "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "CREATE", "REPLACE",
            "ATTACH", "DETACH", "PRAGMA", "VACUUM", "REINDEX", "SAVEPOINT",
            "BEGIN", "COMMIT", "ROLLBACK", "GRANT", "REVOKE", "TRUNCATE",
            "EXEC", "EXECUTE", "CALL", "INTO", "LOAD", "SHUTDOWN"
        )
        for (kw in dangerous) {
            if (Regex("\\b$kw\\b", RegexOption.IGNORE_CASE).containsMatchIn(noStrings)) return null
        }
        // Only the allowed tables may be referenced (FROM / JOIN).
        val refs = Regex("\\b(?:FROM|JOIN)\\s+`?([A-Za-z_][A-Za-z0-9_]*)`?", RegexOption.IGNORE_CASE)
            .findAll(noStrings)
            .map { it.groupValues[1].lowercase() }
            .toSet()
        for (t in refs) if (t !in ALLOWED_TABLES) return null
        // Ensure a LIMIT is present and cap it.
        return if (Regex("\\bLIMIT\\b", RegexOption.IGNORE_CASE).containsMatchIn(noStrings)) {
            q.replace(Regex("\\bLIMIT\\s+(\\d+)", RegexOption.IGNORE_CASE)) { m ->
                "LIMIT ${(m.groupValues[1].toIntOrNull() ?: MAX_ROWS).coerceAtMost(MAX_ROWS)}"
            }
        } else {
            "$q LIMIT $MAX_ROWS"
        }
    }

    /**
     * Execute a sanitized SELECT query read-only and return the results as a text block
     * (a header row plus up to [MAX_ROWS] data rows, pipe-separated). Returns null on error.
     */
    fun execute(context: Context, query: String): String? {
        return try {
            val db = MailchatDatabase.getInstance(context)
            val raw = db.openHelper.readableDatabase
            val cursor = raw.query(query, emptyArray())
            cursor.use { c ->
                if (c.columnCount == 0) return null
                val cols = (0 until c.columnCount).map { c.getColumnName(it) }
                val sb = StringBuilder()
                sb.append(cols.joinToString(" | ")).append('\n')
                var rows = 0
                while (c.moveToNext() && rows < MAX_ROWS) {
                    val line = (0 until c.columnCount).map { i ->
                        if (c.isNull(i)) ""
                        else c.getString(i)?.replace(Regex("\\s+"), " ")?.take(200) ?: ""
                    }.joinToString(" | ")
                    sb.append(line).append('\n')
                    rows++
                }
                if (rows == 0) "KEINE ZEILEN" else sb.toString().trim()
            }
        } catch (e: Exception) {
            android.util.Log.w("MailchatAssistant", "SQL execute failed: ${e.message}")
            null
        }
    }
}
