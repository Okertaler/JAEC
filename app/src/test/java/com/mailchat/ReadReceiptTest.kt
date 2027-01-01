package com.mailchat

import com.mailchat.data.model.EmailAccount
import com.mailchat.network.MimeMessageFactory
import com.mailchat.util.ReadReceipt
import java.util.Properties
import javax.mail.Session
import javax.mail.internet.MimeMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadReceiptTest {

    private val account = EmailAccount(
        displayName = "Test",
        emailAddress = "reader@example.org",
        imapHost = "localhost",
        imapPort = 143,
        imapSsl = false,
        username = "reader@example.org",
        passwordEncrypted = ""
    )

    @Test
    fun requestHeaderIsStandardDispositionNotificationTo() {
        assertEquals(
            mapOf("Disposition-Notification-To" to "reader@example.org"),
            ReadReceipt.requestHeaders("reader@example.org")
        )
    }

    @Test
    fun onlyDisplayedOrProcessedProducesReadStatus() {
        assertEquals(ReadReceipt.STATUS_READ, ReadReceipt.statusForDisposition("displayed"))
        assertEquals(ReadReceipt.STATUS_READ, ReadReceipt.statusForDisposition("processed"))
        assertEquals(ReadReceipt.STATUS_DECLINED, ReadReceipt.statusForDisposition("deleted"))
        assertEquals(ReadReceipt.STATUS_UNKNOWN, ReadReceipt.statusForDisposition("something-else"))
    }

    @Test
    fun ordinaryReplyIsNotAReadReceipt() {
        val reply = MimeMessage(Session.getInstance(Properties())).apply {
            setFrom("sender@example.org")
            setRecipients(javax.mail.Message.RecipientType.TO, "reader@example.org")
            setHeader("In-Reply-To", "<original@example.org>")
            setText("A normal reply")
            saveChanges()
        }
        assertNull(ReadReceipt.parse(reply))
    }

    @Test
    fun generatedReportCanBeParsedWithOriginalIdAndDisposition() {
        val report = MimeMessageFactory.createReadReceipt(
            account = account,
            to = "sender@example.org",
            subject = "Read: Test",
            originalMessageId = "original@example.org",
            readerEmail = "reader@example.org",
            extraHeaders = mapOf(
                "In-Reply-To" to "<original@example.org>",
                "Auto-Submitted" to "auto-replied"
            )
        )
        val parsed = ReadReceipt.parse(report)
        assertTrue(report.contentType.contains("multipart/report"))
        assertEquals("original@example.org", parsed?.originalMessageId)
        assertEquals("displayed", parsed?.disposition)
        assertEquals("reader@example.org", parsed?.finalRecipient)
        assertEquals(ReadReceipt.STATUS_READ, ReadReceipt.statusForDisposition(parsed?.disposition.orEmpty()))
    }
}
