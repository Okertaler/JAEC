package com.mailchat.ai

import java.net.InetAddress
import java.net.URI
import java.util.Locale

/**
 * Shared transport validation for the app and the AI module.
 *
 * HTTPS is always accepted. HTTP is accepted only when the caller explicitly enables the
 * local-network option and the destination is a loopback, private, link-local, or local-only
 * hostname. No DNS lookup is performed while classifying a host, so a public hostname cannot
 * become an HTTP exception merely because it resolves to a private address.
 */
object NetworkSecurity {

    private val LOCAL_SUFFIXES = listOf(".local", ".lan", ".internal", ".home", ".localdomain")
    private val HOST_LABEL = Regex("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")
    private val IPV4_LITERAL = Regex("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}")
    private val IPV6_LITERAL = Regex("[0-9a-fA-F:.]+")

    /** Strict DNS/IP literal validation used for autoconfig and other server host fields. */
    fun isValidHostname(host: String): Boolean {
        val value = host.trim().trim('[', ']').trimEnd('.').lowercase(Locale.ROOT)
        if (value.isBlank() || value.length > 253 || value.any { it.isWhitespace() || it.isISOControl() }) {
            return false
        }
        if (isIpLiteral(value)) return parseIpLiteral(value) != null
        return value.split('.').all { label ->
            label.length in 1..63 && HOST_LABEL.matches(label)
        }
    }

    /**
     * Validates an HTTP(S) URL without following redirects. Userinfo, query strings and
     * fragments are rejected so they cannot smuggle credentials or change the request target.
     */
    fun validateHttpUrl(raw: String, allowLocalHttp: Boolean): URI? {
        val value = raw.trim()
        if (value.isBlank() || value.any { it.isWhitespace() || it == '\\' }) return null
        val uri = try {
            URI(value)
        } catch (_: Exception) {
            return null
        }
        if (uri.scheme == null || uri.host == null || uri.userInfo != null ||
            uri.query != null || uri.fragment != null || uri.port == 0 ||
            uri.port < -1 || uri.port > 65535 || !isValidHostname(uri.host)
        ) {
            return null
        }
        return when (uri.scheme.lowercase(Locale.ROOT)) {
            "https" -> uri
            "http" -> if (allowLocalHttp && isLocalHost(uri.host)) uri else null
            else -> null
        }
    }

    /** Validates the base URL of an OpenAI-compatible endpoint. */
    fun isValidEndpoint(endpoint: String, allowLocalHttp: Boolean): Boolean {
        val uri = validateHttpUrl(endpoint, allowLocalHttp) ?: return false
        return uri.path.isNullOrEmpty() || uri.path.startsWith("/")
    }

    /** True for local destinations eligible for the explicit HTTP exception. */
    fun isLocalHost(host: String): Boolean {
        val value = host.trim().trim('[', ']').trimEnd('.').lowercase(Locale.ROOT)
        if (value.isBlank() || value.contains('%')) return false
        if (value == "localhost" || value.endsWith(".localhost")) return true
        if (LOCAL_SUFFIXES.any { value.endsWith(it) }) return true
        val address = parseIpLiteral(value) ?: return false
        return isLocalAddress(address)
    }

    /** True for addresses that may be used by the explicit local HTTP transport. */
    fun isLocalAddress(address: InetAddress): Boolean {
        if (address.isLoopbackAddress || address.isLinkLocalAddress || address.isSiteLocalAddress) {
            return true
        }
        val bytes = address.address
        if (bytes.size == 16) {
            val first = bytes[0].toInt() and 0xff
            // IPv6 unique-local addresses (fc00::/7).
            if ((first and 0xfe) == 0xfc) return true
        }
        return false
    }

    /** A log-safe URL: no userinfo, query, fragment, or API key is included. */
    fun logSafeUrl(uri: URI): String = buildString {
        append(uri.scheme.lowercase(Locale.ROOT))
        append("://")
        append(uri.host)
        if (uri.port != -1) append(':').append(uri.port)
        uri.rawPath?.take(120)?.let(::append)
    }

    private fun isIpLiteral(value: String): Boolean =
        IPV4_LITERAL.matches(value) || (value.contains(':') && IPV6_LITERAL.matches(value))

    private fun parseIpLiteral(value: String): InetAddress? {
        val normalized = value.trim().trim('[', ']')
        if (normalized.contains('%') || !isIpLiteral(normalized)) return null
        return try {
            InetAddress.getByName(normalized)
        } catch (_: Exception) {
            null
        }
    }
}
