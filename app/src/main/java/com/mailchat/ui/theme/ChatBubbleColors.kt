package com.mailchat.ui.theme

import androidx.compose.ui.graphics.Color
import com.mailchat.util.SettingsUtils

/** A readable light/dark bubble color pair. */
data class ChatBubbleColorPreset(
    val key: String,
    val lightBackground: Color,
    val darkBackground: Color,
    val lightText: Color,
    val darkText: Color
)

/** Preset bubble colors. [SettingsUtils.CHAT_COLOR_DEFAULT] keeps the existing theme colors. */
object ChatBubbleColors {
    val presets: List<ChatBubbleColorPreset> = listOf(
        ChatBubbleColorPreset(
            SettingsUtils.CHAT_COLOR_WHITE,
            Color(0xFFFFFFFF), Color(0xFF202C33), Color(0xFF111B21), Color(0xFFE9EDEF)
        ),
        ChatBubbleColorPreset(
            SettingsUtils.CHAT_COLOR_GREEN,
            Color(0xFFDCF8C6), Color(0xFF005C4B), Color(0xFF111B21), Color(0xFFE9EDEF)
        ),
        ChatBubbleColorPreset(
            SettingsUtils.CHAT_COLOR_BLUE,
            Color(0xFFD1E8FF), Color(0xFF123B5D), Color(0xFF111B21), Color(0xFFE9EDEF)
        ),
        ChatBubbleColorPreset(
            SettingsUtils.CHAT_COLOR_GREY,
            Color(0xFFF0F0F0), Color(0xFF202C33), Color(0xFF111B21), Color(0xFFE9EDEF)
        ),
        ChatBubbleColorPreset(
            SettingsUtils.CHAT_COLOR_YELLOW,
            Color(0xFFFFF9C4), Color(0xFF6B5B1E), Color(0xFF5D4037), Color(0xFFFFF9C4)
        ),
        ChatBubbleColorPreset(
            SettingsUtils.CHAT_COLOR_PINK,
            Color(0xFFFFD1E8), Color(0xFF8E2449), Color(0xFF880E4F), Color(0xFFFFD1E8)
        )
    )

    fun preset(key: String): ChatBubbleColorPreset? = presets.firstOrNull { it.key == key }

    fun background(key: String, darkTheme: Boolean): Color? = preset(key)?.let {
        if (darkTheme) it.darkBackground else it.lightBackground
    }

    fun text(key: String, darkTheme: Boolean, fallback: Color): Color = preset(key)?.let {
        if (darkTheme) it.darkText else it.lightText
    } ?: fallback

    fun secondaryText(key: String, darkTheme: Boolean, fallback: Color): Color {
        if (preset(key) == null) return fallback
        return text(key, darkTheme, fallback).copy(alpha = 0.72f)
    }
}
