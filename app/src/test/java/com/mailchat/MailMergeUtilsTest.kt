package com.mailchat

import com.mailchat.data.model.Chat
import com.mailchat.util.MailMergeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MailMergeUtilsTest {

    private fun chat(participantEmail: String) = Chat(
        participantEmail = participantEmail,
        participantName = participantEmail,
        accountId = 1L
    )

    @Test
    fun oneToOneChatUsesParticipant() {
        assertEquals(
            listOf("partner@example.org"),
            MailMergeUtils.recipients(chat("Partner@Example.org"), "me@example.org")
        )
    }

    @Test
    fun groupExcludesOwnAccount() {
        assertEquals(
            listOf("one@example.org", "two@example.org"),
            MailMergeUtils.recipients(
                chat("me@example.org;one@example.org;two@example.org"),
                "me@example.org"
            )
        )
    }

    @Test
    fun twoPersonGroupStillHasOtherRecipient() {
        assertEquals(
            listOf("other@example.org"),
            MailMergeUtils.recipients(
                chat("me@example.org;other@example.org"),
                "me@example.org"
            )
        )
    }

    @Test
    fun emptyParticipantHasNoRecipients() {
        assertTrue(MailMergeUtils.recipients(chat(""), "me@example.org").isEmpty())
    }

    @Test
    fun additionalRecipientsAreNormalizedAndDeduplicated() {
        assertEquals(
            listOf("one@example.org", "two@example.org"),
            MailMergeUtils.parseAdditionalRecipients(
                " One@Example.org;two@example.org,one@example.org,, "
            )
        )
    }
}
