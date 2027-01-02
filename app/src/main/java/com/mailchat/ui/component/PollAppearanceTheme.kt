package com.mailchat.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.mailchat.util.PollAppearance

/** Applies optional poll colors and a relative font size without changing the rest of the app. */
@Composable
fun PollAppearanceTheme(
    appearance: PollAppearance,
    fillMaxSize: Boolean = true,
    applyBackground: Boolean = true,
    content: @Composable () -> Unit
) {
    if (appearance.isDefault()) {
        content()
        return
    }
    val baseColors = MaterialTheme.colorScheme
    val baseTypography = MaterialTheme.typography
    val background = appearance.backgroundColor.takeIf { it != 0L }?.let { Color(it) }
    val text = appearance.textColor.takeIf { it != 0L }?.let { Color(it) }
    val scale = if (appearance.fontSizeSp > 0f) appearance.fontSizeSp / 16f else 1f
    val colors = baseColors.copy(
        background = background ?: baseColors.background,
        onBackground = text ?: baseColors.onBackground,
        surface = background ?: baseColors.surface,
        onSurface = text ?: baseColors.onSurface,
        surfaceVariant = background ?: baseColors.surfaceVariant,
        onSurfaceVariant = text ?: baseColors.onSurfaceVariant
    )
    MaterialTheme(
        colorScheme = colors,
        typography = scaleTypography(baseTypography, scale)
    ) {
        CompositionLocalProvider(LocalContentColor provides (text ?: colors.onSurface)) {
            Box(
                modifier = Modifier
                    .then(if (fillMaxSize) Modifier.fillMaxSize() else Modifier)
                    .then(if (applyBackground) Modifier.background(background ?: Color.Transparent) else Modifier),
                content = { content() }
            )
        }
    }
}

private fun scaleTypography(typography: Typography, scale: Float): Typography {
    if (scale == 1f) return typography
    return Typography(
        displayLarge = typography.displayLarge.scaled(scale),
        displayMedium = typography.displayMedium.scaled(scale),
        displaySmall = typography.displaySmall.scaled(scale),
        headlineLarge = typography.headlineLarge.scaled(scale),
        headlineMedium = typography.headlineMedium.scaled(scale),
        headlineSmall = typography.headlineSmall.scaled(scale),
        titleLarge = typography.titleLarge.scaled(scale),
        titleMedium = typography.titleMedium.scaled(scale),
        titleSmall = typography.titleSmall.scaled(scale),
        bodyLarge = typography.bodyLarge.scaled(scale),
        bodyMedium = typography.bodyMedium.scaled(scale),
        bodySmall = typography.bodySmall.scaled(scale),
        labelLarge = typography.labelLarge.scaled(scale),
        labelMedium = typography.labelMedium.scaled(scale),
        labelSmall = typography.labelSmall.scaled(scale)
    )
}

private fun TextStyle.scaled(scale: Float): TextStyle {
    if (fontSize == TextUnit.Unspecified) return this
    return copy(fontSize = (fontSize.value * scale).sp)
}
