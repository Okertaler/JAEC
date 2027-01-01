package com.mailchat

import com.mailchat.data.model.Message
import com.mailchat.util.groupDuplicateMessages
import org.junit.Assert.assertEquals
import org.junit.Test

class MessageGroupingTest {

    private fun message(
        id: Long,
        messageId: String = "",
        timestamp: Long = 1_000L,
        body: String = "same body",
        isIncoming: Boolean = true
    ) = Message(
        id = id,
        chatId = 1L,
        accountId = 1L,
        from = "sender@example.org",
        subject = "same subject",
        body = body,
        bodyFull = body,
        timestamp = timestamp,
        isIncoming = isIncoming,
        messageId = messageId
    )

    @Test
    fun sameMessageIdIsRepresentedByOneGroupWithCount() {
        val groups = groupDuplicateMessages(
            listOf(message(1L, messageId = "message-1"), message(2L, messageId = "message-1"))
        )

        assertEquals(1, groups.size)
        assertEquals(2, groups.single().count)
        assertEquals(1L, groups.single().message.id)
    }

    @Test
    fun blankMessageIdRequiresSameContentAndTimestamp() {
        val groups = groupDuplicateMessages(
            listOf(
                message(1L),
                message(2L),
                message(3L, timestamp = 2_000L)
            )
        )

        assertEquals(2, groups.size)
        assertEquals(2, groups.first().count)
        assertEquals(1, groups.last().count)
    }

    @Test
    fun differentContentOrDirectionIsNotGrouped() {
        val groups = groupDuplicateMessages(
            listOf(
                message(1L),
                message(2L, body = "different body"),
                message(3L, isIncoming = false)
            )
        )

        assertEquals(3, groups.size)
        assertEquals(listOf(1, 1, 1), groups.map { it.count })
    }

    @Test
    fun pendingSendIsNotHiddenByDuplicateGrouping() {
        val groups = groupDuplicateMessages(
            messages = listOf(
                message(1L, messageId = "same-message"),
                message(2L, messageId = "same-message")
            ),
            pendingMessageIds = setOf(2L)
        )

        assertEquals(2, groups.size)
        assertEquals(2L, groups.single { it.message.id == 2L }.message.id)
        assertEquals(1, groups.single { it.message.id == 2L }.count)
    }
}
