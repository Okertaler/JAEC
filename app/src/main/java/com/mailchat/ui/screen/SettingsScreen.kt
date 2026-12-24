package com.mailchat.ui.screen

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload

import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.outlined.Help
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mailchat.BuildConfig
import com.mailchat.R
import com.mailchat.data.model.EmailAccount
import com.mailchat.ui.viewmodel.ChatListViewModel
import com.mailchat.util.LanguageUtils
import com.mailchat.util.SettingsUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SectionDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

/**
 * Keeps a focusable field visible when the soft keyboard is shown.
 *
 * When the field gains focus and the IME becomes visible (or while the IME is
 * animating), the field is scrolled into the visible viewport of its nearest
 * scrollable ancestor, so the keyboard never covers the field the user is typing
 * into. This is a no-op while the keyboard is hidden. Requires the enclosing
 * scrollable container to apply [imePadding] so the viewport shrinks with the
 * keyboard.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.keepVisibleOnIme(): Modifier {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var isFocused by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    // Reading the IME insets inside the composition subscribes this field to
    // keyboard show/hide changes (and, on API 30+, to the keyboard animation), so
    // the field is re-scrolled into view continuously while the keyboard animates.
    val imeBottom = WindowInsets.ime.getBottom(density)
    LaunchedEffect(imeBottom, isFocused) {
        if (isFocused && imeBottom > 0) {
            bringIntoViewRequester.bringIntoView()
        }
    }
    return this
        .bringIntoViewRequester(bringIntoViewRequester)
        .onFocusEvent { isFocused = it.isFocused }
}

/**
 * A small group header used inside a collapsible section (e.g. the secure
 * settings) to visually group related items. Optionally shows a help icon
 * with group-specific help text.
 */
