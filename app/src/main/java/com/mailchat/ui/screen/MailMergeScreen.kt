package com.mailchat.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.clickable
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.ContextCompat
import com.mailchat.R
import com.mailchat.ui.component.AiReplyOptionsDialog
import com.mailchat.ui.component.HelpIcon
import com.mailchat.ui.component.LucideIcons
import com.mailchat.ui.component.RichTextEditor
import com.mailchat.ui.component.RichTextEditorController
import com.mailchat.ui.viewmodel.ChatListViewModel
import com.mailchat.util.AiReplyDraft
import com.mailchat.util.AiReplyFormatter
import com.mailchat.util.AttachmentUtils
import com.mailchat.util.EmailGrouping
import com.mailchat.util.MailMergeUtils
import com.mailchat.util.SettingsUtils
import com.mailchat.util.TemplateMerge
import com.mailchat.util.VoiceRecorder
import java.io.File
import kotlinx.coroutines.launch

/** Composer for sending one personalized email per selected chat or group. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MailMergeScreen(
    chatIds: List<Long>,
    onBack: () -> Unit,
    viewModel: ChatListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val selectedChats = remember(uiState.chats, chatIds) {
        uiState.chats.filter { it.id in chatIds }
    }
    val templates = remember { SettingsUtils.getTemplates(context) }
    var selectedTemplate by remember { mutableStateOf<SettingsUtils.Template?>(null) }
    var showTemplateMenu by remember { mutableStateOf(false) }
    var subject by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var additionalEmails by remember { mutableStateOf("") }
    var additionalEmailError by remember { mutableStateOf("") }
    var contactPickerOpen by remember { mutableStateOf(false) }
    var additionalFieldFocused by remember { mutableStateOf(false) }
    var additionalSuggestionsOpen by remember { mutableStateOf(false) }
    var additionalSuggestionsSuppressed by remember { mutableStateOf(false) }
    val editorController = remember { RichTextEditorController() }
    var pickedFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    val additionalRecipients = remember(additionalEmails) {
        MailMergeUtils.parseAdditionalRecipients(additionalEmails)
    }
    val additionalToken = remember(additionalEmails) {
        additionalEmails.split(Regex("[,;]")).last().trim()
    }
    val additionalSuggestions = remember(additionalEmails, uiState.contacts) {
        if (additionalToken.length < 2) {
            emptyList()
        } else {
            uiState.contacts
                .filter { contact ->
                    contact.email.isNotBlank() &&
                        (contact.email.contains(additionalToken, ignoreCase = true) ||
                            contact.name.contains(additionalToken, ignoreCase = true))
                }
                .distinctBy { it.email.lowercase() }
                .take(5)
        }
    }
    val showAdditionalSuggestions = additionalFieldFocused && additionalSuggestionsOpen &&
        !additionalSuggestionsSuppressed && additionalSuggestions.isNotEmpty()

    LaunchedEffect(Unit) {
        viewModel.loadContacts()
    }

    val scope = rememberCoroutineScope()
    var aiBusy by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf("") }
    var showAiToneDialog by remember { mutableStateOf(false) }
    var aiReplyDraft by remember { mutableStateOf<AiReplyDraft?>(null) }
    var grammarText by remember { mutableStateOf("") }
    var showGrammarDialog by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableLongStateOf(0L) }

    val recordPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun showAiError(error: Exception) {
        aiError = if (error is IllegalStateException) {
            context.getString(R.string.assistant_model_missing)
        } else {
            error.message ?: context.getString(R.string.assistant_model_missing)
        }
    }

    fun runMailMergeAi(
        emptyMessage: String? = null,
        action: suspend (String) -> String,
        onResult: (String) -> Unit
    ) {
        if (aiBusy) return
        val draft = body
        if (draft.isBlank()) {
            aiError = emptyMessage ?: context.getString(R.string.ai_grammar_empty)
            return
        }
        if (!SettingsUtils.getAiEnabled(context)) {
            aiError = context.getString(R.string.assistant_ai_off)
            return
        }
        aiBusy = true
        aiError = ""
        scope.launch {
            try {
                com.mailchat.util.AiEngine.configureAndInitialize(context)
                if (!com.mailchat.ai.GeminiService.isEngineReady()) {
                    throw IllegalStateException("No model")
                }
                val result = action(draft)
                if (result.isBlank()) {
                    aiError = context.getString(R.string.assistant_model_missing)
                } else {
                    onResult(result)
                }
            } catch (e: Exception) {
                showAiError(e)
            } finally {
                aiBusy = false
            }
        }
    }

    fun requestAiReply(tone: String, length: String, address: String) {
        showAiToneDialog = false
        runMailMergeAi(
            action = { draft ->
                com.mailchat.ai.GeminiService.suggestReply(
                    context = "",
                    previousWords = emptyList(),
                    language = SettingsUtils.getTranslationLanguage(context),
                    subject = subject,
                    senderName = "",
                    recipientName = selectedChats.joinToString(", ") { it.participantName },
                    draftText = draft,
                    tone = tone,
                    length = length,
                    address = address
                )
            },
            onResult = { result ->
                val parsed = AiReplyFormatter.parse(result, subject)
                aiReplyDraft = AiReplyDraft(parsed.subject, parsed.body)
            }
        )
    }

    fun requestGrammar() {
        runMailMergeAi(
            action = { draft -> com.mailchat.ai.GeminiService.correctGrammar(draft) },
            onResult = { result ->
                grammarText = result
                showGrammarDialog = true
            }
        )
    }

    fun requestSubject() {
        runMailMergeAi(
            emptyMessage = context.getString(R.string.ai_suggest_subject_empty_body),
            action = { draft ->
                com.mailchat.ai.GeminiService.suggestSubject(
                    draft,
                    SettingsUtils.getTranslationLanguage(context)
                )
            },
            onResult = { result -> subject = result }
        )
    }

    fun startRecording() {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            if (VoiceRecorder.start(context) != null) {
                recordingSeconds = 0L
                isRecording = true
            }
        } else {
            recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun stopRecording() {
        if (!isRecording) return
        val file = VoiceRecorder.stop()
        isRecording = false
        if (file != null) pickedFiles = pickedFiles + file
    }

    LaunchedEffect(isRecording) {
        if (!isRecording) {
            recordingSeconds = 0L
            return@LaunchedEffect
        }
        while (isRecording) {
            kotlinx.coroutines.delay(1000)
            recordingSeconds++
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { picked ->
            try {
                val name = picked.lastPathSegment?.substringAfterLast('/')
                    ?.ifBlank { "attachment" } ?: "attachment"
                val file = File(context.cacheDir, name)
                context.contentResolver.openInputStream(picked)?.use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
                if (file.exists()) {
                    pickedFiles = pickedFiles + AttachmentUtils.ensureSharedExtension(
                        file,
                        context.contentResolver.getType(picked)
                    )
                }
            } catch (_: Exception) {
            }
        }
    }

    fun addAdditionalRecipient(email: String, replaceLastToken: Boolean = false) {
        val clean = email.trim()
        if (clean.isBlank()) return
        val existing = MailMergeUtils.parseAdditionalRecipients(additionalEmails)
        if (existing.any { it.equals(clean, ignoreCase = true) }) {
            additionalEmailError = ""
            additionalSuggestionsOpen = false
            additionalSuggestionsSuppressed = true
            return
        }
        val lastSeparator = additionalEmails.indexOfLast { it == ',' || it == ';' }
        val currentToken = additionalToken
        val shouldReplace = replaceLastToken || currentToken.isBlank() || !currentToken.contains("@")
        val prefix = when {
            shouldReplace && lastSeparator >= 0 -> additionalEmails.substring(0, lastSeparator + 1)
            shouldReplace -> ""
            else -> additionalEmails
        }
        val separator = when {
            prefix.isBlank() -> ""
            prefix.trimEnd().endsWith(",") || prefix.trimEnd().endsWith(";") ->
                if (prefix.endsWith(" ")) "" else " "
            else -> ", "
        }
        additionalEmails = prefix + separator + clean
        additionalEmailError = ""
        additionalSuggestionsOpen = false
        additionalSuggestionsSuppressed = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.mail_merge)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        enabled = !uiState.isMailMergeSending
                    ) {
                        Icon(LucideIcons.ArrowLeft, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    HelpIcon(
                        title = stringResource(R.string.help_mail_merge_title),
                        text = stringResource(R.string.help_mail_merge_text)
                    )
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.mail_merge_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = stringResource(R.string.mail_merge_selected_chats),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
            )
            if (selectedChats.isEmpty()) {
                Text(
                    text = stringResource(R.string.mail_merge_no_chats),
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                selectedChats.forEach { chat ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (EmailGrouping.isGroupKey(chat.participantEmail)) {
                                LucideIcons.Users
                            } else {
                                LucideIcons.Mail
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(text = chat.participantName, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = chat.participantEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Box {
                OutlinedTextField(
                    value = additionalEmails,
                    onValueChange = {
                        additionalEmails = it
                        additionalEmailError = ""
                        additionalSuggestionsSuppressed = false
                        additionalSuggestionsOpen = true
                    },
                    label = { Text(stringResource(R.string.mail_merge_additional_recipients)) },
                    placeholder = { Text(stringResource(R.string.mail_merge_additional_recipients_hint)) },
                    singleLine = false,
                    maxLines = 3,
                    isError = additionalEmailError.isNotBlank(),
                    supportingText = {
                        if (additionalEmailError.isNotBlank()) {
                            Text(additionalEmailError, color = MaterialTheme.colorScheme.error)
                        } else {
                            Text(
                                stringResource(R.string.mail_merge_additional_recipients_help),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    trailingIcon = {
                        IconButton(onClick = {
                            additionalSuggestionsOpen = false
                            contactPickerOpen = true
                        }) {
                            Icon(
                                imageVector = LucideIcons.User,
                                contentDescription = stringResource(R.string.select_contact),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focusState ->
                            additionalFieldFocused = focusState.isFocused
                            if (focusState.isFocused) {
                                additionalSuggestionsOpen = true
                                additionalSuggestionsSuppressed = false
                            } else {
                                additionalSuggestionsOpen = false
                            }
                        }
                )
                if (showAdditionalSuggestions) {
                    DropdownMenu(
                        expanded = showAdditionalSuggestions,
                        onDismissRequest = { additionalSuggestionsOpen = false }
                    ) {
                        additionalSuggestions.forEach { contact ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = contact.name.ifBlank { contact.email },
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = contact.email,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                onClick = {
                                    addAdditionalRecipient(contact.email, replaceLastToken = true)
                                }
                            )
                        }
                    }
                }
            }
            if (contactPickerOpen) {
                com.mailchat.ui.component.ContactPickerDialog(
                    contacts = uiState.contacts.filter { it.email.isNotBlank() },
                    onSelect = { contact ->
                        addAdditionalRecipient(contact.email)
                        contactPickerOpen = false
                    },
                    onDismiss = { contactPickerOpen = false }
                )
            }

            Box {
                TextButton(onClick = { showTemplateMenu = true }) {
                    Text(
                        text = selectedTemplate?.subject?.ifBlank { null }
                            ?: stringResource(R.string.mail_merge_templates)
                    )
                }
                DropdownMenu(
                    expanded = showTemplateMenu,
                    onDismissRequest = { showTemplateMenu = false }
                ) {
                    if (templates.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.mail_merge_no_templates)) },
                            onClick = { showTemplateMenu = false },
                            enabled = false
                        )
                    } else {
                        templates.forEach { template ->
                            DropdownMenuItem(
                                text = {
                                    Text(template.subject.ifBlank { template.body.take(60) })
                                },
                                onClick = {
                                    selectedTemplate = template
                                    subject = template.subject
                                    body = template.body
                                    showTemplateMenu = false
                                }
                            )
                        }
                    }
                }
            }
            Text(
                text = stringResource(R.string.mail_merge_template_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            MailMergePlaceholderSection(
                onInsert = { key -> editorController.exec("insertText", key) }
            )

            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text(stringResource(R.string.compose_subject)) },
                singleLine = true,
                trailingIcon = {
                    if (aiBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        IconButton(onClick = { requestSubject() }) {
                            Icon(
                                imageVector = LucideIcons.Sparkles,
                                contentDescription = stringResource(R.string.ai_suggest_subject),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            RichTextEditor(
                initialHtml = body,
                onHtmlChange = { body = it },
                controller = editorController,
                modifier = Modifier.fillMaxWidth(),
                placeholder = stringResource(R.string.compose_body),
                showToolbar = true,
                toolbarLeadingContent = {
                    IconButton(
                        onClick = { showAiToneDialog = true },
                        enabled = !aiBusy
                    ) {
                        Icon(
                            imageVector = LucideIcons.Sparkles,
                            contentDescription = stringResource(R.string.ai_reply),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { requestGrammar() },
                        enabled = !aiBusy
                    ) {
                        Icon(
                            imageVector = LucideIcons.PenLine,
                            contentDescription = stringResource(R.string.ai_grammar)
                        )
                    }
                    IconButton(onClick = {
                        if (isRecording) stopRecording() else startRecording()
                    }) {
                        Icon(
                            imageVector = if (isRecording) LucideIcons.Square else LucideIcons.Mic,
                            contentDescription = stringResource(
                                if (isRecording) R.string.stop_recording else R.string.voice_record
                            ),
                            tint = if (isRecording) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            )
            if (isRecording) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = LucideIcons.Square,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.voice_recording) + " " + recordingSeconds + "s",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = { stopRecording() }) {
                        Text(stringResource(R.string.stop_recording))
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { filePicker.launch(arrayOf("*/*")) }) {
                    Icon(
                        LucideIcons.Paperclip,
                        contentDescription = stringResource(R.string.attachment),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = stringResource(R.string.compose_add_attachment),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            pickedFiles.forEach { file ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(LucideIcons.Paperclip, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { pickedFiles = pickedFiles - file }) {
                        Icon(LucideIcons.X, contentDescription = stringResource(R.string.remove))
                    }
                }
            }

            if (aiBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (aiError.isNotBlank()) {
                Text(
                    text = aiError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            uiState.mailMergeProgress?.let { progress ->
                Text(
                    text = if (uiState.isMailMergeSending) {
                        stringResource(
                            R.string.mail_merge_sending,
                            progress.completed,
                            progress.total
                        )
                    } else {
                        "${progress.completed}/${progress.total}"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                LinearProgressIndicator(
                    progress = {
                        if (progress.total == 0) 0f else progress.completed.toFloat() / progress.total
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            (uiState.mailMergeError ?: uiState.newEmailError)?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    if (body.isBlank()) return@Button
                    val invalidRecipient = additionalEmails.split(",", ";")
                        .map { it.trim() }
                        .firstOrNull {
                            it.isNotBlank() &&
                                !android.util.Patterns.EMAIL_ADDRESS.matcher(it).matches()
                        }
                    if (invalidRecipient != null) {
                        additionalEmailError = context.getString(
                            R.string.mail_merge_invalid_recipient,
                            invalidRecipient
                        )
                        return@Button
                    }
                    if (selectedChats.isEmpty() && additionalRecipients.isEmpty()) return@Button
                    additionalEmailError = ""
                    viewModel.sendMailMerge(
                        chatIds = selectedChats.map { it.id },
                        subject = subject,
                        body = body,
                        attachments = pickedFiles,
                        additionalRecipients = additionalRecipients,
                        onComplete = { count, error ->
                            if (error == null) {
                                android.widget.Toast.makeText(
                                    context,
                                    context.getString(R.string.mail_merge_success, count),
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                                onBack()
                            }
                        }
                    )
                },
                enabled = !uiState.isMailMergeSending && body.isNotBlank() &&
                    (selectedChats.isNotEmpty() || additionalRecipients.isNotEmpty()),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (uiState.isMailMergeSending) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                } else {
                    Icon(LucideIcons.Send, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(stringResource(R.string.mail_merge_send))
            }
        }
    }

    if (showAiToneDialog) {
        AiReplyOptionsDialog(
            onDismiss = { showAiToneDialog = false },
            onConfirm = { length, tone, address -> requestAiReply(tone, length, address) }
        )
    }

    aiReplyDraft?.let { draft ->
        AlertDialog(
            onDismissRequest = { aiReplyDraft = null },
            title = { Text(stringResource(R.string.ai_reply_preview_title)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(text = draft.body, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    subject = draft.subject
                    body = draft.body
                    aiReplyDraft = null
                }) {
                    Text(stringResource(R.string.ai_reply_accept))
                }
            },
            dismissButton = {
                TextButton(onClick = { aiReplyDraft = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showGrammarDialog) {
        AlertDialog(
            onDismissRequest = { showGrammarDialog = false },
            title = { Text(stringResource(R.string.ai_grammar)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(text = grammarText, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    body = grammarText
                    grammarText = ""
                    showGrammarDialog = false
                }) {
                    Text(stringResource(R.string.ai_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    grammarText = ""
                    showGrammarDialog = false
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    uiState.encryptionErrorDialog?.let {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.encryption_error_title)) },
            text = { Text(stringResource(R.string.encryption_error_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.dismissEncryptionErrorDialog()
                    viewModel.retryMailMergeUnencrypted()
                }) {
                    Text(stringResource(R.string.yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelMailMerge() }) {
                    Text(stringResource(R.string.no))
                }
            }
        )
    }
}

/** Shows all mail-merge placeholders; tapping one inserts the exact token at the editor cursor. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MailMergePlaceholderSection(onInsert: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.mail_merge_placeholders),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.mail_merge_placeholders_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TemplateMerge.placeholderKeys().forEach { key ->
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
}
