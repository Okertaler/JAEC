package com.mailchat.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mailchat.R
import com.mailchat.ui.component.LucideIcons
import com.mailchat.util.SettingsUtils

/** Full-page cybersecurity document, similar to the legal document screens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CybersecurityScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val markdown = remember(context) { loadCybersecurityMarkdown(context) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.cybersecurity_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            LucideIcons.ArrowLeft,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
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
            SelectionContainer {
                Text(text = markdown)
            }
        }
    }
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
