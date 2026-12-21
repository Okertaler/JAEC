package com.mailchat.util

import android.content.Context
import android.util.Log
import com.mailchat.ai.AppLogger
import org.apache.lucene.analysis.hunspell.Dictionary
import org.apache.lucene.analysis.hunspell.Hunspell
import org.apache.lucene.analysis.hunspell.SortingStrategy
import java.util.concurrent.ConcurrentHashMap

/**
 * In-app spell checker.
 *
 * German (LANG_DE) uses a real Hunspell dictionary (igerman98 `de_DE`, shipped as
 * `assets/dictionaries/de_DE.aff` + `de_DE.dic`) evaluated by Lucene's pure-Java Hunspell
 * implementation. This correctly handles inflected forms ("vereinfachter") and compounds
 * ("Kontoeinrichtung") via affix stripping + compound splitting, which the previous flat
 * word list could not. German checking is case-sensitive (nouns are capitalised), matching
 * standard German orthography and the reference `hunspell` behaviour.
 *
 * English (LANG_EN) keeps the previous flat word list (`assets/dictionaries/en.txt`) with
 * edit-distance-1 suggestions.
 *
 * Dictionaries are loaded lazily from a background thread on first use. Deliberately
 * self-contained and independent of any IME / Gboard settings.
 */
object SpellCheckEngine {

    private const val TAG = "SpellCheck"

    const val LANG_DE = "de"
    const val LANG_EN = "en"

    /** A misspelled word together with its character range in the source text. */
    data class Misspelling(val word: String, val start: Int, val end: Int)

    // German: Lucene Hunspell instances, keyed by language code.
    // ConcurrentHashMap: the cache is read from several Dispatchers.Default coroutines while a
    // load may be in progress; a plain HashMap is not safe for concurrent read/write.
    private val hunspellCache = ConcurrentHashMap<String, Hunspell>(1)

    // English (and any future flat-list language): lower-cased word sets.
    private val flatCache = ConcurrentHashMap<String, HashSet<String>>(1)

    // Benutzerwörter (alles kleingeschrieben), geladen aus den Settings. Diese Wörter werden
    // nie als Rechtschreibfehler markiert. Wird beim ersten loadDictionary gefüllt;
    // addCustomWord/removeCustomWord halten den Satz konsistent.
    private val userWords = ConcurrentHashMap.newKeySet<String>()

    @Volatile private var userWordsLoaded = false

    // Guards dictionary loading so that only ONE load runs at a time. Without this, several
    // rapid spell-check events (the WebView fires one per keystroke burst) would each pass the
    // isLoaded() check before the first load finished and load the ~90 MB dictionary in parallel
    // — a memory spike that crashed the app (OOM) on startup of the spell checker.
    private val loadLock = Any()

    // App-Context (applicationContext, kein Leak) für AppLogger, der nach
    // filesDir/logs/app_log.txt schreibt. Wird in loadDictionary gesetzt und dient der
    // Lade-Diagnose (Erfolg/Fehler beim Wörterbuch-Laden).
    @Volatile private var appContext: Context? = null

    private fun log(msg: String) {
        appContext?.let { AppLogger.log(it, "SpellCheck: $msg") }
    }

    // Word tokens: letters (incl. umlauts / sharp-s), optionally joined by an apostrophe.
    private val TOKEN_RE = Regex("[A-Za-zÄÖÜäöüß]+(?:['’][A-Za-zÄÖÜäöüß]+)*")

    // Letters used for edit-distance candidate generation (flat dictionaries only).
    private val MUTATION_LETTERS = "abcdefghijklmnopqrstuvwxyzäöüß"

    // Very common function words, used only for language detection.
    private val DE_MARKERS = setOf(
        "und", "der", "die", "das", "ist", "nicht", "ich", "ein", "eine", "mit", "für",
        "auf", "von", "zu", "im", "am", "oder", "aber", "wenn", "dann", "noch", "schon",
        "auch", "nach", "bei", "aus", "sie", "wir", "es", "hallo", "danke", "bitte",
        "sehr", "mich", "mir", "dich", "dir", "wird", "werden", "kann", "muss", "habe",
        "hast", "hat", "bin", "gut"
    )
    private val EN_MARKERS = setOf(
        "the", "is", "and", "you", "this", "that", "with", "for", "it", "are", "as",
        "be", "at", "or", "an", "have", "has", "will", "would", "can", "could",
        "should", "please", "thank", "thanks", "hello", "good", "best", "regards",
        "your", "from", "not", "but", "all", "about"
    )

