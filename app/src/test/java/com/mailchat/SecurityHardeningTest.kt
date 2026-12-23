package com.mailchat

import com.mailchat.crypto.OpenPgpKeyService
import com.mailchat.util.HtmlSanitizer
import org.junit.Test

class SecurityHardeningTest {

    @Test
    fun `email sanitizer removes active content`() {
        val result = HtmlSanitizer.sanitize(
            "<p onclick=\"alert(1)\">Hello</p>" +
                "<script>alert(2)</script>" +
                "<a href=\"javascript:alert(3)\">link</a>"
        )
        check(result.contains("Hello"))
        check(!result.contains("script", ignoreCase = true))
        check(!result.contains("onclick", ignoreCase = true))
        check(!result.contains("javascript:", ignoreCase = true))
    }

    @Test
    fun `editor sanitizer keeps basic formatting only`() {
        val result = HtmlSanitizer.sanitizeEditorHtml(
            "<b>safe</b><img src=\"x\" onerror=\"alert(1)\">" +
                "<span style=\"color:red;position:fixed\">text</span>" +
                "<script>alert(2)</script>"
        )
        check(result.contains("<b>safe</b>"))
        check(result.contains("text"))
        check(!result.contains("<img", ignoreCase = true))
        check(!result.contains("onerror", ignoreCase = true))
        check(!result.contains("position", ignoreCase = true))
        check(!result.contains("script", ignoreCase = true))
    }

    @Test
    fun `fingerprint is calculated from public key`() {
        val identity = OpenPgpKeyService.generate(
            "Security Test <security@mailchat.local>",
            "security-test-passphrase"
        )
        check(OpenPgpKeyService.fingerprintOfPublicKey(identity.publicKeyArmored) == identity.fingerprint)
        check(
            OpenPgpKeyService.normalizeFingerprint("ab:cd ef") == "ABCDEF"
        )
    }
}
