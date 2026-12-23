package com.mailchat.network

import com.mailchat.BuildConfig
import com.mailchat.ai.HttpTransport
import com.mailchat.ai.NetworkSecurity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Document
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Mozilla Autoconfig client (the discovery protocol Thunderbird uses).
 *
 * HTTPS is the only default transport. HTTP is considered only for local destinations and
 * only when [allowLocalHttp] was explicitly enabled by the user. Redirects are not followed:
 * a redirect could otherwise downgrade HTTPS or send the request to an unrelated host.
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

    /** Tries the known autoconfig discovery URLs and returns the first usable result. */
    suspend fun lookup(domain: String, allowLocalHttp: Boolean = false): Result? = withContext(Dispatchers.IO) {
        val d = domain.lowercase().trim().trimEnd('.')
        if (d.isBlank() || !d.contains('.') || !NetworkSecurity.isValidHostname(d)) {
            return@withContext null
        }
        val urls = buildList {
            add("https://autoconfig.$d/mail/config-v1.1.xml")
            add("https://$d/.well-known/autoconfig/mail/config-v1.1.xml")
            if (allowLocalHttp) {
                add("http://autoconfig.$d/mail/config-v1.1.xml")
                add("http://$d/.well-known/autoconfig/mail/config-v1.1.xml")
            }
        }.mapNotNull { url ->
            NetworkSecurity.validateHttpUrl(url, allowLocalHttp)?.toString()
        }
        for (url in urls) {
            val result = tryFetch(url, allowLocalHttp)
            if (result != null) return@withContext result
        }
        null
    }

    private fun tryFetch(url: String, allowLocalHttp: Boolean): Result? {
        val uri = NetworkSecurity.validateHttpUrl(url, allowLocalHttp) ?: return null
        return try {
            val response = HttpTransport.execute(
                uri = uri,
                method = "GET",
                headers = mapOf(
                    "Accept" to "application/xml",
                    "User-Agent" to "JAEC/${BuildConfig.VERSION_NAME} (Autoconfig)"
                ),
                allowLocalHttp = allowLocalHttp,
                connectTimeoutMs = CONNECT_TIMEOUT_MS,
                readTimeoutMs = READ_TIMEOUT_MS,
                maxResponseBytes = 2 * 1024 * 1024
            )
            if (response.statusCode != 200) return null
            val doc = response.body.inputStream().use { parseSecure(it) } ?: return null
            val imap = findServer(doc, "incomingServer", "imap") ?: return null
            val smtp = findServer(doc, "outgoingServer", "smtp") ?: return null
            Result(
                imapHost = imap.first,
                imapPort = imap.second ?: 993,
                smtpHost = smtp.first,
                smtpPort = smtp.second ?: 587
            )
        } catch (_: Exception) {
            // Network error, timeout, DNS failure, non-200, malformed XML, … — all fine here.
            null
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
                isExpandEntityReferences = false
            }
            factory.newDocumentBuilder().parse(input).also { it.documentElement.normalize() }
        } catch (_: Exception) {
            null
        }
    }

    /** Finds <incomingServer type="imap"> / <outgoingServer type="smtp"> and reads host + port. */
    private fun findServer(doc: Document, tag: String, type: String): Pair<String, Int?>? {
        val nodes = doc.getElementsByTagName(tag)
        for (i in 0 until nodes.length) {
            val node = nodes.item(i) as? Element ?: continue
            if (node.getAttribute("type") != type) continue
            val host = node.getElementsByTagName("hostname").item(0)?.textContent?.trim() ?: continue
            if (!NetworkSecurity.isValidHostname(host)) continue
            val rawPort = node.getElementsByTagName("port").item(0)?.textContent?.trim()
            val port = rawPort?.toIntOrNull()
            if (rawPort != null && (port == null || port !in 1..65535)) continue
            return host to port
        }
        return null
    }
}
