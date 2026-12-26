package com.mailchat.ui.screen

import android.text.format.Formatter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mailchat.R
import com.mailchat.data.repository.AccountUsageStats
import com.mailchat.data.repository.UsageStats
import com.mailchat.data.repository.UsageStatsLoader
import com.mailchat.ui.component.HelpIcon
import com.mailchat.ui.component.LucideIcons

/** Full-page usage statistics with graphical bars for the last ten days. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsageStatsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var stats by remember { mutableStateOf<UsageStats?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedParameters by remember { mutableStateOf(UsageParameter.entries.toSet()) }

    LaunchedEffect(Unit) {
        try {
            stats = UsageStatsLoader.load(context)
        } catch (e: Exception) {
            error = e.message
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.usage_stats_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            LucideIcons.ArrowLeft,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                actions = {
                    HelpIcon(
                        title = stringResource(R.string.usage_stats_help_title),
                        text = stringResource(R.string.usage_stats_help_text)
                    )
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            val current = stats
            if (error != null) {
                Text(
                    text = stringResource(R.string.usage_stats_error),
                    color = MaterialTheme.colorScheme.error
                )
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            } else if (current == null) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                Text(
                    text = stringResource(R.string.usage_stats_loading),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            } else {
                val activeAccounts = current.accounts.count { it.incoming + it.outgoing > 0 }
                Text(
                    text = stringResource(R.string.usage_stats_period),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(
                        R.string.usage_stats_accounts,
                        current.accounts.size,
                        activeAccounts
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                UsageParameterSelector(
                    selected = selectedParameters,
                    onToggle = { parameter ->
                        selectedParameters = if (parameter in selectedParameters) {
                            selectedParameters - parameter
                        } else {
                            selectedParameters + parameter
                        }
                    }
                )
                UsageXyChart(
                    stats = current,
                    selected = selectedParameters
                )
                if (UsageParameter.DATABASE_STORAGE in selectedParameters ||
                    UsageParameter.APP_STORAGE in selectedParameters
                ) {
                    Text(
                        text = stringResource(R.string.usage_stats_storage_title),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                    if (UsageParameter.DATABASE_STORAGE in selectedParameters) {
                        StatBar(
                            label = stringResource(R.string.usage_stats_database),
                            value = current.databaseBytes,
                            maxValue = maxOf(1L, current.appBytes),
                            displayValue = Formatter.formatFileSize(context, current.databaseBytes),
                            color = Color(0xFF1565C0)
                        )
                    }
                    if (UsageParameter.APP_STORAGE in selectedParameters) {
                        StatBar(
                            label = stringResource(R.string.usage_stats_app_files),
                            value = current.appBytes,
                            maxValue = maxOf(1L, current.appBytes),
                            displayValue = Formatter.formatFileSize(context, current.appBytes),
                            color = Color(0xFF2E7D32)
                        )
                    }
                }
                if (current.accounts.isEmpty()) {
                    Text(stringResource(R.string.usage_stats_no_accounts))
                }
                current.accounts.forEach { account ->
                    UsageAccountChart(account = account)
                }
            }
        }
    }
}

@Composable
private fun UsageAccountChart(account: AccountUsageStats) {
    val maxValue = maxOf(1, account.incoming, account.outgoing, account.spam)
    Column(modifier = Modifier.padding(top = 20.dp)) {
        Text(
            text = account.emailAddress,
            style = MaterialTheme.typography.titleSmall
        )
        if (account.displayName.isNotBlank() && account.displayName != account.emailAddress) {
            Text(
                text = account.displayName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        StatBar(
            label = stringResource(R.string.usage_stats_received),
            value = account.incoming.toLong(),
            maxValue = maxValue.toLong(),
            displayValue = account.incoming.toString(),
            color = Color(0xFF1565C0)
        )
        StatBar(
            label = stringResource(R.string.usage_stats_sent),
            value = account.outgoing.toLong(),
            maxValue = maxValue.toLong(),
            displayValue = account.outgoing.toString(),
            color = Color(0xFF6A1B9A)
        )
        StatBar(
            label = stringResource(R.string.usage_stats_spam),
            value = account.spam.toLong(),
            maxValue = maxValue.toLong(),
            displayValue = account.spam.toString(),
            color = Color(0xFFD32F2F)
        )
        Text(
            text = stringResource(
                R.string.usage_stats_spam_details,
                account.spam,
                account.phishing,
                account.unwantedAd,
                account.newsletter
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatBar(
    label: String,
    value: Long,
    maxValue: Long,
    displayValue: String,
    color: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(92.dp)
        )
        Canvas(modifier = Modifier
            .weight(1f)
            .height(12.dp)) {
            val fraction = if (maxValue <= 0L) 0f
            else (value.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
            val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            drawRoundRect(
                color = Color.LightGray.copy(alpha = 0.25f),
                size = Size(size.width, size.height),
                cornerRadius = radius
            )
            if (fraction > 0f) {
                drawRoundRect(
                    color = color,
                    size = Size(size.width * fraction, size.height),
                    cornerRadius = radius
                )
            }
        }
        Text(
            text = displayValue,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End,
            modifier = Modifier.width(52.dp)
        )
    }
}
