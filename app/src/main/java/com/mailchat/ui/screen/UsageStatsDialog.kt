package com.mailchat.ui.screen

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mailchat.R
import com.mailchat.data.repository.UsageStats
import com.mailchat.data.repository.UsageStatsLoader
import com.mailchat.util.DateUtils

/** Shows account usage, storage and spam statistics for the last ten days. */
@Composable
fun UsageStatsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var stats by remember { mutableStateOf<UsageStats?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            stats = UsageStatsLoader.load(context)
        } catch (e: Exception) {
            error = e.message
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.usage_stats_title)) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(max = 600.dp)
            ) {
                val current = stats
                if (error != null) {
                    Text(
                        text = stringResource(R.string.usage_stats_error),
                        color = MaterialTheme.colorScheme.error
                    )
                    error?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                } else if (current == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Text(
                            text = stringResource(R.string.usage_stats_loading),
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                } else {
                    val activeAccounts = current.accounts.count {
                        it.incoming + it.outgoing > 0
                    }
                    Text(
                        text = stringResource(R.string.usage_stats_period),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = stringResource(
                            R.string.usage_stats_accounts,
                            current.accounts.size,
                            activeAccounts
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = stringResource(
                            R.string.usage_stats_storage,
                            Formatter.formatFileSize(context, current.databaseBytes),
                            Formatter.formatFileSize(context, current.appBytes)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (current.accounts.isEmpty()) {
                        Text(stringResource(R.string.usage_stats_no_accounts))
                    }
                    current.accounts.forEach { account ->
                        HorizontalDivider(modifier = Modifier.heightIn(min = 1.dp))
                        Text(
                            text = account.emailAddress,
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (account.displayName.isNotBlank() &&
                            account.displayName != account.emailAddress
                        ) {
                            Text(
                                text = account.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.usage_stats_account_usage,
                                account.incoming,
                                account.outgoing
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        val total = account.incoming + account.outgoing
                        val spamRate = if (total > 0) account.spam * 100 / total else 0
                        Text(
                            text = stringResource(R.string.usage_stats_spam_rate, spamRate),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(
                                R.string.usage_stats_spam_details,
                                account.spam,
                                account.phishing,
                                account.unwantedAd,
                                account.newsletter
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                        val lastSync = if (account.lastSyncTimestamp > 0) {
                            DateUtils.formatRelative(context, account.lastSyncTimestamp)
                        } else {
                            stringResource(R.string.usage_stats_never)
                        }
                        Text(
                            text = stringResource(R.string.usage_stats_last_sync, lastSync),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        }
    )
}
