package com.mailchat.ui.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ListItem
import androidx.compose.material3.Switch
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
import java.io.File

/** General settings for chat ordering, bubble colors, font and background image. */
@Composable
fun ChatAppearanceSettings() {
    val context = LocalContext.current
    SettingsUtils.chatAppearanceVersion.value
    var listAscending by remember { mutableStateOf(SettingsUtils.isChatListSortAscending(context)) }
    var messagesAscending by remember { mutableStateOf(SettingsUtils.isChatMessagesSortAscending(context)) }
    var incomingColor by remember { mutableStateOf(SettingsUtils.getChatIncomingBubbleColor(context)) }
    var outgoingColor by remember { mutableStateOf(SettingsUtils.getChatOutgoingBubbleColor(context)) }
    var fontKey by remember { mutableStateOf(SettingsUtils.getChatFontFamilyKey(context)) }
    var backgroundUri by remember { mutableStateOf(SettingsUtils.getChatBackgroundImageUri(context)) }
    var incomingColorExpanded by remember { mutableStateOf(false) }
    var outgoingColorExpanded by remember { mutableStateOf(false) }
    var fontExpanded by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Could not read image")
                val file = File(context.filesDir, "chat_background.jpg")
                file.writeBytes(bytes)
                val path = file.absolutePath
                SettingsUtils.setChatBackgroundImageUri(context, path)
                backgroundUri = path
                android.widget.Toast.makeText(
                    context, R.string.chat_background_saved, android.widget.Toast.LENGTH_SHORT
                ).show()
            } catch (e: Exception) {
                android.widget.Toast.makeText(
                    context,
                    "${context.getString(R.string.chat_background_failed)}: ${e.message}",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    SecureGroupHeader(
        title = stringResource(R.string.chat_appearance_group),
        vectorIcon = LucideIcons.Settings
    )

    ListItem(
        headlineContent = {
            LucideTitle(
                icon = LucideIcons.ListChecks,
                text = stringResource(R.string.chat_list_sort_title)
            )
        },
        supportingContent = {
            Text(stringResource(if (listAscending) R.string.sort_ascending else R.string.sort_descending))
        },
        trailingContent = {
            Switch(
                checked = listAscending,
                onCheckedChange = {
                    listAscending = it
                    SettingsUtils.setChatListSortAscending(context, it)
                }
            )
        }
    )
    ListItem(
        headlineContent = {
            LucideTitle(
                icon = LucideIcons.MessageCircle,
                text = stringResource(R.string.chat_messages_sort_title)
            )
        },
        supportingContent = {
            Text(stringResource(if (messagesAscending) R.string.sort_ascending else R.string.sort_descending))
        },
        trailingContent = {
            Switch(
                checked = messagesAscending,
                onCheckedChange = {
                    messagesAscending = it
                    SettingsUtils.setChatMessagesSortAscending(context, it)
                }
            )
        }
    )

    val colorOptions = listOf(
        SettingsUtils.CHAT_COLOR_DEFAULT to stringResource(R.string.chat_color_default),
        SettingsUtils.CHAT_COLOR_WHITE to stringResource(R.string.chat_color_white),
        SettingsUtils.CHAT_COLOR_GREEN to stringResource(R.string.chat_color_green),
        SettingsUtils.CHAT_COLOR_BLUE to stringResource(R.string.chat_color_blue),
        SettingsUtils.CHAT_COLOR_GREY to stringResource(R.string.chat_color_grey),
        SettingsUtils.CHAT_COLOR_YELLOW to stringResource(R.string.chat_color_yellow),
        SettingsUtils.CHAT_COLOR_PINK to stringResource(R.string.chat_color_pink)
    )
    AppearanceDropdownRow(
        icon = LucideIcons.MessageCircle,
        title = stringResource(R.string.chat_incoming_color_title),
        valueLabel = colorOptions.firstOrNull { it.first == incomingColor }?.second.orEmpty(),
        expanded = incomingColorExpanded,
        onToggle = { incomingColorExpanded = !incomingColorExpanded },
        onDismiss = { incomingColorExpanded = false },
        options = colorOptions,
        onSelect = {
            incomingColor = it
            SettingsUtils.setChatIncomingBubbleColor(context, it)
        }
    )
    AppearanceDropdownRow(
        icon = LucideIcons.Send,
        title = stringResource(R.string.chat_outgoing_color_title),
        valueLabel = colorOptions.firstOrNull { it.first == outgoingColor }?.second.orEmpty(),
        expanded = outgoingColorExpanded,
        onToggle = { outgoingColorExpanded = !outgoingColorExpanded },
        onDismiss = { outgoingColorExpanded = false },
        options = colorOptions,
        onSelect = {
            outgoingColor = it
            SettingsUtils.setChatOutgoingBubbleColor(context, it)
        }
    )

    val fontOptions = listOf(
        SettingsUtils.CHAT_FONT_DEFAULT to stringResource(R.string.chat_font_default),
        SettingsUtils.CHAT_FONT_SANS to stringResource(R.string.chat_font_sans),
        SettingsUtils.CHAT_FONT_SERIF to stringResource(R.string.chat_font_serif),
        SettingsUtils.CHAT_FONT_MONOSPACE to stringResource(R.string.chat_font_monospace)
    )
    AppearanceDropdownRow(
        icon = LucideIcons.Type,
        title = stringResource(R.string.chat_font_title),
        valueLabel = fontOptions.firstOrNull { it.first == fontKey }?.second.orEmpty(),
        expanded = fontExpanded,
        onToggle = { fontExpanded = !fontExpanded },
        onDismiss = { fontExpanded = false },
        options = fontOptions,
        onSelect = {
            fontKey = it
            SettingsUtils.setChatFontFamilyKey(context, it)
        }
    )

    ListItem(
        headlineContent = {
            LucideTitle(
                icon = LucideIcons.Image,
                text = stringResource(R.string.chat_background_title)
            )
        },
        supportingContent = {
            Text(
                stringResource(
                    if (backgroundUri.isBlank()) R.string.chat_background_pick
                    else R.string.chat_background_selected
                )
            )
        },
        trailingContent = {
            if (backgroundUri.isNotBlank()) {
                androidx.compose.material3.IconButton(onClick = {
                    val file = File(backgroundUri)
                    SettingsUtils.setChatBackgroundImageUri(context, null)
                    backgroundUri = ""
                    if (file.parentFile == context.filesDir && file.exists()) file.delete()
                }) {
                    androidx.compose.material3.Icon(
                        LucideIcons.Trash2,
                        contentDescription = stringResource(R.string.chat_background_remove)
                    )
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable { imagePicker.launch(arrayOf("image/*")) }
    )
}

/** A settings row with an anchored dropdown for color or font presets. */
@Composable
private fun AppearanceDropdownRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    valueLabel: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    Box {
        ListItem(
            headlineContent = { LucideTitle(icon = icon, text = title) },
            supportingContent = { Text(valueLabel) },
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
        )
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onSelect(value)
                        onDismiss()
                    }
                )
            }
        }
    }
}
