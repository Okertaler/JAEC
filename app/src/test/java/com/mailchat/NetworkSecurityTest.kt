package com.mailchat

import com.mailchat.ai.NetworkSecurity
import org.junit.Test

class NetworkSecurityTest {

    @Test
    fun `https is allowed and public http is never allowed`() {
        check(NetworkSecurity.validateHttpUrl("https://api.example.com/v1", false) != null)
        check(NetworkSecurity.validateHttpUrl("http://api.example.com/v1", false) == null)
        check(NetworkSecurity.validateHttpUrl("http://api.example.com/v1", true) == null)
    }

    @Test
    fun `local http requires the explicit switch`() {
        val local = "http://192.168.1.20:8080/v1"
        check(NetworkSecurity.validateHttpUrl(local, false) == null)
        check(NetworkSecurity.validateHttpUrl(local, true) != null)
        check(NetworkSecurity.validateHttpUrl("http://localhost:8080/v1", true) != null)
        check(NetworkSecurity.validateHttpUrl("http://server.lan/v1", true) != null)
    }

    @Test
    fun `unsafe url components are rejected`() {
        check(NetworkSecurity.validateHttpUrl("https://user:secret@example.com/v1", false) == null)
        check(NetworkSecurity.validateHttpUrl("https://example.com/v1?token=secret", false) == null)
        check(NetworkSecurity.validateHttpUrl("https://example.com/v1#fragment", false) == null)
        check(NetworkSecurity.validateHttpUrl("https://example.com:0/v1", false) == null)
        check(NetworkSecurity.validateHttpUrl("https://example.com:70000/v1", false) == null)
    }

    @Test
    fun `endpoint validation rejects insecure stored values`() {
        check(NetworkSecurity.isValidEndpoint("https://api.example.com/v1", false))
        check(!NetworkSecurity.isValidEndpoint("http://api.example.com/v1", true))
        check(NetworkSecurity.isValidEndpoint("http://127.0.0.1:8080/v1", true))
        check(!NetworkSecurity.isValidEndpoint("http://127.0.0.1:8080/v1", false))
    }
}
