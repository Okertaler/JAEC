package com.mailchat.util

import javax.mail.Message

/**
 * Parses the email authentication headers (SPF, DKIM, DMARC) of a fetched message.
 *
 * Primary source is the `Authentication-Results` header (written by the receiving server),
 * e.g.:
 *   Authentication-Results: mx.example.com; dkim=pass header.d=example.com;
 *       spf=pass smtp.mailfrom=example.com; dmarc=pass header.from=example.com
 *
 * Fallback is the legacy `Received-SPF` header (SPF only).
 *
 * The result is stored on the message as a compact string: "spf=pass;dkim=fail;dmarc=pass"
 * (only the mechanisms that were actually reported). An empty string means "unknown"
 * (no headers present, outgoing mail, or a local sticky note) — no warning is shown then.
 */
object EmailAuth {

    private val MECHANISMS = listOf("spf", "dkim", "dmarc")

    /** Results that count as "authenticated". */
    private val PASS_RESULTS = setOf("pass")

    /** Results that count as a hard failure (warning shown). */
    private val FAIL_RESULTS = setOf("fail", "softfail", "permerror", "temperror")

    /**
     * Parses the authentication headers of [mail]. Returns "" when no authentication
     * information is available (unknown).
     */
    fun parse(mail: Message): String {
        val results = mutableMapOf<String, String>()

        // 1) Authentication-Results (may appear multiple times; the first/outermost hop wins,
        //    but later entries can add mechanisms the first one did not report).
        try {
            val headers = mail.getHeader("Authentication-Results")
            if (headers != null) {
                for (value in headers) {
                    parseAuthenticationResults(value, results)
                }
            }
        } catch (_: Exception) {
        }

        // 2) Received-SPF fallback (only when SPF was not reported above).
        if (!results.containsKey("spf")) {
            try {
                val receivedSpf = mail.getHeader("Received-SPF")?.firstOrNull()
                if (receivedSpf != null) {
                    // Format: "Pass", "SoftFail", "127.0.0.1: SoftFail", ...
                    val result = receivedSpf.substringBefore(':').trim().lowercase()
                    if (result in PASS_RESULTS || result in FAIL_RESULTS || result == "none") {
                        results["spf"] = result
                    }
                }
            } catch (_: Exception) {
            }
        }

        return MECHANISMS.filter { it in results }.joinToString(";") { "$it=${results[it]}" }
    }

    /**
     * Parses one Authentication-Results header value. Format:
     *   `sws-mx-005a33a2.google.com; dkim=pass header.d=example.com; spf=pass ...`
     * The part before the first ';' is the evaluating server (ignored); the remaining
     * ';'-separated tokens are `mechanism=result` pairs.
     */
    private fun parseAuthenticationResults(value: String, results: MutableMap<String, String>) {
        val tokens = value.split(';').map { it.trim() }.filter { it.isNotEmpty() }
        for (token in tokens.drop(1)) { // drop(1) = skip the server name
            val eq = token.indexOf('=')
            if (eq <= 0) continue
            val mechanism = token.substring(0, eq).trim().lowercase()
            val result = token.substring(eq + 1).trim().lowercase()
            if (mechanism in MECHANISMS && result.isNotEmpty() && !results.containsKey(mechanism)) {
                results[mechanism] = result
            }
        }
    }

    /** True when at least one reported mechanism failed (SPF/DKIM/DMARC). */
    fun hasFailure(status: String): Boolean {
        if (status.isBlank()) return false
        return status.split(';').any { pair ->
            val eq = pair.indexOf('=')
            if (eq <= 0) return@any false
            pair.substring(eq + 1).trim() in FAIL_RESULTS
        }
    }

    /**
     * True when authentication information is available but NO mechanism passed —
     * the message is unauthenticated (warning shown).
     */
    fun isUnauthenticated(status: String): Boolean {
        if (status.isBlank()) return false
        return status.split(';').none { pair ->
            val eq = pair.indexOf('=')
            if (eq <= 0) return@none false
            pair.substring(eq + 1).trim() in PASS_RESULTS
        }
    }
}
