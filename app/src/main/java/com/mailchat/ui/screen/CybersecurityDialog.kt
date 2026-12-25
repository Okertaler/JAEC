package com.mailchat.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mailchat.R
import com.mailchat.util.SettingsUtils

/** Shows the actual cybersecurity.md document from the app assets. */
@Composable
fun CybersecurityDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val markdown = remember(context) { loadCybersecurityMarkdown(context) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cybersecurity_title)) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(max = 600.dp)
            ) {
                SelectionContainer {
                    Text(
                        text = markdown,
                        style = MaterialTheme.typography.bodySmall
                    )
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

private fun loadCybersecurityMarkdown(context: android.content.Context): String =
    runCatching {
        val raw = context.assets.open("cybersecurity.md").bufferedReader().use { it.readText() }
        val language = if (SettingsUtils.isGermanUi(context)) "de-DE" else "en-GB"
        val section = Regex(
            "<$language>\\s*(.*?)\\s*</$language>",
            RegexOption.DOT_MATCHES_ALL
        ).find(raw)
        section?.groupValues?.get(1) ?: raw
    }.getOrElse {
        context.getString(R.string.cybersecurity_desc)
    }