    fun isLoaded(lang: String): Boolean =
        hunspellCache.containsKey(lang) || flatCache.containsKey(lang)

    /**
     * Loads the dictionary for [lang] into memory. Call from a background thread.
     * German loads the Hunspell `.aff`/`.dic` pair; other languages load a flat word list.
     */
    fun loadDictionary(context: Context, lang: String) {
        appContext = context.applicationContext
        ensureUserWords(context)
        // Synchronized: only one thread loads a given dictionary at a time. Concurrent callers
        // wait here and then see isLoaded()==true, so the heavy dictionary is loaded exactly once.
        synchronized(loadLock) {
            if (isLoaded(lang)) return
            if (lang == LANG_DE) loadHunspell(context, lang) else loadFlat(context, lang)
        }
    }

    /** Lädt die Benutzerwörter aus den Settings (nur beim ersten Aufruf). */
    private fun ensureUserWords(context: Context) {
        if (userWordsLoaded) return
        synchronized(userWords) {
            if (userWordsLoaded) return
            userWords.addAll(SettingsUtils.getCustomWords(context).map { it.lowercase() })
            userWordsLoaded = true
        }
    }

    /** Fügt ein Wort zum Benutzerwörterbuch hinzu (case-insensitive). Wirkt sofort. */
    fun addCustomWord(context: Context, word: String) {
        val w = word.trim().lowercase()
        if (w.isEmpty()) return
        ensureUserWords(context)
        userWords.add(w)
        SettingsUtils.setCustomWords(context, userWords.toSet())
        log("Benutzerwort hinzugefügt: '$w'")
    }

    /** Entfernt ein Wort aus dem Benutzerwörterbuch. */
    fun removeCustomWord(context: Context, word: String) {
        val w = word.trim().lowercase()
        // Wichtig: erst laden, sonst würde der leere In-Memory-Satz die Persistenz überschreiben.
        ensureUserWords(context)
        userWords.remove(w)
        SettingsUtils.setCustomWords(context, userWords.toSet())
        log("Benutzerwort entfernt: '$w'")
    }

    /** Alle Benutzerwörter (sortiert, kleingeschrieben) — für die Settings-Oberfläche. */
    fun customWords(): List<String> = userWords.sorted()

    /** Loads `assets/dictionaries/de_DE.aff` + `de_DE.dic` into a Lucene Hunspell instance. */
    private fun loadHunspell(context: Context, lang: String) {
        try {
            // The Dictionary reads both streams eagerly in its constructor, so closing them
            // afterwards (via `use`) is safe. ignoreCase=false keeps German case-sensitivity.
            context.assets.open("dictionaries/de_DE.aff").use { aff ->
                context.assets.open("dictionaries/de_DE.dic").use { dic ->
                    val dict = Dictionary(aff, listOf(dic), false, SortingStrategy.inMemory())
                    hunspellCache[lang] = Hunspell(dict)
                    Log.i(TAG, "Hunspell de_DE loaded successfully")
                    log("loadHunspell: ERFOLG — Hunspell de_DE geladen")
                }
            }
        } catch (t: Throwable) {
            // Throwable (not just Exception): Lucene can throw Errors (e.g. NoSuchMethodError
            // from a missing Java-9 API) that would otherwise crash the app. The language stays
            // unloaded (nothing gets flagged) instead of crashing.
            Log.e(TAG, "Failed to load Hunspell de_DE", t)
            log("loadHunspell: FEHLER ${t.javaClass.name}: ${t.message}\n${Log.getStackTraceString(t)}")
        }
    }

