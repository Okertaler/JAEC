package com.mailchat.network

import javax.net.ssl.SSLContext

/** JavaMail protocol selection without enabling unsupported TLS versions on older Android. */
object TlsSecurity {
    fun javaMailProtocols(): String {
        val supported = try {
            SSLContext.getDefault().supportedSSLParameters.protocols.toSet()
        } catch (_: Exception) {
            emptySet()
        }
        val selected = listOf("TLSv1.3", "TLSv1.2").filter { it in supported }
        // TLS 1.2 is the minimum; never return an empty protocol list to JavaMail.
        return if ("TLSv1.2" in selected) selected.joinToString(" ") else "TLSv1.2"
    }
}
