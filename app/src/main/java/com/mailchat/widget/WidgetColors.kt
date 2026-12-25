package com.mailchat.widget

import com.mailchat.util.SettingsUtils

/** Colors and readable text colors for the home-screen widget. */
data class WidgetColorPreset(
    val key: String,
    val background: Int,
    val text: Int,
    val secondaryText: Int
)

object WidgetColors {
    val presets: List<WidgetColorPreset> = listOf(
        WidgetColorPreset(
            SettingsUtils.CHAT_COLOR_WHITE,
            0xFFFFFFFF.toInt(), 0xFF111B21.toInt(), 0xFF667781.toInt()
        ),
        WidgetColorPreset(
            SettingsUtils.CHAT_COLOR_GREEN,
            0xFF0C6156.toInt(), 0xFFFFFFFF.toInt(), 0xB3FFFFFF.toInt()
        ),
        WidgetColorPreset(
            SettingsUtils.CHAT_COLOR_BLUE,
            0xFF1565C0.toInt(), 0xFFFFFFFF.toInt(), 0xB3FFFFFF.toInt()
        ),
        WidgetColorPreset(
            SettingsUtils.CHAT_COLOR_GREY,
            0xFF424242.toInt(), 0xFFFFFFFF.toInt(), 0xB3FFFFFF.toInt()
        ),
        WidgetColorPreset(
            SettingsUtils.CHAT_COLOR_YELLOW,
            0xFFFFC107.toInt(), 0xFF5D4037.toInt(), 0xFF5D4037.toInt()
        ),
        WidgetColorPreset(
            SettingsUtils.CHAT_COLOR_PINK,
            0xFFAD1457.toInt(), 0xFFFFFFFF.toInt(), 0xB3FFFFFF.toInt()
        )
    )

    fun preset(key: String): WidgetColorPreset? = presets.firstOrNull { it.key == key }
}
