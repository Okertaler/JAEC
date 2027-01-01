package com.mailchat

import com.mailchat.data.model.Message
import com.mailchat.util.AiMessageProcessor
import org.junit.Assert.assertEquals
import org.junit.Test

class AiMessageProcessorTest {

    private fun message(
        bodyFull: String = "",
        body: String = "",
        subject: String = "",
        from: String = "sender@example.org"
    ) = Message(
        from = from,
        subject = subject,
        body = body,
        bodyFull = bodyFull,
        timestamp = 0L
    )

    @Test
    fun shortTextRemainsClassificationInput() {
        assertEquals("Hi", AiMessageProcessor.classificationInput(message(body = "Hi", bodyFull = "Hi")))
    }

    @Test
    fun subjectOnlyEmailStillHasClassificationInput() {
        assertEquals(
            "Invoice attached",
            AiMessageProcessor.classificationInput(message(subject = "Invoice attached"))
        )
    }

    @Test
    fun completelyEmptyBodyAndSubjectFallsBackToSender() {
        assertEquals(
            "sender@example.org",
            AiMessageProcessor.classificationInput(message())
        )
    }
}