    /** Loads `assets/dictionaries/<lang>.txt` (one lower-cased word per line) into a set. */
    private fun loadFlat(context: Context, lang: String) {
        val words = HashSet<String>(300_000)
        try {
            context.assets.open("dictionaries/" + lang + ".txt").bufferedReader().useLines { seq ->
                for (line in seq) {
                    val w = line.trim()
                    if (w.isNotEmpty()) words.add(w)
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to load flat dictionary $lang", t)
            log("loadFlat($lang): FEHLER ${t.javaClass.name}: ${t.message}")
            return
        }
        flatCache[lang] = words
        log("loadFlat($lang): ERFOLG — ${words.size} Wörter")
    }

    /** Simple heuristic: German umlauts are a strong signal, else count common function words. */
    fun detectLanguage(text: String): String {
        if (text.contains('ä') || text.contains('ö') || text.contains('ü') || text.contains('ß')) {
            return LANG_DE
        }
        var de = 0
        var en = 0
        TOKEN_RE.findAll(text.lowercase()).forEach { m ->
            val t = m.value
            if (t in DE_MARKERS) de++
            if (t in EN_MARKERS) en++
        }
        return if (de >= en) LANG_DE else LANG_EN
    }

    /** Returns all tokens that are not in the dictionary (with an email/domain skip heuristic). */
    fun findMisspellings(text: String, lang: String): List<Misspelling> {
        val hs = hunspellCache[lang]
        val flat = flatCache[lang]
        if (hs == null && flat == null) return emptyList()
        val out = ArrayList<Misspelling>()
        TOKEN_RE.findAll(text).forEach { m ->
            val token = m.value
            if (token.length < 2) return@forEach
            val s = m.range.first
            val e = m.range.last + 1
            val prev = if (s > 0) text[s - 1] else ' '
            val next = if (e < text.length) text[e] else ' '
            if (prev == '@' || prev == '.' || next == '@') return@forEach
            // Benutzerwörter werden nie markiert.
            if (userWords.contains(token.lowercase())) return@forEach
            val correct = if (hs != null) {
                try {
                    hs.spell(token)
                } catch (t: Throwable) {
                    Log.e(TAG, "spell() failed for '$token'", t)
                    true // im Zweifel: als korrekt gelten (kein Fehl-Markieren)
                }
            } else flat!!.contains(token.lowercase())
            if (correct) return@forEach
            out.add(Misspelling(token, s, e))
        }
        return out
    }

    /**
     * Checks a single token (already extracted by the caller, e.g. the WebView editor's JS side,
     * which applies its own length / email-fragment heuristics). Returns true if the token is
     * misspelled. German is checked case-sensitively via Hunspell; flat lists are case-insensitive.
     */
    fun checkToken(token: String, lang: String): Boolean {
        if (token.length < 2) return false
        // Benutzerwörter werden nie markiert.
        if (userWords.contains(token.lowercase())) return false
        val hs = hunspellCache[lang]
        if (hs != null) {
            // Throwable-Fang: ein Lucene-Fehler darf die App nicht zum Absturz bringen —
            // im Zweifel gilt das Wort als korrekt (kein Fehl-Markieren).
            return try {
                !hs.spell(token)
            } catch (t: Throwable) {
                Log.e(TAG, "spell() failed for '$token'", t)
                false
            }
        }
        val flat = flatCache[lang] ?: return false
        return !flat.contains(token.lowercase())
    }

    /**
     * Suggestions for a misspelled word. German uses Hunspell's morphological suggestions
     * (correctly capitalised); flat lists use edit-distance-1 candidate generation.
     */
    fun suggest(word: String, lang: String, limit: Int = 6): List<String> {
        val hs = hunspellCache[lang]
        if (hs != null) {
            // Throwable-Fang: Lucene-Fehler dürfen die App nicht zum Absturz bringen.
            return try {
                if (hs.spell(word)) emptyList() else hs.suggest(word).take(limit)
            } catch (t: Throwable) {
                Log.e(TAG, "suggest() failed for '$word'", t)
                emptyList()
            }
        }
        val flat = flatCache[lang] ?: return emptyList()
        return flatSuggest(flat, word, limit)
    }

    /** Edit-distance-1 candidate generation, filtered against a flat dictionary. */
    private fun flatSuggest(dict: HashSet<String>, word: String, limit: Int): List<String> {
        val w = word.lowercase()
        if (dict.contains(w)) return emptyList()
        val candidates = HashSet<String>()
        for (i in w.indices) candidates.add(w.substring(0, i) + w.substring(i + 1))
        for (i in w.indices) {
            for (c in MUTATION_LETTERS) {
                if (w[i] != c) candidates.add(w.substring(0, i) + c + w.substring(i + 1))
            }
        }
        for (i in 0..w.length) {
            for (c in MUTATION_LETTERS) candidates.add(w.substring(0, i) + c + w.substring(i))
        }
        for (i in 0 until w.length - 1) {
            candidates.add(w.substring(0, i) + w[i + 1] + w[i] + w.substring(i + 2))
        }
        val matches = candidates.filter { dict.contains(it) }
        val sorted = matches.sortedWith(compareBy<String> { levenshtein(w, it) }.thenBy { it.length })
        return sorted.take(limit)
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        val la = a.length
        val lb = b.length
        if (la == 0) return lb
        if (lb == 0) return la
        var prev = IntArray(lb + 1) { it }
        var cur = IntArray(lb + 1)
        for (i in 1..la) {
            cur[0] = i
            for (j in 1..lb) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            val tmp = prev; prev = cur; cur = tmp
        }
        return prev[lb]
    }
}