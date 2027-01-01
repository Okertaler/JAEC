package com.mailchat.util

import com.mailchat.data.model.Message

/** One visible chat entry, possibly representing several identical stored messages. */
data class MessageGroup(
    val message: Message,
    val count: Int
)

/**
 * Groups exact duplicates without deleting any database rows.
 *
 * A non-empty Message-ID is the strongest identity. For messages without one, the complete
 * content and timestamp are required, so a later email with the same text is not hidden.
 */
fun groupDuplicateMessages(
    messages: List<Message>,
    pendingMessageIds: Set<Long> = emptySet()
): List<MessageGroup> {
    val groups = linkedMapOf<String, MutableList<Message>>()
    for (message in messages) {
        // A delayed send must remain a separate, visible bubble so its countdown and stop
        // button cannot be hidden by an identical stored message. Once the send finishes,
        // the pending id is removed and normal duplicate grouping resumes.
        val key = if (message.id in pendingMessageIds) {
            "pending:${message.id}"
        } else {
            duplicateKey(message)
        }
        groups.getOrPut(key) { mutableListOf() }.add(message)
    }
    return groups.values.map { group ->
        MessageGroup(message = group.first(), count = group.size)
    }
}

private fun duplicateKey(message: Message): String {
    if (message.messageId.isNotBlank()) {
        return "id:${message.messageId.trim()}"
    }
    val body = message.bodyFull.ifBlank { message.body }.trim()
    return listOf(
        "content",
        EmailGrouping.normalize(message.from),
        message.subject.trim(),
        body,
        message.timestamp.toString(),
        message.isIncoming.toString(),
        message.isStickyNote.toString(),
        message.pollId
    ).joinToString("|")
}
