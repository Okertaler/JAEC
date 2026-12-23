package com.mailchat.network

import org.junit.Assert.assertTrue
import org.junit.Test

class TlsSecurityTest {
    @Test
    fun protocolsAreModernAndNeverEmpty() {
        val protocols = TlsSecurity.javaMailProtocols().split(' ')
        assertTrue(protocols.isNotEmpty())
        assertTrue(protocols.contains("TLSv1.2"))
        assertTrue(protocols.all { it == "TLSv1.2" || it == "TLSv1.3" })
    }
}
