package com.mailchat.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.mailchat.R
import com.mailchat.ui.component.LucideIcons
import com.mailchat.ui.component.LucideTitle
import com.mailchat.util.SettingsUtils

/** Color selection for the home-screen widget. */
@Composable
fun WidgetColorSettings() {
    val context = LocalContext.current
    SettingsUtils.widgetAppearanceVersion.value
    var color by remember { mutableStateOf(SettingsUtils.getWidgetColor(context)) }
    var expanded by remember { mutableStateOf(false) }
    val options = listOf(
        SettingsUtils.CHAT_COLOR_DEFAULT to stringResource(R.string.chat_color_default),
        SettingsUtils.CHAT_COLOR_WHITE to stringResource(R.string.chat_color_white),
        SettingsUtils.CHAT_COLOR_GREEN to stringResource(R.string.chat_color_green),
        SettingsUtils.CHAT_COLOR_BLUE to stringResource(R.string.chat_color_blue),
        SettingsUtils.CHAT_COLOR_GREY to stringResource(R.string.chat_color_grey),
        SettingsUtils.CHAT_COLOR_YELLOW to stringResource(R.string.chat_color_yellow),
        SettingsUtils.CHAT_COLOR_PINK to stringResource(R.string.chat_color_pink)
    )

    Box {
        ListItem(
            headlineContent = {
                LucideTitle(
                    icon = LucideIcons.Palette,
                    text = stringResource(R.string.widget_color_title)
                )
            },
            supportingContent = {
                Text(options.firstOrNull { it.first == color }?.second.orEmpty())
            },
            trailingContent = {
                Icon(
                    LucideIcons.ChevronDown,
                    contentDescription = null
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        color = value
                        SettingsUtils.setWidgetColor(context, value)
                        expanded = false
                    }
                )
            }
        }
    }
}
