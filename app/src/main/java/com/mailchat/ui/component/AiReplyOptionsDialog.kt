package com.mailchat.ui.component

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mailchat.R

/**
 * Shared AI-reply options dialog. Length, address (formal/personal) and tone are independent so
 * the user can review them before a draft is generated. Defaults are short and friendly.
 */
@Composable
fun AiReplyOptionsDialog(
    onDismiss: () -> Unit,
    onConfirm: (length: String, tone: String, address: String) -> Unit
) {
    var length by remember { mutableStateOf("short") }
    var tone by remember { mutableStateOf("friendly") }
    var address by remember { mutableStateOf("informal") }
    val lengths = listOf(
        "short" to R.string.ai_reply_length_short,
        "medium" to R.string.ai_reply_length_medium,
        "long" to R.string.ai_reply_length_long
    )
    val addresses = listOf(
        "formal" to R.string.ai_reply_formal,
        "informal" to R.string.ai_reply_informal
    )
    val tones = listOf(
        "friendly" to R.string.ai_reply_tone_friendly,
        "neutral" to R.string.ai_reply_tone_neutral,
        "strict" to R.string.ai_reply_tone_strict
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ai_reply), modifier = Modifier.weight(1f))
                HelpIcon(
                    title = stringResource(R.string.ai_reply),
                    text = stringResource(R.string.help_ai_reply_options_text)
                )
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(R.string.ai_reply_length_question),
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    lengths.forEach { (value, label) ->
                        FilterChip(
                            selected = length == value,
                            onClick = { length = value },
                            label = {
                                Text(stringResource(label), style = MaterialTheme.typography.labelSmall)
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.ai_reply_address_question),
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    addresses.forEach { (value, label) ->
                        FilterChip(
                            selected = address == value,
                            onClick = { address = value },
                            label = {
                                Text(stringResource(label), style = MaterialTheme.typography.labelSmall)
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.ai_reply_tone_question),
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tones.forEach { (value, label) ->
                        FilterChip(
                            selected = tone == value,
                            onClick = { tone = value },
                            label = {
                                Text(stringResource(label), style = MaterialTheme.typography.labelSmall)
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(length, tone, address) }) {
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
