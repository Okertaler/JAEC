package com.mailchat

import com.mailchat.util.PollAppearance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PollAppearanceTest {

    @Test
    fun appearanceSurvivesEmailMarkerRoundTrip() {
        val appearance = PollAppearance(
            backgroundColor = 0xFF112233L,
            textColor = 0xFF445566L,
            fontSizeSp = 20f
        )
        val body = PollAppearance.appendToBody("[[poll:poll1:s]]", appearance)

        assertEquals(appearance, PollAppearance.fromBody(body))
        assertEquals("[[poll:poll1:s]]", PollAppearance.stripFromBody(body))
        assertFalse(PollAppearance.stripFromBody(body).contains("poll-appearance"))
    }

    @Test
    fun defaultAppearanceDoesNotAddMarker() {
        val body = "[[poll:poll1:s]]"
        assertEquals(body, PollAppearance.appendToBody(body, PollAppearance()))
        assertTrue(PollAppearance.fromBody(body) == null)
        assertEquals(PollAppearance(), PollAppearance.fromJson(""))
    }
}
