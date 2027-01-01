package com.mailchat

import com.mailchat.util.EmailStatusText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailStatusTextTest {

    private fun lines(count: Int): String = List(count) { "line ${it + 1}" }.joinToString("\n")

    @Test
    fun longMessageUsesAiSummaryWhenAiIsEnabled() {
        val original = lines(6)
        assertTrue(EmailStatusText.shouldUseAiSummary(true, original, "KI summary"))
        assertEquals("KI summary", EmailStatusText.selectText(true, original, "KI summary"))
    }

    @Test
    fun fiveLinesOrFewerKeepOriginalText() {
        val original = lines(5)
        assertFalse(EmailStatusText.shouldUseAiSummary(true, original, "KI summary"))
        assertEquals(original, EmailStatusText.selectText(true, original, "KI summary"))
    }

    @Test
    fun longMessageKeepsOriginalWhenAiIsDisabled() {
        val original = lines(6)
        assertFalse(EmailStatusText.shouldUseAiSummary(false, original, "KI summary"))
        assertEquals(original, EmailStatusText.selectText(false, original, "KI summary"))
    }

    @Test
    fun longMessageWithoutSummaryKeepsOriginal() {
        val original = lines(6)
        assertFalse(EmailStatusText.shouldUseAiSummary(true, original, ""))
        assertEquals(original, EmailStatusText.selectText(true, original, ""))
    }

    @Test
    fun blankLinesDoNotCountTowardShortMessageLimit() {
        val original = "one\n\n two \n\nthree\nfour\nfive"
        assertEquals(5, EmailStatusText.nonBlankLineCount(original))
        assertFalse(EmailStatusText.shouldUseAiSummary(true, original, "KI summary"))
    }

    @Test
    fun transcriptionIsQuotedWithoutAddingAnotherPair() {
        assertEquals("\"Hallo Welt\"", EmailStatusText.quotedTranscription("Hallo Welt"))
        assertEquals("\"Hallo Welt\"", EmailStatusText.quotedTranscription("\"Hallo Welt\""))
        assertEquals("\"Hallo Welt\"", EmailStatusText.quotedTranscription("“Hallo Welt”"))
        assertEquals("", EmailStatusText.quotedTranscription("  "))
    }
}
