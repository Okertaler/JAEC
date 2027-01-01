package com.mailchat

import android.content.Context
import android.content.SharedPreferences
import com.mailchat.crypto.EncryptionHelper
import com.mailchat.crypto.OutgoingEncryptionMethod
import com.mailchat.crypto.OutgoingMessage
import com.mailchat.network.BodyFormat
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito
import org.mockito.Mockito.mock

class EncryptionHelperTest {

    private fun contextWithoutKeys(): Context {
        val context = mock(Context::class.java)
        val preferences = mock(SharedPreferences::class.java)
        Mockito.`when`(context.getSharedPreferences(Mockito.anyString(), Mockito.anyInt()))
            .thenReturn(preferences)
        Mockito.`when`(
            preferences.getString(Mockito.anyString(), Mockito.nullable(String::class.java))
        ).thenReturn(null)
        return context
    }

    @Test
    fun forceUnencryptedPreservesCompleteMessage() = runBlocking {
        val attachment = File("original.txt")
        val headers = mapOf("In-Reply-To" to "message-id")
        val prepared = EncryptionHelper.prepare(
            mock(Context::class.java),
            OutgoingMessage(
                recipients = listOf("recipient@example.org"),
                subject = "Subject",
                body = "Body",
                attachments = listOf(attachment),
                extraHeaders = headers,
                bodyFormat = BodyFormat.HTML,
                forceUnencrypted = true
            )
        )

        assertEquals("Body", prepared.body)
        assertEquals("Subject", prepared.subject)
        assertEquals(listOf(attachment), prepared.attachments)
        assertEquals(headers, prepared.headers)
        assertEquals(BodyFormat.HTML, prepared.bodyFormat)
        assertEquals(OutgoingEncryptionMethod.PLAIN, prepared.method)
        assertFalse(prepared.isEncrypted)
        assertFalse(prepared.isSignOnly)
    }

    @Test
    fun legacyWrapperDoesNotReportPlaintextSubjectAsEncrypted() = runBlocking {
        val result = EncryptionHelper.encryptForRecipients(
            context = mock(Context::class.java),
            body = "Body",
            recipients = listOf("recipient@example.org"),
            isGroupChat = false,
            chatEncrypted = true,
            forceUnencrypted = true,
            subject = "Subject"
        )

        assertEquals("Body", result.body)
        assertFalse(result.isEncrypted)
        assertTrue(result.headers.isEmpty())
        assertNull(result.subject)
        assertTrue(result.attachments.isEmpty())
    }

    @Test
    fun legacyWrapperForceUnencryptedPreservesRatingHeaders() = runBlocking {
        val ratingHeaders = mapOf(
            "X-MailChat-Rating" to "1",
            "X-MailChat-Rating-Value" to "0",
            "X-MailChat-Rating-Ref" to "original-message-id",
            "X-MailChat-Rating-From" to "sender@example.org"
        )
        val result = EncryptionHelper.encryptForRecipients(
            context = mock(Context::class.java),
            body = "Body",
            recipients = listOf("recipient@example.org"),
            isGroupChat = false,
            chatEncrypted = true,
            forceUnencrypted = true,
            subject = "Subject",
            extraHeaders = ratingHeaders
        )

        assertEquals("Body", result.body)
        assertEquals(ratingHeaders, result.headers)
        assertFalse(result.isEncrypted)
    }

    @Test
    fun missingRecipientKeyUsesPlaintextWithoutWarning() = runBlocking {
        val headers = mapOf("X-MailChat-Rating" to "1")
        val result = EncryptionHelper.encryptForRecipients(
            context = contextWithoutKeys(),
            body = "Rating body",
            recipients = listOf("recipient@example.org"),
            isGroupChat = false,
            chatEncrypted = true,
            extraHeaders = headers
        )

        assertEquals("Rating body", result.body)
        assertEquals(headers, result.headers)
        assertFalse(result.isEncrypted)
    }

    @Test
    fun missingRecipientKeyUsesPlaintextByDefault() = runBlocking {
        val prepared = EncryptionHelper.prepare(
            contextWithoutKeys(),
            OutgoingMessage(
                recipients = listOf("recipient@example.org"),
                subject = "Subject",
                body = "Body"
            )
        )

        assertEquals("Body", prepared.body)
        assertEquals(OutgoingEncryptionMethod.PLAIN, prepared.method)
        assertFalse(prepared.isEncrypted)
    }

    @Test
    fun explicitForwardWithoutRecipientKeySendsPlaintextWithAttachments() = runBlocking {
        val attachment = File("original.txt")
        val prepared = EncryptionHelper.prepare(
            contextWithoutKeys(),
            OutgoingMessage(
                recipients = listOf("recipient@example.org"),
                subject = "Subject",
                body = "Body",
                attachments = listOf(attachment),
                bodyFormat = BodyFormat.HTML,
                allowPlaintextWithoutRecipientKey = true
            )
        )

        assertEquals("Body", prepared.body)
        assertEquals(listOf(attachment), prepared.attachments)
        assertEquals(BodyFormat.HTML, prepared.bodyFormat)
        assertEquals(OutgoingEncryptionMethod.PLAIN, prepared.method)
        assertFalse(prepared.isEncrypted)
    }
}
