package com.mailchat

import android.content.Context
import com.mailchat.data.model.Chat
import com.mailchat.data.model.Message
import com.mailchat.data.model.PollVote
import com.mailchat.data.repository.AccountRepository
import com.mailchat.data.repository.ChatRepository
import com.mailchat.data.repository.MessageRepository
import com.mailchat.data.repository.PollRepository
import com.mailchat.network.SmtpService
import com.mailchat.service.PollProcessor
import com.mailchat.util.PollFormat
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockingDetails
import org.mockito.Mockito.`when`
import java.nio.file.Files

class PollProcessorTest {

    private fun processor(
        context: Context,
        pollRepository: PollRepository,
        messageRepository: MessageRepository
    ) = PollProcessor(
        context = context,
        pollRepository = pollRepository,
        messageRepository = messageRepository,
        chatRepository = mock(ChatRepository::class.java),
        accountRepository = mock(AccountRepository::class.java),
        smtpService = mock(SmtpService::class.java)
    )

    private fun message(body: String, id: Long = 42L) = Message(
        id = id,
        chatId = 3L,
        accountId = 7L,
        from = "Voter <VOTER@example.org>",
        subject = "Re: Test",
        body = body,
        bodyFull = body,
        timestamp = 1_000L,
        isIncoming = true,
        messageId = "answer-$id"
    )

    private val chat = Chat(
        id = 3L,
        accountId = 7L,
        participantEmail = "creator@example.org",
        participantName = "Creator"
    )

    /** Suspend functions have an extra continuation parameter in bytecode; inspect the invocation
     *  directly instead of using a Kotlin null-returning Mockito matcher. */
    private fun insertedVote(polls: PollRepository): PollVote =
        mockingDetails(polls).invocations
            .single { it.method.name == "insertVote" }
            .arguments[0] as PollVote

    @Test
    fun explicitPollAnswerIsKeptWhenPollRecordIsMissing() = runTest {
        val context = mock(Context::class.java)
        val polls = mock(PollRepository::class.java)
        val messages = mock(MessageRepository::class.java)
        `when`(polls.getPoll("poll1", 7L)).thenReturn(null)
        `when`(polls.getPollAnyAccount("poll1")).thenReturn(null)
        val body = PollFormat.buildAnswerBody(
            options = listOf("Option A", "Option B"),
            selected = listOf(1),
            pollId = "poll1"
        )

        val result = processor(context, polls, messages).processMessageForPolls(message(body), chat)

        assertTrue(result.isPollAnswer)
        assertEquals("poll1", result.pollId)
        val vote = insertedVote(polls)
        assertEquals("poll1", vote.pollId)
        assertEquals("voter@example.org", vote.voterEmail)
        assertEquals("[1]", vote.optionIndices)
    }

    @Test
    fun quotedAppointmentAnswerIsKeptWhenPollRecordIsMissing() = runTest {
        val context = mock(Context::class.java)
        val tempDir = Files.createTempDirectory("mailchat-poll-test").toFile()
        `when`(context.filesDir).thenReturn(tempDir)
        val polls = mock(PollRepository::class.java)
        val messages = mock(MessageRepository::class.java)
        `when`(polls.getPoll("appt1", 7L)).thenReturn(null)
        `when`(polls.getPollAnyAccount("appt1")).thenReturn(null)
        val body = """
            > [ ] Ja
            > [ ] Nein
            > [X] Ja
            Kommentar: später
            [[appt:appt1:2026-12-30:2026-12-30:0]]
        """.trimIndent()

        val result = processor(context, polls, messages).processMessageForPolls(message(body, 43L), chat)

        assertTrue(result.isPollAnswer)
        assertEquals("appt1", result.pollId)
        val vote = insertedVote(polls)
        assertEquals("[0]", vote.optionIndices)
        assertEquals("später", vote.comment)
        assertEquals("voter@example.org", vote.voterEmail)
    }

    @Test
    fun quotedNumericAnswerIsKeptWhenPollRecordIsMissing() = runTest {
        val context = mock(Context::class.java)
        val polls = mock(PollRepository::class.java)
        val messages = mock(MessageRepository::class.java)
        `when`(polls.getPoll("poll1", 7L)).thenReturn(null)
        `when`(polls.getPollAnyAccount("poll1")).thenReturn(null)
        val body = """
            > [ ] Option A
            > [ ] Option B
            > [5] Option A
            > [0] Option B
            [[poll:poll1:n]]
        """.trimIndent()

        val result = processor(context, polls, messages).processMessageForPolls(message(body, 44L), chat)

        assertTrue(result.isPollAnswer)
        val vote = insertedVote(polls)
        assertEquals(listOf(5.0, 0.0), PollFormat.valuesFromJson(vote.values))
    }
}
