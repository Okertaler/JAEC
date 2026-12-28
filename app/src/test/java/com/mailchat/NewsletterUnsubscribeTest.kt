package com.mailchat

import com.mailchat.util.NewsletterUnsubscribe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NewsletterUnsubscribeTest {

    @Test
    fun parsesMailtoWithDefaultSubject() {
        val result = NewsletterUnsubscribe.parseMailto("<mailto:unsubscribe@example.org>")

        assertEquals("unsubscribe@example.org", result?.recipient)
        assertEquals("Unsubscribe", result?.subject)
        assertEquals("", result?.body)
    }

    @Test
    fun decodesSubjectAndBodyFromMailtoQuery() {
        val result = NewsletterUnsubscribe.parseMailto(
            "<MAILTO:unsubscribe@example.org?subject=Please+unsubscribe&body=No+more+news%0AThanks>"
        )

        assertEquals("unsubscribe@example.org", result?.recipient)
        assertEquals("Please unsubscribe", result?.subject)
        assertEquals("No more news\nThanks", result?.body)
    }

    @Test
    fun rejectsOtherSchemesMultipleRecipientsAndInjectedSubject() {
        assertNull(NewsletterUnsubscribe.parseMailto("https://example.org/unsubscribe"))
        assertNull(
            NewsletterUnsubscribe.parseMailto(
                "mailto:first@example.org,second@example.org"
            )
        )
        assertNull(
            NewsletterUnsubscribe.parseMailto(
                "mailto:unsubscribe@example.org?subject=bad%0AInjected"
            )
        )
    }
}
