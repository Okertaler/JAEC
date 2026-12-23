package com.mailchat

import com.mailchat.util.EmailAuth
import java.util.Properties
import javax.mail.Session
import javax.mail.internet.MimeMessage
import org.junit.Test

class EmailAuthTest {

    private fun messageWithHeaders(vararg headers: Pair<String, String>): MimeMessage {
        val message = MimeMessage(Session.getInstance(Properties()))
        headers.forEach { (name, value) -> message.setHeader(name, value) }
        return message
    }

    @Test
    fun `message supplied authentication headers are not trusted`() {
        val message = messageWithHeaders(
            "Authentication-Results" to "mx.example.com; dkim=pass header.d=example.com; spf=pass",
            "Received-SPF" to "Pass"
        )
        val status = EmailAuth.parse(message)
        check(status == EmailAuth.UNVERIFIED)
        check(!EmailAuth.isServerVerified(status))
        check(EmailAuth.isUnauthenticated(status))
        check(!EmailAuth.hasFailure(status))
    }

    @Test
    fun `legacy compact results are not treated as verified`() {
        val legacyStatus = "spf=pass;dkim=pass"
        check(!EmailAuth.isServerVerified(legacyStatus))
        check(EmailAuth.isUnauthenticated(legacyStatus))
        check(!EmailAuth.hasFailure(legacyStatus))
    }

    @Test
    fun `only explicit server status can be verified`() {
        check(EmailAuth.isServerVerified("verified:spf=pass;dkim=pass"))
        check(!EmailAuth.hasFailure("verified:spf=pass;dkim=pass"))
        check(!EmailAuth.isUnauthenticated("verified:spf=pass;dkim=pass"))
        check(EmailAuth.hasFailure("verified:spf=pass;dkim=fail"))
        check(!EmailAuth.isServerVerified("verified:spf=pass;evil=pass"))
    }
}
