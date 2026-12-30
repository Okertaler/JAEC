package com.mailchat

import com.mailchat.data.model.Chat
import com.mailchat.data.model.MAX_PINNED_CHATS_PER_TYPE
import com.mailchat.data.model.nextChatPinState
import com.mailchat.data.model.sortChatListForOverview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatPinningTest {

    private fun chat(
        id: Long,
        favorite: Boolean = false,
        important: Boolean = false,
        timestamp: Long = id * 1000
    ) = Chat(
        id = id,
        participantEmail = "user$id@example.org",
        participantName = "User $id",
        accountId = 1,
        favorite = favorite,
        important = important,
        lastMessageTimestamp = timestamp
    )

    @Test
    fun swipeCycleIsImportantThenFavoriteThenNeutral() {
        val important = nextChatPinState(favorite = false, important = false)
        assertFalse(important.favorite)
        assertTrue(important.important)

        val favorite = nextChatPinState(important.favorite, important.important)
        assertTrue(favorite.favorite)
        assertFalse(favorite.important)

        val neutral = nextChatPinState(favorite.favorite, favorite.important)
        assertFalse(neutral.favorite)
        assertFalse(neutral.important)
    }

    @Test
    fun legacyDualFlagsAreNormalizedToNeutral() {
        val neutral = nextChatPinState(favorite = true, important = true)
        assertFalse(neutral.favorite)
        assertFalse(neutral.important)
    }

    @Test
    fun pinnedRowsKeepIdOrderWhenMessageTimestampsChange() {
        val chats = listOf(
            chat(3, favorite = true, timestamp = 30),
            chat(1, important = true, timestamp = 10),
            chat(2, favorite = true, timestamp = 20),
            chat(4, timestamp = 40)
        )
        val first = sortChatListForOverview(chats, ascending = false)
        assertEquals(listOf(2L, 3L), first.favorites.map { it.id })
        assertEquals(listOf(1L), first.important.map { it.id })

        val changed = chats.map { if (it.favorite) it.copy(lastMessageTimestamp = 9999) else it }
        val second = sortChatListForOverview(changed, ascending = false)
        assertEquals(first.favorites.map { it.id }, second.favorites.map { it.id })
        assertEquals(first.important.map { it.id }, second.important.map { it.id })
        assertEquals(chats.map { it.id }.toSet(), second.regular.map { it.id }.toSet())
    }

    @Test
    fun limitsKeepOverflowVisibleAndAvoidDuplicatePinnedChats() {
        val chats = (1L..12L).map { chat(it, favorite = true) } +
            (13L..24L).map { chat(it, important = true) } +
            chat(25, favorite = true, important = true)
        val sections = sortChatListForOverview(chats, ascending = false)

        assertEquals(MAX_PINNED_CHATS_PER_TYPE, sections.favorites.size)
        assertEquals(MAX_PINNED_CHATS_PER_TYPE, sections.important.size)
        assertEquals((1L..10L).toList(), sections.favorites.map { it.id })
        assertEquals((13L..22L).toList(), sections.important.map { it.id })
        assertTrue(sections.regular.any { it.id == 11L })
        assertTrue(sections.regular.any { it.id == 23L })
        assertTrue(sections.regular.any { it.id == 25L })
        assertTrue(sections.regular.map { it.id }.toSet().containsAll(sections.favorites.map { it.id }))
        assertTrue(sections.regular.map { it.id }.toSet().containsAll(sections.important.map { it.id }))
    }
}
