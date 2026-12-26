package com.mailchat.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mailchat.R
import com.mailchat.data.repository.UsageStats
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** Parameters that can be shown together or hidden independently in the XY chart. */
enum class UsageParameter(val labelRes: Int, val color: Color) {
    INCOMING(R.string.usage_stats_received, Color(0xFF1565C0)),
    OUTGOING(R.string.usage_stats_sent, Color(0xFF6A1B9A)),
    SPAM(R.string.usage_stats_spam, Color(0xFFD32F2F)),
    PHISHING(R.string.usage_parameter_phishing, Color(0xFFB71C1C)),
    UNWANTED_AD(R.string.usage_parameter_ads, Color(0xFFF9A825)),
    NEWSLETTER(R.string.usage_parameter_newsletter, Color(0xFF388E3C)),
    ACTIVE_ACCOUNTS(R.string.usage_parameter_active_accounts, Color(0xFF00838F)),
    DATABASE_STORAGE(R.string.usage_stats_database, Color(0xFF1565C0)),
    APP_STORAGE(R.string.usage_stats_app_files, Color(0xFF2E7D32))
}

@Composable
fun UsageParameterSelector(
    selected: Set<UsageParameter>,
    onToggle: (UsageParameter) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        UsageParameter.entries.forEach { parameter ->
            FilterChip(
                selected = parameter in selected,
                onClick = { onToggle(parameter) },
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(parameter.color, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(parameter.labelRes),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
    }
}

/** Ten-day XY chart. Storage parameters are intentionally shown as separate bars because bytes
 * and message counts cannot share one Y axis. */
@Composable
fun UsageXyChart(stats: UsageStats, selected: Set<UsageParameter>) {
    val chartParameters = selected.filter {
        it != UsageParameter.DATABASE_STORAGE && it != UsageParameter.APP_STORAGE
    }
    val dateFormat = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }
    }
    val labelFormat = remember {
        SimpleDateFormat("dd.MM.", Locale.getDefault()).apply {
            timeZone = TimeZone.getDefault()
        }
    }
    val days = remember(stats.since, dateFormat, labelFormat) {
        (0 until 10).map { index ->
            val calendar = Calendar.getInstance().apply {
                timeInMillis = stats.since
                add(Calendar.DAY_OF_YEAR, index)
            }
            dateFormat.format(calendar.time) to labelFormat.format(calendar.time)
        }
    }
    val dailyByDay = remember(stats.daily) { stats.daily.groupBy { it.day } }

    fun value(parameter: UsageParameter, day: String): Int {
        val rows = dailyByDay[day].orEmpty()
        return when (parameter) {
            UsageParameter.INCOMING -> rows.sumOf { it.incoming }
            UsageParameter.OUTGOING -> rows.sumOf { it.outgoing }
            UsageParameter.SPAM -> rows.sumOf { it.spam }
            UsageParameter.PHISHING -> rows.sumOf { it.phishing }
            UsageParameter.UNWANTED_AD -> rows.sumOf { it.unwantedAd }
            UsageParameter.NEWSLETTER -> rows.sumOf { it.newsletter }
            UsageParameter.ACTIVE_ACCOUNTS -> rows
                .filter { it.incoming + it.outgoing > 0 }
                .map { it.accountId }
                .distinct()
                .size
            UsageParameter.DATABASE_STORAGE, UsageParameter.APP_STORAGE -> 0
        }
    }

    if (chartParameters.isEmpty()) {
        Text(stringResource(R.string.usage_stats_chart_empty))
        return
    }
    val maxValue = chartParameters.flatMap { parameter ->
        days.map { (day, _) -> value(parameter, day) }
    }.maxOrNull()?.coerceAtLeast(1) ?: 1

    Text(
        text = stringResource(R.string.usage_stats_chart_max, maxValue),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    Canvas(modifier = Modifier
        .fillMaxWidth()
        .height(220.dp)) {
        val left = 8.dp.toPx()
        val right = 8.dp.toPx()
        val top = 8.dp.toPx()
        val bottom = 8.dp.toPx()
        val chartWidth = size.width - left - right
        val chartHeight = size.height - top - bottom
        repeat(5) { index ->
            val y = top + chartHeight * index / 4
            drawLine(
                color = gridColor,
                start = Offset(left, y),
                end = Offset(left + chartWidth, y),
                strokeWidth = 1.dp.toPx()
            )
        }
        chartParameters.forEach { parameter ->
            val points = days.map { (day, _) ->
                val x = left + chartWidth * days.indexOfFirst { it.first == day } / 9f
                val y = top + chartHeight * (1f - value(parameter, day) / maxValue.toFloat())
                Offset(x, y)
            }
            for (index in 0 until points.lastIndex) {
                drawLine(
                    color = parameter.color,
                    start = points[index],
                    end = points[index + 1],
                    strokeWidth = 2.dp.toPx()
                )
            }
            points.forEach { point ->
                drawCircle(
                    color = parameter.color,
                    radius = 3.dp.toPx(),
                    center = point
                )
            }
        }
    }
    Row(modifier = Modifier.fillMaxWidth()) {
        days.forEach { (_, label) ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
