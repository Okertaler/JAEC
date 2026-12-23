package com.mailchat.ai

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets
import javax.net.ssl.HttpsURLConnection

/**
 * Small HTTP transport for autoconfig and OpenAI-compatible endpoints.
 *
 * HTTPS uses HttpsURLConnection. Android's network security configuration cannot express
 * private IP ranges, so the explicitly enabled local HTTP exception uses a restricted socket
 * transport instead of enabling cleartext globally. The destination must pass
 * [NetworkSecurity.validateHttpUrl], all resolved addresses must be local, redirects are not
 * followed, and response sizes are bounded.
 */
object HttpTransport {

    data class Response(val statusCode: Int, val body: ByteArray)

    fun execute(
        uri: URI,
        method: String,
        headers: Map<String, String> = emptyMap(),
        body: ByteArray? = null,
        allowLocalHttp: Boolean = false,
        connectTimeoutMs: Int = 3000,
        readTimeoutMs: Int = 3000,
        maxResponseBytes: Int = 10 * 1024 * 1024
    ): Response {
        val valid = NetworkSecurity.validateHttpUrl(uri.toString(), allowLocalHttp)
            ?: throw IllegalArgumentException("Invalid or insecure HTTP URL")
        if (method != "GET" && method != "POST") throw IllegalArgumentException("Unsupported method")
        require(connectTimeoutMs > 0 && readTimeoutMs > 0)
        require(maxResponseBytes in 1..(16 * 1024 * 1024))
        headers.forEach { (name, value) -> validateHeader(name, value) }
        return if (valid.scheme.equals("http", ignoreCase = true)) {
            executeLocal(valid, method, headers, body, connectTimeoutMs, readTimeoutMs, maxResponseBytes)
        } else {
            executeHttps(valid, method, headers, body, connectTimeoutMs, readTimeoutMs, maxResponseBytes)
        }
    }

    private fun executeHttps(
        uri: URI,
        method: String,
        headers: Map<String, String>,
        body: ByteArray?,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        maxResponseBytes: Int
    ): Response {
        val connection = URL(uri.toString()).openConnection() as? HttpsURLConnection
            ?: throw IOException("HTTPS connection required")
        return try {
            connection.requestMethod = method
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseBody = stream?.use { readLimited(it, maxResponseBytes) } ?: ByteArray(0)
            Response(status, responseBody)
        } finally {
            connection.disconnect()
        }
    }

    private fun executeLocal(
        uri: URI,
        method: String,
        headers: Map<String, String>,
        body: ByteArray?,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        maxResponseBytes: Int
    ): Response {
        val host = uri.host.trim('[', ']')
        val addresses = try {
            InetAddress.getAllByName(host)
        } catch (e: Exception) {
            throw IOException("Cannot resolve local HTTP host", e)
        }
        // Check every result and connect to the checked address itself. This avoids a second
        // DNS lookup and rejects a hostname that resolves to any public address.
        if (addresses.isEmpty() || addresses.any { !NetworkSecurity.isLocalAddress(it) }) {
            throw IOException("HTTP destination is not local")
        }
        val port = if (uri.port == -1) 80 else uri.port
        Socket().use { socket ->
            socket.connect(InetSocketAddress(addresses[0], port), connectTimeoutMs)
            socket.soTimeout = readTimeoutMs
            val request = buildRequest(uri, method, headers, body)
            val output = socket.getOutputStream()
            output.write(request)
            if (body != null) output.write(body)
            output.flush()
            val response = readLimited(socket.getInputStream(), maxResponseBytes + 65_536)
            return parseResponse(response, maxResponseBytes)
        }
    }

    private fun buildRequest(
        uri: URI,
        method: String,
        headers: Map<String, String>,
        body: ByteArray?
    ): ByteArray {
        val host = uri.host.trim('[', ']')
        val hostHeader = if (host.contains(':')) "[$host]" else host
        val authority = if (uri.port != -1 && uri.port != 80) "$hostHeader:${uri.port}" else hostHeader
        val requestHeaders = linkedMapOf(
            "Host" to authority,
            "Connection" to "close"
        )
        headers.forEach { (name, value) ->
            if (name.equals("Host", true) || name.equals("Connection", true) ||
                name.equals("Content-Length", true)
            ) {
                throw IllegalArgumentException("Restricted HTTP header")
            }
            requestHeaders[name] = value
        }
        if (body != null) requestHeaders["Content-Length"] = body.size.toString()
        val path = uri.rawPath?.ifBlank { "/" } ?: "/"
        return buildString {
            append(method).append(' ').append(path).append(" HTTP/1.1\r\n")
            requestHeaders.forEach { (name, value) ->
                append(name).append(": ").append(value).append("\r\n")
            }
            append("\r\n")
        }.toByteArray(StandardCharsets.ISO_8859_1)
    }

