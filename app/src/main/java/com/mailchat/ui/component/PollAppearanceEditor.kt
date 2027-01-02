package com.mailchat.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mailchat.R
import com.mailchat.util.PollAppearance

private val COLOR_PALETTE = listOf(
    Color(0xFFFFFFFF), // white
    Color(0xFF000000), // black
    Color(0xFF666666), // dark gray
    Color(0xFFB0B0B0), // light gray
    Color(0xFFE53935), // red
    Color(0xFFF4511E), // orange
    Color(0xFFFDD835), // yellow
    Color(0xFF43A047), // green
    Color(0xFF00897B), // teal
    Color(0xFF1E88E5), // blue
    Color(0xFF8E24AA), // purple
    Color(0xFFD81B60)  // pink
)

/** Editor for the optional appearance of a poll, appointment or checklist. */
@Composable
fun PollAppearanceEditor(
    appearance: PollAppearance,
    onChange: (PollAppearance) -> Unit,
    modifier: Modifier = Modifier,
    helpTitle: String? = null,
    helpText: String? = null
) {
    var showBackgroundPicker by remember { mutableStateOf(false) }
    var showTextPicker by remember { mutableStateOf(false) }
    val defaultBackground = MaterialTheme.colorScheme.surface
    val defaultText = MaterialTheme.colorScheme.onSurface
    val background = appearance.backgroundColor.takeIf { it != 0L }?.let { Color(it) }
        ?: defaultBackground
    val text = appearance.textColor.takeIf { it != 0L }?.let { Color(it) } ?: defaultText
    val fontSize = if (appearance.fontSizeSp > 0f) appearance.fontSizeSp else 16f

    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.poll_appearance),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            if (helpTitle != null && helpText != null) {
                HelpIcon(title = helpTitle, text = helpText)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { showBackgroundPicker = true }, modifier = Modifier.weight(1f)) {
                ColorSwatch(background)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.poll_background_color))
            }
            TextButton(onClick = { showTextPicker = true }, modifier = Modifier.weight(1f)) {
                ColorSwatch(text)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.poll_text_color))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.poll_font_size),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Slider(
                value = fontSize,
                onValueChange = { onChange(appearance.copy(fontSizeSp = it)) },
                valueRange = 12f..32f,
                modifier = Modifier.weight(1f)
            )
            Text("${fontSize.toInt()} sp", style = MaterialTheme.typography.labelSmall)
        }
        TextButton(onClick = { onChange(PollAppearance()) }) {
            Text(stringResource(R.string.poll_appearance_default))
        }
    }

    if (showBackgroundPicker) {
        ColorPickerDialog(
            title = stringResource(R.string.poll_color_picker),
            initialColor = background,
            onDismiss = { showBackgroundPicker = false },
            onSelect = {
                onChange(appearance.copy(backgroundColor = it.toArgb().toLong() and 0xFFFFFFFFL))
                showBackgroundPicker = false
            }
        )
    }
    if (showTextPicker) {
        ColorPickerDialog(
            title = stringResource(R.string.poll_color_picker),
            initialColor = text,
            onDismiss = { showTextPicker = false },
            onSelect = {
                onChange(appearance.copy(textColor = it.toArgb().toLong() and 0xFFFFFFFFL))
                showTextPicker = false
            }
        )
    }
}

@Composable
private fun ColorSwatch(color: Color) {
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun ColorPickerDialog(
    title: String,
    initialColor: Color,
    onDismiss: () -> Unit,
    onSelect: (Color) -> Unit
) {
    val initialHsv = remember(initialColor) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialColor.toArgb(), it) }
    }
    var hue by remember { mutableStateOf(initialHsv[0]) }
    var saturation by remember { mutableStateOf(initialHsv[1]) }
    var brightness by remember { mutableStateOf(initialHsv[2]) }
    val colorInt = android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, brightness))
    val color = Color(colorInt.toLong() and 0xFFFFFFFFL)

    fun selectPaletteColor(selected: Color) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(selected.toArgb(), hsv)
        hue = hsv[0]
        saturation = hsv[1]
        brightness = hsv[2]
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(color)
                )
                Text(
                    stringResource(R.string.poll_color_palette),
                    style = MaterialTheme.typography.labelMedium
                )
                COLOR_PALETTE.chunked(6).forEach { rowColors ->
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowColors.forEach { paletteColor ->
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(paletteColor)
                                    .clickable { selectPaletteColor(paletteColor) }
                            )
                        }
                    }
                }
                Text(
                    stringResource(R.string.poll_fine_adjustment),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Text(
                    stringResource(R.string.poll_hue),
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = hue,
                    onValueChange = { hue = it },
                    valueRange = 0f..360f
                )
                Text(
                    stringResource(R.string.poll_saturation),
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = saturation,
                    onValueChange = { saturation = it },
                    valueRange = 0f..1f
                )
                Text(
                    stringResource(R.string.poll_brightness),
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = brightness,
                    onValueChange = { brightness = it },
                    valueRange = 0f..1f
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(color) }) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
