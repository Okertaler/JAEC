package com.mailchat.data.model

/** Maximum number of chats shown in each fixed pinned row. */
const val MAX_PINNED_CHATS_PER_TYPE = 10

/** The three mutually exclusive pin states used by the overview swipe cycle. */
data class ChatPinState(
    val favorite: Boolean = false,
    val important: Boolean = false
)

/**
 * Advance the overview swipe cycle: neutral -> important -> favorite -> neutral.
 * Chats carrying both flags from an older version are normalized to neutral first.
 */
fun nextChatPinState(favorite: Boolean, important: Boolean): ChatPinState = when {
    favorite && important -> ChatPinState()
    favorite -> ChatPinState()
    important -> ChatPinState(favorite = true)
    else -> ChatPinState(important = true)
}

data class ChatListSections(
    val favorites: List<Chat> = emptyList(),
    val important: List<Chat> = emptyList(),
    val regular: List<Chat> = emptyList()
)

/**
 * Build the fixed overview sections. Pinned rows use chat ID order, so new messages do not
 * reorder them. The overview itself always contains every chat; pinned rows are additional
 * shortcuts and never make a chat disappear from the regular list.
 */
fun sortChatListForOverview(
    chats: List<Chat>,
    ascending: Boolean,
    includePinned: Boolean = true
): ChatListSections {
    val regularOrder = compareBy<Chat> {
        if (ascending) it.lastMessageTimestamp else -it.lastMessageTimestamp
    }.thenBy { it.id }
    if (!includePinned) {
        return ChatListSections(regular = chats.sortedWith(regularOrder))
    }

    val byId = chats.sortedBy { it.id }
    val favorites = byId.filter { it.favorite }.take(MAX_PINNED_CHATS_PER_TYPE)
    val important = byId.filter { it.important && !it.favorite }.take(MAX_PINNED_CHATS_PER_TYPE)
    return ChatListSections(
        favorites = favorites,
        important = important,
        regular = chats.sortedWith(regularOrder)
    )
}
