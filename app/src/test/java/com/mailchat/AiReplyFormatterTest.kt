package com.mailchat

import com.mailchat.service.ContactDetails
import com.mailchat.util.AiReplyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiReplyFormatterTest {

    private val recipient = ContactDetails(
        displayName = "Max Mustermann",
        givenName = "Max",
        familyName = "Mustermann",
        email = "max@example.org"
    )
    private val sender = ContactDetails(
        displayName = "Erika Musterfrau",
        givenName = "Erika",
        familyName = "Musterfrau",
        email = "erika@example.org"
    )

    @Test
    fun parsesSubjectAndBody() {
        val draft = AiReplyFormatter.parse(
            "SUBJECT: Aw: Test\nBODY:\nVielen Dank.",
            fallbackSubject = "Aw: Original"
        )

        assertEquals("Aw: Test", draft.subject)
        assertEquals("Vielen Dank.", draft.body)
    }

    @Test
    fun formalReplyUsesRecipientFamilyNameAndSenderSignature() {
        val body = AiReplyFormatter.formatBody(
            generatedBody = "Vielen Dank für Ihre Nachricht.",
            tone = "formal",
            recipient = recipient,
            sender = sender,
            language = "de"
        )

        assertTrue(body.startsWith("Sehr geehrte/r Mustermann,"))
        assertTrue(body.endsWith("Mit freundlichen Grüßen\nErika Musterfrau"))
        assertFalse(body.contains("Hallo Max"))
    }

    @Test
    fun personalReplyUsesRecipientGivenNameAndSenderSignature() {
        val body = AiReplyFormatter.formatBody(
            generatedBody = "Vielen Dank für deine Nachricht.",
            tone = "informal",
            recipient = recipient,
            sender = sender,
            language = "de"
        )

        assertTrue(body.startsWith("Hallo Max,"))
        assertTrue(body.endsWith("Viele Grüße\nErika Musterfrau"))
        assertFalse(body.contains("Mustermann,"))
    }

    @Test
    fun displayNameIsSplitWhenContactHasNoStructuredName() {
        val details = AiReplyFormatter.withNameFallback(
            ContactDetails(displayName = "Erika Musterfrau", email = "erika@example.org")
        )

        assertEquals("Erika", details.givenName)
        assertEquals("Musterfrau", details.familyName)
    }

    @Test
    fun removesDuplicateAiGreetingSignatureAndPlaceholderLines() {
        val generatedBody = "Hallo JAEC,\n\n" +
            "Hallo \$VORNAME,\n\n" +
            "vielen Dank für deine Sprachnachricht!\n\n" +
            "Liebe Grüße,\n\$VORNAME \$NACHNAME\n\n" +
            "Viele Grüße\nMarc Florescu"

        val body = AiReplyFormatter.formatBody(
            generatedBody = generatedBody,
            tone = "informal",
            recipient = recipient,
            sender = sender,
            language = "de"
        )

        assertFalse(body.contains("\$VORNAME"))
        assertFalse(body.contains("\$NACHNAME"))
        assertEquals(1, body.lines().count { it.startsWith("Hallo ") })
        assertEquals(1, body.lines().count { it == "Viele Grüße" })
        assertTrue(body.contains("vielen Dank für deine Sprachnachricht!"))
    }

    @Test
    fun strictReplyUsesFormalGreeting() {
        val body = AiReplyFormatter.formatBody(
            generatedBody = "Vielen Dank für Ihre Nachricht.",
            tone = "strict",
            recipient = recipient,
            sender = sender,
            language = "de"
        )

        assertTrue(body.startsWith("Sehr geehrte/r Mustermann,"))
        assertTrue(body.endsWith("Mit freundlichen Grüßen\nErika Musterfrau"))
    }

    @Test
    fun personalStrictReplyKeepsPersonalAddress() {
        val body = AiReplyFormatter.formatBody(
            generatedBody = "Das muss so bleiben.",
            tone = "strict",
            recipient = recipient,
            sender = sender,
            language = "de",
            address = "informal"
        )

        assertTrue(body.startsWith("Hallo Max,"))
        assertFalse(body.contains("Mustermann,"))
    }

    @Test
    fun formalFriendlyReplyKeepsFormalAddress() {
        val body = AiReplyFormatter.formatBody(
            generatedBody = "Vielen Dank für Ihre Nachricht.",
            tone = "friendly",
            recipient = recipient,
            sender = sender,
            language = "de",
            address = "formal"
        )

        assertTrue(body.startsWith("Sehr geehrte/r Mustermann,"))
    }

    @Test
    fun neutralReplyUsesNeutralGreeting() {
        val body = AiReplyFormatter.formatBody(
            generatedBody = "Vielen Dank für Ihre Nachricht.",
            tone = "neutral",
            recipient = recipient,
            sender = sender,
            language = "de"
        )

        assertTrue(body.startsWith("Guten Tag Max,"))
        assertTrue(body.endsWith("Mit freundlichen Grüßen\nErika Musterfrau"))
    }
}