@Composable
private fun SecureGroupHeader(
    title: String,
    helpTitle: String? = null,
    helpText: String? = null
) {
    var showGroupHelp by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        if (helpText != null) {
            IconButton(onClick = { showGroupHelp = true }, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Outlined.Help, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            }
        }
    }
    if (showGroupHelp && helpText != null) {
        AlertDialog(
            onDismissRequest = { showGroupHelp = false },
            title = { Text(helpTitle ?: title) },
            text = { Text(helpText) },
            confirmButton = {
                TextButton(onClick = { showGroupHelp = false }) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }
}

/**
 * A row of clickable placeholder chips (e.g. "$NAME", "$FIRMA") for the template editor.
 * Tapping a chip calls [onInsert] with the token so the caller can insert it at the cursor
 * position of the field the user is editing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplatePlaceholderChips(onInsert: (String) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        com.mailchat.util.TemplateMerge.placeholderKeys().forEach { key ->
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .padding(vertical = 2.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onInsert(key) }
            ) {
                Text(
                    text = key,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

/**
 * Color of a settings section header tile. [background] fills the rounded tile, [content]
 * is used for the title text and the expand/collapse chevron so both stay readable on it.
 *
 * The palette is deliberately pale ("blass"): Material-200-level backgrounds with matching
 * 900-level content colors, so the tiles stay soft against the app background while the
 * title and chevron keep good contrast.
 */
private enum class SectionTileColor(val background: Color, val content: Color) {
    /** Yellow — accounts, mail, auto-reply, signature, templates. */
    YELLOW(Color(0xFFFFF59D), Color(0xFF3E2723)),
    /** Green — AI, chat with your data, custom tags. */
    GREEN(Color(0xFFA5D6A7), Color(0xFF1B5E20)),
    /** Red — encryption, security, backup/restore. */
    RED(Color(0xFFEF9A9A), Color(0xFFB71C1C)),
    /** Orange — info. */
    ORANGE(Color(0xFFFFCC80), Color(0xFFE65100)),
    /** Blue — home-screen widget. */
    BLUE(Color(0xFF90CAF9), Color(0xFF0D47A1)),
    /** Pink — general. */
    PINK(Color(0xFFF48FB1), Color(0xFF880E4F))
}

/**
 * A single-line, tappable section header with a help icon and an expand/collapse chevron.
 * The whole row toggles the section; the help icon shows its own dialog without toggling.
 * When [tileColor] is set the header is rendered as a colored tile (rounded background,
 * title and chevron in the tile's content color).
 */
@Composable
private fun CollapsibleSectionHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    helpTitle: String? = null,
    helpText: String? = null,
    icon: Painter? = null,
    tileColor: SectionTileColor? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tileColor?.background ?: Color.Transparent)
            .clickable { onToggle() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            // Custom icon (e.g. the assistant's speech-bubble-with-robot) rendered without a
            // tint so its own two-tone colors are preserved.
            Image(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = tileColor?.content ?: MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        if (helpTitle != null && helpText != null) {
            com.mailchat.ui.component.HelpIcon(
                title = helpTitle,
                text = helpText
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Icon(
            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
            tint = tileColor?.content ?: MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onAddAccount: () -> Unit,
    onEditAccount: (Long) -> Unit,
    onVersionHistory: () -> Unit,
    onHelp: () -> Unit,
    onOpenChat: (Long) -> Unit,
    onCustomTags: () -> Unit = {},
    onComposeEmail: (recipient: String, subject: String, body: String) -> Unit = { _, _, _ -> },
    onLegal: (String) -> Unit = {},
    viewModel: ChatListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalContext.current as? androidx.activity.ComponentActivity
    var accountToDelete by remember { mutableStateOf<EmailAccount?>(null) }
    var accountToRenew by remember { mutableStateOf<EmailAccount?>(null) }
    var accountForColor by remember { mutableStateOf<EmailAccount?>(null) }
    var selectedLanguage by remember { mutableStateOf(LanguageUtils.getLanguage(context)) }
    var selectedTranslationLang by remember { mutableStateOf(SettingsUtils.getTranslationLanguage(context)) }
    var selectedDarkMode by remember { mutableStateOf(SettingsUtils.getDarkMode(context)) }
    var selectedMaxSize by remember { mutableStateOf(SettingsUtils.getMaxEmailSizeMb(context)) }
    var selectedSyncPeriod by remember { mutableStateOf(SettingsUtils.getSyncPeriodDays(context)) }
    var selectedSyncInterval by remember { mutableStateOf(SettingsUtils.getSyncIntervalMinutes(context)) }
    var selectedImapFallback by remember { mutableStateOf(SettingsUtils.getImapFallbackIntervalMinutes(context)) }
    var signatureText by remember { mutableStateOf(SettingsUtils.getSignature(context)) }
    // Signature formatting editor (HTML): opened from the signature setting, edits a copy of
    // the current signature and persists it on "save".
    var showSignatureEditor by remember { mutableStateOf(false) }
    var editedSignature by remember { mutableStateOf("") }
    var aiEnabled by remember { mutableStateOf(SettingsUtils.getAiEnabled(context)) }
    var spellCheckEnabled by remember { mutableStateOf(SettingsUtils.getSpellCheckEnabled(context)) }
    var aiAutoProcess by remember { mutableStateOf(SettingsUtils.getAiAutoProcess(context)) }
    var aiAutoRealNames by remember { mutableStateOf(SettingsUtils.getAiAutoRealNames(context)) }
    var quickRepliesEnabled by remember { mutableStateOf(SettingsUtils.getQuickRepliesEnabled(context)) }
    var showAiWarning by remember { mutableStateOf(false) }
    var showAiLog by remember { mutableStateOf(false) }
    var showOpenAiWarning by remember { mutableStateOf(false) }
    var providerVersion by remember { mutableStateOf(0) }
    var showSecureKeyDialog by remember { mutableStateOf(false) }
    var secureKeyDialogKey by remember { mutableStateOf(0) }
    /** The account whose key pair the generate dialog creates (per-account keys). */
    var keyDialogAccountEmail by remember { mutableStateOf("") }
    var showSecureConnectionDialog by remember { mutableStateOf(false) }
    var secureConnectionTargetEmail by remember { mutableStateOf("") }
    var pgpKeyVersion by remember { mutableStateOf(0) }
    var smimeKeyVersion by remember { mutableStateOf(0) }
    var encryptionMethod by remember { mutableStateOf(SettingsUtils.getEncryptionMethod(context)) }
    var smimeImportAccountEmail by remember { mutableStateOf("") }
    var smimeImportData by remember { mutableStateOf<ByteArray?>(null) }
    var showSmimePassphraseDialog by remember { mutableStateOf(false) }
    var smimePassphrase by remember { mutableStateOf("") }
    var smimeImportError by remember { mutableStateOf("") }
    var isImportingSmime by remember { mutableStateOf(false) }
    var smimeRecipientData by remember { mutableStateOf<ByteArray?>(null) }
    var smimeRecipientEmail by remember { mutableStateOf("") }
    var showSmimeRecipientEmailDialog by remember { mutableStateOf(false) }
    var smimeRecipientError by remember { mutableStateOf("") }
    var autoLookupEnabled by remember { mutableStateOf(com.mailchat.crypto.OpenPgpKeyService.isAutoLookupEnabled(context)) }
    var isScanningContacts by remember { mutableStateOf(false) }

    // Security features (Settings -> Security)
    var securityExpanded by remember { mutableStateOf(false) }
    var blockScreenshots by remember { mutableStateOf(SettingsUtils.isBlockScreenshotsEnabled(context)) }
    var lockSettingsEnabled by remember { mutableStateOf(SettingsUtils.isLockSettingsEnabled(context)) }
    var lockAppEnabled by remember { mutableStateOf(SettingsUtils.isLockAppEnabled(context)) }
    var notificationMaskingEnabled by remember { mutableStateOf(SettingsUtils.isNotificationMaskingEnabled(context)) }
    var allowLocalHttp by remember { mutableStateOf(SettingsUtils.isLocalHttpAllowed(context)) }

    // Private key export/import (.asc)
    var showImportPassphraseDialog by remember { mutableStateOf(false) }
    var importKeyContent by remember { mutableStateOf("") }
    var importPassphrase by remember { mutableStateOf("") }
    var importKeyError by remember { mutableStateOf("") }
    var isImportingKey by remember { mutableStateOf(false) }
    /** The account whose key pair is imported (null = the legacy global identity). */
    var importKeyAccountEmail by remember { mutableStateOf("") }

    // Export: the user chooses the passphrase of the exported file (or none).
    var showExportPassphraseDialog by remember { mutableStateOf(false) }
    var exportPassphrase by remember { mutableStateOf("") }
    var exportPassphraseConfirm by remember { mutableStateOf("") }
    var exportKeyContent by remember { mutableStateOf("") }
    var isExportingKey by remember { mutableStateOf(false) }
    /** The account whose key pair is exported ("" = the legacy global identity). */
    var exportKeyAccountEmail by remember { mutableStateOf("") }

    val exportKeyLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/pgp-keys")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { it.write(exportKeyContent.toByteArray()) }
                android.widget.Toast.makeText(context, R.string.key_export_success, android.widget.Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, R.string.key_export_failed, android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importKeyLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)
                    ?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
                if (content.contains("BEGIN PGP PRIVATE KEY BLOCK") ||
                    content.contains("BEGIN PGP SECRET KEY BLOCK")
                ) {
                    importKeyContent = content
                    importPassphrase = ""
                    importKeyError = ""
                } else {
                    importKeyError = context.getString(R.string.key_import_invalid)
                }
                showImportPassphraseDialog = true
            } catch (e: Exception) {
                importKeyError = context.getString(R.string.key_import_failed)
                showImportPassphraseDialog = true
            }
        }
    }

    val smimeIdentityLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val data = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Could not read certificate")
                smimeImportData = data
                smimePassphrase = ""
                smimeImportError = ""
                showSmimePassphraseDialog = true
            } catch (e: Exception) {
                smimeImportError = e.message.orEmpty()
                showSmimePassphraseDialog = true
            }
        }
    }

    val smimeRecipientLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val data = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Could not read certificate")
                smimeRecipientData = data
                smimeRecipientEmail = ""
                smimeRecipientError = ""
                MainScope().launch {
                    try {
                        withContext(Dispatchers.IO) {
                            com.mailchat.crypto.SmimeKeyService.importCertificate(context, data)
                        }
                        android.widget.Toast.makeText(
                            context, R.string.smime_import_success, android.widget.Toast.LENGTH_SHORT
                        ).show()
                    } catch (e: Exception) {
                        if (e.message?.contains("Enter the recipient email") == true) {
                            showSmimeRecipientEmailDialog = true
                        } else {
                            android.widget.Toast.makeText(
                                context,
                                "${context.getString(R.string.smime_import_failed)}: ${e.message}",
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                    smimeKeyVersion++
                }
            } catch (e: Exception) {
                android.widget.Toast.makeText(
                    context,
                    "${context.getString(R.string.smime_import_failed)}: ${e.message}",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val smimeCaLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val data = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Could not read CA certificate")
                MainScope().launch {
                    try {
                        withContext(Dispatchers.IO) {
                            com.mailchat.crypto.SmimeKeyService.importCaCertificate(context, data)
                        }
                        android.widget.Toast.makeText(
                            context, R.string.smime_import_success, android.widget.Toast.LENGTH_SHORT
                        ).show()
                    } catch (e: Exception) {
                        android.widget.Toast.makeText(
                            context,
                            "${context.getString(R.string.smime_import_failed)}: ${e.message}",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                    smimeKeyVersion++
                }
            } catch (e: Exception) {
                android.widget.Toast.makeText(
                    context,
                    "${context.getString(R.string.smime_import_failed)}: ${e.message}",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // Collapsible sections: all collapsed by default, except Info.
    var accountsExpanded by remember { mutableStateOf(false) }
    var mailSettingsExpanded by remember { mutableStateOf(false) }
    var signatureExpanded by remember { mutableStateOf(false) }
    var aiSettingsExpanded by remember { mutableStateOf(false) }
    var awayAutoReplyExpanded by remember { mutableStateOf(false) }
    var awayAutoReplyEnabled by remember { mutableStateOf(SettingsUtils.getAwayAutoReplyEnabled(context)) }
    var awayAutoReplyMessage by remember { mutableStateOf(SettingsUtils.getAwayAutoReplyMessage(context)) }
    var awayAutoReplyContacts by remember { mutableStateOf(SettingsUtils.getAwayAutoReplyContacts(context)) }
    var showAwayContactsDialog by remember { mutableStateOf(false) }
    var autoLocationContacts by remember { mutableStateOf(SettingsUtils.getAutoLocationReplyContacts(context)) }
    var autoWeatherContacts by remember { mutableStateOf(SettingsUtils.getAutoWeatherReplyContacts(context)) }
    var showLocationContactsDialog by remember { mutableStateOf(false) }
    var showWeatherContactsDialog by remember { mutableStateOf(false) }
    var secureSettingsExpanded by remember { mutableStateOf(false) }
    var generalExpanded by remember { mutableStateOf(false) }
    var backupExpanded by remember { mutableStateOf(false) }
    var customTagsExpanded by remember { mutableStateOf(false) }
    var infoExpanded by remember { mutableStateOf(true) }
    var widgetExpanded by remember { mutableStateOf(false) }
    var widgetOpenMode by remember { mutableStateOf(SettingsUtils.getWidgetOpenMode(context)) }
    var showWidgetModeDropdown by remember { mutableStateOf(false) }
    var widgetContentMode by remember { mutableStateOf(SettingsUtils.getWidgetContentMode(context)) }
    var showWidgetContentDropdown by remember { mutableStateOf(false) }
    var widgetFontSize by remember { mutableStateOf(SettingsUtils.getWidgetFontSize(context)) }
    var showWidgetFontDropdown by remember { mutableStateOf(false) }
    var widgetTransparency by remember { mutableIntStateOf(SettingsUtils.getWidgetTransparency(context)) }

    // Key signature (second signature on encrypted emails)
    var keySigValue by remember { mutableStateOf(SettingsUtils.getEncryptedKeySignature(context)) }
    var showKeySigDropdown by remember { mutableStateOf(false) }

    // Inline custom tags editing
    var tags by remember { mutableStateOf(SettingsUtils.getCustomTags(context)) }
    var showTagEditDialog by remember { mutableStateOf(false) }
    var tagEditIndex by remember { mutableStateOf(-1) }
    var tagEditName by remember { mutableStateOf("") }
    var tagEditDesc by remember { mutableStateOf("") }
    var showTagDeleteDialog by remember { mutableStateOf(false) }
    var tagDeleteIndex by remember { mutableStateOf(-1) }

    // Inline email template (Vorlagen) editing
    var templatesExpanded by remember { mutableStateOf(false) }
    var templates by remember { mutableStateOf(SettingsUtils.getTemplates(context)) }
    var showTemplateEditDialog by remember { mutableStateOf(false) }
    var templateEditIndex by remember { mutableStateOf(-1) }
    // TextFieldValue (not String) so the placeholder chips can insert at the exact cursor
    // position of the field that currently has focus.
    var templateEditSubject by remember { mutableStateOf(TextFieldValue("")) }
    var templateEditBody by remember { mutableStateOf(TextFieldValue("")) }
    // Tracks which field the user focused last (only set to true, never cleared) so the
    // placeholder chips know where to insert — the chip click itself moves focus away.
    var templateEditLastFocusedSubject by remember { mutableStateOf(false) }
    var showTemplateDeleteDialog by remember { mutableStateOf(false) }
    var templateDeleteIndex by remember { mutableStateOf(-1) }

    // Inline assistant ("Chat with your data") prompt editing
    var assistantPromptsExpanded by remember { mutableStateOf(false) }
    var assistantPrompts by remember { mutableStateOf(SettingsUtils.getAssistantPrompts(context)) }
    var showPromptEditDialog by remember { mutableStateOf(false) }
    var promptEditIndex by remember { mutableStateOf(-1) }
    var promptEditName by remember { mutableStateOf("") }
    var promptEditText by remember { mutableStateOf("") }
    var showPromptDeleteDialog by remember { mutableStateOf(false) }
    var promptDeleteIndex by remember { mutableStateOf(-1) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.loadContacts()
    }

    // Opened via the three-dot menu in the home-screen widget: expand the widget section.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (com.mailchat.ui.navigation.PendingSettingsStore.openWidgetSection) {
            com.mailchat.ui.navigation.PendingSettingsStore.openWidgetSection = false
            widgetExpanded = true
        }
    }

    // Security feature "device lock for settings": ask for the device lock (PIN, pattern,
    // biometrics) before the settings content is shown. A cancelled lock goes back to the
    // previous screen. The content stays hidden until the unlock succeeds.
    val lockSettingsRequired = SettingsUtils.isLockSettingsEnabled(context)
    var settingsUnlocked by remember { mutableStateOf(!lockSettingsRequired) }
    var lockError by remember { mutableStateOf<String?>(null) }
    val lockPromptTitle = stringResource(R.string.lock_prompt_title)
    val lockPromptSettingsDesc = stringResource(R.string.lock_prompt_settings_desc)
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (lockSettingsRequired) {
            val act = activity as? androidx.fragment.app.FragmentActivity
            if (act != null) {
                android.util.Log.i("Mailchat", "SettingsLock: showing lock prompt (activity=$act)")
                try {
                    com.mailchat.util.DeviceLock.showLockPrompt(
                        act,
                        lockPromptTitle,
                        lockPromptSettingsDesc,
                        onSuccess = {
                            android.util.Log.i("Mailchat", "SettingsLock: unlocked")
                            settingsUnlocked = true
                        },
                        onCancel = {
                            android.util.Log.i("Mailchat", "SettingsLock: cancelled -> onBack()")
                            onBack()
                        }
                    )
                } catch (e: Throwable) {
                    // Never crash the app because of the lock prompt: show the error so the
                    // problem can be diagnosed (the app would otherwise close silently).
                    android.util.Log.e("Mailchat", "SettingsLock: prompt failed", e)
                    lockError = "${e.javaClass.simpleName}: ${e.message}"
                }
            } else {
                // Not a FragmentActivity (e.g. a Compose preview): skip the lock.
                android.util.Log.w("Mailchat", "SettingsLock: activity is not a FragmentActivity, skipping lock")
                settingsUnlocked = true
            }
        }
    }
    // If the lock prompt could not be shown, report the error instead of crashing or
    // silently going back, so the problem can be diagnosed.
    if (lockError != null) {
        AlertDialog(
            onDismissRequest = { onBack() },
            title = { Text(stringResource(R.string.lock_error_title)) },
            text = { Text(lockError ?: "") },
            confirmButton = {
                TextButton(onClick = { onBack() }) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }
    if (!settingsUnlocked) return

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // imePadding BEFORE verticalScroll: when the soft keyboard opens, the
                // scrollable viewport shrinks instead of being covered, so focused fields
                // stay above the keyboard (combined with keepVisibleOnIme() below).
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            CollapsibleSectionHeader(
                title = "📧 " + stringResource(R.string.accounts),
                tileColor = SectionTileColor.YELLOW,
                expanded = accountsExpanded,
                onToggle = { accountsExpanded = !accountsExpanded },
                helpTitle = stringResource(R.string.help_accounts_title),
                helpText = stringResource(R.string.help_accounts_text)
            )

            if (accountsExpanded) {
            Button(
                onClick = onAddAccount,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.add_account_button))
            }

            if (uiState.accounts.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_accounts),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            uiState.accounts.forEach { account ->
                ListItem(
                    headlineContent = { Text(account.emailAddress) },
                    supportingContent = { Text(account.imapHost) },
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(account.avatarColor))
                                .clickable { accountForColor = account }
                        )
                    },
                    trailingContent = {
                        IconButton(onClick = { accountToDelete = account }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.delete_account),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = { onEditAccount(account.id) })
                )
            }
            }

            SectionDivider()

            CollapsibleSectionHeader(
                title = "⚙️ " + stringResource(R.string.mail_settings),
                tileColor = SectionTileColor.YELLOW,
                expanded = mailSettingsExpanded,
                onToggle = { mailSettingsExpanded = !mailSettingsExpanded },
                helpTitle = stringResource(R.string.help_smtp_title),
                helpText = stringResource(R.string.help_smtp_text)
            )

            if (mailSettingsExpanded) {
            // Delayed send: send emails later instead of immediately. "ten_seconds" delays every
            // send by ten seconds, "one_minute" by one minute; "ask" shows a dialog before each
            // send to pick the delay. First item so it sits directly under the E-Mail header.
            var delayedSendMode by remember { mutableStateOf(SettingsUtils.getDelayedSendMode(context)) }
            var showDelayedSendDropdown by remember { mutableStateOf(false) }
            val delayedSendLabels = mapOf(
                SettingsUtils.DELAYED_SEND_OFF to stringResource(R.string.delayed_send_off),
                SettingsUtils.DELAYED_SEND_TEN_SECONDS to stringResource(R.string.delayed_send_ten_seconds),
                SettingsUtils.DELAYED_SEND_ONE_MINUTE to stringResource(R.string.delayed_send_one_minute),
                SettingsUtils.DELAYED_SEND_ASK to stringResource(R.string.delayed_send_ask)
            )
            ListItem(
                headlineContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.delayed_send))
                        Spacer(modifier = Modifier.width(8.dp))
                        com.mailchat.ui.component.HelpIcon(
                            title = stringResource(R.string.help_delayed_send_title),
                            text = stringResource(R.string.help_delayed_send_text)
                        )
                    }
                },
                supportingContent = { Text(stringResource(R.string.delayed_send_desc)) },
                trailingContent = {
                    androidx.compose.material3.DropdownMenu(
                        expanded = showDelayedSendDropdown,
                        onDismissRequest = { showDelayedSendDropdown = false }
                    ) {
                        delayedSendLabels.forEach { (mode, label) ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    showDelayedSendDropdown = false
                                    delayedSendMode = mode
                                    SettingsUtils.setDelayedSendMode(context, mode)
                                }
                            )
                        }
                    }
                    TextButton(onClick = { showDelayedSendDropdown = true }) {
                        Text(delayedSendLabels[delayedSendMode] ?: stringResource(R.string.delayed_send_off))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            SectionDivider()
            val smtpAccounts = uiState.accounts.filter { it.smtpHost.isNotBlank() }
            if (smtpAccounts.isNotEmpty()) {
                var showSenderDropdown by remember { mutableStateOf(false) }
                var senderId by remember { mutableLongStateOf(SettingsUtils.getSenderAccountId(context)) }
                LaunchedEffect(smtpAccounts, senderId) {
                    if (senderId != 0L && smtpAccounts.none { it.id == senderId }) {
                        SettingsUtils.setSenderAccountId(context, 0L)
                        senderId = 0L
                    }
                }
                val senderAccount = smtpAccounts.firstOrNull { it.id == senderId }
                ListItem(
                    headlineContent = { Text(stringResource(R.string.smtp_sender_account)) },
                    supportingContent = {
                        Text(
                            senderAccount?.let { "${it.emailAddress} (${it.smtpHost})" }
                                ?: stringResource(R.string.smtp_sender_auto)
                        )
                    },
                    trailingContent = {
                        androidx.compose.material3.DropdownMenu(
                            expanded = showSenderDropdown,
                            onDismissRequest = { showSenderDropdown = false }
                        ) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(R.string.smtp_sender_auto)) },
                                onClick = {
                                    showSenderDropdown = false
                                    SettingsUtils.setSenderAccountId(context, 0L)
                                    senderId = 0L
                                }
                            )
                            smtpAccounts.forEach { acc ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text("${acc.emailAddress} · ${acc.smtpHost}") },
                                    onClick = {
                                        showSenderDropdown = false
                                        SettingsUtils.setSenderAccountId(context, acc.id)
                                        senderId = acc.id
                                    }
                                )
                            }
                        }
                        TextButton(onClick = { showSenderDropdown = true }) {
                            Text(
                                senderAccount?.emailAddress
                                    ?: stringResource(R.string.smtp_sender_auto_short),
                                maxLines = 1
                            )
                        }
                    },
                     modifier = Modifier.fillMaxWidth()
                 )
            }
            SectionDivider()
            ListItem(
                headlineContent = { Text(stringResource(R.string.max_email_size)) },
                supportingContent = { Text(stringResource(R.string.max_email_size_value, selectedMaxSize)) },
                trailingContent = {
                    Row {
                        TextButton(
                            onClick = {
                                val newSize = (selectedMaxSize - 1).coerceAtLeast(1)
                                selectedMaxSize = newSize
                                SettingsUtils.setMaxEmailSizeMb(context, newSize)
                            },
                            enabled = selectedMaxSize > 1
                        ) { Text("−") }
                        Text(
                            text = "$selectedMaxSize MB",
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        TextButton(
                            onClick = {
                                val newSize = (selectedMaxSize + 1).coerceAtMost(50)
                                selectedMaxSize = newSize
                                SettingsUtils.setMaxEmailSizeMb(context, newSize)
                            }
                        ) { Text("+") }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            SectionDivider()
            ListItem(
                headlineContent = { Text(stringResource(R.string.sync_period)) },
                supportingContent = { Text(stringResource(R.string.sync_period_value, selectedSyncPeriod)) },
                trailingContent = {
                    Row {
                        TextButton(
                            onClick = {
                                val newDays = (selectedSyncPeriod - 1).coerceAtLeast(1)
                                selectedSyncPeriod = newDays
                                SettingsUtils.setSyncPeriodDays(context, newDays)
                                com.mailchat.service.SyncWorker.runImmediateSync(context)
                            },
                            enabled = selectedSyncPeriod > 1
                        ) { Text("−") }
                        Text(
                            text = stringResource(R.string.sync_period_value, selectedSyncPeriod),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        TextButton(
                            onClick = {
                                val newDays = (selectedSyncPeriod + 1).coerceAtMost(3650)
                                selectedSyncPeriod = newDays
                                SettingsUtils.setSyncPeriodDays(context, newDays)
                                com.mailchat.service.SyncWorker.runImmediateSync(context)
                            }
                        ) { Text("+") }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.reset_sync)) },
                supportingContent = { Text(stringResource(R.string.reset_sync_desc)) },
                trailingContent = {
                    TextButton(
                        onClick = {
                            com.mailchat.service.SyncWorker.resetSync(context)
                        }
                    ) {
                        Text(stringResource(R.string.reset_sync))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            SectionDivider()
            var showSyncDropdown by remember { mutableStateOf(false) }
            // Note: no sub-15-minute option — WorkManager periodic work cannot run more
            // frequently than every 15 minutes, so a "5 minutes" entry would be misleading.
            val syncIntervals = listOf(0, 15, 30, 60)
            val syncLabels = listOf(
                stringResource(R.string.sync_off),
                stringResource(R.string.sync_15min),
                stringResource(R.string.sync_30min),
                stringResource(R.string.sync_1hour)
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.auto_sync)) },
                supportingContent = { Text(stringResource(R.string.auto_sync_desc)) },
                trailingContent = {
                    androidx.compose.material3.DropdownMenu(
                        expanded = showSyncDropdown,
                        onDismissRequest = { showSyncDropdown = false }
                    ) {
                        syncIntervals.forEachIndexed { index, minutes ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(syncLabels[index]) },
                                onClick = {
                                    showSyncDropdown = false
                                    selectedSyncInterval = minutes
                                    SettingsUtils.setSyncIntervalMinutes(context, minutes)
                                    com.mailchat.service.SyncWorker.schedule(context, minutes)
                                }
                            )
                        }
                    }
                    TextButton(onClick = { showSyncDropdown = true }) {
                        // A legacy stored value (e.g. 5) is not in the list; it is coerced to
                        // 15 minutes by SyncWorker, so show that instead of falling back to "Off".
                        val idx = syncIntervals.indexOf(selectedSyncInterval)
                        Text(if (idx >= 0) syncLabels[idx] else stringResource(R.string.sync_15min))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            // Additional pull interval for the IMAP push fallback (ImapPushService). Exposed here so
            // battery/data-usage trade-offs can be tested directly: shorter = fresher mail but more
            // usage, Off = rely on the IDLE push channel only. Only relevant while IMAP push is on.
            SectionDivider()
            var showImapFallbackDropdown by remember { mutableStateOf(false) }
            val imapFallbackIntervals = listOf(0, 1, 3, 5, 10, 15, 30)
            ListItem(
                headlineContent = { Text(stringResource(R.string.imap_fallback_sync)) },
                supportingContent = { Text(stringResource(R.string.imap_fallback_sync_desc)) },
                trailingContent = {
                    androidx.compose.material3.DropdownMenu(
                        expanded = showImapFallbackDropdown,
                        onDismissRequest = { showImapFallbackDropdown = false }
                    ) {
                        imapFallbackIntervals.forEach { minutes ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = {
                                    Text(
                                        if (minutes == 0) stringResource(R.string.imap_fallback_off)
                                        else stringResource(R.string.imap_fallback_every_min, minutes)
                                    )
                                },
                                onClick = {
                                    showImapFallbackDropdown = false
                                    selectedImapFallback = minutes
                                    SettingsUtils.setImapFallbackIntervalMinutes(context, minutes)
                                    // Restart the push service so the new interval takes effect
                                    // immediately (the loop re-reads the setting on its next tick).
                                    if (SettingsUtils.isImapPushEnabled(context)) {
                                        com.mailchat.service.ImapPushService.stop(context)
                                        com.mailchat.service.ImapPushService.start(context)
                                    }
                                }
                            )
                        }
                    }
                    TextButton(onClick = { showImapFallbackDropdown = true }) {
                        Text(
                            if (selectedImapFallback == 0) stringResource(R.string.imap_fallback_off)
                            else stringResource(R.string.imap_fallback_every_min, selectedImapFallback)
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            SectionDivider()
            var imapPushEnabled by remember { mutableStateOf(SettingsUtils.isImapPushEnabled(context)) }
            var showBatteryDialog by remember { mutableStateOf(false) }
            ListItem(
                headlineContent = { Text(stringResource(R.string.imap_push)) },
                supportingContent = { Text(stringResource(R.string.imap_push_desc)) },
                trailingContent = {
                    Switch(
                        checked = imapPushEnabled,
                        onCheckedChange = { checked ->
                            imapPushEnabled = checked
                            SettingsUtils.setImapPushEnabled(context, checked)
                            if (checked) {
                                com.mailchat.service.ImapPushService.start(context)
                                if (!com.mailchat.service.ImapPushService.isIgnoringBatteryOptimizations(context)) {
                                    showBatteryDialog = true
                                }
                            } else {
                                com.mailchat.service.ImapPushService.stop(context)
                            }
                        }
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            SectionDivider()
            val ignoringBatteryOptimization =
                com.mailchat.service.ImapPushService.isIgnoringBatteryOptimizations(context)
            ListItem(
                headlineContent = { Text(stringResource(R.string.battery_optimization_item)) },
                supportingContent = {
                    Text(
                        if (ignoringBatteryOptimization) stringResource(R.string.battery_optimization_active)
                        else stringResource(R.string.battery_optimization_desc)
                    )
                },
                trailingContent = {
                    if (!ignoringBatteryOptimization) {
                        TextButton(onClick = { showBatteryDialog = true }) {
                            Text(stringResource(R.string.battery_optimization_action))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (showBatteryDialog) {
                AlertDialog(
                    onDismissRequest = { showBatteryDialog = false },
                    title = { Text(stringResource(R.string.battery_optimization_title)) },
                    text = { Text(stringResource(R.string.battery_optimization_message)) },
                    confirmButton = {
                        TextButton(onClick = {
                            showBatteryDialog = false
                            com.mailchat.service.ImapPushService.requestIgnoreBatteryOptimizations(context)
                        }) {
                            Text(stringResource(R.string.battery_optimization_action))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showBatteryDialog = false }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }

            }

            SectionDivider()

            CollapsibleSectionHeader(
                title = "✉️ " + stringResource(R.string.auto_reply_settings_title),
                tileColor = SectionTileColor.YELLOW,
                expanded = awayAutoReplyExpanded,
                onToggle = { awayAutoReplyExpanded = !awayAutoReplyExpanded },
                helpTitle = stringResource(R.string.help_auto_reply_title),
                helpText = stringResource(R.string.help_auto_reply_text)
            )

            if (awayAutoReplyExpanded) {
                // Subsection: Abwesenheit (away)
                AutoReplySubsectionHeader(stringResource(R.string.auto_reply_subsection_away))
                ListItem(
                    headlineContent = { Text(stringResource(R.string.away_auto_reply_switch)) },
                    supportingContent = {
                        Text(stringResource(R.string.away_auto_reply_desc))
                    },
                    trailingContent = {
                        androidx.compose.material3.Switch(
                            checked = awayAutoReplyEnabled,
                            onCheckedChange = {
                                awayAutoReplyEnabled = it
                                SettingsUtils.setAwayAutoReplyEnabled(context, it)
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (awayAutoReplyEnabled) {
                    OutlinedTextField(
                        value = awayAutoReplyMessage,
                        onValueChange = {
                            awayAutoReplyMessage = it
                            SettingsUtils.setAwayAutoReplyMessage(context, it)
                        },
                        label = { Text(stringResource(R.string.away_auto_reply_message)) },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .keepVisibleOnIme()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    AutoReplyContactsRow(
                        contacts = awayAutoReplyContacts,
                        onPick = { showAwayContactsDialog = true }
                    )
                }

                // Subsection: Standort (location)
                AutoReplySubsectionHeader(stringResource(R.string.auto_reply_subsection_location))
                AutoReplyContactsRow(
                    contacts = autoLocationContacts,
                    onPick = { showLocationContactsDialog = true }
                )

                // Subsection: Wetter (weather)
                AutoReplySubsectionHeader(stringResource(R.string.auto_reply_subsection_weather))
                AutoReplyContactsRow(
                    contacts = autoWeatherContacts,
                    onPick = { showWeatherContactsDialog = true }
                )
            }

            SectionDivider()

            CollapsibleSectionHeader(
                title = "✍️ " + stringResource(R.string.signature),
                tileColor = SectionTileColor.YELLOW,
                expanded = signatureExpanded,
                onToggle = { signatureExpanded = !signatureExpanded },
                helpTitle = stringResource(R.string.help_signature_title),
                helpText = stringResource(R.string.help_signature_text)
            )

            if (signatureExpanded) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.text_signature)) },
                supportingContent = { Text(stringResource(R.string.signature_desc)) },
                modifier = Modifier.fillMaxWidth()
            )
            // Read-only preview of the current signature. The signature is edited with the
            // formatting (HTML) editor that opens via the button below, so bold/italic/lists/
            // colors can be used; the result is stored as HTML and inserted HTML-aware into
            // outgoing mails (see SettingsUtils.appendSignatureToBody).
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = signatureText,
                    onValueChange = { },
                    label = { Text(stringResource(R.string.text_signature)) },
                    readOnly = true,
                    minLines = 1,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        editedSignature = signatureText
                        showSignatureEditor = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.FormatQuote,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.signature_edit))
                }
            }

            val keySigOptions = listOf(
                SettingsUtils.KEY_SIG_OFF to stringResource(R.string.key_sig_off),
                SettingsUtils.KEY_SIG_KEY to stringResource(R.string.key_sig_key),
                SettingsUtils.KEY_SIG_LINK to stringResource(R.string.key_sig_link)
            )
            val currentKeySigLabel = keySigOptions.firstOrNull { it.first == keySigValue }?.second
                ?: stringResource(R.string.key_sig_off)
            ListItem(
                headlineContent = { Text(stringResource(R.string.key_signature)) },
                supportingContent = { Text(stringResource(R.string.key_signature_desc)) },
                trailingContent = {
                    androidx.compose.material3.DropdownMenu(
                        expanded = showKeySigDropdown,
                        onDismissRequest = { showKeySigDropdown = false }
                    ) {
                        keySigOptions.forEach { (value, label) ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    showKeySigDropdown = false
                                    keySigValue = value
                                    SettingsUtils.setEncryptedKeySignature(context, value)
                                }
                            )
                        }
                    }
                    TextButton(onClick = { showKeySigDropdown = true }) {
                        Text(currentKeySigLabel)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            }

            SectionDivider()

            CollapsibleSectionHeader(
                title = "📄 " + stringResource(R.string.templates),
                tileColor = SectionTileColor.YELLOW,
                expanded = templatesExpanded,
                onToggle = { templatesExpanded = !templatesExpanded },
                helpTitle = stringResource(R.string.help_templates_title),
                helpText = stringResource(R.string.help_templates_text)
            )

            if (templatesExpanded) {
            templates.forEachIndexed { index, template ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = template.subject.ifBlank { stringResource(R.string.template_no_subject) },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = template.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = {
                        templateDeleteIndex = index
                        showTemplateDeleteDialog = true
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    }
                    IconButton(onClick = {
                        templateEditIndex = index
                        templateEditSubject = TextFieldValue(template.subject)
                        templateEditBody = TextFieldValue(template.body)
                        showTemplateEditDialog = true
                    }) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                    }
                }
            }
            Button(
                onClick = {
                    templateEditIndex = -1
                    templateEditSubject = TextFieldValue("")
                    templateEditBody = TextFieldValue("")
                    showTemplateEditDialog = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.add_template))
            }
            }

            SectionDivider()

            CollapsibleSectionHeader(
                title = "🤖 " + stringResource(R.string.ai_settings),
                tileColor = SectionTileColor.GREEN,
                expanded = aiSettingsExpanded,
                onToggle = { aiSettingsExpanded = !aiSettingsExpanded },
                helpTitle = stringResource(R.string.help_ai_settings_title),
                helpText = stringResource(R.string.help_ai_settings_text)
            )

            if (aiSettingsExpanded) {

            ListItem(
                headlineContent = { Text(stringResource(R.string.ai_enabled)) },
                supportingContent = {
                    Text(
                        if (aiEnabled) stringResource(R.string.ai_on) else stringResource(R.string.ai_off)
                    )
                },
                trailingContent = {
                    androidx.compose.material3.Switch(
                        checked = aiEnabled,
                        onCheckedChange = {
                            if (it) {
                                showAiWarning = true
                            } else {
                                aiEnabled = false
                                SettingsUtils.setAiEnabled(context, false)
                            }
                        }
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (aiEnabled) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.ai_auto_process)) },
                    supportingContent = {
                        Column {
                            Text(stringResource(R.string.ai_auto_process_desc))
                            Text(
                                text = stringResource(R.string.ai_auto_process_warning),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    trailingContent = {
                        androidx.compose.material3.Switch(
                            checked = aiAutoProcess,
                            onCheckedChange = {
                                aiAutoProcess = it
                                SettingsUtils.setAiAutoProcess(context, it)
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                ListItem(
                    headlineContent = { Text(stringResource(R.string.ai_auto_real_names)) },
                    supportingContent = {
                        Text(stringResource(R.string.ai_auto_real_names_desc))
                    },
                    trailingContent = {
                        androidx.compose.material3.Switch(
                            checked = aiAutoRealNames,
                            onCheckedChange = {
                                aiAutoRealNames = it
                                SettingsUtils.setAiAutoRealNames(context, it)
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                ListItem(
                    headlineContent = { Text(stringResource(R.string.ai_quick_replies_setting)) },
                    supportingContent = {
                        Text(stringResource(R.string.ai_quick_replies_setting_desc))
                    },
                    trailingContent = {
                        androidx.compose.material3.Switch(
                            checked = quickRepliesEnabled,
                            onCheckedChange = {
                                quickRepliesEnabled = it
                                SettingsUtils.setQuickRepliesEnabled(context, it)
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            var showModelDropdown by remember { mutableStateOf(false) }
            var selectedModelId by remember { mutableStateOf(SettingsUtils.getAiModel(context)) }
            val modelOptions = com.mailchat.ai.GeminiService.getAvailableModels()
            val currentModel = com.mailchat.ai.GeminiService.getModelById(selectedModelId)
            val currentModelLabel = currentModel?.label ?: selectedModelId
            val isDownloaded = com.mailchat.ai.GeminiService.isModelDownloaded(context, selectedModelId)
            val downloadState by com.mailchat.ai.GeminiService.downloadState.collectAsStateWithLifecycle()
            val isDownloading = downloadState is com.mailchat.ai.GeminiService.DownloadState.Downloading

            ListItem(
                headlineContent = { Text(stringResource(R.string.ai_model)) },
                supportingContent = {
                    Text(
                        if (isDownloaded) {
                            "${currentModelLabel} · ${stringResource(R.string.ai_downloaded)}"
                        } else {
                            "${currentModelLabel} · ${currentModel?.sizeGb?.let { "%.1f GB".format(it) } ?: ""}"
                        }
                    )
                },
                trailingContent = {
                    androidx.compose.material3.DropdownMenu(
                        expanded = showModelDropdown,
                        onDismissRequest = { showModelDropdown = false }
                    ) {
                        modelOptions.forEach { model ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("${model.label} (${model.sizeGb} GB, ${stringResource(R.string.ai_local)})") },
                                onClick = {
                                    showModelDropdown = false
                                    selectedModelId = model.id
                                    SettingsUtils.setAiModel(context, model.id)
                                }
                            )
                        }
                    }
                    TextButton(onClick = { showModelDropdown = true }) {
                        Text("$currentModelLabel (${stringResource(R.string.ai_local)})")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (!isDownloaded && !isDownloading) {
                Button(
                    onClick = {
                        val model = com.mailchat.ai.GeminiService.getModelById(selectedModelId)
                        if (model != null) {
                            MainScope().launch {
                                val ok = com.mailchat.ai.GeminiService.downloadModel(context, model) { _ ->
                                    // Progress wird ueber GeminiService.downloadState getrackt
                                }
                                if (ok) {
                                    SettingsUtils.setAiModel(context, model.id)
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(stringResource(R.string.ai_download_button))
                }
            }

            val ds = downloadState
            if (isDownloading && ds is com.mailchat.ai.GeminiService.DownloadState.Downloading) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.ai_downloading)) },
                    supportingContent = {
                        Text("${(ds.progress * 100).toInt()}%")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (ds is com.mailchat.ai.GeminiService.DownloadState.Error) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.ai_download_error)) },
                    supportingContent = { Text(ds.message) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val embeddingModel = com.mailchat.ai.GeminiService.getEmbeddingModel()
            val embeddingDownloaded = com.mailchat.ai.GeminiService.isModelDownloaded(context, embeddingModel.id)
            ListItem(
                headlineContent = { Text(stringResource(R.string.ai_embedding_model)) },
                supportingContent = {
                    Text(
                        if (embeddingDownloaded) {
                            "${embeddingModel.label} · ${stringResource(R.string.ai_downloaded)}"
                        } else {
                            "${embeddingModel.label} · ${"%.1f GB".format(embeddingModel.sizeGb)} · ${stringResource(R.string.ai_embedding_desc)}"
                        }
                    )
                },
                trailingContent = {
                    if (!embeddingDownloaded) {
                        TextButton(
                            onClick = {
                                MainScope().launch {
                                    com.mailchat.ai.GeminiService.downloadModel(context, embeddingModel)
                                }
                            },
                            enabled = !isDownloading
                        ) {
                            Text(stringResource(R.string.ai_download_button))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            SectionDivider()

            var showProviderDropdown by remember { mutableStateOf(false) }
            val currentProvider = remember(providerVersion) { SettingsUtils.getAiProvider(context) }
            val providerOptions = listOf(
                SettingsUtils.AI_PROVIDER_ON_DEVICE to stringResource(R.string.ai_provider_on_device),
                SettingsUtils.AI_PROVIDER_OPENAI to stringResource(R.string.ai_provider_openai)
            )
            // firstOrNull + fallback: a stored value that is not in the list (e.g. from an
            // older app version) must not crash the screen.
            val currentProviderLabel = providerOptions.firstOrNull { it.first == currentProvider }?.second
                ?: stringResource(R.string.ai_provider_on_device)
            ListItem(
                headlineContent = { Text(stringResource(R.string.ai_provider)) },
                supportingContent = { Text(currentProviderLabel) },
                trailingContent = {
                    androidx.compose.material3.DropdownMenu(
                        expanded = showProviderDropdown,
                        onDismissRequest = { showProviderDropdown = false }
                    ) {
                        providerOptions.forEach { (value, label) ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    showProviderDropdown = false
                                    if (value == SettingsUtils.AI_PROVIDER_OPENAI) {
                                        showOpenAiWarning = true
                                    } else {
                                        SettingsUtils.setAiProvider(context, value)
                                        providerVersion++
                                    }
                                }
                            )
                        }
                    }
                    TextButton(onClick = { showProviderDropdown = true }) {
                        Text(currentProviderLabel)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (currentProvider == SettingsUtils.AI_PROVIDER_OPENAI) {
                var apiKey by remember { mutableStateOf(SettingsUtils.getOpenAiApiKey(context)) }
                var endpoint by remember { mutableStateOf(SettingsUtils.getOpenAiEndpoint(context)) }
                var apiModel by remember { mutableStateOf(SettingsUtils.getOpenAiModel(context)) }
                val endpointValid = SettingsUtils.isValidOpenAiEndpoint(context, endpoint)

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = {
                        apiKey = it
                        SettingsUtils.setOpenAiApiKey(context, it)
                    },
                    label = { Text(stringResource(R.string.ai_api_key)) },
                    singleLine = true,

                    modifier = Modifier
                        .fillMaxWidth()
                        .keepVisibleOnIme()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = {
                        endpoint = it
                        SettingsUtils.setOpenAiEndpoint(context, it)
                    },
                    label = { Text(stringResource(R.string.ai_api_endpoint)) },
                    singleLine = true,
                    isError = endpoint.isNotBlank() && !endpointValid,
                    supportingText = {
                        if (endpoint.isNotBlank() && !endpointValid) {
                            Text(
                                text = stringResource(R.string.ai_endpoint_invalid),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .keepVisibleOnIme()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
                OutlinedTextField(
                    value = apiModel,
                    onValueChange = {
                        apiModel = it
                        SettingsUtils.setOpenAiModel(context, it)
                    },
                    label = { Text(stringResource(R.string.ai_api_model)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .keepVisibleOnIme()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
                // "Load models": fetches the available models from the OpenAI-compatible
                // endpoint (GET /models) so the user can pick one instead of typing the ID.
                var isLoadingModels by remember { mutableStateOf(false) }
                var availableModels by remember { mutableStateOf<List<String>>(emptyList()) }
                var showModelPicker by remember { mutableStateOf(false) }
                var modelLoadError by remember { mutableStateOf<String?>(null) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            modelLoadError = null
                            isLoadingModels = true
                            MainScope().launch {
                                try {
                                    val models = com.mailchat.ai.OpenAiService.listModels(
                                        endpoint, apiKey, allowLocalHttp
                                    )
                                    availableModels = models
                                    isLoadingModels = false
                                    if (models.isEmpty()) {
                                        modelLoadError = context.getString(R.string.ai_models_empty)
                                    } else {
                                        showModelPicker = true
                                    }
                                } catch (e: Exception) {
                                    isLoadingModels = false
                                    modelLoadError = context.getString(R.string.ai_models_load_failed)
                                }
                            }
                        },
                        enabled = !isLoadingModels && endpointValid
                    ) {
                        if (isLoadingModels) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(stringResource(R.string.ai_load_models))
                    }
                }
                if (modelLoadError != null) {
                    Text(
                        text = modelLoadError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
                if (showModelPicker) {
                    AlertDialog(
                        onDismissRequest = { showModelPicker = false },
                        title = { Text(stringResource(R.string.ai_models_title)) },
                        text = {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 400.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                availableModels.forEach { model ->
                                    ListItem(
                                        headlineContent = { Text(model) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                apiModel = model
                                                SettingsUtils.setOpenAiModel(context, model)
                                                showModelPicker = false
                                            }
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showModelPicker = false }) {
                                Text(stringResource(R.string.cancel))
                            }
                        }
                    )
                }
                var contextSize by remember { mutableStateOf(SettingsUtils.getOpenAiContextSize(context).toString()) }
                OutlinedTextField(
                    value = contextSize,
                    onValueChange = {
                        contextSize = it.filter { c -> c.isDigit() }
                        contextSize.toIntOrNull()?.let { SettingsUtils.setOpenAiContextSize(context, it) }
                    },
                    label = { Text(stringResource(R.string.ai_context_size)) },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .keepVisibleOnIme()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            }

            SectionDivider()

            CollapsibleSectionHeader(
                title = stringResource(R.string.assistant_title),
                tileColor = SectionTileColor.GREEN,
                expanded = assistantPromptsExpanded,
                onToggle = { assistantPromptsExpanded = !assistantPromptsExpanded },
                helpTitle = stringResource(R.string.help_assistant_prompts_title),
                helpText = stringResource(R.string.help_assistant_prompts_text),
                icon = painterResource(R.drawable.ic_assistant_chat)
            )

            if (assistantPromptsExpanded) {
            assistantPrompts.forEachIndexed { index, p ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = p.name,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = p.prompt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        promptDeleteIndex = index
                        showPromptDeleteDialog = true
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    }
                    IconButton(onClick = {
                        promptEditIndex = index
                        promptEditName = p.name
                        promptEditText = p.prompt
                        showPromptEditDialog = true
                    }) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                    }
                }
            }
            Button(
                onClick = {
                    promptEditIndex = -1
                    promptEditName = ""
                    promptEditText = ""
                    showPromptEditDialog = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.add_prompt))
            }
            }

            SectionDivider()

            // Custom tags (Eigene Tags): own section placed directly below the assistant
            // ("Chat with your data") section — not nested as a sub-block.
            CollapsibleSectionHeader(
                title = "🏷️ " + stringResource(R.string.ai_custom_tags),
                tileColor = SectionTileColor.GREEN,
                expanded = customTagsExpanded,
                onToggle = { customTagsExpanded = !customTagsExpanded },
                helpTitle = stringResource(R.string.help_custom_tags_title),
                helpText = stringResource(R.string.help_custom_tags_text)
            )

            if (customTagsExpanded) {
            tags.forEachIndexed { index, tag ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tag.name,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = tag.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        tagDeleteIndex = index
                        showTagDeleteDialog = true
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    }
                    IconButton(onClick = {
                        tagEditIndex = index
                        tagEditName = tag.name
                        tagEditDesc = tag.description
                        showTagEditDialog = true
                    }) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                    }
                }
            }
            Button(
                onClick = {
                    tagEditIndex = -1
                    tagEditName = ""
                    tagEditDesc = ""
                    showTagEditDialog = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.add_tag))
            }
            }

            SectionDivider()

            CollapsibleSectionHeader(
                title = "🔒 " + stringResource(R.string.secure_settings_title),
                tileColor = SectionTileColor.RED,
                expanded = secureSettingsExpanded,
                onToggle = { secureSettingsExpanded = !secureSettingsExpanded },
                helpTitle = stringResource(R.string.help_secure_title),
                helpText = stringResource(R.string.help_secure_text)
            )

            if (secureSettingsExpanded) {

            Text(
                text = stringResource(R.string.encryption_method_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                TextButton(onClick = {
                    encryptionMethod = SettingsUtils.ENCRYPTION_OPENPGP
                    SettingsUtils.setEncryptionMethod(context, encryptionMethod)
                }) {
                    Text(if (encryptionMethod == SettingsUtils.ENCRYPTION_OPENPGP) "✓ OpenPGP" else "OpenPGP")
                }
                TextButton(onClick = {
                    encryptionMethod = SettingsUtils.ENCRYPTION_SMIME
                    SettingsUtils.setEncryptionMethod(context, encryptionMethod)
                }) {
                    Text(if (encryptionMethod == SettingsUtils.ENCRYPTION_SMIME) "✓ S/MIME" else "S/MIME (Business)")
                }
            }
            Text(
                text = stringResource(
                    if (encryptionMethod == SettingsUtils.ENCRYPTION_SMIME)
                        R.string.encryption_method_smime_hint else R.string.encryption_method_openpgp_hint
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            SecureGroupHeader(
                title = "🔐 " + stringResource(R.string.smime_group_title),
                helpTitle = stringResource(R.string.smime_help_title),
                helpText = stringResource(R.string.smime_help_text)
            )
            uiState.accounts.forEach { account ->
                val hasSmimeIdentity = remember(smimeKeyVersion, account.emailAddress) {
                    com.mailchat.crypto.SmimeKeyService.hasIdentityForAccount(context, account.emailAddress)
                }
                ListItem(
                    headlineContent = { Text("🔐 " + account.emailAddress) },
                    supportingContent = {
                        Text(
                            if (hasSmimeIdentity) stringResource(R.string.smime_own_certificate)
                            else stringResource(R.string.smime_no_certificate)
                        )
                    },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                smimeImportAccountEmail = account.emailAddress
                                smimeIdentityLauncher.launch(
                                    arrayOf(
                                        "application/pkcs12", "application/x-pkcs12",
                                        "application/octet-stream"
                                    )
                                )
                            }) {
                                Icon(
                                    Icons.Default.Download,
                                    contentDescription = stringResource(R.string.smime_certificate_import),
                                    tint = Color(0xFF1976D2)
                                )
                            }
                            if (hasSmimeIdentity) {
                                IconButton(onClick = {
                                    com.mailchat.crypto.SmimeKeyService.deleteIdentity(context, account.emailAddress)
                                    smimeKeyVersion++
                                }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.smime_certificate_delete),
                                        tint = Color(0xFFD32F2F)
                                    )
                                }
                            }
                        }
                    }
                )
            }
            TextButton(onClick = {
                smimeRecipientLauncher.launch(
                    arrayOf(
                        "application/pkcs7-mime", "application/x-x509-ca-cert",
                        "application/octet-stream", "text/plain"
                    )
                )
            }) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.smime_recipient_import))
            }
            val smimePeers = remember(smimeKeyVersion) { com.mailchat.crypto.SmimeKeyService.getPeers(context) }
            if (smimePeers.isEmpty()) {
                Text(
                    text = stringResource(R.string.smime_no_recipients),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            } else {
                smimePeers.forEach { peer ->
                    ListItem(
                        headlineContent = { Text(peer.email) },
                        supportingContent = {
                            Text(
                                "${peer.fingerprint.take(23)}… · " + stringResource(
                                    if (peer.valid) R.string.smime_valid else R.string.smime_expired
                                )
                            )
                        },
                        trailingContent = {
                            IconButton(onClick = {
                                com.mailchat.crypto.SmimeKeyService.deletePeer(context, peer.email)
                                smimeKeyVersion++
                            }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = stringResource(R.string.smime_certificate_delete),
                                    tint = Color(0xFFD32F2F)
                                )
                            }
                        }
                    )
                }
            }

            Text(
                text = stringResource(R.string.smime_ca_title),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            TextButton(onClick = {
                smimeCaLauncher.launch(
                    arrayOf(
                        "application/pkix-cert", "application/x-x509-ca-cert",
                        "application/octet-stream", "text/plain"
                    )
                )
            }) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.smime_ca_import))
            }
            val smimeCaCertificates = remember(smimeKeyVersion) {
                com.mailchat.crypto.SmimeKeyService.getTrustedCaCertificates(context)
            }
            if (smimeCaCertificates.isEmpty()) {
                Text(
                    text = stringResource(R.string.smime_no_ca),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            } else {
                smimeCaCertificates.forEach { ca ->
                    val fingerprint = com.mailchat.crypto.SmimeKeyService.fingerprint(ca)
                    ListItem(
                        headlineContent = { Text(ca.subjectX500Principal.name) },
                        supportingContent = { Text(fingerprint.take(23) + "…") },
                        trailingContent = {
                            IconButton(onClick = {
                                com.mailchat.crypto.SmimeKeyService.deleteCaCertificate(context, fingerprint)
                                smimeKeyVersion++
                            }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = stringResource(R.string.smime_certificate_delete),
                                    tint = Color(0xFFD32F2F)
                                )
                            }
                        }
                    )
                }
            }

            if (showSmimePassphraseDialog) {
                AlertDialog(
                    onDismissRequest = {
                        if (!isImportingSmime) {
                            showSmimePassphraseDialog = false
                            smimeImportData = null
                        }
                    },
                    title = { Text(stringResource(R.string.smime_passphrase_title)) },
                    text = {
                        Column {
                            Text(stringResource(R.string.smime_passphrase_hint))
                            OutlinedTextField(
                                value = smimePassphrase,
                                onValueChange = { smimePassphrase = it },
                                label = { Text(stringResource(R.string.smime_password)) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (smimeImportError.isNotBlank()) {
                                Text(smimeImportError, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = !isImportingSmime,
                            onClick = {
                                val data = smimeImportData
                                if (data == null) {
                                    smimeImportError = context.getString(R.string.smime_import_failed)
                                    return@TextButton
                                }
                                isImportingSmime = true
                                MainScope().launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            com.mailchat.crypto.SmimeKeyService.importPkcs12(
                                                context, data, smimePassphrase, smimeImportAccountEmail
                                            )
                                        }
                                        android.widget.Toast.makeText(
                                            context, R.string.smime_import_success, android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    } catch (e: Exception) {
                                        smimeImportError = e.message.orEmpty()
                                        android.widget.Toast.makeText(
                                            context,
                                            "${context.getString(R.string.smime_import_failed)}: ${e.message}",
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                    }
                                    isImportingSmime = false
                                    showSmimePassphraseDialog = false
                                    smimeImportData = null
                                    smimePassphrase = ""
                                    smimeKeyVersion++
                                }
                            }
                        ) {
                            if (isImportingSmime) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            } else {
                                Text(stringResource(R.string.ok))
                            }
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            showSmimePassphraseDialog = false
                            smimeImportData = null
                        }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }
            if (showSmimeRecipientEmailDialog) {
                AlertDialog(
                    onDismissRequest = { showSmimeRecipientEmailDialog = false },
                    title = { Text(stringResource(R.string.smime_recipient_email_title)) },
                    text = {
                        Column {
                            Text(stringResource(R.string.smime_recipient_email_hint))
                            OutlinedTextField(
                                value = smimeRecipientEmail,
                                onValueChange = { smimeRecipientEmail = it },
                                label = { Text(stringResource(R.string.smime_recipient_email_title)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (smimeRecipientError.isNotBlank()) {
                                Text(smimeRecipientError, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = smimeRecipientEmail.contains('@'),
                            onClick = {
                                val data = smimeRecipientData
                                if (data == null) return@TextButton
                                MainScope().launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            com.mailchat.crypto.SmimeKeyService.importCertificate(
                                                context, data, smimeRecipientEmail
                                            )
                                        }
                                        showSmimeRecipientEmailDialog = false
                                        smimeRecipientData = null
                                        android.widget.Toast.makeText(
                                            context, R.string.smime_import_success, android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    } catch (e: Exception) {
                                        smimeRecipientError = e.message.orEmpty()
                                    }
                                    smimeKeyVersion++
                                }
                            }
                        ) {
                            Text(stringResource(R.string.ok))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showSmimeRecipientEmailDialog = false }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }

            val hasPgpKey = remember(pgpKeyVersion) { com.mailchat.crypto.OpenPgpKeyService.hasIdentity(context) }
            SecureGroupHeader(
                title = "🔑 " + stringResource(R.string.secure_group_key),
                helpTitle = stringResource(R.string.help_secure_title),
                helpText = stringResource(R.string.help_secure_key_text)
            )

            // Per-account key pairs: each email account can have its own key pair, so encrypted
            // mail addressed to any of the user's accounts can be decrypted (decryption tries
            // every stored key pair). Tap an account without a key to generate one.
            var deleteKeyAccountEmail by remember { mutableStateOf<String?>(null) }
            uiState.accounts.forEach { account ->
                val hasAccountKey = remember(pgpKeyVersion, account.emailAddress) {
                    com.mailchat.crypto.OpenPgpKeyService.hasIdentityForAccount(context, account.emailAddress)
                }
                ListItem(
                    headlineContent = { Text("🔑 " + account.emailAddress) },
                    supportingContent = {
                        Text(
                            if (hasAccountKey) stringResource(R.string.secure_key_generated)
                            else stringResource(R.string.secure_no_key_yet)
                        )
                    },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Import a .asc key for this account (replaces an existing key).
                            IconButton(onClick = {
                                importKeyAccountEmail = account.emailAddress
                                importKeyLauncher.launch(arrayOf("application/pgp-keys", "application/octet-stream", "text/plain"))
                            }) {
                                Icon(
                                    Icons.Default.Download,
                                    contentDescription = stringResource(R.string.key_import_title),
                                    tint = Color(0xFF1976D2)
                                )
                            }
                            if (hasAccountKey) {
                                IconButton(onClick = {
                                    // Export this account's key pair (the user picks the passphrase
                                    // of the exported .asc file in the dialog that follows).
                                    exportKeyAccountEmail = account.emailAddress
                                    exportPassphrase = ""
                                    exportPassphraseConfirm = ""
                                    showExportPassphraseDialog = true
                                }) {
                                    Icon(
                                        Icons.Default.Upload,
                                        contentDescription = stringResource(R.string.key_export_title),
                                        tint = Color(0xFF1976D2)
                                    )
                                }
                                IconButton(onClick = { deleteKeyAccountEmail = account.emailAddress }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.secure_delete_key),
                                        tint = Color(0xFFD32F2F)
                                    )
                                }
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF4CAF50)
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !hasAccountKey) {
                            keyDialogAccountEmail = account.emailAddress
                            secureKeyDialogKey++
                            showSecureKeyDialog = true
                        }
                )
            }
            if (deleteKeyAccountEmail != null) {
                AlertDialog(
                    onDismissRequest = { deleteKeyAccountEmail = null },
                    title = { Text(stringResource(R.string.secure_delete_key)) },
                    text = { Text(stringResource(R.string.secure_delete_key_warning)) },
                    confirmButton = {
                        TextButton(onClick = {
                            com.mailchat.crypto.OpenPgpKeyService.deleteIdentityForAccount(context, deleteKeyAccountEmail!!)
                            pgpKeyVersion++
                            deleteKeyAccountEmail = null
                        }) {
                            Text(stringResource(R.string.secure_delete_key_confirm), color = Color(0xFFD32F2F))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { deleteKeyAccountEmail = null }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }
            if (showExportPassphraseDialog) {
                AlertDialog(
                    onDismissRequest = { if (!isExportingKey) showExportPassphraseDialog = false },
                    title = {
                        Text(stringResource(R.string.key_export_title_for, exportKeyAccountEmail))
                    },
                    text = {
                        Column {
                            Text(stringResource(R.string.key_export_passphrase_hint))
                            OutlinedTextField(
                                value = exportPassphrase,
                                onValueChange = { exportPassphrase = it },
                                label = { Text(stringResource(R.string.key_export_passphrase)) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (exportPassphrase.isNotBlank()) {
                                OutlinedTextField(
                                    value = exportPassphraseConfirm,
                                    onValueChange = { exportPassphraseConfirm = it },
                                    label = { Text(stringResource(R.string.password_confirm)) },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (exportPassphraseConfirm.isNotEmpty() && exportPassphraseConfirm != exportPassphrase) {
                                    Text(
                                        stringResource(R.string.password_mismatch),
                                        color = Color(0xFFD32F2F),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            } else {
                                Text(
                                    stringResource(R.string.key_export_unprotected_warning),
                                    color = Color(0xFFF57C00),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                isExportingKey = true
                                MainScope().launch {
                                    // Re-armor the stored key with the user-chosen passphrase.
                                    // Fallback: if the internal passphrase is unavailable
                                    // (e.g. after a backup restore on another device), export
                                    // the stored key as-is (previous behavior).
                                    val ok = withContext(Dispatchers.IO) {
                                        try {
                                            // Re-armor the account's key with the user-chosen
                                            // passphrase; fall back to the stored key if the internal
                                            // passphrase is unavailable (e.g. restored on another device).
                                            val stored = com.mailchat.crypto.OpenPgpKeyService.getSecretKeyArmoredForAccount(context, exportKeyAccountEmail)
                                            val internalPassphrase = com.mailchat.crypto.OpenPgpKeyService.getPassphraseForAccount(context, exportKeyAccountEmail)
                                            exportKeyContent = if (internalPassphrase.isNotEmpty()) {
                                                com.mailchat.crypto.OpenPgpKeyService.reArmorSecretKey(
                                                    stored, internalPassphrase, exportPassphrase
                                                )
                                            } else {
                                                stored
                                            }
                                            true
                                        } catch (e: Exception) {
                                            com.mailchat.ai.AppLogger.log(context, "Key export re-armor failed: ${e.message}")
                                            exportKeyContent = com.mailchat.crypto.OpenPgpKeyService.getSecretKeyArmoredForAccount(context, exportKeyAccountEmail)
                                            true
                                        }
                                    }
                                    isExportingKey = false
                                    showExportPassphraseDialog = false
                                    if (ok) {
                                        val fileName = "mailchat_private_key_${exportKeyAccountEmail}.asc"
                                        exportKeyLauncher.launch(fileName)
                                    } else {
                                        android.widget.Toast.makeText(context, R.string.key_export_failed, android.widget.Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            enabled = !isExportingKey &&
                                (exportPassphrase.isBlank() || exportPassphraseConfirm == exportPassphrase)
                        ) {
                            if (isExportingKey) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            } else {
                                Text(stringResource(R.string.ok))
                            }
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { if (!isExportingKey) showExportPassphraseDialog = false }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }
            if (showImportPassphraseDialog) {
                AlertDialog(
                    onDismissRequest = { if (!isImportingKey) showImportPassphraseDialog = false },
                    title = {
                        Text(stringResource(R.string.key_import_title_for, importKeyAccountEmail))
                    },
                    text = {
                        Column {
                            if (importKeyError.isNotBlank()) {
                                Text(importKeyError, color = Color(0xFFD32F2F))
                            } else {
                                Text(stringResource(R.string.key_import_passphrase_hint))
                                OutlinedTextField(
                                    value = importPassphrase,
                                    onValueChange = { importPassphrase = it },
                                    label = { Text(stringResource(R.string.key_import_passphrase)) },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                if (importKeyError.isNotBlank()) {
                                    showImportPassphraseDialog = false
                                    return@TextButton
                                }
                                isImportingKey = true
                                MainScope().launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        com.mailchat.crypto.OpenPgpKeyService.importSecretKeyForAccount(
                                            context, importKeyAccountEmail, importKeyContent, importPassphrase
                                        )
                                    }
                                    isImportingKey = false
                                    showImportPassphraseDialog = false
                                    pgpKeyVersion++
                                    android.widget.Toast.makeText(
                                        context,
                                        if (ok) R.string.key_import_success else R.string.key_import_failed,
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            enabled = !isImportingKey && importKeyError.isBlank()
                        ) {
                            if (isImportingKey) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            } else {
                                Text(stringResource(R.string.key_import_confirm))
                            }
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { if (!isImportingKey) showImportPassphraseDialog = false }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }

            SecureGroupHeader(
                title = "🌐 " + stringResource(R.string.secure_group_directory),
                helpTitle = stringResource(R.string.help_secure_title),
                helpText = stringResource(R.string.help_secure_directory_text)
            )

            ListItem(
                headlineContent = { Text("🌐 " + stringResource(R.string.secure_auto_lookup)) },
                supportingContent = { Text(stringResource(R.string.secure_auto_lookup_hint)) },
                trailingContent = {
                    Switch(
                        checked = autoLookupEnabled,
                        onCheckedChange = {
                            autoLookupEnabled = it
                            com.mailchat.crypto.OpenPgpKeyService.setAutoLookupEnabled(context, it)
                        }
                    )
                }
            )

            var showPublishKeyDialog by remember { mutableStateOf(false) }
            var isPublishing by remember { mutableStateOf(false) }
            /** The account whose public key is published/deleted from the directory. */
            var publishKeyAccountEmail by remember { mutableStateOf("") }
            var deleteDirKeyAccountEmail by remember { mutableStateOf("") }
            if (showPublishKeyDialog) {
                AlertDialog(
                    onDismissRequest = { if (!isPublishing) showPublishKeyDialog = false },
                    title = { Text(stringResource(R.string.secure_publish_key)) },
                    text = { Text(stringResource(R.string.secure_publish_key_warning)) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                isPublishing = true
                                MainScope().launch {
                                    val result = withContext(Dispatchers.IO) {
                                        com.mailchat.crypto.OpenPgpKeyService.publishKeyForAccount(context, publishKeyAccountEmail)
                                    }
                                    isPublishing = false
                                    showPublishKeyDialog = false
                                    val message = when (result) {
                                        com.mailchat.crypto.OpenPgpKeyService.PublishResult.VERIFICATION_SENT ->
                                            context.getString(R.string.secure_publish_key_success)
                                        com.mailchat.crypto.OpenPgpKeyService.PublishResult.UPLOADED ->
                                            context.getString(R.string.secure_publish_key_uploaded)
                                        com.mailchat.crypto.OpenPgpKeyService.PublishResult.FAILED ->
                                            context.getString(R.string.secure_publish_key_failed)
                                    }
                                    android.widget.Toast.makeText(
                                        context, message, android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            enabled = !isPublishing
                        ) {
                            if (isPublishing) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            } else {
                                Text(stringResource(R.string.secure_publish_key_confirm))
                            }
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { if (!isPublishing) showPublishKeyDialog = false }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }

            var showDeleteDirKeyDialog by remember { mutableStateOf(false) }
            var isDeletingDirKey by remember { mutableStateOf(false) }
            if (showDeleteDirKeyDialog) {
                AlertDialog(
                    onDismissRequest = { if (!isDeletingDirKey) showDeleteDirKeyDialog = false },
                    title = { Text(stringResource(R.string.key_delete_title)) },
                    text = { Text(stringResource(R.string.key_delete_warning)) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                isDeletingDirKey = true
                                MainScope().launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        com.mailchat.crypto.OpenPgpKeyService.deleteKeyFromDirectoryForAccount(context, deleteDirKeyAccountEmail)
                                    }
                                    isDeletingDirKey = false
                                    showDeleteDirKeyDialog = false
                                    val message = if (ok) context.getString(R.string.key_delete_success)
                                    else context.getString(R.string.key_delete_failed)
                                    android.widget.Toast.makeText(
                                        context, message, android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            enabled = !isDeletingDirKey
                        ) {
                            if (isDeletingDirKey) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            } else {
                                Text(stringResource(R.string.key_delete_confirm))
                            }
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { if (!isDeletingDirKey) showDeleteDirKeyDialog = false }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }

            // Per-account publish/delete: each account with a key can publish its public key
            // to keys.openpgp.org and delete it again.
            uiState.accounts.forEach { account ->
                val hasAccountKey = remember(pgpKeyVersion, account.emailAddress) {
                    com.mailchat.crypto.OpenPgpKeyService.hasIdentityForAccount(context, account.emailAddress)
                }
                if (hasAccountKey) {
                    ListItem(
                        headlineContent = { Text("🌐 " + account.emailAddress) },
                        supportingContent = { Text(stringResource(R.string.secure_directory_account_hint)) },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    publishKeyAccountEmail = account.emailAddress
                                    showPublishKeyDialog = true
                                }) {
                                    Icon(
                                        Icons.Default.CloudUpload,
                                        contentDescription = stringResource(R.string.secure_publish_key),
                                        tint = Color(0xFF1976D2)
                                    )
                                }
                                IconButton(onClick = {
                                    deleteDirKeyAccountEmail = account.emailAddress
                                    showDeleteDirKeyDialog = true
                                }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.key_delete_title),
                                        tint = Color(0xFFD32F2F)
                                    )
                                }
                            }
                        }
                    )
                }
            }

            SecureGroupHeader(
                title = "⚙️ " + stringResource(R.string.secure_group_behavior),
                helpTitle = stringResource(R.string.help_secure_title),
                helpText = stringResource(R.string.help_secure_behavior_text)
            )

            var encryptSubjectEnabled by remember { mutableStateOf(com.mailchat.crypto.OpenPgpKeyService.isEncryptSubjectEnabled(context)) }
            ListItem(
                headlineContent = { Text("🔏 " + stringResource(R.string.secure_encrypt_subject_title)) },
                supportingContent = { Text(stringResource(R.string.secure_encrypt_subject_hint)) },
                trailingContent = {
                    Switch(
                        checked = encryptSubjectEnabled,
                        onCheckedChange = {
                            encryptSubjectEnabled = it
                            com.mailchat.crypto.OpenPgpKeyService.setEncryptSubjectEnabled(context, it)
                        }
                    )
                }
            )

            if (remember { com.mailchat.crypto.OpenPgpKeyService.hasIdentity(context) }) {
                var signOnlyEnabled by remember { mutableStateOf(SettingsUtils.isSignOnlyEnabled(context)) }
                ListItem(
                    headlineContent = { Text("✍️ " + stringResource(R.string.secure_sign_only_title)) },
                    supportingContent = { Text(stringResource(R.string.secure_sign_only_hint)) },
                    trailingContent = {
                        Switch(
                            checked = signOnlyEnabled,
                            onCheckedChange = {
                                signOnlyEnabled = it
                                SettingsUtils.setSignOnlyEnabled(context, it)
                            }
                        )
                    }
                )
            }

            var writeBackEnabled by remember { mutableStateOf(com.mailchat.crypto.OpenPgpKeyService.isAutoWriteBackEnabled(context)) }
            var writeBackInboxEnabled by remember { mutableStateOf(com.mailchat.crypto.OpenPgpKeyService.isAutoWriteBackInboxEnabled(context)) }
            var showWriteBackDialog by remember { mutableStateOf(false) }
            ListItem(
                headlineContent = { Text("🔓 " + stringResource(R.string.secure_writeback_combined_title)) },
                supportingContent = { Text(stringResource(R.string.secure_writeback_combined_hint)) },
                trailingContent = {
                    Text(">", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showWriteBackDialog = true }
            )
            if (showWriteBackDialog) {
                AlertDialog(
                    onDismissRequest = { showWriteBackDialog = false },
                    title = { Text(stringResource(R.string.secure_writeback_combined_title)) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.secure_writeback_title), style = MaterialTheme.typography.bodyMedium)
                                    Text(stringResource(R.string.secure_writeback_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = writeBackEnabled,
                                    onCheckedChange = {
                                        writeBackEnabled = it
                                        com.mailchat.crypto.OpenPgpKeyService.setAutoWriteBackEnabled(context, it)
                                    }
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.secure_writeback_inbox_title), style = MaterialTheme.typography.bodyMedium)
                                    Text(stringResource(R.string.secure_writeback_inbox_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = writeBackInboxEnabled,
                                    onCheckedChange = {
                                        writeBackInboxEnabled = it
                                        com.mailchat.crypto.OpenPgpKeyService.setAutoWriteBackInboxEnabled(context, it)
                                    }
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showWriteBackDialog = false }) {
                            Text(stringResource(R.string.close))
                        }
                    }
                )
            }

            SecureGroupHeader(
                title = "👥 " + stringResource(R.string.secure_group_contacts),
                helpTitle = stringResource(R.string.help_secure_title),
                helpText = stringResource(R.string.help_secure_contacts_text)
            )

            var showPeersDialog by remember { mutableStateOf(false) }
            val peersCount = com.mailchat.crypto.OpenPgpKeyService.getPeers(context).size
            ListItem(
                headlineContent = { Text("👥 " + stringResource(R.string.secure_peers_title)) },
                supportingContent = {
                    if (peersCount > 0) Text("$peersCount")
                    else Text("")
                },
                trailingContent = {
                    Text(">", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showPeersDialog = true }
            )

            if (showPeersDialog) {
                var peersVersion by remember { mutableIntStateOf(0) }
                val peers = remember(peersVersion) { com.mailchat.crypto.OpenPgpKeyService.getPeers(context) }
                var showPeersHelp by remember { mutableStateOf(false) }
                AlertDialog(
                    onDismissRequest = { showPeersDialog = false },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.secure_peers_title), modifier = Modifier.weight(1f))
                            IconButton(onClick = { showPeersHelp = true }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Outlined.Help, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    if (isScanningContacts) return@TextButton
                                    isScanningContacts = true
                                    MainScope().launch {
                                        val contacts = uiState.contacts.filter { it.email.isNotBlank() }
                                        val ownEmails = uiState.accounts.map { it.emailAddress.lowercase() }
                                        var found = 0
                                        withContext(Dispatchers.IO) {
                                            for (contact in contacts) {
                                                val email = contact.email.lowercase()
                                                if (ownEmails.contains(email)) continue
                                                if (com.mailchat.crypto.OpenPgpKeyService.getPeer(context, email) != null) continue
                                                val pubKey = com.mailchat.crypto.OpenPgpKeyService.fetchKeyByEmail(email, 8000, 12000)
                                                if (!pubKey.isNullOrBlank() &&
                                                    com.mailchat.crypto.OpenPgpKeyService.fingerprintOfPublicKey(pubKey) != null
                                                ) {
                                                    // Do not silently turn a keyserver response into a
                                                    // stored peer. The user must explicitly import and
                                                    // confirm the fingerprint in Secure Connection.
                                                    found++
                                                }
                                            }
                                        }
                                        isScanningContacts = false
                                        peersVersion++
                                        android.widget.Toast.makeText(
                                            context,
                                            context.getString(R.string.secure_scan_result, found),
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                    }
                                },
                                enabled = !isScanningContacts
                            ) {
                                if (isScanningContacts) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.secure_scan_in_progress))
                                } else {
                                    Text(stringResource(R.string.secure_scan_contacts))
                                }
                            }
                            if (peers.isEmpty()) {
                                Text(stringResource(R.string.secure_no_peers))
                            } else {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            ) {
                                peers.forEach { peer ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(peer.email, style = MaterialTheme.typography.bodyMedium)
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    peer.fingerprint.take(4),
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = " (i)",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.clickable {
                                                        val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                                        cb.setPrimaryClip(android.content.ClipData.newPlainText("Fingerprint", peer.fingerprint))
                                                        android.widget.Toast.makeText(context, peer.fingerprint, android.widget.Toast.LENGTH_LONG).show()
                                                    }
                                                )
                                            }
                                        }
                                        TextButton(
                                            onClick = {
                                                secureConnectionTargetEmail = peer.email
                                                showPeersDialog = false
                                                showSecureConnectionDialog = true
                                            },
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        ) {
                                            Text(stringResource(R.string.secure_verify))
                                        }
                                        Text(
                                            text = "✕",
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier
                                                .clickable {
                                                    com.mailchat.crypto.OpenPgpKeyService.removePeer(context, peer.email)
                                                    showPeersDialog = false
                                                }
                                                .padding(4.dp)
                                        )
                                    }
                                }
                            }
                        }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showPeersDialog = false }) {
                            Text(stringResource(R.string.close))
                        }
                    }
                )
                if (showPeersHelp) {
                    AlertDialog(
                        onDismissRequest = { showPeersHelp = false },
                        title = { Text(stringResource(R.string.help_secure_title)) },
                        text = { Text(stringResource(R.string.help_peers_text)) },
                        confirmButton = {
                            TextButton(onClick = { showPeersHelp = false }) {
                                Text(stringResource(R.string.ok))
                            }
                        }
                    )
                }
            }

            ListItem(
                headlineContent = { Text("🔄 " + stringResource(R.string.secure_exchange_setting)) },
                supportingContent = { Text(stringResource(R.string.secure_exchange_hint)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = hasPgpKey) {
                        secureConnectionTargetEmail = ""
                        showSecureConnectionDialog = true
                    }
            )
            }

            SectionDivider()

            CollapsibleSectionHeader(
                title = "🛡️ " + stringResource(R.string.security_settings_title),
                tileColor = SectionTileColor.RED,
                expanded = securityExpanded,
                onToggle = { securityExpanded = !securityExpanded },
                helpTitle = stringResource(R.string.help_security_title),
                helpText = stringResource(R.string.help_security_text)
            )

            if (securityExpanded) {

            ListItem(
                headlineContent = { Text("📷 " + stringResource(R.string.security_block_screenshots)) },
                supportingContent = { Text(stringResource(R.string.security_block_screenshots_hint)) },
                trailingContent = {
                    Switch(
                        checked = blockScreenshots,
                        onCheckedChange = {
                            blockScreenshots = it
                            SettingsUtils.setBlockScreenshotsEnabled(context, it)
                            // Apply immediately so the effect is visible right away.
                            activity?.window?.let { w ->
                                if (it) w.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                                else w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                            }
                        }
                    )
                }
            )
            ListItem(
                headlineContent = { Text("🔐 " + stringResource(R.string.security_lock_settings)) },
                supportingContent = { Text(stringResource(R.string.security_lock_settings_hint)) },
                trailingContent = {
                    Switch(
                        checked = lockSettingsEnabled,
                        onCheckedChange = {
                            lockSettingsEnabled = it
                            SettingsUtils.setLockSettingsEnabled(context, it)
                        }
                    )
                }
            )
            ListItem(
                headlineContent = { Text("🔒 " + stringResource(R.string.security_lock_app)) },
                supportingContent = { Text(stringResource(R.string.security_lock_app_hint)) },
                trailingContent = {
                    Switch(
                        checked = lockAppEnabled,
                        onCheckedChange = {
                            lockAppEnabled = it
                            SettingsUtils.setLockAppEnabled(context, it)
                        }
                    )
                }
            )
            ListItem(
                headlineContent = { Text("🙈 " + stringResource(R.string.security_mask_notifications)) },
                supportingContent = { Text(stringResource(R.string.security_mask_notifications_hint)) },
                trailingContent = {
                    Switch(
                        checked = notificationMaskingEnabled,
                        onCheckedChange = {
                            notificationMaskingEnabled = it
                            SettingsUtils.setNotificationMaskingEnabled(context, it)
                        }
                    )
                }
            )
            ListItem(
                headlineContent = { Text("🌐 " + stringResource(R.string.security_allow_local_http)) },
                supportingContent = { Text(stringResource(R.string.security_allow_local_http_hint)) },
                trailingContent = {
                    Switch(
                        checked = allowLocalHttp,
                        onCheckedChange = {
                            allowLocalHttp = it
                            SettingsUtils.setLocalHttpAllowed(context, it)
                        }
                    )
                }
            )
            }

            SectionDivider()

            CollapsibleSectionHeader(
                title = "💾 " + stringResource(R.string.backup_restore),
                tileColor = SectionTileColor.RED,
                expanded = backupExpanded,
                onToggle = { backupExpanded = !backupExpanded },
                helpTitle = stringResource(R.string.help_backup_title),
                helpText = stringResource(R.string.help_backup_text)
            )

            if (backupExpanded) {

            var showExportDialog by remember { mutableStateOf(false) }
            var showImportDialog by remember { mutableStateOf(false) }
            var backupMessage by remember { mutableStateOf<String?>(null) }

            ListItem(
                headlineContent = { Text("📤 " + stringResource(R.string.backup_export)) },
                supportingContent = { Text(stringResource(R.string.backup_export_desc)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showExportDialog = true }
            )
            SectionDivider()
            ListItem(
                headlineContent = { Text("📥 " + stringResource(R.string.backup_import)) },
                supportingContent = { Text(stringResource(R.string.backup_import_desc)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showImportDialog = true }
            )

            backupMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (msg.startsWith("OK")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            var pendingExportPassword by remember { mutableStateOf<String?>(null) }
            var pendingIncludeAttachments by remember { mutableStateOf(false) }
            val savePicker = rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/octet-stream")
            ) { uri ->
                val pw = pendingExportPassword
                val includeAtt = pendingIncludeAttachments
                if (uri != null && pw != null) {
                    MainScope().launch {
                        try {
                            val file = com.mailchat.util.ConfigBackupUtils.exportConfig(context, pw, includeAtt)
                            val bytes = file.readBytes()
                            android.util.Log.i("MailchatExport", "exportConfig produced ${bytes.size} bytes")
                            if (bytes.isEmpty()) {
                                backupMessage = "Fehler: Export ist leer (0 Bytes)"
                                return@launch
                            }
                            val out = context.contentResolver.openOutputStream(uri)
                            if (out == null) {
                                android.util.Log.e("MailchatExport", "openOutputStream returned null")
                                backupMessage = "Fehler: Ziel-Datei konnte nicht geöffnet werden"
                                return@launch
                            }
                            out.use { it.write(bytes) }
                            file.delete()
                            android.util.Log.i("MailchatExport", "Export written: ${bytes.size} bytes")
                            backupMessage = "OK: Export erstellt (${bytes.size} Bytes)"
                        } catch (e: Exception) {
                            android.util.Log.e("MailchatExport", "Export failed: ${e.javaClass.simpleName}")
                            backupMessage = "Fehler: Export konnte nicht erstellt werden"
                        }
                    }
                }
                pendingExportPassword = null
            }

            if (showExportDialog) {
                var exportPassword by remember { mutableStateOf("") }
                var exportPasswordConfirm by remember { mutableStateOf("") }
                var includeAttachments by remember { mutableStateOf(false) }
                Dialog(onDismissRequest = { showExportDialog = false }) {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Text(stringResource(R.string.backup_export), style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(stringResource(R.string.backup_password_hint), style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = exportPassword,
                                onValueChange = { exportPassword = it },
                                label = { Text(stringResource(R.string.backup_password)) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = exportPasswordConfirm,
                                onValueChange = { exportPasswordConfirm = it },
                                label = { Text(stringResource(R.string.password_confirm)) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (exportPasswordConfirm.isNotEmpty() && exportPasswordConfirm != exportPassword) {
                                Text(
                                    stringResource(R.string.password_mismatch),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = includeAttachments,
                                    onCheckedChange = { includeAttachments = it }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.backup_include_attachments), style = MaterialTheme.typography.bodyMedium)
                                    Text(stringResource(R.string.backup_include_attachments_desc), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { showExportDialog = false }) {
                                    Text(stringResource(R.string.cancel))
                                }
                                TextButton(
                                    onClick = {
                                        if (exportPassword.length < 12) {
                                            backupMessage = "Min. 12 Zeichen"
                                            return@TextButton
                                        }
                                        if (exportPasswordConfirm != exportPassword) {
                                            return@TextButton
                                        }
                                        showExportDialog = false
                                        pendingExportPassword = exportPassword
                                        pendingIncludeAttachments = includeAttachments
                                        savePicker.launch("mailchat_config.enc")
                                    },
                                    enabled = exportPassword.length >= 12 && exportPasswordConfirm == exportPassword
                                ) {
                                    Text(stringResource(R.string.ok))
                                }
                            }
                        }
                    }
                }
            }

            if (showImportDialog) {
                var importPassword by remember { mutableStateOf("") }
                var importFile by remember { mutableStateOf<File?>(null) }
                var importReadError by remember { mutableStateOf(false) }
                val filePicker = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        try {
                            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            if (bytes != null && bytes.isNotEmpty()) {
                                val tmpFile = File(context.cacheDir, "import_config.enc")
                                tmpFile.writeBytes(bytes)
                                importFile = tmpFile
                            } else {
                                // The selected file could not be read (or is empty). Show an error
                                // instead of silently proceeding with an empty file.
                                importFile = null
                                importReadError = true
                            }
                        } catch (e: Exception) {
                            importFile = null
                            importReadError = true
                            android.util.Log.e("MailchatImport", "Failed to read selected file: ${e.javaClass.simpleName}")
                        }
                    }
                }
                LaunchedEffect(Unit) { filePicker.launch(arrayOf("*/*")) }
                Dialog(onDismissRequest = { showImportDialog = false }) {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Text(stringResource(R.string.backup_import), style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.height(12.dp))
                            when {
                                importFile != null ->
                                    Text(stringResource(R.string.backup_file_selected), style = MaterialTheme.typography.bodyMedium)
                                importReadError ->
                                    Text(stringResource(R.string.backup_file_read_error), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                                else ->
                                    Text(stringResource(R.string.backup_no_file), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = importPassword,
                                onValueChange = { importPassword = it },
                                label = { Text(stringResource(R.string.backup_password)) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { showImportDialog = false }) {
                                    Text(stringResource(R.string.cancel))
                                }
                                TextButton(
                                    onClick = {
                                        val file = importFile ?: return@TextButton
                                        if (importPassword.isBlank()) return@TextButton
                                        showImportDialog = false
                                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                                            val result = com.mailchat.util.ConfigBackupUtils.importConfig(context, file, importPassword)
                                            backupMessage = if (result.isSuccess) "OK: Import erfolgreich" else "Fehler: ${result.exceptionOrNull()?.message}"
                                            file.delete()
                                            if (result.isSuccess) {
                                                if (result.getOrThrow().needsRestart) {
                                                    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                                                    intent?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                                    context.startActivity(intent)
                                                    android.os.Process.killProcess(android.os.Process.myPid())
                                                } else {
                                                    viewModel.syncAll()
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Text(stringResource(R.string.ok))
                                }
                            }
                        }
                    }
                }
            }
            }

            SectionDivider()

            CollapsibleSectionHeader(
                title = "📱 " + stringResource(R.string.widget_title),
                tileColor = SectionTileColor.BLUE,
                expanded = widgetExpanded,
                onToggle = { widgetExpanded = !widgetExpanded },
                helpTitle = stringResource(R.string.help_widget_title),
                helpText = stringResource(R.string.help_widget_text)
            )

            if (widgetExpanded) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.widget_open_mode)) },
                    trailingContent = {
                        androidx.compose.material3.DropdownMenu(
                            expanded = showWidgetModeDropdown,
                            onDismissRequest = { showWidgetModeDropdown = false }
                        ) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(R.string.widget_open_chat)) },
                                onClick = {
                                    showWidgetModeDropdown = false
                                    widgetOpenMode = SettingsUtils.WIDGET_MODE_CHAT
                                    SettingsUtils.setWidgetOpenMode(context, SettingsUtils.WIDGET_MODE_CHAT)
                                    // Rebuild the widget so its PendingIntents pick up the new mode
                                    // (detail mode adds a message_id extra to each item).
                                    com.mailchat.widget.MailWidgetProvider.refreshAll(context)
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(R.string.widget_open_detail)) },
                                onClick = {
                                    showWidgetModeDropdown = false
                                    widgetOpenMode = SettingsUtils.WIDGET_MODE_DETAIL
                                    SettingsUtils.setWidgetOpenMode(context, SettingsUtils.WIDGET_MODE_DETAIL)
                                    // Rebuild the widget so its PendingIntents pick up the new mode
                                    // (detail mode adds a message_id extra to each item).
                                    com.mailchat.widget.MailWidgetProvider.refreshAll(context)
                                }
                            )
                        }
                        TextButton(onClick = { showWidgetModeDropdown = true }) {
                            Text(
                                if (widgetOpenMode == SettingsUtils.WIDGET_MODE_DETAIL)
                                    stringResource(R.string.widget_open_detail)
                                else
                                    stringResource(R.string.widget_open_chat)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Content mode: latest or unread emails.
                ListItem(
                    headlineContent = { Text(stringResource(R.string.widget_content_mode)) },
                    trailingContent = {
                        androidx.compose.material3.DropdownMenu(
                            expanded = showWidgetContentDropdown,
                            onDismissRequest = { showWidgetContentDropdown = false }
                        ) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(R.string.widget_content_latest)) },
                                onClick = {
                                    showWidgetContentDropdown = false
                                    widgetContentMode = SettingsUtils.WIDGET_CONTENT_LATEST
                                    SettingsUtils.setWidgetContentMode(context, SettingsUtils.WIDGET_CONTENT_LATEST)
                                    com.mailchat.widget.MailWidgetProvider.refreshAll(context)
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(R.string.widget_content_unread)) },
                                onClick = {
                                    showWidgetContentDropdown = false
                                    widgetContentMode = SettingsUtils.WIDGET_CONTENT_UNREAD
                                    SettingsUtils.setWidgetContentMode(context, SettingsUtils.WIDGET_CONTENT_UNREAD)
                                    com.mailchat.widget.MailWidgetProvider.refreshAll(context)
                                }
                            )
                        }
                        TextButton(onClick = { showWidgetContentDropdown = true }) {
                            Text(
                                if (widgetContentMode == SettingsUtils.WIDGET_CONTENT_UNREAD)
                                    stringResource(R.string.widget_content_unread)
                                else
                                    stringResource(R.string.widget_content_latest)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Font size: small / normal / large.
                ListItem(
                    headlineContent = { Text(stringResource(R.string.widget_font_size)) },
                    trailingContent = {
                        androidx.compose.material3.DropdownMenu(
                            expanded = showWidgetFontDropdown,
                            onDismissRequest = { showWidgetFontDropdown = false }
                        ) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(R.string.widget_font_small)) },
                                onClick = {
                                    showWidgetFontDropdown = false
                                    widgetFontSize = SettingsUtils.WIDGET_FONT_SMALL
                                    SettingsUtils.setWidgetFontSize(context, SettingsUtils.WIDGET_FONT_SMALL)
                                    com.mailchat.widget.MailWidgetProvider.refreshAll(context)
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(R.string.widget_font_normal)) },
                                onClick = {
                                    showWidgetFontDropdown = false
                                    widgetFontSize = SettingsUtils.WIDGET_FONT_NORMAL
                                    SettingsUtils.setWidgetFontSize(context, SettingsUtils.WIDGET_FONT_NORMAL)
                                    com.mailchat.widget.MailWidgetProvider.refreshAll(context)
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(R.string.widget_font_large)) },
                                onClick = {
                                    showWidgetFontDropdown = false
                                    widgetFontSize = SettingsUtils.WIDGET_FONT_LARGE
                                    SettingsUtils.setWidgetFontSize(context, SettingsUtils.WIDGET_FONT_LARGE)
                                    com.mailchat.widget.MailWidgetProvider.refreshAll(context)
                                }
                            )
                        }
                        TextButton(onClick = { showWidgetFontDropdown = true }) {
                            Text(
                                when (widgetFontSize) {
                                    SettingsUtils.WIDGET_FONT_SMALL -> stringResource(R.string.widget_font_small)
                                    SettingsUtils.WIDGET_FONT_LARGE -> stringResource(R.string.widget_font_large)
                                    else -> stringResource(R.string.widget_font_normal)
                                }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Background transparency in percent (scrollable slider).
                ListItem(
                    headlineContent = { Text(stringResource(R.string.widget_transparency)) },
                    trailingContent = { Text("${widgetTransparency} %") },
                    modifier = Modifier.fillMaxWidth()
                )
                androidx.compose.material3.Slider(
                    value = widgetTransparency.toFloat(),
                    onValueChange = { widgetTransparency = it.toInt() },
                    onValueChangeFinished = {
                        SettingsUtils.setWidgetTransparency(context, widgetTransparency)
                        com.mailchat.widget.MailWidgetProvider.refreshAll(context)
                    },
                    valueRange = 0f..100f,
                    steps = 9,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            SectionDivider()

            CollapsibleSectionHeader(
                title = "📋 " + stringResource(R.string.general),
                tileColor = SectionTileColor.PINK,
                expanded = generalExpanded,
                onToggle = { generalExpanded = !generalExpanded },
                helpTitle = stringResource(R.string.help_contact_title),
                helpText = stringResource(R.string.help_contact_text)
            )

            if (generalExpanded) {

            ListItem(
                headlineContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("📝 " + stringResource(R.string.spell_check_title))
                        Spacer(modifier = Modifier.width(4.dp))
                        com.mailchat.ui.component.HelpIcon(
                            title = stringResource(R.string.help_spell_check_title),
                            text = stringResource(R.string.help_spell_check_text)
                        )
                    }
                },
                supportingContent = { Text(stringResource(R.string.spell_check_desc)) },
                trailingContent = {
                    Switch(
                        checked = spellCheckEnabled,
                        onCheckedChange = {
                            spellCheckEnabled = it
                            SettingsUtils.setSpellCheckEnabled(context, it)
                        }
                    )
                }
            )

            // Eigene Wörter (Benutzerwörterbuch): Wörter, die nie mehr unterkringelt werden.
            // Quelle der Wahrheit ist die Persistenz (SettingsUtils); der Engine-Satz wird
            // über addCustomWord/removeCustomWord konsistent mitgehalten.
            var customWords by remember {
                mutableStateOf(
                    SettingsUtils.getCustomWords(context).map { it.lowercase() }.sorted()
                )
            }
            var newCustomWord by remember { mutableStateOf("") }
            ListItem(
                headlineContent = { Text("📖 " + stringResource(R.string.custom_words_title)) },
                supportingContent = { Text(stringResource(R.string.custom_words_desc)) }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newCustomWord,
                    onValueChange = { newCustomWord = it },
                    label = { Text(stringResource(R.string.custom_words_add_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .keepVisibleOnIme()
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val w = newCustomWord.trim()
                        if (w.isNotEmpty()) {
                            com.mailchat.util.SpellCheckEngine.addCustomWord(context, w)
                            customWords = SettingsUtils.getCustomWords(context).map { it.lowercase() }.sorted()
                            newCustomWord = ""
                        }
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                }
            }
            if (customWords.isEmpty()) {
                Text(
                    text = stringResource(R.string.custom_words_empty),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                customWords.forEach { w ->
                    ListItem(
                        headlineContent = { Text(w) },
                        trailingContent = {
                            IconButton(onClick = {
                                com.mailchat.util.SpellCheckEngine.removeCustomWord(context, w)
                                customWords = SettingsUtils.getCustomWords(context).map { it.lowercase() }.sorted()
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = null)
                            }
                        }
                    )
                }
            }

            ListItem(
                headlineContent = { Text("👤 " + stringResource(R.string.manage_contacts)) },
                supportingContent = { Text(stringResource(R.string.manage_contacts_desc)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = {
                        try {
                            val intent = android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.provider.ContactsContract.Contacts.CONTENT_URI
                            )
                            context.startActivity(intent)
                        } catch (_: Exception) {
                        }
                    })
            )

            SectionDivider()

            var showLangDropdown by remember { mutableStateOf(false) }
            val langOptions = listOf(
                LanguageUtils.SYSTEM to stringResource(R.string.language_system),
                LanguageUtils.GERMAN to stringResource(R.string.language_german),
                LanguageUtils.ENGLISH to stringResource(R.string.language_english)
            )
            // firstOrNull + fallback: a stored value that is not in the list (e.g. from an
            // older app version) must not crash the screen.
            val currentLangLabel = langOptions.firstOrNull { it.first == selectedLanguage }?.second
                ?: stringResource(R.string.language_system)
            ListItem(
                headlineContent = { Text("🌐 " + stringResource(R.string.language)) },
                supportingContent = { Text(currentLangLabel) },
                trailingContent = {
                    androidx.compose.material3.DropdownMenu(
                        expanded = showLangDropdown,
                        onDismissRequest = { showLangDropdown = false }
                    ) {
                        langOptions.forEach { (value, label) ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    showLangDropdown = false
                                    selectedLanguage = value
                                    LanguageUtils.setLanguage(context, value)
                                    activity?.recreate()
                                }
                            )
                        }
                    }
                    TextButton(onClick = { showLangDropdown = true }) {
                        Text(currentLangLabel)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            SectionDivider()

            var showTransLangDropdown by remember { mutableStateOf(false) }
            val transLangCollator = remember { java.text.Collator.getInstance() }
            val transLangOptions = listOf(
                SettingsUtils.TRANSLATION_LANG_EN to stringResource(R.string.language_english),
                SettingsUtils.TRANSLATION_LANG_DE to stringResource(R.string.language_german),
                SettingsUtils.TRANSLATION_LANG_ES to stringResource(R.string.language_spanish),
                SettingsUtils.TRANSLATION_LANG_IT to stringResource(R.string.language_italian),
                SettingsUtils.TRANSLATION_LANG_FR to stringResource(R.string.language_french),
                SettingsUtils.TRANSLATION_LANG_RU to stringResource(R.string.language_russian),
                SettingsUtils.TRANSLATION_LANG_KO to stringResource(R.string.language_korean),
                SettingsUtils.TRANSLATION_LANG_JA to stringResource(R.string.language_japanese),
                SettingsUtils.TRANSLATION_LANG_ZH to stringResource(R.string.language_chinese),
                SettingsUtils.TRANSLATION_LANG_SV to stringResource(R.string.language_swedish),
                SettingsUtils.TRANSLATION_LANG_NO to stringResource(R.string.language_norwegian),
                SettingsUtils.TRANSLATION_LANG_DA to stringResource(R.string.language_danish),
                SettingsUtils.TRANSLATION_LANG_HI to stringResource(R.string.language_hindi),
                SettingsUtils.TRANSLATION_LANG_AR to stringResource(R.string.language_arabic)
            ).sortedWith { a, b ->
                // Locale-aware alphabetical order of the visible labels (e.g. "Dänisch"
                // is sorted correctly among the D entries in the German UI).
                transLangCollator.compare(a.second, b.second)
            }
            // firstOrNull + fallback: a stored value that is not in the list must not crash the screen.
            val currentTransLangLabel = transLangOptions.firstOrNull { it.first == selectedTranslationLang }?.second
                ?: stringResource(R.string.language_english)
            ListItem(
                headlineContent = { Text("🌍 " + stringResource(R.string.ai_translation_language)) },
                supportingContent = { Text(stringResource(R.string.ai_translation_language_desc)) },
                trailingContent = {
                    androidx.compose.material3.DropdownMenu(
                        expanded = showTransLangDropdown,
                        onDismissRequest = { showTransLangDropdown = false }
                    ) {
                        transLangOptions.forEach { (value, label) ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    showTransLangDropdown = false
                                    selectedTranslationLang = value
                                    SettingsUtils.setTranslationLanguage(context, value)
                                }
                            )
                        }
                    }
                    TextButton(onClick = { showTransLangDropdown = true }) {
                        Text(currentTransLangLabel)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            SectionDivider()

            var showDisplayDropdown by remember { mutableStateOf(false) }
            val displayOptions = listOf(
                SettingsUtils.DARK_MODE_SYSTEM to stringResource(R.string.dark_mode_system),
                SettingsUtils.DARK_MODE_LIGHT to stringResource(R.string.dark_mode_light),
                SettingsUtils.DARK_MODE_DARK to stringResource(R.string.dark_mode_dark)
            )
            // firstOrNull + fallback: a stored value that is not in the list (e.g. from an
            // older app version) must not crash the screen.
            val currentDisplayLabel = displayOptions.firstOrNull { it.first == selectedDarkMode }?.second
                ?: stringResource(R.string.dark_mode_system)
            ListItem(
                headlineContent = { Text("🌙 " + stringResource(R.string.display)) },
                supportingContent = { Text(currentDisplayLabel) },
                trailingContent = {
                    androidx.compose.material3.DropdownMenu(
                        expanded = showDisplayDropdown,
                        onDismissRequest = { showDisplayDropdown = false }
                    ) {
                        displayOptions.forEach { (value, label) ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    showDisplayDropdown = false
                                    selectedDarkMode = value
                                    SettingsUtils.setDarkMode(context, value)
                                    activity?.recreate()
                                }
                            )
                        }
                    }
                    TextButton(onClick = { showDisplayDropdown = true }) {
                        Text(currentDisplayLabel)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            }

            SectionDivider()

            CollapsibleSectionHeader(
                title = "ℹ️ " + stringResource(R.string.info),
                tileColor = SectionTileColor.ORANGE,
                expanded = infoExpanded,
                onToggle = { infoExpanded = !infoExpanded }
            )

            if (infoExpanded) {

            ListItem(
                headlineContent = { Text("📝 " + stringResource(R.string.app_log)) },
                supportingContent = { Text(stringResource(R.string.app_log_desc)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAiLog = true }
            )
            SectionDivider()
            ListItem(
                headlineContent = { Text("☕ " + stringResource(R.string.buy_me_coffee)) },
                supportingContent = { Text("PayPal · florescu@web.de") },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = {
                        try {
                            val intent = android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://www.paypal.com/cgi-bin/webscr?cmd=_xclick&business=florescu@web.de")
                            )
                            context.startActivity(intent)
                        } catch (_: Exception) {
                        }
                    })
            )
            SectionDivider()
            ListItem(
                headlineContent = { Text("✉️ " + stringResource(R.string.contact_developer)) },
                supportingContent = { Text("florescu@web.de") },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        viewModel.openDeveloperChat { chatId ->
                            onOpenChat(chatId)
                        }
                    }
            )
            SectionDivider()
            ListItem(
                headlineContent = { Text("❓ " + stringResource(R.string.help)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onHelp)
            )
            SectionDivider()
            ListItem(
                headlineContent = { Text("🔒 " + stringResource(R.string.legal_privacy)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLegal("privacy") }
            )
            SectionDivider()
            ListItem(
                headlineContent = { Text("⚠️ " + stringResource(R.string.legal_disclaimer)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLegal("disclaimer") }
            )
            SectionDivider()
            ListItem(
                headlineContent = { Text("📋 " + stringResource(R.string.legal_imprint)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLegal("imprint") }
            )
            SectionDivider()
            ListItem(
                headlineContent = { Text("⚖️ " + stringResource(R.string.legal_licenses)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLegal("licenses") }
            )
            SectionDivider()
            ListItem(
                headlineContent = { Text("📱 " + stringResource(R.string.app_name)) },
                supportingContent = {
                    Text("${BuildConfig.VERSION_NAME} · ${stringResource(R.string.app_description)}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onVersionHistory)
            )
            }
        }
    }

    accountToDelete?.let { account ->
        Dialog(
            onDismissRequest = { accountToDelete = null }
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = stringResource(R.string.delete_account_confirm_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.delete_account_confirm_message),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { accountToDelete = null }) {
                            Text(stringResource(R.string.cancel))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = {
                            viewModel.deleteAccount(account)
                            accountToDelete = null
                        }) {
                            Text(
                                stringResource(R.string.delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }

    accountToRenew?.let { account ->
        Dialog(
            onDismissRequest = { accountToRenew = null }
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = stringResource(R.string.renew_emails_confirm_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.renew_emails_confirm_message),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { accountToRenew = null }) {
                            Text(stringResource(R.string.cancel))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = {
                            viewModel.renewAccountEmails(account)
                            accountToRenew = null
                        }) {
                            Text(stringResource(R.string.renew_emails))
                        }
                    }
                }
            }
        }
    }

    accountForColor?.let { account ->
        AccountColorDialog(
            account = account,
            onDismiss = { accountForColor = null },
            onColorSelected = { color ->
                viewModel.updateAccountColor(account, color)
                accountForColor = null
            }
        )
    }

    if (showTagEditDialog) {
        AlertDialog(
            onDismissRequest = { showTagEditDialog = false },
            title = { Text(if (tagEditIndex >= 0) stringResource(R.string.edit_tag) else stringResource(R.string.add_tag)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = tagEditName,
                        onValueChange = { tagEditName = it },
                        label = { Text(stringResource(R.string.tag_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = tagEditDesc,
                        onValueChange = { tagEditDesc = it },
                        label = { Text(stringResource(R.string.tag_description)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (tagEditName.isNotBlank()) {
                            val newTags = tags.toMutableList()
                            if (tagEditIndex >= 0) {
                                newTags[tagEditIndex] = SettingsUtils.CustomTag(tagEditName.trim(), tagEditDesc.trim())
                            } else {
                                newTags.add(SettingsUtils.CustomTag(tagEditName.trim(), tagEditDesc.trim()))
                            }
                            tags = newTags
                            SettingsUtils.saveCustomTags(context, tags)
                        }
                        showTagEditDialog = false
                    },
                    enabled = tagEditName.isNotBlank()
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showTagEditDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showTagDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showTagDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_tag)) },
            text = { Text(stringResource(R.string.delete_tag_confirm, tags.getOrNull(tagDeleteIndex)?.name ?: "")) },
            confirmButton = {
                TextButton(onClick = {
                    val newTags = tags.toMutableList()
                    if (tagDeleteIndex in newTags.indices) {
                        newTags.removeAt(tagDeleteIndex)
                        tags = newTags
                        SettingsUtils.saveCustomTags(context, tags)
                    }
                    showTagDeleteDialog = false
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showTagDeleteDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showTemplateEditDialog) {
        // Inserts a placeholder token at the cursor position of the field the user focused last
        // (subject or body). The chip click moves focus away from the text field, so the target
        // field is remembered via onFocusEvent instead of read from the current focus.
        fun insertTemplatePlaceholder(placeholder: String) {
            val target = if (templateEditLastFocusedSubject) templateEditSubject else templateEditBody
            val pos = target.selection.start.coerceIn(0, target.text.length)
            val updated = TextFieldValue(
                text = target.text.substring(0, pos) + placeholder + target.text.substring(pos),
                selection = TextRange(pos + placeholder.length)
            )
            if (templateEditLastFocusedSubject) templateEditSubject = updated else templateEditBody = updated
        }
        AlertDialog(
            onDismissRequest = { showTemplateEditDialog = false },
            title = { Text(if (templateEditIndex >= 0) stringResource(R.string.edit_template) else stringResource(R.string.add_template)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = templateEditSubject,
                        onValueChange = { templateEditSubject = it },
                        label = { Text(stringResource(R.string.template_subject)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusEvent { if (it.isFocused) templateEditLastFocusedSubject = true }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = templateEditBody,
                        onValueChange = { templateEditBody = it },
                        label = { Text(stringResource(R.string.template_body)) },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusEvent { if (it.isFocused) templateEditLastFocusedSubject = false }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    // Clickable placeholder chips: tapping one inserts the token at the cursor
                    // position of the last focused field (subject or body). The chips replace the
                    // old static placeholder hint text.
                    TemplatePlaceholderChips(onInsert = { insertTemplatePlaceholder(it) })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (templateEditSubject.text.isNotBlank() || templateEditBody.text.isNotBlank()) {
                            val newTemplates = templates.toMutableList()
                            val t = SettingsUtils.Template(templateEditSubject.text.trim(), templateEditBody.text.trim())
                            if (templateEditIndex >= 0) {
                                newTemplates[templateEditIndex] = t
                            } else {
                                newTemplates.add(t)
                            }
                            templates = newTemplates
                            SettingsUtils.saveTemplates(context, templates)
                        }
                        showTemplateEditDialog = false
                    }
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showTemplateEditDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showTemplateDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showTemplateDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_template)) },
            text = { Text(stringResource(R.string.delete_template_confirm, templates.getOrNull(templateDeleteIndex)?.subject ?: "")) },
            confirmButton = {
                TextButton(onClick = {
                    val newTemplates = templates.toMutableList()
                    if (templateDeleteIndex in newTemplates.indices) {
                        newTemplates.removeAt(templateDeleteIndex)
                        templates = newTemplates
                        SettingsUtils.saveTemplates(context, templates)
                    }
                    showTemplateDeleteDialog = false
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showTemplateDeleteDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showPromptEditDialog) {
        AlertDialog(
            onDismissRequest = { showPromptEditDialog = false },
            title = { Text(if (promptEditIndex >= 0) stringResource(R.string.edit_prompt) else stringResource(R.string.add_prompt)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = promptEditName,
                        onValueChange = { promptEditName = it },
                        label = { Text(stringResource(R.string.prompt_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = promptEditText,
                        onValueChange = { promptEditText = it },
                        label = { Text(stringResource(R.string.prompt_text)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (promptEditName.isNotBlank()) {
                            val newPrompts = assistantPrompts.toMutableList()
                            // If the prompt text is left empty, fall back to the name so the chip
                            // always sends a meaningful question to the AI.
                            val promptText = promptEditText.trim().ifBlank { promptEditName.trim() }
                            if (promptEditIndex >= 0) {
                                newPrompts[promptEditIndex] = SettingsUtils.AssistantPrompt(promptEditName.trim(), promptText)
                            } else {
                                newPrompts.add(SettingsUtils.AssistantPrompt(promptEditName.trim(), promptText))
                            }
                            assistantPrompts = newPrompts
                            SettingsUtils.saveAssistantPrompts(context, assistantPrompts)
                        }
                        showPromptEditDialog = false
                    },
                    enabled = promptEditName.isNotBlank()
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showPromptEditDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showPromptDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showPromptDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_prompt)) },
            text = { Text(stringResource(R.string.delete_prompt_confirm, assistantPrompts.getOrNull(promptDeleteIndex)?.name ?: "")) },
            confirmButton = {
                TextButton(onClick = {
                    val newPrompts = assistantPrompts.toMutableList()
                    if (promptDeleteIndex in newPrompts.indices) {
                        newPrompts.removeAt(promptDeleteIndex)
                        assistantPrompts = newPrompts
                        SettingsUtils.saveAssistantPrompts(context, assistantPrompts)
                    }
                    showPromptDeleteDialog = false
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showPromptDeleteDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showAwayContactsDialog) {
        AutoReplyContactsPickerDialog(
            title = stringResource(R.string.away_auto_reply_pick_contacts),
            contacts = uiState.contacts,
            selected = awayAutoReplyContacts,
            onDismiss = { showAwayContactsDialog = false },
            onConfirm = { selected ->
                awayAutoReplyContacts = selected
                SettingsUtils.setAwayAutoReplyContacts(context, selected)
                showAwayContactsDialog = false
            }
        )
    }

    if (showLocationContactsDialog) {
        AutoReplyContactsPickerDialog(
            title = stringResource(R.string.away_auto_reply_pick_contacts),
            contacts = uiState.contacts,
            selected = autoLocationContacts,
            onDismiss = { showLocationContactsDialog = false },
            onConfirm = { selected ->
                autoLocationContacts = selected
                SettingsUtils.setAutoLocationReplyContacts(context, selected)
                showLocationContactsDialog = false
            }
        )
    }

    if (showWeatherContactsDialog) {
        AutoReplyContactsPickerDialog(
            title = stringResource(R.string.away_auto_reply_pick_contacts),
            contacts = uiState.contacts,
            selected = autoWeatherContacts,
            onDismiss = { showWeatherContactsDialog = false },
            onConfirm = { selected ->
                autoWeatherContacts = selected
                SettingsUtils.setAutoWeatherReplyContacts(context, selected)
                showWeatherContactsDialog = false
            }
        )
    }

    // Signature formatting editor: a rich-text (HTML) editor with a formatting toolbar
    // (bold, italic, underline, colors, lists, ...). The edited copy is only persisted on
    // "Save"; the result is inserted HTML-aware into outgoing mails.
    if (showSignatureEditor) {
        AlertDialog(
            onDismissRequest = { showSignatureEditor = false },
            title = { Text(stringResource(R.string.signature_edit_title)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    com.mailchat.ui.component.RichTextEditor(
                        initialHtml = editedSignature,
                        onHtmlChange = { editedSignature = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = stringResource(R.string.text_signature),
                        spellCheck = false
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        SettingsUtils.setSignature(context, editedSignature)
                        signatureText = editedSignature
                        showSignatureEditor = false
                    }
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignatureEditor = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showAiWarning) {
        Dialog(onDismissRequest = { showAiWarning = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = stringResource(R.string.ai_warning_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.ai_warning_message),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showAiWarning = false }) {
                            Text(stringResource(R.string.cancel))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = {
                            showAiWarning = false
                            aiEnabled = true
                            SettingsUtils.setAiEnabled(context, true)
                        }) {
                            Text(stringResource(R.string.ai_enable_confirm))
                        }
                    }
                }
            }
        }
    }

    if (showOpenAiWarning) {
        Dialog(onDismissRequest = { showOpenAiWarning = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = stringResource(R.string.ai_openai_warning_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.ai_openai_warning_message),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showOpenAiWarning = false }) {
                            Text(stringResource(R.string.cancel))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = {
                            showOpenAiWarning = false
                            SettingsUtils.setAiProvider(context, SettingsUtils.AI_PROVIDER_OPENAI)
                            providerVersion++
                        }) {
                            Text(stringResource(R.string.ai_openai_warning_confirm))
                        }
                    }
                }
            }
        }
    }

    if (showAiLog) {
        var logContent by remember { mutableStateOf(com.mailchat.ai.AppLogger.getLog(context)) }
        var copied by remember { mutableStateOf(false) }
        val scrollState = rememberScrollState()
        LaunchedEffect(logContent) {
            scrollState.scrollTo(scrollState.maxValue)
        }
        Dialog(onDismissRequest = { showAiLog = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.app_log),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .verticalScroll(scrollState)
                    ) {
                        Text(
                            text = logContent,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = {
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Log", logContent))
                            copied = true
                        }) {
                            Text(if (copied) "Copied!" else "Copy")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = {
                            com.mailchat.ai.AppLogger.clear(context)
                            logContent = "(empty)"
                        }) {
                            Text("Clear")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = { showAiLog = false }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                }
            }
        }
    }

    if (showSecureKeyDialog) {
        val targetAccountEmail = keyDialogAccountEmail.ifBlank {
            uiState.accounts.firstOrNull()?.emailAddress ?: ""
        }
        // The user chooses the passphrase protecting the private key (min. 12 characters) so the
        // key can also be exported and used in other OpenPGP-aware mail programs. It is stored
        // Keystore-encrypted for automatic decryption of incoming mail.
        var passphraseInput by remember { mutableStateOf("") }
        var passphraseConfirm by remember { mutableStateOf("") }
        var isGenerating by remember { mutableStateOf(false) }
        var genError by remember { mutableStateOf("") }
        val passphraseTooShort = passphraseInput.isNotEmpty() && passphraseInput.length < 12
        val passphraseMismatch = passphraseConfirm.isNotEmpty() && passphraseConfirm != passphraseInput
        val canGenerate = passphraseInput.length >= 12 && passphraseInput == passphraseConfirm
        AlertDialog(
            onDismissRequest = { if (!isGenerating) showSecureKeyDialog = false },
            title = { Text(stringResource(R.string.secure_generate_key)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.secure_generate_key_for_account, targetAccountEmail),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        stringResource(R.string.secure_key_gen_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = passphraseInput,
                        onValueChange = { passphraseInput = it },
                        label = { Text(stringResource(R.string.secure_key_passphrase)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = passphraseConfirm,
                        onValueChange = { passphraseConfirm = it },
                        label = { Text(stringResource(R.string.password_confirm)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (passphraseTooShort) {
                        Text(
                            stringResource(R.string.secure_key_passphrase_too_short),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFF57C00)
                        )
                    }
                    if (passphraseMismatch) {
                        Text(
                            stringResource(R.string.password_mismatch),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD32F2F)
                        )
                    }
                    if (genError.isNotEmpty()) {
                        Text(
                            genError,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD32F2F)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val accountEmail = targetAccountEmail.ifBlank { "mailchat@local" }
                        isGenerating = true
                        genError = ""
                        MainScope().launch {
                            var failed = false
                            withContext(Dispatchers.IO) {
                                try {
                                    com.mailchat.crypto.OpenPgpKeyService.generateIdentityForAccount(context, accountEmail, passphraseInput)
                                } catch (e: Exception) {
                                    failed = true
                                    genError = e.message ?: "Key generation failed"
                                }
                            }
                            isGenerating = false
                            if (failed) {
                                // keep dialog open so the user sees the error
                            } else {
                                pgpKeyVersion++
                                showSecureKeyDialog = false
                            }
                        }
                    },
                    enabled = !isGenerating && canGenerate
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    } else {
                        Text(stringResource(R.string.secure_generate_key))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!isGenerating) showSecureKeyDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showSecureConnectionDialog) {
        val contactItems = uiState.contacts
            .filter { it.email.isNotBlank() }
            .map { contact ->
                com.mailchat.ui.component.ContactItem(
                    name = contact.name,
                    email = contact.email,
                    photoUri = contact.photoUri
                )
            }
        com.mailchat.ui.component.SecureConnectionDialog(
            ownEmails = uiState.accounts.map { it.emailAddress.lowercase() },
            contacts = contactItems,
            initialTargetEmail = secureConnectionTargetEmail,
            onDismiss = {
                showSecureConnectionDialog = false
                secureConnectionTargetEmail = ""
            },
            onConnected = { },
            onSendKeyByEmail = { recipient, keyData ->
                showSecureConnectionDialog = false
                onComposeEmail(recipient, "MailChat PGP Key", keyData)
            }
        )
    }
}

private val ACCOUNT_COLORS = listOf(
    0xFF128C7E.toInt(),
    0xFFE53935.toInt(),
    0xFF1E88E5.toInt(),
    0xFFFB8C00.toInt(),
    0xFF8E24AA.toInt(),
    0xFF43A047.toInt(),
    0xFF000000.toInt(),
    0xFFFF00FF.toInt(),
    0xFF795548.toInt(),
    0xFF1A237E.toInt(),
    0xFFFFEB3B.toInt(),
    0xFFE91E63.toInt()
)



@Composable
private fun AccountColorDialog(
    account: EmailAccount,
    onDismiss: () -> Unit,
    onColorSelected: (Int) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.account_color),
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ACCOUNT_COLORS.chunked(6).forEach { rowColors ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowColors.forEach { color ->
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color(color))
                                        .clickable { onColorSelected(color) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (account.avatarColor == color) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}

@Composable
private fun LanguageOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(label) },
        trailingContent = {
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(20.dp)
                    .background(
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = androidx.compose.foundation.shape.CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .width(8.dp)
                            .height(8.dp)
                            .background(
                                color = MaterialTheme.colorScheme.onPrimary,
                                shape = androidx.compose.foundation.shape.CircleShape
                            )
                    )
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    )
}

/**
 * Subsection heading inside the auto-reply settings (e.g. "Abwesenheit", "Standort", "Wetter").
 */
@Composable
private fun AutoReplySubsectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
    )
}

/**
 * A settings row showing the selected auto-reply contacts and a button to open the picker.
 */
@Composable
private fun AutoReplyContactsRow(
    contacts: Set<String>,
    onPick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.away_auto_reply_contacts)) },
        supportingContent = {
            Text(
                if (contacts.isEmpty()) {
                    stringResource(R.string.away_auto_reply_contacts_empty)
                } else {
                    contacts.sorted().joinToString(", ")
                }
            )
        },
        trailingContent = {
            TextButton(onClick = onPick) {
                Text(stringResource(R.string.away_auto_reply_pick_contacts))
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * Multi-select dialog for the auto-reply contacts: a search field plus the device
 * contacts as a checkbox list. [selected] holds the currently selected email addresses
 * (lowercase); [onConfirm] receives the new selection.
 */
@Composable
private fun AutoReplyContactsPickerDialog(
    title: String,
    contacts: List<com.mailchat.service.Contact>,
    selected: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit
) {
    // NOTE: must be updated immutably (selectedEmails = selectedEmails + x) so Compose
    // detects the change; mutating a Set in place does NOT trigger recomposition.
    var selectedEmails by remember { mutableStateOf(selected) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredContacts = remember(contacts, searchQuery) {
        if (searchQuery.isBlank()) contacts
        else contacts.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.email.contains(searchQuery, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text(stringResource(R.string.away_auto_reply_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (filteredContacts.isEmpty()) {
                    Text(
                        stringResource(R.string.away_auto_reply_no_contacts),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    filteredContacts.forEach { contact ->
                        val email = contact.email.trim().lowercase()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (email in selectedEmails) selectedEmails = selectedEmails - email
                                    else selectedEmails = selectedEmails + email
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = email in selectedEmails, onCheckedChange = { checked ->
                                if (checked) selectedEmails = selectedEmails + email
                                else selectedEmails = selectedEmails - email
                            })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    contact.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Text(
                                    contact.email,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedEmails) }) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
