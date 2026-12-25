package com.mailchat.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import com.mailchat.util.SettingsUtils

/** Applies the user's chat font family while keeping the rest of the Material text style. */
@Composable
fun chatTextStyle(style: TextStyle): TextStyle {
    val context = LocalContext.current
    SettingsUtils.chatAppearanceVersion.value
    return style.copy(fontFamily = SettingsUtils.getChatFontFamily(context))
}
