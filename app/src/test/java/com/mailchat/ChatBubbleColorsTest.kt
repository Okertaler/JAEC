package com.mailchat

import androidx.compose.ui.graphics.Color
import com.mailchat.ui.theme.ChatBubbleColors
import com.mailchat.util.SettingsUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ChatBubbleColorsTest {

    @Test
    fun defaultKeepsThemeAndPresetsProvideBothModes() {
        val fallback = Color(0xFF112233)
        assertNull(ChatBubbleColors.background(SettingsUtils.CHAT_COLOR_DEFAULT, false))
        assertEquals(fallback, ChatBubbleColors.secondaryText(SettingsUtils.CHAT_COLOR_DEFAULT, false, fallback))

        ChatBubbleColors.presets.forEach { preset ->
            assertNotNull(ChatBubbleColors.background(preset.key, false))
            assertNotNull(ChatBubbleColors.background(preset.key, true))
            assertNotNull(ChatBubbleColors.text(preset.key, false, fallback))
            assertNotNull(ChatBubbleColors.text(preset.key, true, fallback))
        }
    }
}
