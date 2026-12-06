package com.mailchat.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Contact avatar (initials in a circle). When [colors] holds more than one account color — i.e. the
 * contact's addresses were merged from different email accounts — the circle is drawn as a "pie"
 * with one segment per account; otherwise it is filled with the single [color].
 */
@Composable
fun AccountAvatar(
    name: String,
    color: Int,
    modifier: Modifier = Modifier,
    size: Int = 48,
    colors: List<Int> = emptyList()
) {
    val initial = name.filter { it.isLetter() }.take(3).uppercase().ifEmpty { "?" }
    val fontSize = when {
        initial.length >= 3 -> (size * 0.35f).sp
        initial.length == 2 -> (size * 0.45f).sp
        else -> (size * 0.55f).sp
    }
    val pieColors = if (colors.size > 1) colors.map { Color(it) } else listOf(Color(color))
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (pieColors.size <= 1) {
                drawRect(color = pieColors.first())
            } else {
                val sweep = 360f / pieColors.size
                pieColors.forEachIndexed { i, c ->
                    drawArc(
                        color = c,
                        startAngle = -90f + i * sweep,
                        sweepAngle = sweep,
                        useCenter = true
                    )
                }
            }
        }
        Text(
            text = initial,
            fontSize = fontSize,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}

/**
 * A "pie" ring (border) split into one arc per account color, drawn around a contact photo when the
 * contact spans multiple email accounts. A single-entry [colors] draws a solid ring.
 */
@Composable
fun PieRingBorder(
    colors: List<Int>,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 3.dp
) {
    val ringColors = colors.map { Color(it) }
    Canvas(modifier = modifier) {
        if (ringColors.isEmpty()) return@Canvas
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        val style = Stroke(width = stroke)
        if (ringColors.size == 1) {
            drawArc(
                color = ringColors.first(),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = style
            )
        } else {
            val sweep = 360f / ringColors.size
            ringColors.forEachIndexed { i, c ->
                drawArc(
                    color = c,
                    startAngle = -90f + i * sweep,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = style
                )
            }
        }
    }
}

@Composable
fun GroupAvatar(
    color: Int,
    modifier: Modifier = Modifier,
    size: Int = 48
) {
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(Color(color)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Group,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size((size * 0.55f).dp)
        )
    }
}