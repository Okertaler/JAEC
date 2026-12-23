package com.mailchat.util

import javax.mail.Message

/**
 * Authentication status for a message.
 *
 * `Authentication-Results` and `Received-SPF` are message headers and can therefore be
 * supplied or changed by the sender. They are not proof that the receiving server verified
 * anything. [parse] consequently returns [UNVERIFIED] when such headers are present and never
 * returns a pass/fail result from them.
 *
 * A status prefixed with `verified:` is reserved for a future, explicitly trusted server
 * integration. No message header can create that prefix. Existing database rows containing
 * the old compact format (for example `spf=pass`) are deliberately treated as unverified.
 */
object EmailAuth {

    const val UNVERIFIED: String = "unverified"
    private const val VERIFIED_PREFIX: String = "verified:"

    private val MECHANISMS = setOf("spf", "dkim", "dmarc")
    private val PASS_RESULTS = setOf("pass")
    private val FAIL_RESULTS = setOf("fail", "softfail", "permerror", "temperror")
    private val KNOWN_RESULTS = PASS_RESULTS + FAIL_RESULTS + setOf("none", "neutral")

    /**
     * Returns [UNVERIFIED] when the message contains authentication headers, or an empty
     * string when no such information is available. Header values are never trusted.
     */
    fun parse(mail: Message): String = try {
        val authenticationResults = mail.getHeader("Authentication-Results")
        val receivedSpf = mail.getHeader("Received-SPF")
        if (authenticationResults?.isNotEmpty() == true || receivedSpf?.isNotEmpty() == true) {
            UNVERIFIED
        } else {
            ""
        }
    } catch (_: Exception) {
        // Fail closed if the message implementation cannot provide its headers.
        UNVERIFIED
    }

    /** True only for the explicit, trusted-server status format. */
    fun isServerVerified(status: String): Boolean {
        if (!status.startsWith(VERIFIED_PREFIX)) return false
        val results = verifiedResults(status) ?: return false
        return results.isNotEmpty()
    }

    /** True when a trusted server reported at least one hard failure. */
    fun hasFailure(status: String): Boolean {
        val results = verifiedResults(status) ?: return false
        return results.any { it.value in FAIL_RESULTS }
    }

    /**
     * True when the status is explicitly unverified, or when a trusted server reported no
     * passing mechanism. This also covers legacy rows written by older app versions.
     */
    fun isUnauthenticated(status: String): Boolean {
        if (status.isBlank()) return false
        val results = verifiedResults(status) ?: return true
        return results.none { it.value in PASS_RESULTS }
    }

    private fun verifiedResults(status: String): Map<String, String>? {
        if (!status.startsWith(VERIFIED_PREFIX)) return null
        val payload = status.removePrefix(VERIFIED_PREFIX)
        if (payload.isBlank()) return null
        val results = linkedMapOf<String, String>()
        for (pair in payload.split(';')) {
            val eq = pair.indexOf('=')
            if (eq <= 0) return null
            val mechanism = pair.substring(0, eq).trim().lowercase()
            val result = pair.substring(eq + 1).trim().lowercase()
            if (mechanism !in MECHANISMS || result !in KNOWN_RESULTS || results.containsKey(mechanism)) {
                return null
            }
            results[mechanism] = result
        }
        return results
    }
}
