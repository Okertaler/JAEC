package com.mailchat

import com.mailchat.ai.HttpTransport
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URI
import kotlin.concurrent.thread
import org.junit.Test

class HttpTransportTest {

    private fun serveOnce(response: String): Pair<URI, Thread> {
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        server.soTimeout = 5000
        val thread = thread {
            try {
                server.accept().use { socket ->
                    socket.soTimeout = 5000
                    val reader = socket.getInputStream().bufferedReader()
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                    socket.getOutputStream().apply {
                        write(response.toByteArray(Charsets.ISO_8859_1))
                        flush()
                    }
                }
            } finally {
                server.close()
            }
        }
        return URI("http://127.0.0.1:${server.localPort}/test") to thread
    }

    @Test
    fun `local http transport reads content length response`() {
        val (uri, serverThread) = serveOnce(
            "HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nok"
        )
        val response = HttpTransport.execute(uri, "GET", allowLocalHttp = true)
        check(response.statusCode == 200)
        check(String(response.body, Charsets.UTF_8) == "ok")
        serverThread.join(5000)
        check(!serverThread.isAlive)
    }

    @Test
    fun `local http transport decodes chunked response`() {
        val (uri, serverThread) = serveOnce(
            "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\nConnection: close\r\n\r\n" +
                "5\r\nhello\r\n0\r\n\r\n"
        )
        val response = HttpTransport.execute(uri, "GET", allowLocalHttp = true)
        check(String(response.body, Charsets.UTF_8) == "hello")
        serverThread.join(5000)
        check(!serverThread.isAlive)
    }

    @Test
    fun `local http transport accepts repeated non framing headers`() {
        val (uri, serverThread) = serveOnce(
            "HTTP/1.1 200 OK\r\nContent-Length: 2\r\n" +
                "Set-Cookie: first=1; Path=/\r\nSet-Cookie: second=2; Path=/\r\n" +
                "X-Request-Id: one\r\nX-Request-Id: two\r\nConnection: close\r\n\r\nok"
        )
        val response = HttpTransport.execute(uri, "GET", allowLocalHttp = true)
        check(response.statusCode == 200)
        check(String(response.body, Charsets.UTF_8) == "ok")
        serverThread.join(5000)
        check(!serverThread.isAlive)
    }

    @Test
    fun `duplicate content length is rejected`() {
        val (uri, serverThread) = serveOnce(
            "HTTP/1.1 200 OK\r\nContent-Length: 2\r\nContent-Length: 2\r\n" +
                "Connection: close\r\n\r\nok"
        )
        check(runCatching { HttpTransport.execute(uri, "GET", allowLocalHttp = true) }.isFailure)
        serverThread.join(5000)
        check(!serverThread.isAlive)
    }

    @Test
    fun `invalid content length is rejected`() {
        val (uri, serverThread) = serveOnce(
            "HTTP/1.1 200 OK\r\nContent-Length: invalid\r\nConnection: close\r\n\r\nok"
        )
        check(runCatching { HttpTransport.execute(uri, "GET", allowLocalHttp = true) }.isFailure)
        serverThread.join(5000)
        check(!serverThread.isAlive)
    }

    @Test
    fun `public http is rejected before opening a connection`() {
        check(
            runCatching {
                HttpTransport.execute(URI("http://example.com/test"), "GET", allowLocalHttp = true)
            }.isFailure
        )
        check(
            runCatching {
                HttpTransport.execute(URI("http://127.0.0.1/test"), "GET", allowLocalHttp = false)
            }.isFailure
        )
    }
}
