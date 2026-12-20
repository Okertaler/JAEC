package com.mailchat.network

import com.mailchat.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.net.HttpURLConnection
import java.net.URL
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Mozilla Autoconfig client (the discovery protocol Thunderbird uses).
 *
 * For an email domain that is not one of the built-in providers, the app queries the
 * provider's own autoconfig XML document and reads the IMAP/SMTP server settings from it.
 * The query goes to the provider's own domain (autoconfig.<domain> or <domain>/.well-known/…),
 * so no third party is involved.
 *
 * All failures are swallowed and reported as `null` — the caller then falls back to a
 * heuristic. This must never crash the setup flow.
 */
object AutoConfig {

    data class Result(
        val imapHost: String,
        val imapPort: Int,
        val smtpHost: String,
        val smtpPort: Int
    )

    private const val CONNECT_TIMEOUT_MS = 3000
    private const val READ_TIMEOUT_MS = 3000

    /**
     * Tries the known autoconfig discovery URLs in order and returns the first successful
     * result, or null if none of them yields usable IMAP + SMTP settings.
     */
    suspend fun lookup(domain: String): Result? = withContext(Dispatchers.IO) {
        val d = domain.lowercase().trim()
        if (d.isBlank()) return@withContext null
        val urls = listOf(
            "https://autoconfig.$d/mail/config-v1.1.xml",
            "https://$d/.well-known/autoconfig/mail/config-v1.1.xml",
            "http://autoconfig.$d/mail/config-v1.1.xml",
            "http://$d/.well-known/autoconfig/mail/config-v1.1.xml"
        )
        for (url in urls) {
            val result = tryFetch(url)
            if (result != null) return@withContext result
        }
        null
    }

    private fun tryFetch(url: String): Result? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "JAEC/${BuildConfig.VERSION_NAME} (Autoconfig)")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val doc = parseSecure(conn.inputStream) ?: return null
            val imap = findServer(doc, "incomingServer", "imap") ?: return null
            val smtp = findServer(doc, "outgoingServer", "smtp") ?: return null
            Result(
                imapHost = imap.first,
                imapPort = imap.second ?: 993,
                smtpHost = smtp.first,
                smtpPort = smtp.second ?: 587
            )
        } catch (e: Exception) {
            // Network error, timeout, DNS failure, non-200, malformed XML, … — all fine here.
            null
        } finally {
            conn?.disconnect()
        }
    }

    /** Parses XML with XXE protection (no DOCTYPE, no external entities). */
    private fun parseSecure(input: java.io.InputStream): Document? {
        return try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                setFeature("http://xml.org/sax/features/external-general-entities", false)
                setFeature("http://xml.org/sax/features/external-parameter-entities", false)
                isXIncludeAware = false
                isNamespaceAware = false
            }
            factory.newDocumentBuilder().parse(input).also { it.documentElement.normalize() }
        } catch (e: Exception) {
            null
        }
    }

    /** Finds <incomingServer type="imap"> / <outgoingServer type="smtp"> and reads host + port. */
    private fun findServer(doc: Document, tag: String, type: String): Pair<String, Int?>? {
        val nodes = doc.getElementsByTagName(tag)
        for (i in 0 until nodes.length) {
            val node = nodes.item(i) as? Element ?: continue
            if (node.getAttribute("type") != type) continue
            val host = node.getElementsByTagName("hostname").item(0)?.textContent?.trim()
            val port = node.getElementsByTagName("port").item(0)?.textContent?.trim()?.toIntOrNull()
            if (!host.isNullOrBlank()) return host to port
        }
        return null
    }
}