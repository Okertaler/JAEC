package com.mailchat.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mailchat.R
import com.mailchat.data.model.Message
import com.mailchat.ui.theme.WhatsAppBubbleIn
import com.mailchat.ui.theme.WhatsAppBubbleOut
import com.mailchat.ui.viewmodel.AssistantReplyDraft
import com.mailchat.ui.viewmodel.AssistantTimeRange
import com.mailchat.ui.viewmodel.AssistantViewModel
import com.mailchat.util.SettingsUtils
import com.mailchat.ui.component.LucideIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatAssistantScreen(
    onBack: () -> Unit,
    onSettings: () -> Unit = {},
    onOpenMessage: (Message) -> Unit = {},
    onDraftReply: (AssistantReplyDraft) -> Unit = {},
    viewModel: AssistantViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val aiEnabled = SettingsUtils.getAiEnabled(context)
    var input by remember { mutableStateOf("") }
    var todoMessage by remember { mutableStateOf<Message?>(null) }
    var accountMenu by remember { mutableStateOf(false) }
    var chatMenu by remember { mutableStateOf(false) }
    var showExcludedAccounts by remember { mutableStateOf(false) }
    var excludedSelection by remember { mutableStateOf(uiState.excludedAccountIds) }
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scopeLabels = mapOf(
        AssistantTimeRange.ALL to stringResource(R.string.assistant_scope_all),
        AssistantTimeRange.LAST_24_HOURS to stringResource(R.string.assistant_scope_24h),
        AssistantTimeRange.LAST_7_DAYS to stringResource(R.string.assistant_scope_7d),
        AssistantTimeRange.LAST_30_DAYS to stringResource(R.string.assistant_scope_30d)
    )
    val allAccountsLabel = stringResource(R.string.assistant_all_accounts)
    val allChatsLabel = stringResource(R.string.assistant_all_chats)
    fun accountLabel(accountId: Long?): String =
        uiState.accounts.firstOrNull { it.id == accountId }?.emailAddress ?: allAccountsLabel
    fun chatLabel(chatId: Long?): String =
        uiState.chats.firstOrNull { it.id == chatId }?.participantName ?: allChatsLabel
    val lastSearchDescription = buildString {
        append(scopeLabels.getValue(uiState.lastSearchScope.timeRange))
        uiState.lastSearchScope.accountId?.let {
            append(" · ").append(accountLabel(it))
        }
        uiState.lastSearchScope.chatId?.let {
            append(" · ").append(chatLabel(it))
        }
    }

    LaunchedEffect(uiState.turns.size, uiState.isProcessing) {
        if (uiState.turns.isEmpty()) return@LaunchedEffect
        // The processing indicator (if any) is the LAST item; otherwise the last turn is.
        // Scrolling to turns.size while not processing is out of bounds and crashes the app
        // (this is what made the second question crash).
        val target = if (uiState.isProcessing) uiState.turns.size else uiState.turns.size - 1
        if (target >= 0) listState.animateScrollToItem(target)
    }
    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }
    LaunchedEffect(uiState.notice) {
        uiState.notice?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearNotice()
        }
    }
    LaunchedEffect(uiState.replyDraft) {
        uiState.replyDraft?.let { draft ->
            onDraftReply(draft)
            viewModel.clearReplyDraft()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.assistant_title), modifier = Modifier.weight(1f))
                        com.mailchat.ui.component.HelpIcon(
                            title = stringResource(R.string.help_assistant_title),
                            text = stringResource(R.string.help_assistant_text)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(LucideIcons.ArrowLeft, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (!aiEnabled) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        LucideIcons.Sparkles,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(stringResource(R.string.assistant_ai_off), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onSettings) {
                        Text(stringResource(R.string.settings))
                    }
                }
                return@Scaffold
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.assistant_scope),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        AssistantTimeRange.ALL,
                        AssistantTimeRange.LAST_24_HOURS,
                        AssistantTimeRange.LAST_7_DAYS,
                        AssistantTimeRange.LAST_30_DAYS
                    ).forEach { range ->
                        FilterChip(
                            selected = uiState.scope.timeRange == range,
                            enabled = !uiState.isProcessing,
                            onClick = { viewModel.setTimeRange(range) },
                            label = { Text(scopeLabels.getValue(range), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        TextButton(onClick = { accountMenu = true }, enabled = !uiState.isProcessing) {
                            Text(accountLabel(uiState.scope.accountId))
                        }
                        DropdownMenu(
                            expanded = accountMenu,
                            onDismissRequest = { accountMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(allAccountsLabel) },
                                onClick = {
                                    viewModel.setAccountFilter(null)
                                    accountMenu = false
                                }
                            )
                            uiState.accounts.forEach { account ->
                                DropdownMenuItem(
                                    text = { Text(account.emailAddress) },
                                    onClick = {
                                        viewModel.setAccountFilter(account.id)
                                        accountMenu = false
                                    }
                                )
                            }
                        }
                    }
                    Box {
                        TextButton(onClick = { chatMenu = true }, enabled = !uiState.isProcessing) {
                            Text(chatLabel(uiState.scope.chatId))
                        }
                        DropdownMenu(
                            expanded = chatMenu,
                            onDismissRequest = { chatMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(allChatsLabel) },
                                onClick = {
                                    viewModel.setChatFilter(null)
                                    chatMenu = false
                                }
                            )
                            uiState.chats
                                .filter {
                                    uiState.scope.accountId == null ||
                                        it.accountId == uiState.scope.accountId
                                }
                                .forEach { chat ->
                                    DropdownMenuItem(
                                        text = { Text(chat.participantName) },
                                        onClick = {
                                            viewModel.setChatFilter(chat.id)
                                            chatMenu = false
                                        }
                                    )
                                }
                        }
                    }
                    TextButton(onClick = {
                        excludedSelection = uiState.excludedAccountIds
                        showExcludedAccounts = true
                    }, enabled = !uiState.isProcessing) {
                        Text(
                            stringResource(
                                R.string.assistant_excluded_accounts,
                                uiState.excludedAccountIds.size
                            )
                        )
                    }
                }
                Text(
                    text = stringResource(
                        if (SettingsUtils.getAiProvider(context) == SettingsUtils.AI_PROVIDER_ON_DEVICE) {
                            R.string.assistant_provider_on_device
                        } else {
                            R.string.assistant_provider_cloud
                        }
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (uiState.hasSearched) {
                    Text(
                        text = stringResource(
                            R.string.assistant_last_search,
                            uiState.lastSearchCount,
                            lastSearchDescription
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (uiState.turns.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            LucideIcons.Sparkles,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        stringResource(R.string.assistant_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.assistant_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    // Suggested questions are user-editable (Settings → "Chat with your data"):
                    // each entry has a short chip NAME and the PROMPT actually sent to the AI.
                    val prompts = SettingsUtils.getAssistantPrompts(context)
                    Column(horizontalAlignment = Alignment.Start) {
                        prompts.forEach { p ->
                            AssistChip(
                                onClick = { viewModel.ask(p.prompt.ifBlank { p.name }); input = "" },
                                label = { Text(p.name, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.turns) { turn ->
                        val bubbleColor = if (turn.isUser) WhatsAppBubbleOut else WhatsAppBubbleIn
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (turn.isUser) Arrangement.End else Arrangement.Start,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            if (!turn.isUser) {
                                // Assistant avatar (sparkle in a green circle), like a contact in WhatsApp.
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        LucideIcons.Sparkles,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 320.dp)
                                    .clip(
                                        if (turn.isUser) {
                                            // User bubble: small corner at bottom-right (tail side).
                                            RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
                                        } else {
                                            // Assistant bubble: small corner at bottom-left.
                                            RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)
                                        }
                                    )
                                    .background(bubbleColor)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Column {
                                    Text(turn.text, style = MaterialTheme.typography.bodyMedium)
                                    if (turn.sources.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = stringResource(R.string.assistant_sources),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        turn.sources.forEach { m ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { onOpenMessage(m) }
                                                    .padding(vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = m.from,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = m.subject.ifBlank { "…" },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                    )
                                                }
                                                Icon(
                                                    imageVector = LucideIcons.ExternalLink,
                                                    contentDescription = stringResource(R.string.assistant_open_source),
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        turn.sources.forEach { actionSource ->
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = stringResource(
                                                    R.string.assistant_actions_for,
                                                    actionSource.from
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(
                                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                AssistChip(
                                                    onClick = { viewModel.createReplyDraft(actionSource) },
                                                    enabled = !uiState.isCreatingReply && !uiState.isDetectingFollowUps && !uiState.isProcessing,
                                                    label = {
                                                        Text(
                                                            stringResource(R.string.assistant_action_reply),
                                                            style = MaterialTheme.typography.labelSmall
                                                        )
                                                    }
                                                )
                                                AssistChip(
                                                    onClick = { todoMessage = actionSource },
                                                    label = {
                                                        Text(
                                                            stringResource(
                                                                if (actionSource.isTodo) {
                                                                    R.string.assistant_action_remove_todo
                                                                } else {
                                                                    R.string.assistant_action_todo
                                                                }
                                                            ),
                                                            style = MaterialTheme.typography.labelSmall
                                                        )
                                                    }
                                                )
                                                AssistChip(
                                                    onClick = { viewModel.detectFollowUps(actionSource) },
                                                    enabled = !uiState.isDetectingFollowUps && !uiState.isCreatingReply && !uiState.isProcessing,
                                                    label = {
                                                        Text(
                                                            stringResource(R.string.assistant_action_followups),
                                                            style = MaterialTheme.typography.labelSmall
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                        if (uiState.isCreatingReply) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    stringResource(R.string.assistant_creating_reply),
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                        if (uiState.isDetectingFollowUps) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    stringResource(R.string.follow_ups_analyzing),
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                        val firstSource = turn.sources.first()
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            AssistChip(
                                                onClick = { viewModel.setChatFilter(firstSource.chatId) },
                                                label = {
                                                    Text(
                                                        stringResource(R.string.assistant_followup_this_chat),
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            )
                                            AssistChip(
                                                onClick = { viewModel.setTimeRange(AssistantTimeRange.ALL) },
                                                label = {
                                                    Text(
                                                        stringResource(R.string.assistant_followup_all_time),
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            )
                                            AssistChip(
                                                onClick = {
                                                    viewModel.ask("Fasse die zuletzt genannten E-Mails zusammen")
                                                },
                                                enabled = !uiState.isProcessing,
                                                label = {
                                                    Text(
                                                        stringResource(R.string.assistant_action_summarize),
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (uiState.isProcessing) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        LucideIcons.Sparkles,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                                        .background(WhatsAppBubbleIn)
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            uiState.statusMessage ?: stringResource(R.string.assistant_thinking),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.assistant_input_hint)) },
                    maxLines = 4
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        viewModel.ask(input)
                        input = ""
                    },
                    enabled = input.isNotBlank() && !uiState.isProcessing
                ) {
                    Icon(LucideIcons.Send, contentDescription = stringResource(R.string.send))
                }
            }
        }
    }

    todoMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { todoMessage = null },
            title = {
                Text(
                    stringResource(
                        if (message.isTodo) {
                            R.string.assistant_remove_todo_title
                        } else {
                            R.string.assistant_mark_todo_title
                        }
                    )
                )
            },
            text = {
                Text("${message.from} · ${message.subject.ifBlank { "…" }}")
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setMessageTodo(message, !message.isTodo)
                    todoMessage = null
                }) {
                    Text(stringResource(R.string.yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { todoMessage = null }) {
                    Text(stringResource(R.string.no))
                }
            }
        )
    }

    if (showExcludedAccounts) {
        AlertDialog(
            onDismissRequest = { showExcludedAccounts = false },
            title = { Text(stringResource(R.string.assistant_excluded_accounts_title)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    uiState.accounts.forEach { account ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = account.id in excludedSelection,
                                onCheckedChange = { checked ->
                                    excludedSelection = if (checked) {
                                        excludedSelection + account.id
                                    } else {
                                        excludedSelection - account.id
                                    }
                                }
                            )
                            Text(
                                text = account.emailAddress,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setExcludedAccountIds(excludedSelection)
                    showExcludedAccounts = false
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExcludedAccounts = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (uiState.followUpSourceId != null && uiState.followUps.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { viewModel.clearFollowUps() },
            title = { Text(stringResource(R.string.assistant_action_followups)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    uiState.followUps.forEach { followUp ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(followUp.text, style = MaterialTheme.typography.bodySmall)
                                val details = buildString {
                                    if (followUp.date.isNotBlank()) append(followUp.date)
                                    if (followUp.time.isNotBlank()) {
                                        if (isNotEmpty()) append(" · ")
                                        append(followUp.time)
                                    }
                                }
                                if (details.isNotEmpty()) {
                                    Text(details, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            IconButton(onClick = { viewModel.createFollowUpReminder(followUp) }) {
                                Icon(
                                    LucideIcons.Calendar,
                                    contentDescription = stringResource(R.string.follow_up_reminder)
                                )
                            }
                            IconButton(onClick = { viewModel.shareFollowUpToTasks(followUp) }) {
                                Icon(
                                    LucideIcons.ListChecks,
                                    contentDescription = stringResource(R.string.follow_up_to_tasks)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.clearFollowUps() }) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }
}
