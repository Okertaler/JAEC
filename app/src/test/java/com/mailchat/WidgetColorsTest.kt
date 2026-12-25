package com.mailchat

import com.mailchat.util.SettingsUtils
import com.mailchat.widget.WidgetColorResources
import com.mailchat.widget.WidgetColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WidgetColorsTest {

    @Test
    fun everyWidgetColorHasAllTransparencyResources() {
        val keys = listOf(
            SettingsUtils.CHAT_COLOR_DEFAULT,
            SettingsUtils.CHAT_COLOR_WHITE,
            SettingsUtils.CHAT_COLOR_GREEN,
            SettingsUtils.CHAT_COLOR_BLUE,
            SettingsUtils.CHAT_COLOR_GREY,
            SettingsUtils.CHAT_COLOR_YELLOW,
            SettingsUtils.CHAT_COLOR_PINK
        )
        keys.forEach { key ->
            (0..10).forEach { step ->
                assertNotEquals(
                    "Missing widget background for $key step $step",
                    0,
                    WidgetColorResources.backgroundResource(key, step)
                )
            }
        }
        assertEquals(
            WidgetColorResources.backgroundResource(SettingsUtils.CHAT_COLOR_DEFAULT, 0),
            WidgetColorResources.backgroundResource("unknown", 0)
        )
        WidgetColors.presets.forEach { preset ->
            assertEquals(preset.key, WidgetColors.preset(preset.key)?.key)
        }
    }
}