    private fun validateHeader(name: String, value: String) {
        if (!Regex("[A-Za-z0-9-]+").matches(name) || value.any { it == '\r' || it == '\n' || it.code > 127 }) {
            throw IllegalArgumentException("Invalid HTTP header")
        }
    }

    private fun readLimited(input: InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            total += count
            if (total > maxBytes) throw IOException("HTTP response too large")
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun parseResponse(data: ByteArray, maxBodyBytes: Int): Response {
        if (data.size < 4) throw IOException("Incomplete HTTP response")
        val headerEnd = findHeaderEnd(data)
        if (headerEnd < 0) throw IOException("Incomplete HTTP headers")
        val headerText = String(data, 0, headerEnd, StandardCharsets.ISO_8859_1)
        val lines = headerText.split("\r\n")
        val statusParts = lines.firstOrNull().orEmpty().trim().split(Regex("\\s+"))
        val status = statusParts.getOrNull(1)?.toIntOrNull()
            ?: throw IOException("Invalid HTTP status")
        // HTTP permits repeated fields such as Set-Cookie. Keep all values instead of
        // rejecting an otherwise valid API/proxy response. Only framing headers need
        // special handling below; duplicate framing fields are rejected.
        val responseHeaders = mutableMapOf<String, MutableList<String>>()
        for (line in lines.drop(1)) {
            val colon = line.indexOf(':')
            if (colon <= 0) throw IOException("Invalid HTTP header")
            val name = line.substring(0, colon).trim().lowercase()
            if (name.isBlank()) throw IOException("Invalid HTTP header")
            responseHeaders.getOrPut(name) { mutableListOf() }
                .add(line.substring(colon + 1).trim())
        }

        val transferEncodingHeaders = responseHeaders["transfer-encoding"].orEmpty()
        val contentLengthHeaders = responseHeaders["content-length"].orEmpty()
        if (transferEncodingHeaders.size > 1 || contentLengthHeaders.size > 1) {
            throw IOException("Invalid HTTP framing headers")
        }

        val rawBody = data.copyOfRange(headerEnd + 4, data.size)
        val body = when {
            transferEncodingHeaders.singleOrNull()?.equals("chunked", true) == true ->
                decodeChunked(rawBody, maxBodyBytes)
            transferEncodingHeaders.isNotEmpty() ->
                throw IOException("Unsupported HTTP transfer encoding")
            else -> {
                val rawLength = contentLengthHeaders.firstOrNull()
                if (rawLength != null) {
                    val length = rawLength.toLongOrNull()
                        ?: throw IOException("Invalid HTTP content length")
                    if (length < 0 || length > maxBodyBytes || length > rawBody.size) {
                        throw IOException("Invalid HTTP content length")
                    }
                    rawBody.copyOf(length.toInt())
                } else {
                    rawBody
                }
            }
        }
        if (body.size > maxBodyBytes) throw IOException("HTTP response too large")
        return Response(status, body)
    }

    private fun decodeChunked(data: ByteArray, maxBodyBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        var offset = 0
        while (true) {
            val lineEnd = findCrlf(data, offset)
            if (lineEnd < 0) throw IOException("Invalid chunk header")
            val sizeText = String(data, offset, lineEnd - offset, StandardCharsets.ISO_8859_1)
                .substringBefore(';').trim()
            val size = sizeText.toLongOrNull(16) ?: throw IOException("Invalid chunk size")
            if (size < 0 || size > Int.MAX_VALUE) throw IOException("Invalid chunk size")
            offset = lineEnd + 2
            if (size == 0L) break
            val chunkSize = size.toInt()
            if (chunkSize > maxBodyBytes - output.size() || chunkSize > data.size - offset) {
                throw IOException("Invalid chunk length")
            }
            output.write(data, offset, chunkSize)
            offset += chunkSize
            if (offset + 1 >= data.size || data[offset] != 13.toByte() || data[offset + 1] != 10.toByte()) {
                throw IOException("Invalid chunk terminator")
            }
            offset += 2
        }
        return output.toByteArray()
    }

    private fun findHeaderEnd(data: ByteArray): Int {
        for (i in 0..data.size - 4) {
            if (data[i] == 13.toByte() && data[i + 1] == 10.toByte() &&
                data[i + 2] == 13.toByte() && data[i + 3] == 10.toByte()
            ) {
                return i
            }
        }
        return -1
    }

    private fun findCrlf(data: ByteArray, from: Int): Int {
        for (i in from until data.size - 1) {
            if (data[i] == 13.toByte() && data[i + 1] == 10.toByte()) return i
        }
        return -1
    }
}
