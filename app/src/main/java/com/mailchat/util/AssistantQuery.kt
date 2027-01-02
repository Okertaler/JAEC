package com.mailchat.util

import java.util.Calendar

object AssistantQuery {

    private val STOPWORDS = setOf(
        // Deutsch
        "der", "die", "das", "den", "dem", "des", "ein", "eine", "einer", "einen", "einem",
        "und", "oder", "aber", "denn", "sondern", "auch", "noch", "schon", "nur", "sehr",
        "wie", "was", "wer", "wen", "wem", "wann", "wo", "warum", "welche", "welcher",
        "ich", "du", "er", "sie", "es", "wir", "ihr", "mich", "dich", "sich", "uns", "euch",
        "mit", "von", "auf", "aus", "bei", "fuer", "für", "über", "ueber", "unter", "zwischen",
        "an", "am", "im", "um", "zum", "zur", "hat", "habe", "hatte", "ist", "sind", "war",
        "als", "wird", "werden", "wurden", "bekommen", "habt", "sei", "seien", "könnte",
        "wurde", "werden", "kann", "koennen", "können", "mal", "dir", "mir", "dich",
        // Englisch
        "the", "a", "an", "and", "or", "but", "what", "who", "when", "where", "why",
        "which", "i", "you", "he", "she", "it", "we", "they", "me", "my", "your",
        "with", "from", "about", "have", "has", "had", "is", "are", "was", "were",
        "can", "could", "would", "should", "will", "tell", "show", "find", "search",
        "emails", "email", "mail", "mails", "message", "messages"
    )

    fun extractKeywords(question: String, max: Int = 5): List<String> {
        return question.lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 3 && it !in STOPWORDS }
            .distinct()
            .take(max)
    }

    /** Erkennt Meta-Fragen nach Markierungen (Spam/ToDo). */
    fun detectIntents(question: String): List<String> {
        val q = question.lowercase()
        val intents = mutableListOf<String>()
        if (listOf("spam", "phishing", "junk", "unerwünscht", "unwanted", "markiert als spam").any { q.contains(it) }) {
            intents.add("spam")
        }
        if (listOf("todo", "to-do", "erledigen", "aufgabe", "vorhaben", "memo").any { q.contains(it) }) {
            intents.add("todo")
        }
        return intents
    }

    /** Faengt bei deutschen Zeitangaben den Start-Zeitstempel (ms) ein. */
    fun sinceTimestamp(
        question: String,
        now: Long = System.currentTimeMillis(),
        defaultSince: Long? = null
    ): Long {
        val q = question.lowercase()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        when {
            q.contains("vorgestern") -> { addDays(cal, -2); return cal.timeInMillis }
            q.contains("gestern") -> { addDays(cal, -1); return cal.timeInMillis }
            q.contains("heute") -> { setMidnight(cal); return cal.timeInMillis }
            q.contains("letzte woche") || q.contains("letzte woche") || q.contains("letzten woche") ||
                q.contains("vergangene woche") -> { addDays(cal, -7); return cal.timeInMillis }
            q.contains("diese woche") || q.contains(" diese woche") -> {
                setMidnight(cal)
                cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
                return cal.timeInMillis
            }
            q.contains("letzter monat") || q.contains("letzten monat") ||
                q.contains("vergangenen monat") -> { addDays(cal, -30); return cal.timeInMillis }
            q.contains("diesen monat") -> { addDays(cal, -30); return cal.timeInMillis }
            q.contains("letztes jahr") || q.contains("vergangenes jahr") -> { addDays(cal, -365); return cal.timeInMillis }
        }
        // Relative ranges like "letzte 24h", "3 tage", "2 wochen". The "h" alternative uses a
        // word boundary so "24h" matches but e.g. "5 himmel" does not.
        val m = Regex("(\\d+)\\s*(stunden?|wochen?|monaten?|jahren?|tagen?|h\\b)").find(q)
        if (m != null) {
            val n = m.groupValues[1].toIntOrNull() ?: 0
            val unit = m.groupValues[2].lowercase()
            val offsetMs = when {
                unit == "h" || unit.startsWith("stunde") -> n * 3_600_000L
                unit.startsWith("tag") -> n * 86_400_000L
                unit.startsWith("woche") -> n * 7 * 86_400_000L
                unit.startsWith("monat") -> n * 30 * 86_400_000L
                unit.startsWith("jahr") -> n * 365 * 86_400_000L
                else -> 7 * 86_400_000L
            }
            return cal.timeInMillis - offsetMs
        }
        defaultSince?.let { return it }
        addDays(cal, -90)
        return cal.timeInMillis
    }

    /**
     * True for overview/all-questions ("Übersicht aller E-Mails", "alle Nachrichten", "Liste ...").
     * For these the data assistant selects the whole time range via SQL instead of filtering by
     * keywords — keyword matching would otherwise drop most emails (or match filler words).
     */
    fun isOverviewQuestion(question: String): Boolean {
        val q = question.lowercase()
        return Regex("\\b(alle|aller|alles|übersicht|uebersicht|overview|liste|gesamt|complete)\\b")
            .containsMatchIn(q)
    }

    private fun addDays(cal: Calendar, days: Int) { cal.add(Calendar.DAY_OF_YEAR, days) }

    private fun setMidnight(cal: Calendar) {
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
    }
}
