package com.mailchat.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.mailchat.util.stripHtml
import com.mailchat.util.normalizeWhitespace
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.filter
import kotlin.math.abs
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.mailchat.R
import com.mailchat.data.model.Attachment
import com.mailchat.data.model.Message
import com.mailchat.data.model.PollVote
import com.mailchat.ui.component.AiReplyOptionsDialog
import com.mailchat.ui.component.PollAppearanceEditor
import com.mailchat.ui.component.PollAppearanceTheme
import com.mailchat.ui.component.ChatBubble
import com.mailchat.ui.component.ZoomableImage
import com.mailchat.ui.component.AccountAvatar
import com.mailchat.ui.component.PieRingBorder
import com.mailchat.ui.component.GroupAvatar
import com.mailchat.ui.component.SpinningRefreshButton
import com.mailchat.ui.component.SpellCheckEditText
import com.mailchat.util.SpellCheckEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.mailchat.ui.viewmodel.ChatDetailViewModel
import com.mailchat.util.AppointmentFormat
import com.mailchat.util.ChecklistFormat
import com.mailchat.util.DateUtils
import com.mailchat.util.EmailGrouping
import com.mailchat.util.ImageScale
import com.mailchat.util.PollFormat
import com.mailchat.util.PollAppearance
import com.mailchat.util.SettingsUtils
import com.mailchat.util.VoiceRecorder
import com.mailchat.util.cleanInvisible
import com.mailchat.util.sanitizeFileName
import java.io.File
import com.mailchat.ui.component.LucideIcons
import com.mailchat.ui.component.resolveSignatureStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    chatId: Long,
    onBack: () -> Unit,
    onToggleSplit: (() -> Unit)? = null,
    splitActive: Boolean = false,
    viewModel: ChatDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Ratings (one per rater, e.g. in group chats), keyed by the rated message's Message-ID.
    val ratingsByMessage by viewModel.ratingsByMessage.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val aiEnabled = SettingsUtils.getAiEnabled(context)
    var selectedMessage by remember { mutableStateOf<Message?>(null) }
    var returnToMessageId by remember { mutableStateOf<Long?>(null) }
    var highlightedMessageId by remember { mutableStateOf<Long?>(null) }
    var messageToDelete by remember { mutableStateOf<Message?>(null) }
    var messageMenuFor by remember { mutableStateOf<Message?>(null) }
    // Message whose details (tags + authentication) are shown in a dialog.
    var detailsMessage by remember { mutableStateOf<Message?>(null) }
    // Message whose newsletter unsubscribe dialog is shown (opened by tapping the green
    // "Newsletter" tag in the chat).
    var unsubMessage by remember { mutableStateOf<Message?>(null) }
    // Message pending a smiley rating (one of EmailRating.ALL). Shown in a dialog with the smileys.
    var ratingMessage by remember { mutableStateOf<Message?>(null) }
    var customTagMessage by remember { mutableStateOf<Message?>(null) }
    var replyToneMessage by remember { mutableStateOf<Message?>(null) }
    var translatedMessage by remember { mutableStateOf<Message?>(null) }
    var showComposeAiTone by remember { mutableStateOf(false) }
    var showGrammarDialog by remember { mutableStateOf(false) }
    // Translation dialog for the text currently being composed (AI menu → "KI-Übersetzen").
    var showComposeTranslateDialog by remember { mutableStateOf(false) }
    // Multiple appointments detected in the compose text: picker shown before the
    // "send as appointment / add to calendar" choice (null = none).
    var composeApptChoices by remember { mutableStateOf<List<com.mailchat.ai.GeminiService.Appointment>?>(null) }
    var showPollEditor by remember { mutableStateOf(false) }
    var pollEditorListMode by remember { mutableStateOf(false) }
    var showAppointmentEditor by remember { mutableStateOf(false) }
    // When set (an AI-detected appointment), the appointment editor is pre-filled with it.
    var appointmentEditorInitial by remember { mutableStateOf<AppointmentInitial?>(null) }
    // Forwarding a poll/appointment ("Abfrage/Umfrage weiterleiten"): pre-fill for the editors
    // and the results-so-far section embedded in the forwarded poll/appointment body.
    // Pre-fill for the poll editor when forwarding a regular poll (null = normal creation).
    var forwardPollInitial by remember { mutableStateOf<com.mailchat.data.model.Poll?>(null) }
    // Results-so-far section embedded in the forwarded poll/appointment body (null = none).
    var forwardResultsText by remember { mutableStateOf<String?>(null) }
    // Attachments reused by the recycle action as editor templates (never as old answers).
    var editorAttachments by remember { mutableStateOf<List<File>>(emptyList()) }
    // An AI appointment was detected: (appointment, subject) pending the user's choice
    // ("send as appointment poll" vs. "add to my calendar"). Null = none.
    var pendingApptAction by remember { mutableStateOf<Pair<com.mailchat.ai.GeminiService.Appointment, String>?>(null) }
    // When starting an appointment poll from an AI-detected appointment, the user first picks the
    // recipient/group (chat). Null = use the current chat.
    var apptTargetChat by remember { mutableStateOf<com.mailchat.data.model.Chat?>(null) }
    // When forwarding a regular poll, the recipient/group picked in the picker (null = current chat).
    var pollTargetChat by remember { mutableStateOf<com.mailchat.data.model.Chat?>(null) }
    var showApptChatPicker by remember { mutableStateOf(false) }
    var apptPickerChats by remember { mutableStateOf<List<com.mailchat.data.model.Chat>>(emptyList()) }
    var apptPickerQuery by remember { mutableStateOf("") }
    // Load the chat list for the recipient/group picker when the dialog opens.
    LaunchedEffect(showApptChatPicker) {
        if (showApptChatPicker) {
            apptPickerQuery = ""
            apptPickerChats = viewModel.chatsForPicker()
        }
    }
    var showMembersDialog by remember { mutableStateOf(false) }
    var showSizeWarning by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    // Focus target for the in-chat search field: tapping the magnifying glass gives the field
    // cursor focus AND raises the soft keyboard (see the LaunchedEffect(showSearch) below — a
    // focused field does not always raise the keyboard on its own, so it is shown explicitly).
    val searchFocusRequester = remember { FocusRequester() }
    val searchKeyboardController = LocalSoftwareKeyboardController.current
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableLongStateOf(0L) }
    var showEmailAttachDialog by remember { mutableStateOf(false) }
    var selectedEmailIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var forwardMessage by remember { mutableStateOf<Message?>(null) }
    var archiveFile by remember { mutableStateOf<java.io.File?>(null) }
    val openAttachmentSmart: (Attachment) -> Unit = { att ->
        if ((att.fileName.endsWith(".zip", ignoreCase = true) || att.mimeType.contains("zip")) && java.io.File(att.uri).exists()) {
            archiveFile = java.io.File(att.uri)
        } else {
            com.mailchat.util.AttachmentUtils.openAttachment(context, att)
        }
    }
    // Full-screen (zoomable) image viewer for images tapped in the chat.
    var fullScreenImage by remember { mutableStateOf<java.io.File?>(null) }
    val openImageFullScreen: (Attachment) -> Unit = { att ->
        if (att.fileName.endsWith(".pdf", ignoreCase = true) ||
            att.mimeType.equals("application/pdf", ignoreCase = true)
        ) {
            openAttachmentSmart(att)
        } else {
            val file = com.mailchat.util.AttachmentUtils.resolveFile(context, att)
            if (file == null) {
                android.widget.Toast.makeText(
                    context,
                    context.getString(com.mailchat.R.string.attachment_not_found),
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            } else {
                fullScreenImage = file
            }
        }
    }
    // The compose area (bottom bar) is hidden for no-reply chats — either the manual
    // "Antwort-Verbot" flag or a no-reply sender address — and for chats that contain an
    // incoming phishing email ("blocked" contact): replies and attachments are not possible there.
    val isNoReply = uiState.chat?.let { EmailGrouping.isNoReply(it) } ?: false
    val hasPhishing = uiState.messages.any { it.isIncoming && it.spamCategory == "phishing" }
    // Non-null only when the current contact key is explicitly verified. Bubbles use this to
    // upgrade an already valid signature from UNVERIFIED/VERIFIED to TRUSTED, but never for
    // messages created before the current key existed.
    val verifiedPeersVersion = com.mailchat.crypto.OpenPgpKeyService.verifiedPeersVersion
    val verifiedContactKeyCreated = remember(uiState.chat?.participantEmail, verifiedPeersVersion) {
        com.mailchat.crypto.OpenPgpKeyService.verifiedPeerKeyCreationTime(
            context, uiState.chat?.participantEmail ?: ""
        )
    }

    var selectedSubject by remember { mutableStateOf("") }
    var showSubjectDropdown by remember { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }
    // "Wo bist Du?" confirmation dialog (hint + Senden/Abbrechen) before the location request
    // is sent.
    var showWhereAreYouConfirm by remember { mutableStateOf(false) }
    var showCompressDialog by remember { mutableStateOf(false) }
    // Drawing (Zeichnung/Bild): a full-screen finger-drawing canvas; the result is attached.
    var showDrawingScreen by remember { mutableStateOf(false) }
    // The image handed over from the full-screen image viewer for editing (the visible area,
    // cropped); null when the drawing is opened from the plus menu.
    var drawingInitialImage by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var drawingInitialName by remember { mutableStateOf<String?>(null) }
    // Sticky note (Notizzettel): a local note written in the chat, never sent as an email.
    var showStickyNoteDialog by remember { mutableStateOf(false) }
    var stickyNoteText by remember { mutableStateOf("") }
    // The selected color for the note (one of StickyNoteColors keys).
    var stickyNoteColor by remember { mutableStateOf(com.mailchat.util.StickyNoteColors.YELLOW) }
    // Non-null when the dialog edits an existing note (opened by clicking the note in the chat).
    var editingStickyNote by remember { mutableStateOf<Message?>(null) }
    // Non-empty when the note should be pinned under EACH of these selected messages
    // (opened from the "Bearbeiten" menu with a selection).
    var stickyNoteTargetMessages by remember { mutableStateOf<List<Message>>(emptyList()) }
    var messageSelectionMode by remember { mutableStateOf(false) }
    var selectedMessageIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showMessageEditSheet by remember { mutableStateOf(false) }
    var showSpamCategoryDialog by remember { mutableStateOf(false) }
    // True when the spam category dialog was opened from the header button and therefore applies
    // to the whole conversation (all incoming messages), not just the selected messages.
    var spamDialogWholeChat by remember { mutableStateOf(false) }
    // Set when the spam category dialog was opened from the "full email" detail view; the dialog
    // then applies to that single message (and, for phishing/ham, to the whole sender).
    var spamDialogSingleMessage by remember { mutableStateOf<Message?>(null) }

    // Shared entry point for forwarding a poll/appointment from the selection menu and from
    // the full email detail view. The destination picker and editor are the same in both flows.
    val startForwardPoll: (Message) -> Unit = { msg ->
        showMessageEditSheet = false
        editorAttachments = emptyList()
        scope.launch {
            val data = viewModel.resolveForwardPoll(msg)
            if (data != null) {
                // The detail view is replaced by the destination picker/editor. Keeping it open
                // would also leave the full compose overlay in a misleading state.
                selectedMessage = null
                forwardResultsText = data.resultsText
                if (data.poll.appointmentMode) {
                    appointmentEditorInitial = AppointmentInitial(
                        title = data.poll.title,
                        question = data.poll.question,
                        startDate = data.poll.startDate,
                        startTime = data.poll.startTime,
                        endDate = data.poll.endDate,
                        endTime = data.poll.endTime,
                        allDay = data.poll.allDay,
                        location = data.poll.location,
                        appearance = PollAppearance.fromJson(data.poll.appearance),
                        image = editorAttachments.firstOrNull { file ->
                            file.extension.lowercase() in setOf("jpg", "jpeg", "png", "gif", "webp")
                        }
                    )
                    apptTargetChat = null
                    showApptChatPicker = true
                } else {
                    forwardPollInitial = data.poll
                    pollEditorListMode = data.poll.groupId.startsWith(ChecklistFormat.GROUP_PREFIX)
                    pollTargetChat = null
                    showApptChatPicker = true
                }
            }
        }
    }

    /** Reuses a message as a template, deliberately excluding votes, results and answer comments. */
    val startRecycle: (Message) -> Unit = { msg ->
        showMessageEditSheet = false
        selectedMessage = null
        forwardPollInitial = null
        appointmentEditorInitial = null
        forwardResultsText = null
        scope.launch {
            if (msg.isPollAnswer) return@launch
            val attachments = uiState.attachmentsByMessage[msg.id].orEmpty()
                .mapNotNull { com.mailchat.util.AttachmentUtils.resolveFile(context, it) }
            if (msg.pollId.isNotBlank() && !msg.isPollAnswer) {
                val data = viewModel.resolveForwardPoll(msg, includeResults = false)
                if (data != null) {
                    editorAttachments = if (data.poll.appointmentMode) {
                        attachments.filterNot { it.extension.equals("ics", ignoreCase = true) }
                    } else {
                        attachments
                    }
                    forwardResultsText = null
                    if (data.poll.appointmentMode) {
                        appointmentEditorInitial = AppointmentInitial(
                            title = data.poll.title,
                            question = data.poll.question,
                            startDate = data.poll.startDate,
                            startTime = data.poll.startTime,
                            endDate = data.poll.endDate,
                            endTime = data.poll.endTime,
                            allDay = data.poll.allDay,
                            location = data.poll.location,
                            appearance = PollAppearance.fromJson(data.poll.appearance),
                            image = attachments.firstOrNull { file ->
                                file.extension.lowercase() in setOf("jpg", "jpeg", "png", "gif", "webp")
                            }
                        )
                        apptTargetChat = null
                        showApptChatPicker = true
                    } else {
                        forwardPollInitial = data.poll
                        pollEditorListMode = data.poll.groupId.startsWith(ChecklistFormat.GROUP_PREFIX)
                        pollTargetChat = null
                        showApptChatPicker = true
                    }
                    return@launch
                }
            }
            // Never turn an unresolved poll/answer into a regular email with old answers.
            if (msg.pollId.isNotBlank()) return@launch
            // Ordinary email: reuse content and addressing, but not reply/answer metadata.
            editorAttachments = emptyList()
            forwardPollInitial = null
            appointmentEditorInitial = null
            forwardResultsText = null
            selectedSubject = msg.subject
            viewModel.recycleEmail(msg, attachments)
        }
    }

    val chatSubjects = remember(uiState.messages) {
        val subjects = uiState.messages.map { it.subject }.filter { it.isNotBlank() }.toSet()
        (listOf("MailChat für Dich", "Sprachnachricht für Dich") + subjects.toList()).distinct()
    }
    val maxEmailSizeBytes = remember {
        SettingsUtils.getMaxEmailSizeMb(context) * 1024L * 1024L
    }
    val lazyListState = rememberLazyListState()
    var previousMessageCount by remember { mutableStateOf(0) }
    var previousChatId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(uiState.draftSubject) {
        uiState.draftSubject?.let { draft ->
            if (selectedSubject.isBlank()) selectedSubject = draft
        }
    }

    // KI-Betreff: when the AI suggests a subject, fill the subject field and clear the suggestion.
    LaunchedEffect(uiState.aiSuggestedSubject) {
        if (uiState.aiSuggestedSubject.isNotBlank()) {
            selectedSubject = uiState.aiSuggestedSubject
            viewModel.onSubjectChange(uiState.aiSuggestedSubject)
            viewModel.clearSuggestedSubject()
        }
    }

    // Stopped delayed send: move the subject back into the subject field so the message can be
    // edited and sent again (the body is restored directly into composeText by the ViewModel).
    LaunchedEffect(uiState.restoredSubject) {
        uiState.restoredSubject?.let { subject ->
            selectedSubject = subject
            viewModel.onSubjectChange(subject)
            viewModel.clearRestoredSubject()
        }
    }

    val recordPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            // permission denied, do nothing
        }
    }

    // Requests the location permission (for "Mein Standort" / "Wo bist Du?"). The background
    // location permission is requested together with the foreground one — it is needed for the
    // "Wo bist Du?" auto-reply to read a fresh location fix while the phone is locked (the app
    // is in the background). On Android 12+ the system shows a combined prompt ("Allow all the
    // time" grants both).
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            while (isRecording) {
                kotlinx.coroutines.delay(1000)
                recordingSeconds += 1
            }
        } else {
            recordingSeconds = 0
        }
    }

    val chatMessagesSortAscending = SettingsUtils.isChatMessagesSortAscending(context)
    val chatAppearanceVersion = SettingsUtils.chatAppearanceVersion.value
    val orderedMessages = remember(uiState.messages, chatMessagesSortAscending, chatAppearanceVersion) {
        if (chatMessagesSortAscending) uiState.messages.sortedBy { it.timestamp }
        else uiState.messages.sortedByDescending { it.timestamp }
    }

    val chatBackgroundImageUri = SettingsUtils.getChatBackgroundImageUri(context)

    // Auto-open a specific message in full view (e.g. from the home-screen widget when
    // configured to open the email detail). We observe BOTH the pending id and the message
    // list: the list may still be loading when the id arrives (cold start), and the id may
    // arrive while this chat is already open (widget tap). The pending id is only cleared
    // once the message has actually been found, so a premature clear can't lose the request.
    LaunchedEffect(Unit) {
        snapshotFlow {
            com.mailchat.ui.navigation.PendingMessageStore.messageId to uiState.messages
        }
            .filter { (pendingId, _) -> pendingId != null }
            .collect { (pendingId, messages) ->
                val message = messages.firstOrNull { it.id == pendingId }
                if (message != null) {
                    com.mailchat.ui.navigation.PendingMessageStore.messageId = null
                    if (message.isPollAnswer) {
                        // A poll/termin answer is just the vehicle for the vote: redirect to the
                        // ORIGINAL poll/appointment message (which shows the live result) instead of
                        // the raw answer. Fall back to the answer card when the original can't be
                        // found (e.g. deleted or in an unreachable chat).
                        val original = viewModel.resolveOriginalPollMessage(message)
                        selectedMessage = original ?: message
                    } else {
                        selectedMessage = message
                    }
                }
            }
    }



    val filteredMessageGroups = remember(orderedMessages, searchQuery, uiState.pendingSends) {
        // Collapse exact duplicates first, then apply the existing poll/result visibility rules.
        // Pending sends stay separate so their countdown cannot be hidden by duplicate grouping.
        var visibleGroups = com.mailchat.util.groupDuplicateMessages(
            orderedMessages,
            pendingMessageIds = uiState.pendingSends.keys
        )
        visibleGroups = visibleGroups.filter { group ->
            val msg = group.message
            !msg.isPollAnswer &&
                PollFormat.parseResultMarker(msg.bodyFull.ifBlank { msg.body }) == null &&
                PollFormat.parseInterimResultMarker(msg.bodyFull.ifBlank { msg.body }) == null &&
                AppointmentFormat.parseApptResultMarker(msg.bodyFull.ifBlank { msg.body }) == null
        }
        // The creator sends one poll email per recipient (each with its own poll-ID, all linked by
        // a shared groupId). Show only ONE poll message per group (the first one) so the chat
        // doesn't show the same poll N times.
        val seenGroups = mutableSetOf<String>()
        visibleGroups = visibleGroups.filter { group ->
            val msg = group.message
            val isPollMsg = msg.pollId.isNotBlank() && !msg.isPollAnswer
            if (!isPollMsg) return@filter true
            if (msg.pollId in seenGroups) return@filter false
            seenGroups.add(msg.pollId)
            true
        }
        if (searchQuery.isBlank()) {
            visibleGroups
        } else {
            visibleGroups.filter { group ->
                val msg = group.message
                msg.subject.contains(searchQuery, ignoreCase = true) ||
                    msg.body.contains(searchQuery, ignoreCase = true) ||
                    msg.bodyFull.contains(searchQuery, ignoreCase = true)
            }
        }
    }
    val filteredMessages = remember(filteredMessageGroups) {
        filteredMessageGroups.map { it.message }
    }

    // On opening a chat, jump directly to the last visible bubble. The index is based on the
    // filtered list (poll answers/result emails can be hidden), not on the raw message count.
    LaunchedEffect(
        filteredMessages.size,
        chatMessagesSortAscending,
        chatAppearanceVersion,
        uiState.chat?.id
    ) {
        val chatId = uiState.chat?.id
        if (previousChatId != chatId) {
            previousChatId = chatId
            previousMessageCount = 0
        }
        val currentCount = filteredMessages.size
        if (currentCount > 0 && currentCount > previousMessageCount) {
            val target = if (chatMessagesSortAscending) currentCount - 1 else 0
            if (previousMessageCount == 0) {
                lazyListState.scrollToItem(target)
            } else {
                lazyListState.animateScrollToItem(target)
            }
        }
        previousMessageCount = currentCount
    }

    // Returning from FullEmailView (including the widget's message_id path) scrolls to the
    // corresponding bubble and briefly highlights it. Poll result emails fall back to their
    // original poll bubble, which is the visible representation in the chat.
    LaunchedEffect(returnToMessageId, filteredMessages) {
        val messageId = returnToMessageId ?: return@LaunchedEffect
        val directIndex = filteredMessages.indexOfFirst { it.id == messageId }
        if (directIndex < 0 && searchQuery.isNotBlank()) {
            searchQuery = ""
            return@LaunchedEffect
        }
        val message = uiState.messages.firstOrNull { it.id == messageId }
        val pollId = message?.pollId
        val pollIndex = filteredMessages.indexOfLast { it.pollId == pollId && !it.isPollAnswer }
        val target = when {
            directIndex >= 0 -> directIndex
            !pollId.isNullOrBlank() && pollIndex >= 0 -> pollIndex
            else -> filteredMessages.lastIndex
        }
        val targetMessage = filteredMessages.getOrNull(target) ?: run {
            returnToMessageId = null
            return@LaunchedEffect
        }
        returnToMessageId = null
        highlightedMessageId = targetMessage.id
        scope.launch {
            lazyListState.animateScrollToItem(target)
            delay(3000)
            if (highlightedMessageId == targetMessage.id) highlightedMessageId = null
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { picked ->
            val file = copyUriToFile(context, picked)
            if (file != null) viewModel.addComposeAttachment(file)
        }
    }

    var photoPickEmail by remember { mutableStateOf<String?>(null) }
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        val email = photoPickEmail
        if (uri != null && email != null) {
            viewModel.setContactPhoto(email, uri)
        }
        photoPickEmail = null
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        if (success) {
            val file = java.io.File(context.cacheDir, "camera/camera_capture.jpg").apply { parentFile?.mkdirs() }
            if (file.exists()) {
                val compressed = compressImage(file, 800)
                if (compressed != null) {
                    viewModel.addComposeAttachment(compressed)
                }
            }
        }
    }
    val cameraFile = remember {
        java.io.File(context.cacheDir, "camera/camera_capture.jpg").apply { parentFile?.mkdirs() }
    }
    val cameraUri = remember {
        androidx.core.content.FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", cameraFile
        )
    }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val data = result.data
            val contactUri = data?.data
            if (contactUri != null) {
                val cursor = context.contentResolver.query(contactUri, null, null, null, null)
                if (cursor != null && cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(android.provider.ContactsContract.Contacts.DISPLAY_NAME)
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "" else ""
                    val emailIdx = cursor.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Email.ADDRESS)
                    val email = if (emailIdx >= 0) cursor.getString(emailIdx) ?: "" else ""
                    cursor.close()
                    val vCard = "BEGIN:VCARD\nVERSION:3.0\nFN:$name\nEMAIL:$email\nEND:VCARD"
                    val vCardFile = java.io.File(context.cacheDir, "contact_${name.ifBlank { "unknown" }}.vcf")
                    vCardFile.writeText(vCard)
                    viewModel.addComposeAttachment(vCardFile)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.markAsRead()
        if (uiState.chat?.participantEmail == "florescu@web.de") {
            selectedSubject = context.resources.getString(R.string.dev_chat_subject)
        }
    }

    BackHandler(enabled = messageSelectionMode) {
        messageSelectionMode = false
        selectedMessageIds = emptySet()
    }

    BackHandler(enabled = showSearch) {
        showSearch = false
        searchQuery = ""
    }

    // When the search field appears (magnifying glass tapped), move the cursor focus into it
    // and raise the soft keyboard.
    LaunchedEffect(showSearch) {
        if (showSearch) {
            searchFocusRequester.requestFocus()
            searchKeyboardController?.show()
        }
    }

    BackHandler(enabled = selectedMessage != null) {
        returnToMessageId = selectedMessage?.id
        selectedMessage = null
    }

    BackHandler(enabled = messageMenuFor != null) {
        messageMenuFor = null
    }

    // Swipe-back / back button closes the drawing screen, same as its "X" (close) button.
    BackHandler(enabled = showDrawingScreen) {
        showDrawingScreen = false
    }

    // Swipe-back / back button closes the full-screen image viewer, same as its "X" button.
    BackHandler(enabled = fullScreenImage != null) {
        fullScreenImage = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (messageSelectionMode) {
                        Text(
                            text = stringResource(R.string.select_messages, selectedMessageIds.size),
                            style = MaterialTheme.typography.titleLarge
                        )
                    } else {
                        val isGroup = EmailGrouping.isGroupKey(uiState.chat?.participantEmail ?: "")
                        val members = uiState.chat?.participantEmail
                            ?.split(";")?.filter { it.isNotBlank() } ?: emptyList()
                        val selectedRecipient = uiState.selectedRecipient
                        // A contact is shown as verified only when the user confirmed the exact
                        // current OpenPGP key fingerprint through a trusted channel.
                        val isVerifiedContact = !isGroup && verifiedContactKeyCreated != null
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { showMembersDialog = true }
                                .padding(vertical = 4.dp)
                        ) {
                            if (isGroup) {
                                GroupAvatar(color = uiState.accountColor, size = 36)
                            } else {
                                val encryptionType = when {
                                    com.mailchat.crypto.OpenPgpKeyService.getPeer(context, uiState.chat?.participantEmail ?: "") != null -> "openpgp"
                                    com.mailchat.crypto.CryptoService.getPeers(context)
                                        .any { it.email.lowercase() == (uiState.chat?.participantEmail ?: "").lowercase() && it.pinVerified } -> "legacy"
                                    else -> ""
                                }
                                // Respect the manual "Antwort-Verbot" flag too (same check as the
                                // chat list), not just the no-reply sender address pattern.
                                val isNoReply = uiState.chat?.let { com.mailchat.util.EmailGrouping.isNoReply(it) } ?: false
                                // Auto-reply "Wo bist Du?" indicators on the contact photo.
                                val mainParticipant = (uiState.chat?.participantEmail ?: "").trim().lowercase()
                                // Subscribe to auto-reply settings changes so the badges on the
                                // contact photo update immediately when auto-reply is toggled
                                // (SharedPreferences are not observable by Compose — see
                                // SettingsUtils.autoReplySettingsVersion).
                                com.mailchat.util.SettingsUtils.autoReplySettingsVersion.value
                                val autoLocationEnabled = mainParticipant.isNotBlank() &&
                                    com.mailchat.util.SettingsUtils.getAutoLocationReply(context, mainParticipant)
                                val autoWeatherEnabled = autoLocationEnabled &&
                                    com.mailchat.util.SettingsUtils.getAutoWeather(context, mainParticipant)
                                // Auto-reply badge: shown only when the "Auto-Antwort: Abwesenheit"
                                // toggle in the "Empfänger auswählen" dialog is on for this contact.
                                // Shown bottom-right, outside the contact photo (car Icon below).
                                val autoReplyActive = com.mailchat.util.SettingsUtils.isAutoReplyActive(context, mainParticipant)
                                // Tapping the contact photo opens the recipient settings dialog
                                // (handled by the parent Row's clickable); the pen badge sits left
                                // of the photo (in black) and marks it as editable.
                                Icon(
                                    LucideIcons.Pencil,
                                    contentDescription = stringResource(R.string.edit_contact_photo),
                                    tint = Color.Black,
                                    modifier = Modifier.size(16.dp)
                                )
                                Box {
                                    ChatHeaderAvatar(
                                        name = uiState.contactName ?: uiState.chat?.participantName ?: "",
                                        photoUri = uiState.contactPhotoUri,
                                        accountColor = uiState.accountColor,
                                        accountColors = uiState.accountColors
                                    )
                                    if (isNoReply) {
                                        Text(
                                            text = "🚫",
                                            fontSize = 10.sp,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .offset(x = (-4).dp, y = (-4).dp)
                                        )
                                    }
                                    if (encryptionType != "") {
                                        Icon(
                                            LucideIcons.Lock,
                                            contentDescription = null,
                                            // green = OpenPGP key, blue = legacy MailChat key
                                            tint = if (encryptionType == "openpgp") MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(12.dp)
                                                .align(Alignment.TopEnd)
                                                .offset(x = 2.dp, y = (-2).dp)
                                                .background(Color.White, CircleShape)
                                        )
                                    }
                                    if (autoLocationEnabled) {
                                        Icon(
                                            LucideIcons.MapPin,
                                            contentDescription = stringResource(R.string.auto_reply_location),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(12.dp)
                                                .align(Alignment.BottomStart)
                                                .offset(x = (-6).dp, y = 6.dp)
                                                .background(Color.White, CircleShape)
                                        )
                                    }
                                    if (autoWeatherEnabled) {
                                        // Cloud icon: transparent background, drawn after (in the
                                        // foreground on top of) the location icon at the same
                                        // bottom-left position.
                                        Icon(
                                            LucideIcons.Cloud,
                                            contentDescription = stringResource(R.string.auto_reply_weather),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(12.dp)
                                                .align(Alignment.BottomStart)
                                                .offset(x = (-6).dp, y = 6.dp)
                                        )
                                    }
                                    if (autoReplyActive) {
                                        // Auto-reply car (black): bottom-right, pushed just outside
                                        // the circular photo so it reads as a separate indicator.
                                        Icon(
                                            LucideIcons.Car,
                                            contentDescription = null,
                                            tint = Color.Black,
                                            modifier = Modifier
                                                .size(12.dp)
                                                .align(Alignment.BottomEnd)
                                                .offset(x = 6.dp, y = 6.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                if (isVerifiedContact) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            LucideIcons.CircleCheck,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.verified_contact),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF4CAF50),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                // Contact name hidden to save space — only the contact image is shown.
                                // (The name is still available in the "Empfänger auswählen" dialog.)
                                if (isGroup) {
                                    GroupMemberAvatars(
                                        emails = members,
                                        contactPhotos = uiState.contactPhotos,
                                        contactNames = uiState.contactNames
                                    )
                                }
                                if (isGroup) {
                                    Text(
                                        text = stringResource(R.string.members_count, members.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selectedRecipient != null) {
                                    Text(
                                        text = stringResource(R.string.reply_to, selectedRecipient),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                // Per-chat sender account (persisted): shown permanently in the header.
                                if (uiState.chatSenderAccountId != 0L && uiState.chatSenderEmail != null) {
                                    Text(
                                        text = "${stringResource(R.string.from_label)}: ${uiState.chatSenderEmail}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF4CAF50),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                },
                navigationIcon = {
                    if (messageSelectionMode) {
                        IconButton(onClick = {
                            messageSelectionMode = false
                            selectedMessageIds = emptySet()
                        }) {
                            Icon(
                                LucideIcons.ArrowLeft,
                                contentDescription = stringResource(R.string.cancel)
                            )
                        }
                    } else {
                        IconButton(onClick = onBack) {
                            Icon(
                                LucideIcons.ArrowLeft,
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    }
                },
                actions = {
                    if (messageSelectionMode) {
                        // Explicit button to leave multi-select mode (in addition to the back arrow).
                        IconButton(onClick = {
                            messageSelectionMode = false
                            selectedMessageIds = emptySet()
                        }) {
                            Icon(
                                LucideIcons.Check,
                                contentDescription = stringResource(R.string.done)
                            )
                        }
                        // The edit menu is shown immediately when multi-select mode is enabled
                        // (not only after the first message is checked).
                        run {
                            val allSelected = filteredMessages.isNotEmpty() && selectedMessageIds.size >= filteredMessages.size
                            val selectedMsgs = filteredMessages.filter { it.id in selectedMessageIds }
                            val isSingle = selectedMsgs.size == 1
                            val singleMsg = selectedMsgs.firstOrNull()
                            Box {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { showMessageEditSheet = true }) {
                                        Text(
                                            stringResource(R.string.edit),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Icon(
                                            LucideIcons.ChevronDown,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    com.mailchat.ui.component.HelpIcon(
                                        title = stringResource(R.string.help_selection_title),
                                        text = stringResource(R.string.help_selection_text)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMessageEditSheet,
                                    onDismissRequest = { showMessageEditSheet = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(if (allSelected) R.string.deselect_all else R.string.select_all)) },
                                        leadingIcon = { Icon(LucideIcons.ListChecks, null) },
                                        onClick = {
                                            selectedMessageIds = if (allSelected) emptySet() else filteredMessages.map { it.id }.toSet()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.reverse_selection)) },
                                        leadingIcon = { Icon(LucideIcons.ArrowLeftRight, null) },
                                        onClick = {
                                            val allIds = filteredMessages.map { it.id }.toSet()
                                            selectedMessageIds = allIds - selectedMessageIds
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.select_recipients)) },
                                        leadingIcon = { Icon(LucideIcons.User, null) },
                                        onClick = {
                                            selectedMessageIds = filteredMessages.filter { it.isIncoming }.map { it.id }.toSet()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.select_senders)) },
                                        leadingIcon = { Icon(LucideIcons.Send, null) },
                                        onClick = {
                                            selectedMessageIds = filteredMessages.filter { !it.isIncoming }.map { it.id }.toSet()
                                        }
                                    )
                                    androidx.compose.material3.HorizontalDivider()
                                    // Smiley rating (Bewerten): rate the selected email. Only
                                    // available when exactly one INCOMING message is selected (the
                                    // rating is per-message, and the sender cannot rate their own
                                    // outgoing emails). This replaces the rating entry that used to
                                    // live in the long-press action menu.
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.rate_email)) },
                                        leadingIcon = { Text("😄", fontSize = 20.sp) },
                                        enabled = isSingle && singleMsg?.isIncoming == true,
                                        onClick = {
                                            singleMsg?.let { ratingMessage = it }
                                        }
                                    )
                                    // Message details (all tags + authentication status): only
                                    // available when exactly one message is selected. This
                                    // replaces the details entry that used to live in the
                                    // long-press action menu.
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.message_details)) },
                                        leadingIcon = { Icon(LucideIcons.Info, null) },
                                        enabled = isSingle,
                                        onClick = {
                                            singleMsg?.let { detailsMessage = it }
                                        }
                                    )
                                    val isNoReply = uiState.chat?.let { com.mailchat.util.EmailGrouping.isNoReply(it) } ?: false
                                    val isPhishing = selectedMsgs.any { it.spamCategory == "phishing" }
                                    val canReply = isSingle && !isNoReply && !isPhishing
                                    if (aiEnabled) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.ai_reply)) },
                                            leadingIcon = { Icon(LucideIcons.Sparkles, null, tint = if (canReply) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)) },
                                            enabled = canReply,
                                            onClick = {
                                                singleMsg?.let { replyToneMessage = it }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.ai_summarize)) },
                                            leadingIcon = {
                                                if (uiState.isAiProcessing) {
                                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                } else {
                                                    Icon(
                                                        LucideIcons.FileSearch,
                                                        null,
                                                        tint = if (selectedMsgs.isEmpty()) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f) else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            },
                                            enabled = !uiState.isAiProcessing && selectedMsgs.isNotEmpty(),
                                            onClick = {
                                                viewModel.summarizeMessages(selectedMsgs)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.reply_quote_5)) },
                                        leadingIcon = { Icon(LucideIcons.Reply, null, tint = if (canReply) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)) },
                                        enabled = canReply,
                                        onClick = {
                                            singleMsg?.let { viewModel.replyWithFiveLinesQuote(it) }
                                        }
                                    )
                                    // "Zitat": inserts a five-line summary quote of the selected
                                    // chat bubbles at the bottom of the message field. Works with
                                    // any number of selections; when nothing is selected it falls
                                    // back to the last message of the chat (the latest reply).
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.quote_action)) },
                                        leadingIcon = { Icon(LucideIcons.MessageCircle, null) },
                                        enabled = true,
                                        onClick = {
                                            viewModel.quoteSelected(selectedMsgs)
                                            // Leave selection mode so the quote is immediately
                                            // visible and editable in the message field.
                                            messageSelectionMode = false
                                            selectedMessageIds = emptySet()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.forward_5_lines)) },
                                        leadingIcon = { Icon(LucideIcons.Forward, null, tint = if (isSingle) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)) },
                                        enabled = isSingle,
                                        onClick = {
                                            singleMsg?.let { forwardMessage = it }
                                        }
                                    )
                                    // Forward a poll/appointment as a NEW poll: the editor is
                                    // pre-filled with the original data and the results so far are
                                    // embedded in the new body. Only available when exactly one
                                    // poll/appointment message is selected (answers and result
                                    // emails are already filtered out of the chat list, so a
                                    // selected message with a pollId IS a poll/appointment).
                                    val singleMsgIsPoll = isSingle && singleMsg?.pollId?.isNotBlank() == true
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.forward_poll)) },
                                        leadingIcon = { Icon(LucideIcons.ListChecks, null, tint = if (singleMsgIsPoll) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)) },
                                        enabled = singleMsgIsPoll,
                                        onClick = {
                                            val msg = singleMsg ?: return@DropdownMenuItem
                                            startForwardPoll(msg)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.recycle_action)) },
                                        leadingIcon = { Icon(LucideIcons.Reply, null) },
                                        enabled = isSingle && singleMsg?.isPollAnswer != true,
                                        onClick = {
                                            singleMsg?.let { startRecycle(it) }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.copy_5_lines)) },
                                        leadingIcon = { Icon(LucideIcons.Copy, null, tint = if (isSingle) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)) },
                                        enabled = isSingle,
                                        onClick = {
                                            singleMsg?.let { viewModel.copyFiveLines(it) }
                                        }
                                    )
                                    androidx.compose.material3.HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.spam_category)) },
                                        leadingIcon = { Icon(LucideIcons.Flag, null) },
                                        onClick = {
                                            spamDialogWholeChat = false
                                            showSpamCategoryDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.ai_custom_tags)) },
                                        leadingIcon = {
                                            Icon(
                                                LucideIcons.Tag,
                                                null,
                                                tint = if (isSingle) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                            )
                                        },
                                        enabled = isSingle,
                                        onClick = {
                                            customTagMessage = singleMsg
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.to_processed)) },
                                        leadingIcon = {
                                            Icon(
                                                LucideIcons.Flag,
                                                null,
                                                tint = if (selectedMsgs.isEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        },
                                        enabled = selectedMsgs.isNotEmpty(),
                                        onClick = {
                                            viewModel.setTodoForMessages(selectedMsgs, true)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.mark_processed)) },
                                        leadingIcon = {
                                            Icon(
                                                LucideIcons.CircleCheck,
                                                null,
                                                tint = if (selectedMsgs.isEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        },
                                        enabled = selectedMsgs.isNotEmpty(),
                                        onClick = {
                                            viewModel.setProcessedForMessages(selectedMsgs, true)
                                        }
                                    )
                                    // Create a sticky note (Notizzettel) under the selected message(s):
                                    // with several selected, the SAME note is pinned under each one.
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.sticky_note)) },
                                        leadingIcon = {
                                            Icon(
                                                LucideIcons.StickyNote,
                                                null,
                                                tint = if (selectedMsgs.isEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        },
                                        enabled = selectedMsgs.isNotEmpty(),
                                        onClick = {
                                            stickyNoteText = ""
                                            stickyNoteColor = com.mailchat.util.StickyNoteColors.YELLOW
                                            editingStickyNote = null
                                            stickyNoteTargetMessages = selectedMsgs.toList()
                                            showStickyNoteDialog = true
                                        }
                                    )
                                    androidx.compose.material3.HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.delete)) },
                                        leadingIcon = {
                                            Icon(
                                                LucideIcons.Trash2,
                                                null,
                                                tint = if (selectedMsgs.isEmpty()) MaterialTheme.colorScheme.error.copy(alpha = 0.3f) else MaterialTheme.colorScheme.error
                                            )
                                        },
                                        enabled = selectedMsgs.isNotEmpty(),
                                        onClick = {
                                            viewModel.deleteMessages(selectedMessageIds.toList())
                                            selectedMessageIds = emptySet()
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        // Split-view toggle: only shown when this screen is a pane of the
                        // two-pane layout (onToggleSplit != null). Collapses the split.
                        if (onToggleSplit != null) {
                            IconButton(onClick = { onToggleSplit() }) {
                                Icon(
                                    LucideIcons.Columns,
                                    contentDescription = stringResource(
                                        if (splitActive) R.string.split_view_off else R.string.split_view_on
                                    ),
                                    tint = if (splitActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        // Manual sync for this chat (spins while running).
                        SpinningRefreshButton(isSpinning = uiState.isSyncing, onClick = { viewModel.syncChat() })
                        // "Nachrichten auswählen" (multi-select mode) – back in the header row.
                        IconButton(
                            onClick = { messageSelectionMode = true },
                            enabled = !uiState.isSending
                        ) {
                            Icon(
                                LucideIcons.ListChecks,
                                contentDescription = stringResource(R.string.select_messages_action)
                            )
                        }
                        // Search within this chat – back in the header row.
                        IconButton(onClick = {
                            showSearch = !showSearch
                            if (!showSearch) searchQuery = ""
                        }) {
                            Icon(
                                LucideIcons.Search,
                                contentDescription = stringResource(R.string.search)
                            )
                        }
                        // Spam classification for the whole conversation (all incoming messages).
                        IconButton(onClick = {
                            spamDialogWholeChat = true
                            showSpamCategoryDialog = true
                        }) {
                            Icon(
                                LucideIcons.Flag,
                                contentDescription = stringResource(R.string.spam_category)
                            )
                        }
                        // Create a sticky note (Notizzettel) for this chat – back in the header row.
                        IconButton(
                            onClick = {
                                stickyNoteText = ""
                                stickyNoteColor = com.mailchat.util.StickyNoteColors.YELLOW
                                editingStickyNote = null
                                stickyNoteTargetMessages = emptyList()
                                showStickyNoteDialog = true
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFFFC107))
                        ) {
                            Icon(
                                LucideIcons.StickyNote,
                                contentDescription = stringResource(R.string.sticky_note),
                                tint = Color(0xFF5D4037)
                            )
                        }
                        // The three-dot menu is dissolved: it only reappears (with the single
                        // "Leere Nachrichten neu laden" item) when there are empty messages.
                        var showChatEditMenu by remember { mutableStateOf(false) }
                        if (uiState.messages.any { it.body.isBlank() && it.bodyFull.isBlank() }) {
                            Box {
                                IconButton(onClick = { showChatEditMenu = true }) {
                                    Icon(
                                        LucideIcons.MoreVertical,
                                        contentDescription = stringResource(R.string.edit)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showChatEditMenu,
                                    onDismissRequest = { showChatEditMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.refetch_empty_messages)) },
                                        leadingIcon = { Icon(LucideIcons.RefreshCw, null) },
                                        onClick = { viewModel.refetchEmptyMessages() }
                                    )
                                }
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!isNoReply && !hasPhishing) {
                // Keep the complete compose area (subject, message field and action buttons)
                // clear of the system navigation bar. The additional 15.dp bottom padding
                // provides the requested gap; imePadding still moves it above the keyboard.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(bottom = 15.dp)
                ) {
                if (uiState.aiSuggestion.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable {
                                        viewModel.onComposeTextChange(uiState.aiSuggestion)
                                        viewModel.clearAiSuggestion()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = uiState.aiSuggestion.take(80),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else if (uiState.isGeneratingSuggestion) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.ai_generating),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else if (uiState.aiError.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "AI: ${uiState.aiError.take(60)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                viewModel.generateReplySuggestion(selectedSubject)
                            }) {
                                Text("Retry", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        val isGroupChat = EmailGrouping.isGroupKey(uiState.chat?.participantEmail ?: "")
                        if (isGroupChat) {
                            // Group chats always use the group name as the subject: fixed, not editable.
                            OutlinedTextField(
                                value = uiState.chat?.participantName ?: "",
                                onValueChange = {},
                                enabled = false,
                                placeholder = { Text(stringResource(R.string.subject)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                trailingIcon = {
                                    Icon(
                                        LucideIcons.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            )
                        } else {
                            // Native EditText (via AndroidView) so the subject gets the same red
                            // wavy underlines + in-app suggestion popup as the message field
                            // (independent of Gboard). Trailing icons are overlaid on the right.
                            val subjectColorScheme = MaterialTheme.colorScheme
                            val subjectDensity = LocalDensity.current
                            var isSubjectFocused by remember { mutableStateOf(false) }
                            val subjectLastReported = remember { mutableStateOf("") }
                            val subjectEditHolder = remember { arrayOfNulls<SpellCheckEditText>(1) }
                            val subjectForSpell by rememberUpdatedState(selectedSubject)
                            val subjectSpellEnabled = com.mailchat.util.SettingsUtils.getSpellCheckEnabled(context)
                            LaunchedEffect(selectedSubject, subjectSpellEnabled) {
                                val current = selectedSubject
                                if (!subjectSpellEnabled || current.isBlank()) {
                                    subjectEditHolder[0]?.errorRanges = emptyList()
                                    return@LaunchedEffect
                                }
                                delay(300) // debounce — restarts on every keystroke
                                val lang = SpellCheckEngine.detectLanguage(current)
                                withContext(Dispatchers.Default) {
                                    SpellCheckEngine.loadDictionary(context, lang)
                                }
                                val ranges = withContext(Dispatchers.Default) {
                                    SpellCheckEngine.findMisspellings(current, lang).map { it.start until it.end }
                                }
                                subjectEditHolder[0]?.errorRanges = ranges
                            }
                            val subjectTrailingPad = with(subjectDensity) { (if (aiEnabled) 100.dp else 52.dp).toPx() }.toInt()
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 1.dp,
                                        color = if (isSubjectFocused) subjectColorScheme.primary else subjectColorScheme.onSurfaceVariant,
                                        shape = RoundedCornerShape(4.dp)
                                    )
                            ) {
                                AndroidView(
                                    factory = { ctx ->
                                        SpellCheckEditText(ctx).apply {
                                            subjectEditHolder[0] = this
                                            suggestionsProvider = { word ->
                                                val lang = SpellCheckEngine.detectLanguage(subjectForSpell)
                                                SpellCheckEngine.suggest(word, lang)
                                            }
                                            hint = ctx.getString(R.string.subject)
                                            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                                            isSingleLine = true
                                            maxLines = 1
                                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                                            val padH = with(subjectDensity) { 12.dp.toPx() }.toInt()
                                            val padV = with(subjectDensity) { 10.dp.toPx() }.toInt()
                                            setPadding(padH, padV, padH + subjectTrailingPad, padV)
                                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                            setTextColor(subjectColorScheme.onSurface.toArgb())
                                            setHintTextColor(subjectColorScheme.onSurfaceVariant.toArgb())
                                            addTextChangedListener(object : TextWatcher {
                                                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                                                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                                                override fun afterTextChanged(s: Editable?) {
                                                    val current = s?.toString() ?: ""
                                                    if (current != subjectLastReported.value) {
                                                        subjectLastReported.value = current
                                                        selectedSubject = current
                                                        viewModel.onSubjectChange(current)
                                                    }
                                                }
                                            })
                                            setOnFocusChangeListener { _, hasFocus -> isSubjectFocused = hasFocus }
                                        }
                                    },
                                    update = { editText ->
                                        editText.setTextColor(subjectColorScheme.onSurface.toArgb())
                                        editText.setHintTextColor(subjectColorScheme.onSurfaceVariant.toArgb())
                                        // Sync external changes (AI suggestion, dropdown pick, draft,
                                        // Re:/Fwd: prefix, …) into the EditText without re-triggering
                                        // the TextWatcher.
                                        if (selectedSubject != subjectLastReported.value) {
                                            subjectLastReported.value = selectedSubject
                                            val sel = editText.selectionStart.coerceIn(0, selectedSubject.length)
                                            editText.setText(selectedSubject)
                                            editText.setSelection(sel)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                // Trailing icons (AI subject suggestion + subject dropdown),
                                // overlaid on the right edge of the field.
                                Row(
                                    modifier = Modifier.align(Alignment.CenterEnd),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (aiEnabled) {
                                        IconButton(
                                            onClick = { viewModel.suggestSubjectForCompose() },
                                            enabled = !uiState.isSuggestingSubject
                                        ) {
                                            if (uiState.isSuggestingSubject) {
                                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                            } else {
                                                Icon(
                                                    LucideIcons.Sparkles,
                                                    contentDescription = stringResource(R.string.ai_suggest_subject),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                    IconButton(onClick = { showSubjectDropdown = true }) {
                                        Text("▼", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                    // Subject picker: a dialog with a list that opens scrolled to the bottom so
                    // the most recent subject is visible. (A DropdownMenu + verticalScroll crashes
                    // because the menu measures its content with unbounded height constraints.)
                    if (showSubjectDropdown) {
                        val subjectListState = rememberLazyListState()
                        LaunchedEffect(Unit) {
                            if (chatSubjects.isNotEmpty()) {
                                subjectListState.scrollToItem(chatSubjects.size - 1)
                            }
                        }
                        val templates = remember { com.mailchat.util.SettingsUtils.getTemplates(context) }
                        Dialog(
                            onDismissRequest = { showSubjectDropdown = false },
                            properties = DialogProperties(usePlatformDefaultWidth = false)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 400.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(stringResource(R.string.subject), style = MaterialTheme.typography.titleMedium)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    LazyColumn(
                                        state = subjectListState,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(chatSubjects) { subject ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        selectedSubject = subject
                                                        showSubjectDropdown = false
                                                    }
                                                    .padding(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = subject,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (subject == selectedSubject) {
                                                    Icon(
                                                        LucideIcons.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                        // Templates (Vorlagen): applying one mail-merges its subject
                                        // and body with the chat partner's contact data — same as the
                                        // template menu in the full compose screen.
                                        if (templates.isNotEmpty()) {
                                            item {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 8.dp, bottom = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(1.dp)
                                                            .background(MaterialTheme.colorScheme.outlineVariant)
                                                    )
                                                    Text(
                                                        text = stringResource(R.string.templates),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 8.dp)
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(1.dp)
                                                            .background(MaterialTheme.colorScheme.outlineVariant)
                                                    )
                                                }
                                            }
                                            items(templates) { template ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable {
                                                            showSubjectDropdown = false
                                                            val contactEmail =
                                                                uiState.chat?.participantEmail?.takeIf { it.isNotBlank() } ?: ""
                                                            scope.launch {
                                                                val (subj, body) = viewModel.mergeTemplate(template, contactEmail)
                                                                selectedSubject = subj
                                                                viewModel.onSubjectChange(subj)
                                                                viewModel.onComposeTextChange(body)
                                                            }
                                                        }
                                                        .padding(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        LucideIcons.StickyNote,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = template.subject.ifBlank {
                                                            stringResource(R.string.template_no_subject)
                                                        },
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    // "+" menu moved to the bottom ComposeBar row.
                }
                if (uiState.composeCc.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CC:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = uiState.composeCc,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.clearComposeCc() }, modifier = Modifier.size(20.dp)) {
                            Icon(LucideIcons.X, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                // Schnell-Antworten: one-tap quick-reply chips for the latest incoming message.
                if (uiState.quickReplies.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.quickReplies.forEach { reply ->
                            Surface(
                                onClick = {
                                    viewModel.applyQuickReply(reply)
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = reply,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                // Follow-up-Erkennung: detected deadlines/tasks with a "create reminder" button.
                if (uiState.followUps.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        uiState.followUps.forEach { followUp ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("⏰", fontSize = 16.sp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = buildString {
                                            append(followUp.text)
                                            if (followUp.date.isNotBlank()) append(" · ").append(followUp.date)
                                            if (followUp.time.isNotBlank()) append(" · ").append(followUp.time)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    // Calendar reminder (existing) + send to a tasks app (new).
                                    IconButton(onClick = { viewModel.createFollowUpReminder(followUp) }) {
                                        Icon(
                                            LucideIcons.Calendar,
                                            contentDescription = stringResource(R.string.follow_up_reminder),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    IconButton(onClick = { viewModel.shareFollowUpToTasks(followUp) }) {
                                        Icon(
                                            LucideIcons.ListChecks,
                                            contentDescription = stringResource(R.string.follow_up_to_tasks),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
                ComposeBar(
                    text = uiState.composeText,
                    onTextChange = viewModel::onComposeTextChange,
                    onClear = {
                        viewModel.onComposeTextChange("")
                        selectedSubject = ""
                        viewModel.onSubjectChange("")
                    },
                    // Group chats use a fixed (non-editable) group-name subject, so the clear
                    // "X" only depends on the message text there.
                    subject = if (EmailGrouping.isGroupKey(uiState.chat?.participantEmail ?: "")) "" else selectedSubject,
                    attachments = uiState.composeAttachments,
                    onRemoveAttachment = viewModel::removeComposeAttachment,
                    onRemoveAllAttachments = viewModel::removeAllComposeAttachments,
                    onSend = {
                        val size = calculateEmailSize(uiState.composeText, uiState.composeAttachments)
                        if (size > maxEmailSizeBytes) {
                            showSizeWarning = true
                        } else {
                            viewModel.send(subject = selectedSubject.ifBlank { null })
                            selectedSubject = ""
                            viewModel.onSubjectChange("")
                        }
                    },
                    isSending = uiState.isSending,
                    sendError = uiState.sendError,
                    isRecording = isRecording,
                    recordingSeconds = recordingSeconds,
                    onRecordStart = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            val file = VoiceRecorder.start(context)
                            if (file != null) {
                                isRecording = true
                            }
                        } else {
                            recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onRecordStop = {
                        if (isRecording) {
                            val file = VoiceRecorder.stop()
                            isRecording = false
                            if (file != null) {
                                viewModel.addComposeAttachment(file)
                            }
                        }
                    },
                    onRecordCancel = {
                        VoiceRecorder.cancel()
                        isRecording = false
                    },
                    showAiButton = aiEnabled,
                    onGenerateAi = {
                        val latestIncoming = uiState.messages.lastOrNull { it.isIncoming }
                        if (latestIncoming != null) {
                            replyToneMessage = latestIncoming
                        } else {
                            showComposeAiTone = true
                        }
                    },
                    onGrammarCheck = {
                        showGrammarDialog = true
                        viewModel.correctGrammarForCompose()
                    },
                    onAiAppointment = {
                        viewModel.detectAppointmentForCompose()
                    },
                    onAiTranslateCompose = {
                        showComposeTranslateDialog = true
                        viewModel.translateCompose()
                    },
                    onFocusChange = { viewModel.onComposeFocusChanged(it) },
                    onShowDrawing = {
                        drawingInitialImage = null
                        drawingInitialName = null
                        showDrawingScreen = true
                    },
                    onUploadMedia = { filePicker.launch(arrayOf("*/*")) },
                    onTakePhoto = {
                        cameraFile.delete()
                        cameraLauncher.launch(cameraUri)
                    },
                    onAttachContact = {
                        val intent = android.content.Intent(android.provider.ContactsContract.CommonDataKinds.Email.CONTENT_TYPE).apply {
                            action = android.content.Intent.ACTION_PICK
                            data = android.provider.ContactsContract.CommonDataKinds.Email.CONTENT_URI
                        }
                        contactPickerLauncher.launch(intent)
                    },
                    onAiFollowUps = { viewModel.generateFollowUps() },
                    isGeneratingFollowUps = uiState.isGeneratingFollowUps,
                    onAttachEmails = {
                        selectedEmailIds = emptySet()
                        showEmailAttachDialog = true
                    },
                    onCreatePoll = {
                        pollEditorListMode = false
                        editorAttachments = emptyList()
                        forwardPollInitial = null
                        forwardResultsText = null
                        showPollEditor = true
                    },
                    onCreateList = {
                        pollEditorListMode = true
                        editorAttachments = emptyList()
                        forwardPollInitial = null
                        forwardResultsText = null
                        showPollEditor = true
                    },
                    onCreateAppointment = {
                        appointmentEditorInitial = null
                        editorAttachments = emptyList()
                        forwardResultsText = null
                        showAppointmentEditor = true
                    },
                    onAddMyLocation = {
                        val lm = context.getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
                        val hasPermission = androidx.core.content.ContextCompat.checkSelfPermission(
                            context, android.Manifest.permission.ACCESS_FINE_LOCATION
                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
                            androidx.core.content.ContextCompat.checkSelfPermission(
                                context, android.Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (!hasPermission) {
                            com.mailchat.ai.AppLogger.log(context, "Mein Standort: skipped — location permission missing")
                            android.widget.Toast.makeText(context, R.string.location_permission_needed, android.widget.Toast.LENGTH_LONG).show()
                            locationPermissionLauncher.launch(
                                arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
                            )
                        } else {
                        scope.launch {
                            try {
                                var location = try {
                                    lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
                                        ?: lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
                                        ?: lm.getLastKnownLocation(android.location.LocationManager.PASSIVE_PROVIDER)
                                } catch (e: Exception) { null }
                                if (location == null) location = requestSingleLocationFix(lm)
                                if (location != null) {
                                    val lat = location.latitude
                                    val lon = location.longitude
                                    val german = com.mailchat.util.SettingsUtils.isGermanUi(context)
                                    val locationText = (if (german) "\n📍 Mein Standort:\n" else "\n📍 My Location:\n") +
                                        "OpenStreetMap: https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=16/$lat/$lon\n" +
                                        "Google Maps: https://www.google.com/maps?q=$lat,$lon\n" +
                                        "Apple Maps: https://maps.apple.com/?ll=$lat,$lon"
                                    viewModel.onComposeTextChange(uiState.composeText + locationText)
                                    val mapOk = viewModel.attachLocationMap(lat, lon)
                                    android.widget.Toast.makeText(
                                        context,
                                        if (mapOk) R.string.location_map_attached else R.string.location_map_failed,
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    android.widget.Toast.makeText(context, R.string.location_unavailable, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(context, R.string.location_error, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                        }
                    },
                    onWhereAreYou = {
                        val hasLocationPermission = androidx.core.content.ContextCompat.checkSelfPermission(
                            context, android.Manifest.permission.ACCESS_FINE_LOCATION
                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
                            androidx.core.content.ContextCompat.checkSelfPermission(
                                context, android.Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (!hasLocationPermission) {
                            com.mailchat.ai.AppLogger.log(context, "Wo bist Du?: skipped — location permission missing")
                            android.widget.Toast.makeText(context, R.string.location_permission_needed, android.widget.Toast.LENGTH_LONG).show()
                            locationPermissionLauncher.launch(
                                arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
                            )
                        } else {
                            showWhereAreYouConfirm = true
                        }
                    },
                    onAttachLog = {
                        val logFile = com.mailchat.ai.AppLogger.getLogFile(context)
                        if (logFile != null) {
                            val cacheDir = File(context.cacheDir, "attachments").apply { mkdirs() }
                            val copy = File(cacheDir, "mailchat_log.txt")
                            logFile.copyTo(copy, overwrite = true)
                            viewModel.addComposeAttachment(copy)
                        }
                        if (selectedSubject.isBlank() || selectedSubject == null) {
                            selectedSubject = "MailChat Anfrage"
                        }
                    },
                    showAttachLog = (uiState.chat?.participantEmail == "florescu@web.de"),
                    onCompress = { showCompressDialog = true },
                    onQuote = {
                        val selected = uiState.messages.filter { it.id in selectedMessageIds }
                        viewModel.quoteSelected(selected)
                        // Leave selection mode so the quote is immediately visible and editable
                        // in the compose field. With no selection, quoteSelected uses the latest
                        // incoming reply as a one-shot fallback.
                        messageSelectionMode = false
                        selectedMessageIds = emptySet()
                    }
                )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.search_messages)) },
                    singleLine = true,
                    leadingIcon = { Icon(LucideIcons.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(LucideIcons.X, contentDescription = stringResource(R.string.clear_search))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .focusRequester(searchFocusRequester)
                )
            }
            // "AI in use" banner with a stop button (same as in the chat list overview).
            if (uiState.isAiProcessing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.ai_in_use),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.stopAiProcessing() }) {
                        Text(
                            text = stringResource(R.string.ai_stop),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (chatBackgroundImageUri.isNotBlank()) {
                    AsyncImage(
                        model = chatBackgroundImageUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.35f)
                    )
                }
                val bgTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier
                        .size(150.dp)
                        .align(Alignment.TopStart)
                        .padding(start = 20.dp, top = 20.dp)
                        .alpha(0.06f)
                )
                Icon(LucideIcons.Bell, null, tint = bgTint,
                    modifier = Modifier.size(90.dp).align(Alignment.TopCenter).padding(top = 24.dp))
                Icon(LucideIcons.Bot, null, tint = bgTint,
                    modifier = Modifier.size(120.dp).align(Alignment.TopEnd).padding(end = 24.dp, top = 48.dp))
                Icon(LucideIcons.Lock, null, tint = bgTint,
                    modifier = Modifier.size(110.dp).align(Alignment.CenterStart).padding(start = 36.dp))
                Icon(LucideIcons.ShieldCheck, null, tint = bgTint,
                    modifier = Modifier.size(100.dp).align(Alignment.Center))
                Icon(LucideIcons.KeyRound, null, tint = bgTint,
                    modifier = Modifier.size(110.dp).align(Alignment.CenterEnd).padding(end = 36.dp))
                Icon(LucideIcons.Globe, null, tint = bgTint,
                    modifier = Modifier.size(120.dp).align(Alignment.BottomStart).padding(start = 24.dp, bottom = 48.dp))
                Icon(LucideIcons.Cloud, null, tint = bgTint,
                    modifier = Modifier.size(90.dp).align(Alignment.BottomCenter).padding(bottom = 24.dp))
                Icon(LucideIcons.Save, null, tint = bgTint,
                    modifier = Modifier.size(110.dp).align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 20.dp))
                Icon(LucideIcons.Mail, null, tint = bgTint,
                    modifier = Modifier.size(80.dp).align(Alignment.TopCenter).offset(x = (-90).dp, y = 90.dp))
                Icon(LucideIcons.Calendar, null, tint = bgTint,
                    modifier = Modifier.size(70.dp).align(Alignment.TopCenter).offset(x = 90.dp, y = 90.dp))
                Icon(LucideIcons.Fingerprint, null, tint = bgTint,
                    modifier = Modifier.size(80.dp).align(Alignment.Center).offset(x = 90.dp, y = 90.dp))
                Icon(LucideIcons.Star, null, tint = bgTint,
                    modifier = Modifier.size(70.dp).align(Alignment.Center).offset(x = (-90).dp, y = (-90).dp))
                Icon(LucideIcons.Send, null, tint = bgTint,
                    modifier = Modifier.size(80.dp).align(Alignment.BottomCenter).offset(x = (-90).dp, y = (-90).dp))
                Icon(LucideIcons.Wifi, null, tint = bgTint,
                    modifier = Modifier.size(70.dp).align(Alignment.Center).offset(y = 130.dp))
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else if (filteredMessages.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    // Note: no imePadding here — the bottom bar (input field) applies it, which
                    // grows the bottom bar by the keyboard height and shrinks this list accordingly.
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier
                            .fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 16.dp),
                        reverseLayout = false
                    ) {
                        items(
                            items = filteredMessageGroups,
                            key = { it.message.id }
                        ) { group ->
                            val message = group.message
                            val attachments = uiState.attachmentsByMessage[message.id] ?: emptyList()
                            val dismissState = androidx.compose.material3.rememberSwipeToDismissBoxState(
                                positionalThreshold = { total -> total * 0.3f },
                                confirmValueChange = { value ->
                                    when (value) {
                                        SwipeToDismissBoxValue.EndToStart -> {
                                            if (messageSelectionMode) {
                                                selectedMessageIds = selectedMessageIds - message.id
                                            } else {
                                                messageToDelete = message
                                            }
                                        }
                                        SwipeToDismissBoxValue.StartToEnd -> {
                                            if (messageSelectionMode) {
                                                selectedMessageIds = selectedMessageIds + message.id
                                            } else {
                                                viewModel.cycleMessageFlags(message)
                                            }
                                        }
                                        else -> {}
                                    }
                                    false
                                }
                            )
                            androidx.compose.material3.SwipeToDismissBox(
                                state = dismissState,
                                backgroundContent = {
                                    val active = dismissState.targetValue != SwipeToDismissBoxValue.Settled ||
                                        dismissState.currentValue != SwipeToDismissBoxValue.Settled
                                    if (active) {
                                        val isRightSwipe = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd ||
                                            (dismissState.targetValue == SwipeToDismissBoxValue.Settled && dismissState.currentValue == SwipeToDismissBoxValue.StartToEnd)
                                        Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp),
                                        contentAlignment = if (isRightSwipe) Alignment.CenterStart else Alignment.CenterEnd
                                    ) {
                                        if (messageSelectionMode) {
                                            Icon(
                                                imageVector = if (isRightSwipe) LucideIcons.Check else LucideIcons.X,
                                                contentDescription = null,
                                                modifier = Modifier.size(32.dp),
                                                tint = if (isRightSwipe) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = when {
                                                    !isRightSwipe -> LucideIcons.Trash2
                                                    message.isTodo -> LucideIcons.CircleCheck
                                                    message.isProcessed -> LucideIcons.ShieldAlert
                                                    else -> LucideIcons.Flag
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(32.dp),
                                                tint = when {
                                                    !isRightSwipe -> MaterialTheme.colorScheme.error
                                                    message.isTodo -> androidx.compose.ui.graphics.Color(0xFF4CAF50)
                                                    message.isProcessed -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    else -> androidx.compose.ui.graphics.Color(0xFFF44336)
                                                }
                                            )
                                        }
                                    }
                                    }
                                }
                            ) {
                            val isGroupChat = com.mailchat.util.EmailGrouping.isGroupKey(uiState.chat?.participantEmail ?: "")
                            val senderEmailLower = message.from.lowercase()
                            val isSelected = message.id in selectedMessageIds
                            // The "Bewerten" chip is only shown for chats that allow replies
                            // (i.e. not for no-reply chats, where a reply is prohibited).
                            val chatAllowsReply = uiState.chat?.let { !com.mailchat.util.EmailGrouping.isNoReply(it) } ?: false
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (messageSelectionMode) {
                                    androidx.compose.material3.Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = {
                                            selectedMessageIds = if (isSelected) selectedMessageIds - message.id else selectedMessageIds + message.id
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    ChatBubble(
                                        message = message,
                                        groupedCount = group.count,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(
                                                if (highlightedMessageId == message.id) {
                                                    Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                                                } else {
                                                    Modifier
                                                }
                                            ),
                                        attachments = attachments,
                                        onClick = {
                                            if (messageSelectionMode) {
                                                selectedMessageIds = if (isSelected) selectedMessageIds - message.id else selectedMessageIds + message.id
                                            } else if (message.isStickyNote) {
                                                // Clicking a sticky note opens the editor so the note can be modified.
                                                editingStickyNote = message
                                                stickyNoteText = message.body
                                                stickyNoteColor = message.stickyNoteColor
                                                stickyNoteTargetMessages = emptyList()
                                                showStickyNoteDialog = true
                                            } else {
                                                selectedMessage = message
                                            }
                                        },
                                        onLongClick = {
                                            if (messageSelectionMode) {
                                                selectedMessageIds = if (isSelected) selectedMessageIds - message.id else selectedMessageIds + message.id
                                            } else {
                                                // Long-press enters multi-select mode with only this
                                                // message pre-selected, so further messages can be
                                                // added to the selection right away.
                                                messageSelectionMode = true
                                                selectedMessageIds = setOf(message.id)
                                            }
                                        },
                                        onAttachmentClick = { attachment ->
                                            if (message.spamCategory == "phishing") {
                                                android.widget.Toast.makeText(context, "Anhänge aus Phishing-E-mails können nicht geöffnet werden", android.widget.Toast.LENGTH_SHORT).show()
                                            } else {
                                                openAttachmentSmart(attachment)
                                            }
                                        },
                                        onImageClick = { attachment ->
                                            if (message.spamCategory == "phishing") {
                                                android.widget.Toast.makeText(context, "Anhänge aus Phishing-E-mails können nicht geöffnet werden", android.widget.Toast.LENGTH_SHORT).show()
                                            } else {
                                                openImageFullScreen(attachment)
                                            }
                                        },
                                        senderName = if (!message.isIncoming && isGroupChat) (uiState.contactNames[senderEmailLower] ?: message.from) else null,
                                        senderPhotoUri = if (!message.isIncoming && isGroupChat) uiState.contactPhotos[senderEmailLower] else null,
                                        isGroup = isGroupChat,
                                        isSummarizing = uiState.currentSummarizingMessageId == message.id,
                                        isEncrypted = message.isEncrypted,
                                        verifiedContactKeyCreated = verifiedContactKeyCreated,
                                        pendingSend = uiState.pendingSends[message.id],
                                        onStopSend = { viewModel.stopDelayedSend(message.id) },
                                        queued = message.id in uiState.queuedMessageIds,
                                        // Only incoming emails can be rated: the sender must not be
                                        // able to rate their own outgoing emails (no pen-smiley icon
                                        // there). An existing rating is still shown on outgoing
                                        // messages (handled inside ChatBubble), just not editable.
                                        onRate = if (chatAllowsReply && message.isIncoming) ({ ratingMessage = message }) else null,
                                        // All ratings for this message (one per rater). Used only to
                                        // decide whether the pen-smiley entry point is shown; who
                                        // rated is visible in the details dialog, not in the chat.
                                        ratings = ratingsByMessage[message.messageId].orEmpty(),
                                        // Tapping a tag (spam category other than newsletter/unwanted,
                                        // or the custom tag) opens the message's details dialog.
                                        onShowDetails = { detailsMessage = message },
                                        // Tapping the "Newsletter" or "Ungewollt" tag opens the
                                        // unsubscribe dialog.
                                        onUnsubscribeTag = { unsubMessage = message },
                                        onImportKey = {
                                            val parsed = com.mailchat.crypto.KeyExchangeService.parseQrScanResult(message.bodyFull)
                                            if (parsed != null) {
                                                val (email, fingerprint, pubKey) = parsed
                                                val effectiveEmail = if (email.isNotBlank()) email else message.from.lowercase()
                                                com.mailchat.crypto.CryptoService.addPeer(
                                                    context,
                                                    com.mailchat.crypto.CryptoService.PeerKey(
                                                        email = effectiveEmail,
                                                        publicKeyArmored = pubKey,
                                                        fingerprint = fingerprint,
                                                        pinVerified = false
                                                    )
                                                )
                                                android.widget.Toast.makeText(context, R.string.key_imported, android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                }
                            }
                            }
                        }
                    }
                }

                messageMenuFor?.let { actionMessage ->
                    // Floating menu (centered dialog) instead of a bottom sheet: it is fully
                    // displayed (no cut-off) and has no drag handle. It scrolls if the items
                    // exceed the screen height.
                    Dialog(
                        onDismissRequest = { messageMenuFor = null },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 40.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 8.dp)
                        ) {
                            // Smiley rating (Bewerten): opens a dialog with the smileys. The rating is
                            // shown below the message in the chat; for emails it is forwarded as a
                            // system email, for sticky notes it is stored locally only. The icon is the
                            // laughing smiley (😄) and this item is the first row of the menu.
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        messageMenuFor = null
                                        ratingMessage = actionMessage
                                    }
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "😄",
                                    fontSize = 22.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = if (com.mailchat.util.EmailRating.isValid(actionMessage.rating))
                                        "${stringResource(R.string.rate_email)}: ${actionMessage.rating}"
                                    else stringResource(R.string.rate_email),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            // Mark (Markieren): opens the multi-select mode with this message
                            // already selected, so further messages can be added to the selection.
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        messageMenuFor = null
                                        messageSelectionMode = true
                                        selectedMessageIds = setOf(actionMessage.id)
                                    }
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = LucideIcons.ListChecks,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = stringResource(R.string.mark_message),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        messageMenuFor = null
                                        viewModel.toggleProcessed(actionMessage)
                                    }
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = LucideIcons.CircleCheck,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (actionMessage.isProcessed) 1f else 0.5f)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = stringResource(R.string.mark_processed),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (actionMessage.isProcessed) androidx.compose.ui.graphics.Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        messageMenuFor = null
                                        viewModel.toggleTodo(actionMessage)
                                    }
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Flag,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (actionMessage.isTodo) 1f else 0.5f)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = stringResource(R.string.mark_todo),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (actionMessage.isTodo) androidx.compose.ui.graphics.Color(0xFFF44336) else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        messageMenuFor = null
                                        viewModel.copyFiveLines(actionMessage)
                                    }
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Copy,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = stringResource(R.string.copy_5_lines),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        messageMenuFor = null
                                        // Open the forwarding window (same as the multi-select menu),
                                        // instead of only filling the compose field.
                                        forwardMessage = actionMessage
                                    }
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Forward,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = stringResource(R.string.forward_5_lines),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        messageMenuFor = null
                                        viewModel.toggleSpam(actionMessage)
                                    }
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Flag,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = if (actionMessage.isSpam) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = if (actionMessage.isSpam) stringResource(R.string.not_spam) else stringResource(R.string.mark_spam),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (actionMessage.isSpam) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        messageMenuFor = null
                                        customTagMessage = actionMessage
                                    }
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Tag,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = if (actionMessage.customTag.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = if (actionMessage.customTag.isNotBlank()) "${stringResource(R.string.ai_custom_tags)}: ${actionMessage.customTag}" else stringResource(R.string.ai_custom_tags),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (actionMessage.customTag.isNotBlank()) Color(0xFF1565C0) else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        messageMenuFor = null
                                        viewModel.replyWithFiveLinesQuote(actionMessage)
                                    }
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Reply,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = stringResource(R.string.reply_quote_5),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (aiEnabled) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            messageMenuFor = null
                                            viewModel.summarizeMessage(actionMessage)
                                        }
                                        .padding(horizontal = 24.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = LucideIcons.FileSearch,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Text(
                                        text = stringResource(R.string.ai_summarize),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !uiState.isTranslating) {
                                            messageMenuFor = null
                                            translatedMessage = actionMessage
                                            viewModel.translateMessage(actionMessage)
                                        }
                                        .padding(horizontal = 24.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = LucideIcons.Languages,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = if (uiState.isTranslating) 0.4f else 1f)
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Text(
                                        text = stringResource(R.string.ai_translate),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (uiState.isTranslating) 0.4f else 1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !uiState.isGeneratingSuggestion) {
                                            messageMenuFor = null
                                            replyToneMessage = actionMessage
                                        }
                                        .padding(horizontal = 24.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = LucideIcons.Sparkles,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = if (uiState.isGeneratingSuggestion) 0.4f else 1f)
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Text(
                                        text = stringResource(R.string.ai_reply),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (uiState.isGeneratingSuggestion) 0.4f else 1f)
                                    )
                                }
                            }
                            // Details: shows the email details (all tags + authentication status)
                            // in a dialog. Second-to-last item of the menu, (i) icon.
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        messageMenuFor = null
                                        detailsMessage = actionMessage
                                    }
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = stringResource(R.string.message_details),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        messageMenuFor = null
                                        messageToDelete = actionMessage
                                    }
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Trash2,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = stringResource(R.string.delete),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Smiley rating dialog: all smileys (EmailRating.ALL). Tapping one rates the message
    // (shown below it in the chat); for emails the rating is forwarded as a system email to the
    // contact (chat partner), for sticky notes it is stored locally only.
    ratingMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { ratingMessage = null },
            title = {
                Text(
                    stringResource(
                        if (msg.isStickyNote) R.string.rate_note_dialog_title else R.string.rate_email_dialog_title
                    )
                )
            },
            text = {
                Column(
                    // verticalScroll keeps the dialog usable on short screens now that the smiley
                    // grid can span several rows (13 smileys -> 4 rows of 4).
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    com.mailchat.util.EmailRating.ALL.chunked(4).forEach { rowSmileys ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            rowSmileys.forEach { r ->
                                val isSelected = msg.rating == r
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .clickable {
                                            viewModel.rateMessage(msg, r)
                                            ratingMessage = null
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = r,
                                        style = MaterialTheme.typography.displaySmall
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (com.mailchat.util.EmailRating.isValid(msg.rating)) msg.rating else "–",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    // Info: the rating is sent to the contact immediately (emails only; sticky
                    // notes are rated locally).
                    if (!msg.isStickyNote) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.rate_email_dialog_contact_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { ratingMessage = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Details dialog: shows the email details — all tags of the message and the
    // authentication status (SPF/DKIM/DMARC). Opened from the long-press menu ((i) item).
    detailsMessage?.let { msg ->
        // Sender's key fingerprint, shortened to the first 4 characters, shown as a "verification
        // key" in the encryption and authentication sections. Incoming mail: the sender's (peer's)
        // key; outgoing mail: the user's own key. "" when no key is known (then nothing is shown).
        val senderFpShort = (
            if (msg.isIncoming) {
                com.mailchat.crypto.OpenPgpKeyService.getPeer(context, msg.from)?.fingerprint ?: ""
            } else {
                com.mailchat.crypto.OpenPgpKeyService.getFingerprint(context)
            }
            ).replace(" ", "").uppercase().take(4)
        // All tags currently set on the message (the same tags as the badges below the bubble).
        val tags = mutableListOf<String>()
        if (msg.isProcessed) tags.add(stringResource(R.string.mark_processed))
        if (msg.isTodo) tags.add(stringResource(R.string.mark_todo))
        if (msg.isSpam) {
            tags.add(
                when (msg.spamCategory) {
                    "phishing" -> stringResource(R.string.spam_phishing)
                    "unwanted_ad" -> stringResource(R.string.spam_unwanted)
                    "newsletter" -> stringResource(R.string.spam_newsletter)
                    else -> stringResource(R.string.spam)
                }
            )
        }
        // Ratings (one per rater, e.g. in group chats): show who rated this message. Sticky notes
        // and legacy messages without per-rater rows fall back to the single Message.rating field.
        val msgRatings = ratingsByMessage[msg.messageId].orEmpty()
            .filter { com.mailchat.util.EmailRating.isValid(it.rating) }
        if (msgRatings.isNotEmpty()) {
            msgRatings.forEach { r ->
                val raterLabel = r.raterName.ifBlank { r.raterEmail }
                tags.add(
                    if (raterLabel.isNotBlank()) {
                        "${r.rating} ${stringResource(R.string.rating_by, raterLabel)}"
                    } else {
                        "${r.rating} ${stringResource(R.string.rate_email)}"
                    }
                )
            }
        } else if (com.mailchat.util.EmailRating.isValid(msg.rating)) {
            tags.add("${stringResource(R.string.rate_email)}: ${msg.rating}")
        }
        if (msg.isEncrypted) tags.add(stringResource(R.string.secure_encrypted))
        val effectiveSignatureStatus = resolveSignatureStatus(msg, verifiedContactKeyCreated)
        if (effectiveSignatureStatus.isNotBlank() && effectiveSignatureStatus != "TRUSTED") {
            tags.add(
                when (effectiveSignatureStatus) {
                    "TRUSTED" -> stringResource(R.string.sig_verified)
                    "VERIFIED", "UNVERIFIED" -> stringResource(R.string.sig_unverified)
                    "INVALID" -> stringResource(R.string.sig_invalid)
                    "NOT_SIGNED" -> stringResource(R.string.sig_not_signed)
                    else -> stringResource(R.string.sig_no_key)
                }
            )
        }
        if (!msg.isStickyNote && msg.transcription.isBlank() && msg.summary.isNotBlank()) tags.add("🤖")
        if (msg.customTag.isNotBlank()) tags.add(msg.customTag)
        if (msg.isStickyNote) tags.add(stringResource(R.string.sticky_note_not_sent))
        // Authentication status: message-supplied headers are never a trust decision. Only an
        // explicitly server-verified status can show "Authenticated" or a failure; everything
        // else is shown as "Not verified" (including legacy database rows).
        val (authLabel, authColor) = when {
            msg.authStatus.isBlank() ->
                stringResource(R.string.auth_unknown) to MaterialTheme.colorScheme.onSurfaceVariant
            com.mailchat.util.EmailAuth.isServerVerified(msg.authStatus) &&
                com.mailchat.util.EmailAuth.hasFailure(msg.authStatus) ->
                stringResource(R.string.auth_failed) to Color(0xFFD32F2F)
            com.mailchat.util.EmailAuth.isUnauthenticated(msg.authStatus) ->
                stringResource(R.string.auth_unverified) to Color(0xFFF9A825)
            com.mailchat.util.EmailAuth.isServerVerified(msg.authStatus) ->
                stringResource(R.string.auth_verified) to Color(0xFF4CAF50)
            else ->
                stringResource(R.string.auth_unverified) to Color(0xFFF9A825)
        }
        // Recipient: for incoming mail the user's own address, for outgoing mail the chat
        // participant (a group chat shows the group's address list).
        val recipient = if (msg.isIncoming) uiState.accountEmail
            else uiState.chat?.participantEmail
        // Attachments (names only) and total size (body + attachments, the same calculation as
        // the compose size warning).
        val msgAttachments = uiState.attachmentsByMessage[msg.id] ?: emptyList()
        val msgSize = msg.bodyFull.toByteArray().size.toLong() + msgAttachments.sumOf { it.sizeBytes }
        val readReceiptLabel = when (msg.readReceiptStatus) {
            com.mailchat.util.ReadReceipt.STATUS_READ -> stringResource(R.string.read_receipt_read)
            com.mailchat.util.ReadReceipt.STATUS_DECLINED -> stringResource(R.string.read_receipt_declined)
            com.mailchat.util.ReadReceipt.STATUS_FAILED -> stringResource(R.string.read_receipt_failed)
            com.mailchat.util.ReadReceipt.STATUS_UNKNOWN -> stringResource(R.string.read_receipt_unknown)
            else -> stringResource(R.string.read_receipt_requested)
        }
        AlertDialog(
            onDismissRequest = { detailsMessage = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.message_details))
                    Spacer(modifier = Modifier.width(8.dp))
                    com.mailchat.ui.component.HelpIcon(
                        title = stringResource(R.string.message_details),
                        text = stringResource(R.string.help_details_text)
                    )
                }
            },
            text = {
                DetailTable(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.details_from),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(110.dp)
                        )
                        Text(
                            text = msg.from,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (!recipient.isNullOrBlank()) {
                        Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                            Text(
                                text = stringResource(R.string.details_to),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(110.dp)
                            )
                            Text(
                                text = recipient,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.details_subject),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(110.dp)
                        )
                        Text(
                            text = msg.subject.ifBlank { "—" },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.details_date),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(110.dp)
                        )
                        Text(
                            text = DateUtils.formatFull(msg.timestamp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (msg.cc.isNotBlank()) {
                        Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                            Text(
                                text = stringResource(R.string.details_cc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(110.dp)
                            )
                            Text(
                                text = msg.cc,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    if (msg.bcc.isNotBlank()) {
                        Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                            Text(
                                text = stringResource(R.string.details_bcc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(110.dp)
                            )
                            Text(
                                text = msg.bcc,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.details_size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(110.dp)
                        )
                        Text(
                            text = formatFileSize(msgSize),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.details_encryption),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(110.dp)
                        )
                        Text(
                            text = stringResource(
                                if (msg.isEncrypted) R.string.secure_encrypted else R.string.encryption_none
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (msg.isEncrypted) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (msg.readReceiptRequested || msg.readReceiptStatus.isNotBlank()) {
                        Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                            Text(
                                text = stringResource(R.string.details_read_receipt),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(110.dp)
                            )
                            Text(
                                text = readReceiptLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (msg.readReceiptStatus == com.mailchat.util.ReadReceipt.STATUS_READ) {
                                    Color(0xFF4CAF50)
                                } else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (msg.readReceiptAt > 0) {
                            Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                                Text(
                                    text = stringResource(R.string.details_read_receipt_at),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(110.dp)
                                )
                                Text(
                                    text = buildString {
                                        append(DateUtils.formatFull(msg.readReceiptAt))
                                        if (msg.readReceiptBy.isNotBlank()) append(" · ").append(msg.readReceiptBy)
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        if (msg.readReceiptSentAt > 0) {
                            Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                                Text(
                                    text = stringResource(R.string.details_read_receipt_sent),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(110.dp)
                                )
                                Text(
                                    text = DateUtils.formatFull(msg.readReceiptSentAt),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                    if (msg.transcription.isNotBlank()) {
                        Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                            Text(
                                text = stringResource(R.string.details_transcription),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(110.dp)
                            )
                            Text(
                                text = com.mailchat.util.EmailStatusText.quotedTranscription(msg.transcription),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    // Verification key: the sender's key fingerprint (first 4 characters), shown
                    // when a key is known for the sender.
                    if (senderFpShort.isNotBlank()) {
                        Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                            Text(
                                text = stringResource(R.string.verification_key),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(110.dp)
                            )
                            Text(
                                text = senderFpShort,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    if (msg.isSpam) {
                        Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                            Text(
                                text = stringResource(R.string.details_spam),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(110.dp)
                            )
                            Text(
                                text = when (msg.spamCategory) {
                                    "phishing" -> stringResource(R.string.spam_phishing)
                                    "unwanted_ad" -> stringResource(R.string.spam_unwanted)
                                    "newsletter" -> stringResource(R.string.spam_newsletter)
                                    else -> stringResource(R.string.spam)
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    if (msgAttachments.isNotEmpty()) {
                        Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                            Text(
                                text = stringResource(R.string.details_attachments),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(110.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                msgAttachments.forEach { att ->
                                    Text(
                                        text = att.fileName,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.details_tags),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (tags.isEmpty()) {
                        Text(
                            text = stringResource(R.string.details_no_tags),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        tags.forEach { tag ->
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 1.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.details_authentication),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        com.mailchat.ui.component.HelpIcon(
                            title = stringResource(R.string.details_authentication),
                            text = stringResource(R.string.help_auth_text)
                        )
                    }
                    Text(
                        text = authLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = authColor
                    )
                    if (effectiveSignatureStatus == "TRUSTED") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.details_verification),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(110.dp)
                            )
                            Icon(
                                imageVector = LucideIcons.CircleCheck,
                                contentDescription = stringResource(R.string.sig_manually_verified),
                                modifier = Modifier.size(16.dp),
                                tint = Color(0xFF4CAF50)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.sig_manually_verified),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF4CAF50)
                            )
                        }
                    }
                    // Verification key: the sender's key fingerprint (first 4 characters), shown
                    // when a key is known for the sender.
                    if (senderFpShort.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${stringResource(R.string.verification_key)}: $senderFpShort",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { detailsMessage = null }) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }

    // Newsletter unsubscribe dialog, opened by tapping the green "Newsletter" tag in the chat.
    // Same behaviour as in the full email view: mailto: sends directly without compose,
    // https: opens the browser (fallback: show the URL as a toast).
    unsubMessage?.let { msg ->
        NewsletterUnsubscribeDialog(
            listUnsubscribe = msg.listUnsubscribe,
            onDismiss = { unsubMessage = null },
            onMailto = {
                unsubMessage = null
                viewModel.unsubscribeFromNewsletter(msg)
            },
            onUrl = { url ->
                unsubMessage = null
                try {
                    context.startActivity(
                        android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(url)
                        )
                    )
                } catch (_: Exception) {
                    android.widget.Toast.makeText(context, url, android.widget.Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    translatedMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { translatedMessage = null },
            title = { Text(stringResource(R.string.ai_translation)) },
            text = {
                if (uiState.isTranslating) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(stringResource(R.string.ai_translating))
                    }
                } else if (uiState.translationError.isNotBlank()) {
                    Text(uiState.translationError)
                } else if (uiState.translationText.isBlank()) {
                    Text(stringResource(R.string.ai_translation_empty))
                } else {
                    // Selectable so the user can mark parts of the translation and copy them,
                    // and scrollable so long translations can be read in full.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        SelectionContainer {
                            Text(uiState.translationText)
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    if (uiState.translationText.isNotBlank()) {
                        TextButton(onClick = {
                            val cm = android.content.ClipData.newPlainText("translation", uiState.translationText)
                            val cmService = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cmService.setPrimaryClip(cm)
                            android.widget.Toast.makeText(context, context.getString(R.string.copied_to_clipboard), android.widget.Toast.LENGTH_SHORT).show()
                        }) { Text(stringResource(R.string.copy)) }
                    }
                    TextButton(onClick = { translatedMessage = null }) { Text(stringResource(R.string.close)) }
                }
            }
        )
    }

    // Grammar-check dialog (KI-Grammatik-Korrektur): shows the corrected version of the text
    // currently being composed, with actions to apply it back to the field or copy it.
    if (showGrammarDialog) {
        AlertDialog(
            onDismissRequest = { showGrammarDialog = false },
            title = { Text(stringResource(R.string.ai_grammar)) },
            text = {
                if (uiState.isCorrectingGrammar) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(stringResource(R.string.ai_grammar_checking))
                    }
                } else if (uiState.grammarError.isNotBlank()) {
                    Text(uiState.grammarError)
                } else if (uiState.grammarText.isBlank()) {
                    Text(stringResource(R.string.ai_grammar_no_changes))
                } else {
                    // Selectable so the user can mark parts and copy them, and scrollable so long
                    // corrected texts can be read in full.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        SelectionContainer {
                            Text(uiState.grammarText)
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showGrammarDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
            confirmButton = {
                if (uiState.grammarText.isNotBlank()) {
                    Row {
                        TextButton(onClick = {
                            val cm = android.content.ClipData.newPlainText("grammar", uiState.grammarText)
                            val cmService = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cmService.setPrimaryClip(cm)
                            android.widget.Toast.makeText(context, context.getString(R.string.copied_to_clipboard), android.widget.Toast.LENGTH_SHORT).show()
                        }) { Text(stringResource(R.string.copy)) }
                        TextButton(onClick = {
                            viewModel.applyGrammarCorrection()
                            showGrammarDialog = false
                        }) { Text(stringResource(R.string.ai_grammar_apply)) }
                    }
                }
            }
        )
    }

    // Consume the appointments detected in the compose text (AI menu → "KI-Termin"): a single
    // detection opens the "send as appointment / add to calendar" choice, multiple detections
    // open a picker first. The one-shot state is cleared immediately.
    LaunchedEffect(uiState.composeApptDetected) {
        val results = uiState.composeApptDetected
        if (results.isEmpty()) return@LaunchedEffect
        viewModel.clearComposeApptDetected()
        if (results.size == 1) {
            pendingApptAction = results[0] to selectedSubject
        } else {
            composeApptChoices = results
        }
    }

    // Multiple appointments detected in the compose text: let the user pick one before the
    // "send as appointment / add to calendar" choice. (An `if` + `for` loop is used instead of
    // `let`/`forEach` because those are regular lambdas and would leave the composable context.)
    val composeApptChoicesList = composeApptChoices
    if (composeApptChoicesList != null) {
        AlertDialog(
            onDismissRequest = { composeApptChoices = null },
            title = { Text(stringResource(R.string.select_appointment)) },
            text = {
                Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
                    for (appt in composeApptChoicesList) {
                        val dateLabel = try {
                            val parsed = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).parse(appt.date)
                            if (parsed != null) {
                                java.text.SimpleDateFormat("d.M.yyyy", java.util.Locale.getDefault()).format(parsed)
                            } else appt.date
                        } catch (_: Exception) { appt.date }
                        ListItem(
                            headlineContent = { Text(appt.title) },
                            supportingContent = {
                                val loc = if (appt.location.isNotBlank()) " · 📍 ${appt.location}" else ""
                                Text("$dateLabel · ${appt.time}$loc")
                            },
                            modifier = Modifier.clickable {
                                composeApptChoices = null
                                // Same choice as for a single detection: send as poll or own calendar.
                                pendingApptAction = appt to selectedSubject
                            }
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { composeApptChoices = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Translation dialog for the text currently being composed (AI menu → "KI-Übersetzen"):
    // shows the translation with actions to apply it back to the compose field or copy it.
    if (showComposeTranslateDialog) {
        AlertDialog(
            onDismissRequest = { showComposeTranslateDialog = false },
            title = { Text(stringResource(R.string.ai_translate)) },
            text = {
                if (uiState.isTranslatingCompose) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(stringResource(R.string.ai_translating))
                    }
                } else if (uiState.composeTranslationError.isNotBlank()) {
                    Text(uiState.composeTranslationError)
                } else if (uiState.composeTranslationText.isBlank()) {
                    Text(stringResource(R.string.ai_translation_empty))
                } else {
                    // Selectable so the user can mark parts of the translation and copy them,
                    // and scrollable so long translations can be read in full.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        SelectionContainer {
                            Text(uiState.composeTranslationText)
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showComposeTranslateDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
            confirmButton = {
                if (uiState.composeTranslationText.isNotBlank()) {
                    Row {
                        TextButton(onClick = {
                            val cm = android.content.ClipData.newPlainText("translation", uiState.composeTranslationText)
                            val cmService = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cmService.setPrimaryClip(cm)
                            android.widget.Toast.makeText(context, context.getString(R.string.copied_to_clipboard), android.widget.Toast.LENGTH_SHORT).show()
                        }) { Text(stringResource(R.string.copy)) }
                        TextButton(onClick = {
                            viewModel.applyComposeTranslation()
                            showComposeTranslateDialog = false
                        }) { Text(stringResource(R.string.ai_translate_apply)) }
                    }
                }
            }
        )
    }

    customTagMessage?.let { targetMessage ->
        val tags = com.mailchat.util.SettingsUtils.getCustomTags(androidx.compose.ui.platform.LocalContext.current).filter { it.name.isNotBlank() }
        AlertDialog(
            onDismissRequest = { customTagMessage = null },
            title = { Text(stringResource(R.string.ai_custom_tags)) },
            text = {
                Column {
                    tags.forEach { tag ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setCustomTag(targetMessage, tag.name)
                                    customTagMessage = null
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                LucideIcons.Tag,
                                contentDescription = null,
                                tint = if (targetMessage.customTag == tag.name) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = tag.name,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.setCustomTag(targetMessage, "")
                                customTagMessage = null
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            LucideIcons.X,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.cancel),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { customTagMessage = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    uiState.encryptionErrorDialog?.let {
        // Not dismissible via back button or outside tap: the user must explicitly
        // confirm with "Ja" (send unencrypted) or "Nein" (abort).
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.encryption_error_title)) },
            text = { Text(stringResource(R.string.encryption_error_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.dismissEncryptionErrorDialog()
                    viewModel.retryEncryptionErrorUnencrypted()
                }) {
                    Text(stringResource(R.string.yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissEncryptionErrorDialog() }) {
                    Text(stringResource(R.string.no))
                }
            }
        )
    }

    // Delayed-send dialog (Settings -> Mail -> Delayed send = "Ask before each send"):
    // lets the user pick when the email should go out. Dismissing it keeps the compose text.
    if (uiState.showDelayedSendDialog) {
        var showSendDatePicker by remember { mutableStateOf(false) }
        var showSendTimePicker by remember { mutableStateOf(false) }
        var sendDate by remember { mutableStateOf(java.time.LocalDate.now().toString()) }
        var sendTime by remember { mutableStateOf("20:00") }
        AlertDialog(
            onDismissRequest = { viewModel.dismissDelayedSendDialog() },
            title = { Text(stringResource(R.string.delayed_send_dialog_title)) },
            text = {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.sendWithDelay(0) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = LucideIcons.Send,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(stringResource(R.string.delayed_send_now))
                    }
                    listOf(1, 5, 10, 30, 60).forEach { minutes ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.sendWithDelay(minutes * 60_000L) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = LucideIcons.Clock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(stringResource(R.string.delayed_send_in_minutes, minutes))
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showSendDatePicker = true }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = LucideIcons.Calendar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(stringResource(R.string.delayed_send_at_time))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { viewModel.dismissDelayedSendDialog() }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
        if (showSendDatePicker) {
            val state = androidx.compose.material3.rememberDatePickerState(
                initialSelectedDateMillis = apptDateToMillis(sendDate)
            )
            androidx.compose.material3.DatePickerDialog(
                onDismissRequest = { showSendDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        state.selectedDateMillis?.let { sendDate = apptMillisToDate(it) }
                        showSendDatePicker = false
                        showSendTimePicker = true
                    }) { Text(stringResource(R.string.ok)) }
                },
                dismissButton = {
                    TextButton(onClick = { showSendDatePicker = false }) { Text(stringResource(R.string.cancel)) }
                }
            ) {
                androidx.compose.material3.DatePicker(state = state)
            }
        }
        if (showSendTimePicker) {
            ApptTimePickerDialog(
                initialTime = sendTime,
                onDismiss = { showSendTimePicker = false },
                onConfirm = { time ->
                    showSendTimePicker = false
                    val (h, m) = apptTimeParts(time)
                    val selected = try {
                        java.time.LocalDate.parse(sendDate)
                            .atTime(h, m)
                            .atZone(java.time.ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                    } catch (_: Exception) {
                        System.currentTimeMillis()
                    }
                    viewModel.sendWithDelay((selected - System.currentTimeMillis()).coerceAtLeast(0L))
                }
            )
        }
    }

    if (showSpamCategoryDialog) {
        val spamCategories = listOf(
            "ham" to stringResource(R.string.spam_ham),
            "newsletter" to stringResource(R.string.spam_newsletter),
            "unwanted_ad" to stringResource(R.string.spam_unwanted),
            "phishing" to stringResource(R.string.spam_phishing)
        )
        // Whole-conversation mode (header button) targets all incoming messages of the chat
        // (ignoring any active search filter); single-message mode (full email view) targets the
        // one open message; selection mode targets only the selected messages.
        val targetMessages = if (spamDialogWholeChat) {
            uiState.messages.filter { it.isIncoming }
        } else if (spamDialogSingleMessage != null) {
            listOfNotNull(uiState.messages.firstOrNull { it.id == spamDialogSingleMessage?.id })
        } else {
            filteredMessages.filter { it.id in selectedMessageIds }
        }
        AlertDialog(
            onDismissRequest = {
                showSpamCategoryDialog = false
                spamDialogSingleMessage = null
            },
            title = { Text(stringResource(R.string.spam_category)) },
            text = {
                Column {
                    spamCategories.forEach { (value, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setSpamCategoryForMessages(targetMessages, value)
                                    showSpamCategoryDialog = false
                                    spamDialogSingleMessage = null
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                LucideIcons.Flag,
                                contentDescription = null,
                                tint = when (value) {
                                    "phishing" -> Color(0xFFD32F2F)
                                    "unwanted_ad" -> Color(0xFFF9A825)
                                    "newsletter" -> Color(0xFF388E3C)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(text = label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    // Custom tags section (single-message mode only): the same dialog also lets
                    // the user set the custom tag for this message, so one button covers both
                    // the spam category and the own tags.
                    val singleMsg = spamDialogSingleMessage
                    if (singleMsg != null) {
                        val tags = com.mailchat.util.SettingsUtils
                            .getCustomTags(androidx.compose.ui.platform.LocalContext.current)
                            .filter { it.name.isNotBlank() }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.ai_custom_tags),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        tags.forEach { tag ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.setCustomTag(singleMsg, tag.name)
                                        showSpamCategoryDialog = false
                                        spamDialogSingleMessage = null
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    LucideIcons.Tag,
                                    contentDescription = null,
                                    tint = if (singleMsg.customTag == tag.name) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(text = tag.name, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setCustomTag(singleMsg, "")
                                    showSpamCategoryDialog = false
                                    spamDialogSingleMessage = null
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                LucideIcons.X,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(text = stringResource(R.string.cancel), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = {
                    showSpamCategoryDialog = false
                    spamDialogSingleMessage = null
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    selectedMessage?.let { message ->
        val liveMessage = uiState.messages.firstOrNull { it.id == message.id } ?: message
        val attachments = uiState.attachmentsByMessage[liveMessage.id] ?: emptyList()
        val toAddress = if (liveMessage.isIncoming) {
            uiState.accountEmail ?: ""
        } else {
            uiState.chat?.participantEmail ?: ""
        }
        val visibleIndex = filteredMessages.indexOfFirst { it.id == liveMessage.id }
        val navigationMessages = if (visibleIndex >= 0) filteredMessages else uiState.messages
        val msgIndex = if (visibleIndex >= 0) {
            visibleIndex
        } else {
            uiState.messages.indexOfFirst { it.id == liveMessage.id }
        }
        FullEmailView(
            message = liveMessage,
            toAddress = toAddress,
            attachments = attachments,
            // All ratings for this message (one per rater), shown in the header as "who rated".
            ratings = ratingsByMessage[liveMessage.messageId].orEmpty(),
            noReply = uiState.chat?.let { EmailGrouping.isNoReply(it) } ?: false,
            onBack = {
                returnToMessageId = liveMessage.id
                selectedMessage = null
            },
            onReplyWithQuote = { msg ->
                viewModel.replyWithQuote(msg)
                selectedMessage = null
            },
            onReply = { msg ->
                viewModel.replyWithQuote(msg)
                val subj = msg.subject
                val reSubject = if (subj.startsWith("Re:", ignoreCase = true)) subj else "Re: $subj"
                selectedSubject = reSubject
                viewModel.onSubjectChange(reSubject)
                selectedMessage = null
                viewModel.openFullCompose()
            },
            onReplyAll = { msg ->
                viewModel.replyAll(msg)
                val subj = msg.subject
                val reSubject = if (subj.startsWith("Re:", ignoreCase = true)) subj else "Re: $subj"
                selectedSubject = reSubject
                viewModel.onSubjectChange(reSubject)
                selectedMessage = null
                viewModel.openFullCompose()
            },
            onForward = { msg ->
                // Keep the explicit forward dialog for the detail-email view. Its recipient
                // field is passed directly to forwardTo; the full compose fallback would
                // otherwise use the chat participant (often the original sender).
                forwardMessage = msg
                selectedMessage = null
            },
            onForwardPoll = startForwardPoll,
            onRecycle = startRecycle,
            isSpamNow = liveMessage.isSpam,
            spamCategory = liveMessage.spamCategory,
            onShowSpamCategory = {
                spamDialogSingleMessage = liveMessage
                showSpamCategoryDialog = true
            },
            onMarkAsPhishing = { msg ->
                viewModel.setSpamCategoryForMessages(listOf(msg), "phishing")
            },
            customTag = liveMessage.customTag,
            isStarredNow = liveMessage.isStarred,
            onToggleStarred = { viewModel.toggleStarred(liveMessage) },
            onDeleteMessage = { msg ->
                selectedMessage = null
                messageToDelete = msg
            },
            isTodoNow = liveMessage.isTodo,
            onToggleTodo = { viewModel.toggleTodo(liveMessage) },
            onShowRawSource = { viewModel.loadRawSource(liveMessage, toAddress) },
            onSaveDecryptedToSent = { msg -> viewModel.saveDecryptedToSent(msg) },
            onOpenAttachment = openAttachmentSmart,
            onOpenImage = openImageFullScreen,
            onPrevious = {
                if (msgIndex > 0) selectedMessage = navigationMessages[msgIndex - 1]
            },
            onNext = {
                if (msgIndex in navigationMessages.indices && msgIndex < navigationMessages.size - 1) {
                    selectedMessage = navigationMessages[msgIndex + 1]
                }
            },
            viewModel = viewModel,
            onApptAction = { appt, subject ->
                pendingApptAction = appt to subject
            }
        )
    }

    // Full-screen zoomable image viewer (tapped image in the chat).
    fullScreenImage?.let { file ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            ZoomableImage(
                file.absolutePath,
                Modifier.fillMaxSize(),
                onEdit = { cropped ->
                    // Pencil icon: open the visible image area in the drawing window for editing.
                    drawingInitialImage = cropped
                    drawingInitialName = file.name
                    fullScreenImage = null
                    showDrawingScreen = true
                }
            )
            IconButton(
                onClick = { fullScreenImage = null },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Icon(
                    LucideIcons.X,
                    contentDescription = stringResource(R.string.close),
                    tint = Color.White
                )
            }
        }
    }

    if (uiState.fullComposeOpen && selectedMessage == null) {
        FullComposeOverlay(
            fromAddress = uiState.accountEmail ?: "",
            toValue = uiState.selectedRecipient ?: "",
            subject = selectedSubject,
            ccValue = uiState.composeCc,
            bccValue = uiState.composeBcc,
            body = uiState.composeText,
            hasQuote = uiState.replyQuote != null,
            quoteEnabled = uiState.quoteEnabled,
            isSending = uiState.isSending,
            attachments = uiState.composeAttachments,
            isRecording = isRecording,
            recordingSeconds = recordingSeconds,
            isGeneratingSuggestion = uiState.isGeneratingSuggestion,
            aiSuggestion = uiState.aiSuggestion,
            isSuggestingSubject = uiState.isSuggestingSubject,
            onSuggestSubject = { viewModel.suggestSubjectForCompose() },
            onClose = { viewModel.closeFullCompose() },
            onSend = {
                viewModel.send(to = uiState.selectedRecipient?.takeIf { it.isNotBlank() }, subject = selectedSubject.takeIf { it.isNotBlank() })
            },
            onToChange = { viewModel.setSelectedRecipient(it) },
            onSubjectChange = {
                selectedSubject = it
                viewModel.onSubjectChange(it)
            },
            onCcChange = { viewModel.setComposeCc(it) },
            onBccChange = { viewModel.setComposeBcc(it) },
            onBodyChange = { viewModel.onComposeTextChange(it) },
            onToggleQuote = { viewModel.toggleQuote() },
            onRemoveAttachment = { viewModel.removeComposeAttachment(it) },
            onPickFile = { filePicker.launch(arrayOf("*/*")) },
            onCompress = { viewModel.createCompressedAttachment(it) },
            onRecordStart = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    if (VoiceRecorder.start(context) != null) isRecording = true
                } else {
                    recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onRecordStop = {
                if (isRecording) {
                    val file = VoiceRecorder.stop()
                    isRecording = false
                    if (file != null) viewModel.addComposeAttachment(file)
                }
            },
            onGenerateAi = { showComposeAiTone = true },
            onApplyAi = {
                // The compose text may already be HTML (rich-text editor) — in that case the
                // plain-text AI suggestion is appended as an HTML paragraph.
                val current = uiState.composeText
                val merged = when {
                    current.isBlank() -> uiState.aiSuggestion
                    com.mailchat.network.SmtpService.looksLikeHtml(current) ->
                        current + "<p>" +
                            com.mailchat.network.SmtpService.escapeHtml(uiState.aiSuggestion).replace("\n", "<br>") +
                            "</p>"
                    else -> "$current\n\n${uiState.aiSuggestion}"
                }
                viewModel.onComposeTextChange(merged)
                viewModel.clearAiSuggestion()
            },
            onClearAi = { viewModel.clearAiSuggestion() },
            onGrammarCheck = {
                showGrammarDialog = true
                viewModel.correctGrammarForCompose()
            },
            contacts = uiState.contacts,
            smtpAccounts = uiState.smtpAccounts,
            fromAccountId = uiState.composeFromAccountId,
            onFromChange = { viewModel.setComposeFrom(it) },
            templates = com.mailchat.util.SettingsUtils.getTemplates(context),
            onApplyTemplate = { template ->
                // Mail-merge the template with the recipient's contact data (system address
                // book) and fill the subject + body. Falls back to the chat partner when the
                // recipient field is still empty.
                val contactEmail = uiState.selectedRecipient?.takeIf { it.isNotBlank() }
                    ?: uiState.chat?.participantEmail?.takeIf { it.isNotBlank() }
                    ?: ""
                scope.launch {
                    val (subject, body) = viewModel.mergeTemplate(template, contactEmail)
                    selectedSubject = subject
                    viewModel.onSubjectChange(subject)
                    viewModel.onComposeTextChange(body)
                }
            }
        )
    }

    // "Wo bist Du?" confirmation: explains that the auto-reply only works when the recipient
    // granted the location permission AND enabled auto-replies for this contact in their app.
    if (showWhereAreYouConfirm) {
        val whereAreYouContactName = uiState.chat?.participantName?.takeIf { it.isNotBlank() }
            ?: uiState.contactName?.takeIf { it.isNotBlank() }
            ?: (uiState.chat?.participantEmail ?: "")
        AlertDialog(
            onDismissRequest = { showWhereAreYouConfirm = false },
            title = { Text(stringResource(R.string.where_are_you)) },
            text = { Text(stringResource(R.string.where_are_you_confirm_hint)) },
            confirmButton = {
                TextButton(onClick = {
                    showWhereAreYouConfirm = false
                    viewModel.sendLocationRequest(whereAreYouContactName)
                }) {
                    Text(stringResource(R.string.send))
                }
            },
            dismissButton = {
                TextButton(onClick = { showWhereAreYouConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Sticky note (Notizzettel): a local note written into the chat, never sent as an email.
    // The dialog background follows the selected note color. The help icon lives here (moved
    // out of the chat header). In "pin under" mode (opened from "Bearbeiten" with a selection)
    // the SAME note is pinned under each selected message.
    if (showStickyNoteDialog) {
        val noteColor = com.mailchat.util.StickyNoteColors.byKey(stickyNoteColor)
        val isPinMode = stickyNoteTargetMessages.isNotEmpty()
        AlertDialog(
            onDismissRequest = {
                showStickyNoteDialog = false
                editingStickyNote = null
                stickyNoteTargetMessages = emptyList()
            },
            containerColor = noteColor.bubbleLight,
            titleContentColor = noteColor.textLight,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        LucideIcons.StickyNote,
                        contentDescription = null,
                        tint = noteColor.textLight,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(noteColor.accent)
                            .padding(4.dp)
                            .size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(
                            when {
                                editingStickyNote != null -> R.string.sticky_note_edit
                                isPinMode -> R.string.sticky_note_pin
                                else -> R.string.sticky_note
                            }
                        )
                    )
                    Spacer(Modifier.weight(1f))
                    // Help icon moved here from the chat header.
                    com.mailchat.ui.component.HelpIcon(
                        title = stringResource(R.string.help_sticky_note_title),
                        text = stringResource(R.string.help_sticky_note_text)
                    )
                }
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = stickyNoteText,
                        onValueChange = { stickyNoteText = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.sticky_note_hint)) },
                        minLines = 3,
                        maxLines = 8,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = noteColor.bubbleLight,
                            unfocusedContainerColor = noteColor.bubbleLight
                        )
                    )
                    Spacer(Modifier.height(8.dp))
                    // Color picker: yellow (default), pink, orange, purple.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        com.mailchat.util.StickyNoteColors.ALL.forEach { color ->
                            val isSelected = color.key == stickyNoteColor
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(color.accent)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) noteColor.textLight else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { stickyNoteColor = color.key },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        LucideIcons.Check,
                                        contentDescription = color.labelDe,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(
                            if (isPinMode) R.string.sticky_note_pin_hint else R.string.sticky_note_not_sent
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = noteColor.textLight.copy(alpha = 0.7f)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (stickyNoteText.isNotBlank()) {
                            val editing = editingStickyNote
                            if (editing != null) {
                                viewModel.updateStickyNote(editing, stickyNoteText.trim(), stickyNoteColor)
                            } else if (isPinMode) {
                                viewModel.saveStickyNoteUnderMessages(
                                    stickyNoteTargetMessages,
                                    stickyNoteText.trim(),
                                    stickyNoteColor
                                )
                            } else {
                                viewModel.saveStickyNote(stickyNoteText.trim(), stickyNoteColor)
                            }
                            showStickyNoteDialog = false
                            editingStickyNote = null
                            stickyNoteTargetMessages = emptyList()
                        }
                    },
                    enabled = stickyNoteText.isNotBlank()
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showStickyNoteDialog = false
                    editingStickyNote = null
                    stickyNoteTargetMessages = emptyList()
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showPollEditor) {
        PollEditor(
            isSending = uiState.isSending,
            listMode = pollEditorListMode,
            // Forwarding/recycling a poll: pre-filled with the original poll's data.
            initial = forwardPollInitial,
            initialAttachments = editorAttachments,
            onDismiss = {
                showPollEditor = false
                pollEditorListMode = false
                editorAttachments = emptyList()
                forwardPollInitial = null
                forwardResultsText = null
                pollTargetChat = null
            },
            onCreate = { title, question, options, optionImages, attachments, appearance, multi, numberMode, personMode ->
                val listMode = pollEditorListMode
                showPollEditor = false
                pollEditorListMode = false
                editorAttachments = emptyList()
                val results = forwardResultsText
                forwardPollInitial = null
                forwardResultsText = null
                // pollTargetChat is set in the recipient picker (forwarding flow); null means
                // "use the current chat". A contact that is not in the chats has id = 0: pass its
                // email so the poll is sent to that contact.
                val targetChatId = pollTargetChat?.takeIf { it.id != 0L }?.id
                val targetEmail = pollTargetChat?.takeIf { it.id == 0L }?.participantEmail
                pollTargetChat = null
                viewModel.createPoll(
                    title, question, options, multi, numberMode, personMode,
                    targetChatId = targetChatId, targetEmail = targetEmail,
                    forwardedResults = results, optionImages = optionImages, attachments = attachments, appearance = appearance, listMode = listMode
                )
                // The poll is a standalone email — close the compose overlay for a clean flow.
                viewModel.closeFullCompose()
            }
        )
    }

    if (showAppointmentEditor) {
        AppointmentEditor(
            isSending = uiState.isSending,
            initial = appointmentEditorInitial,
            initialAttachments = editorAttachments,
            onDismiss = {
                showAppointmentEditor = false
                appointmentEditorInitial = null
                editorAttachments = emptyList()
                forwardResultsText = null
            },
            onCreate = { title, question, startDate, startTime, endDate, endTime, allDay, location, image, attachments, appearance ->
                showAppointmentEditor = false
                appointmentEditorInitial = null
                editorAttachments = emptyList()
                val results = forwardResultsText
                forwardResultsText = null
                // apptTargetChat is set only in the AI flow (recipient/group picked first);
                // null in the "+"-menu flow means "use the current chat". A contact that is not
                // in the chats has id = 0: pass its email so the poll is sent to that contact.
                val targetChatId = apptTargetChat?.takeIf { it.id != 0L }?.id
                val targetEmail = apptTargetChat?.takeIf { it.id == 0L }?.participantEmail
                apptTargetChat = null
                viewModel.createAppointment(
                    title, question, startDate, startTime, endDate, endTime, allDay, location,
                    targetChatId, targetEmail, forwardedResults = results, image = image, attachments = attachments, appearance = appearance
                )
                // The appointment is a standalone email — close the compose overlay for a clean flow.
                viewModel.closeFullCompose()
            }
        )
    }

    // Drawing (Zeichnung/Bild): full-screen finger-drawing canvas. The saved PNG is stored in
    // the Pictures folder and attached to the email being composed — unless the contact is
    // blocked (no-reply / phishing), where there is no compose area to attach it to.
    if (showDrawingScreen) {
        DrawingScreen(
            onDismiss = {
                showDrawingScreen = false
                drawingInitialImage = null
                drawingInitialName = null
            },
            onConfirm = { file ->
                showDrawingScreen = false
                drawingInitialImage = null
                drawingInitialName = null
                if (!isNoReply && !hasPhishing) {
                    viewModel.addComposeAttachment(file)
                }
            },
            initialImage = drawingInitialImage,
            initialImageName = drawingInitialName
        )
    }

    // AI appointment detected: let the user choose between sending it as an appointment poll
    // (Termin-Umfrage) or adding it to their own calendar.
    val pendingApptActionValue = pendingApptAction
    if (pendingApptActionValue != null) {
        val (appt, subject) = pendingApptActionValue
        // Captured here (composable context) because the onClick lambdas below are not composable.
        val apptContext = LocalContext.current
        val apptCreateEventLabel = stringResource(R.string.create_event)
        AlertDialog(
            onDismissRequest = { pendingApptAction = null },
            title = { Text(stringResource(R.string.appt_ai_title)) },
            text = {
                Column {
                    Text(appt.title)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${appt.date} · ${appt.time} (${appt.durationMin} min)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (appt.location.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "📍 ${appt.location}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingApptAction = null
                    // Remember the appointment for the editor, then let the user choose the
                    // recipient/group before the editor opens.
                    appointmentEditorInitial = AppointmentInitial(
                        title = appt.title,
                        startDate = appt.date,
                        startTime = appt.time,
                        endDate = appt.date,
                        endTime = addMinutesToTime(appt.time, appt.durationMin),
                        location = appt.location
                    )
                    apptTargetChat = null
                    showApptChatPicker = true
                }) {
                    Text(stringResource(R.string.appt_ai_send))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        pendingApptAction = null
                        launchCalendarEventInsert(apptContext, appt, subject, apptCreateEventLabel)
                    }) {
                        Text(stringResource(R.string.appt_ai_calendar))
                    }
                    TextButton(onClick = { pendingApptAction = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        )
    }

    // Recipient/group picker shown before starting an appointment poll from an AI-detected
    // appointment. The chosen chat is stored in apptTargetChat and used by createAppointment.
    if (showApptChatPicker) {
        AlertDialog(
            onDismissRequest = { showApptChatPicker = false },
            title = { Text(stringResource(R.string.appt_pick_recipient)) },
            text = {
                val filteredApptChats = apptPickerChats
                    .filter { chat ->
                        apptPickerQuery.isBlank() ||
                            chat.participantName.contains(apptPickerQuery, ignoreCase = true) ||
                            chat.participantEmail.contains(apptPickerQuery, ignoreCase = true)
                    }
                    .sortedBy { apptPickerDisplayName(it).lowercase() }
                Column {
                    OutlinedTextField(
                        value = apptPickerQuery,
                        onValueChange = { apptPickerQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.search)) },
                        leadingIcon = { Icon(LucideIcons.Search, contentDescription = null) },
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    // Free-form destination address: when the query looks like an email address
                    // that is not an existing chat, offer to use it directly — so any Zieladresse
                    // can be entered, not just contacts that already have a chat.
                    val trimmedPickerQuery = apptPickerQuery.trim()
                    val pickerQueryIsEmail = trimmedPickerQuery.contains('@') &&
                        trimmedPickerQuery.substringAfter('@').contains('.')
                    val pickerQueryIsExistingChat = apptPickerChats.any {
                        it.participantEmail.equals(trimmedPickerQuery, ignoreCase = true)
                    }
                    if (pickerQueryIsEmail && !pickerQueryIsExistingChat) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val synthetic = com.mailchat.data.model.Chat(
                                        id = 0,
                                        participantEmail = trimmedPickerQuery,
                                        participantName = trimmedPickerQuery.substringBefore('@'),
                                        accountId = 0
                                    )
                                    if (forwardPollInitial != null) {
                                        pollTargetChat = synthetic
                                        showPollEditor = true
                                    } else {
                                        apptTargetChat = synthetic
                                        showAppointmentEditor = true
                                    }
                                    showApptChatPicker = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                LucideIcons.Mail,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                stringResource(R.string.appt_pick_recipient_use_address, trimmedPickerQuery),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (filteredApptChats.isEmpty()) {
                        Text(stringResource(R.string.appt_pick_recipient_empty))
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                            items(filteredApptChats) { chat ->
                                val isGroup = com.mailchat.util.EmailGrouping.isGroupKey(chat.participantEmail)
                                val name = apptPickerDisplayName(chat)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (forwardPollInitial != null) {
                                                // Forwarding a regular poll: remember the target and
                                                // open the poll editor.
                                                pollTargetChat = chat
                                                showPollEditor = true
                                            } else {
                                                apptTargetChat = chat
                                                showAppointmentEditor = true
                                            }
                                            showApptChatPicker = false
                                        }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (isGroup) LucideIcons.Users else LucideIcons.User,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(name, style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            chat.participantEmail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showApptChatPicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (uiState.rawSourceLoading || uiState.rawSource != null) {
        RawSourceDialog(
            loading = uiState.rawSourceLoading,
            rawSource = uiState.rawSource,
            onDismiss = { viewModel.closeRawSource() }
        )
    }

    replyToneMessage?.let { msg ->
        AiReplyOptionsDialog(
            onDismiss = { replyToneMessage = null },
            onConfirm = { length, tone, address ->
                replyToneMessage = null
                viewModel.generateMessageReply(msg, tone, length, address = address)
            }
        )
    }

    if (showComposeAiTone) {
        AiReplyOptionsDialog(
            onDismiss = { showComposeAiTone = false },
            onConfirm = { length, tone, address ->
                showComposeAiTone = false
                viewModel.generateReplySuggestion(selectedSubject, tone, length, address = address)
            }
        )
    }

    uiState.aiReplyDraft?.let { draft ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissAiReplyDraft() },
            title = { Text(stringResource(R.string.ai_reply_preview_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = stringResource(R.string.subject),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = draft.subject, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.ai_reply_preview_body),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = draft.body, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.acceptAiReplyDraft() }) {
                    Text(stringResource(R.string.ai_reply_accept))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissAiReplyDraft() }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    forwardMessage?.let { msg ->
        var forwardTo by remember { mutableStateOf("") }
        var forwardContactName by remember { mutableStateOf("") }
        var forwardText by remember { mutableStateOf("") }
        var showForwardContactPicker by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { forwardMessage = null },
            title = { Text(stringResource(R.string.forward)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = forwardTo,
                        onValueChange = { forwardTo = it },
                        label = { Text(stringResource(R.string.to_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        trailingIcon = {
                            // Contact picker (unified with new email / share): pick a recipient.
                            IconButton(onClick = { showForwardContactPicker = true }) {
                                Icon(
                                    LucideIcons.User,
                                    contentDescription = stringResource(R.string.select_contact),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    // Rich-text editor for the forward note (same as reply / reply-all),
                    // including the in-app spell check when enabled in settings.
                    com.mailchat.ui.component.RichTextEditor(
                        initialHtml = forwardText,
                        onHtmlChange = { forwardText = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = stringResource(R.string.message),
                        spellCheck = com.mailchat.util.SettingsUtils.getSpellCheckEnabled(LocalContext.current)
                    )
                    val fwdAttachments = uiState.attachmentsByMessage[msg.id].orEmpty()
                    if (fwdAttachments.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.forward_attachments_hint, fwdAttachments.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (forwardTo.isNotBlank()) {
                            viewModel.forwardTo(forwardTo, msg, forwardText, forwardContactName)
                            forwardMessage = null
                        }
                    },
                    enabled = forwardTo.isNotBlank()
                ) {
                    Text(stringResource(R.string.forward))
                }
            },
            dismissButton = {
                TextButton(onClick = { forwardMessage = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
        // New contact picker (same as new email / share): full-screen dialog with photos + search.
        if (showForwardContactPicker) {
            com.mailchat.ui.component.ContactPickerDialog(
                contacts = uiState.contacts,
                onSelect = { contact ->
                    if (contact.email.isNotBlank()) {
                        forwardTo = contact.email
                        forwardContactName = contact.name
                    }
                    showForwardContactPicker = false
                },
                onDismiss = { showForwardContactPicker = false }
            )
        }
    }

    archiveFile?.let { af ->
        ArchiveViewerDialog(file = af, onDismiss = { archiveFile = null })
    }

    if (showMembersDialog) {
        val isGroup = EmailGrouping.isGroupKey(uiState.chat?.participantEmail ?: "")
        val replyProhibited = uiState.chat?.let { EmailGrouping.isNoReply(it) } ?: false
        val currentMembers = uiState.chat?.participantEmail
            ?.split(";")?.filter { it.isNotBlank() } ?: emptyList()
        val myEmail = uiState.accountEmail?.lowercase()
        val allParticipants = if (isGroup) currentMembers else viewModel.getChatParticipants()
        val participants = allParticipants.filter { it.lowercase() != myEmail }
        val selectedRecipient = uiState.selectedRecipient
        var addText by remember { mutableStateOf("") }
        var nameText by remember { mutableStateOf(uiState.chat?.participantName ?: "") }
        AlertDialog(
            onDismissRequest = { showMembersDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (isGroup) stringResource(R.string.group_members)
                        else stringResource(R.string.select_recipient),
                        modifier = Modifier.weight(1f)
                    )
                    com.mailchat.ui.component.HelpIcon(
                        title = stringResource(R.string.help_recipient_title),
                        text = stringResource(R.string.help_recipient_text)
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = nameText,
                        onValueChange = { nameText = it },
                        label = { Text(stringResource(if (isGroup) R.string.group_name else R.string.contact_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    // Per-chat sender account (only offered with multiple accounts). The
                    // selection is persisted per chat and shown with a green checkmark.
                    if (uiState.smtpAccounts.size > 1) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.send_account),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val effectiveSenderId = viewModel.effectiveSenderAccountId()
                        uiState.smtpAccounts.forEach { acc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.setChatSenderAccount(acc.id) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (acc.id == effectiveSenderId) LucideIcons.Check else LucideIcons.Mail,
                                    contentDescription = null,
                                    tint = if (acc.id == effectiveSenderId) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = acc.emailAddress,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    // Auto-reply "Wo bist Du?" options (for the chat's main participant, 1:1 chats only).
                    if (!isGroup) {
                        val mainParticipant = (uiState.chat?.participantEmail ?: "").trim().lowercase()
                        if (mainParticipant.isNotBlank()) {
                            // SharedPreferences are not observable by Compose. Reading the version
                            // counter (bumped by every auto-reply setter) re-keys the remembered
                            // states below, so the icons always reflect the current settings — even
                            // when auto-reply is switched off outside this dialog. Without this the
                            // dialog could keep showing a stale "on" icon after auto-reply was disabled.
                            val autoReplyVersion = com.mailchat.util.SettingsUtils.autoReplySettingsVersion.value
                            var autoLocation by remember(mainParticipant, autoReplyVersion) {
                                mutableStateOf(com.mailchat.util.SettingsUtils.getAutoLocationReply(context, mainParticipant))
                            }
                            var autoWeather by remember(mainParticipant, autoReplyVersion) {
                                mutableStateOf(com.mailchat.util.SettingsUtils.getAutoWeather(context, mainParticipant))
                            }
                            var autoMap by remember(mainParticipant, autoReplyVersion) {
                                mutableStateOf(com.mailchat.util.SettingsUtils.getAutoMap(context, mainParticipant))
                            }
                            var autoAway by remember(mainParticipant, autoReplyVersion) {
                                mutableStateOf(mainParticipant in com.mailchat.util.SettingsUtils.getAwayAutoReplyContacts(context))
                            }
                            var showWeatherWarning by remember { mutableStateOf(false) }
                            var showMapWarning by remember { mutableStateOf(false) }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.auto_reply_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        autoLocation = !autoLocation
                                        com.mailchat.util.SettingsUtils.setAutoLocationReply(context, mainParticipant, autoLocation)
                                        if (!autoLocation) {
                                            autoWeather = false
                                            com.mailchat.util.SettingsUtils.setAutoWeather(context, mainParticipant, false)
                                            autoMap = false
                                            com.mailchat.util.SettingsUtils.setAutoMap(context, mainParticipant, false)
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    LucideIcons.MapPin,
                                    contentDescription = null,
                                    tint = if (autoLocation) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.auto_reply_location),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(checked = autoLocation, onCheckedChange = {
                                    autoLocation = it
                                    com.mailchat.util.SettingsUtils.setAutoLocationReply(context, mainParticipant, it)
                                    if (!it) {
                                        autoWeather = false
                                        com.mailchat.util.SettingsUtils.setAutoWeather(context, mainParticipant, false)
                                        autoMap = false
                                        com.mailchat.util.SettingsUtils.setAutoMap(context, mainParticipant, false)
                                    }
                                })
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = autoLocation) {
                                        if (autoWeather) {
                                            autoWeather = false
                                            com.mailchat.util.SettingsUtils.setAutoWeather(context, mainParticipant, false)
                                        } else {
                                            // Enabling requires a warning: the location is sent to open-meteo.com.
                                            showWeatherWarning = true
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    LucideIcons.Cloud,
                                    contentDescription = null,
                                    tint = if (autoWeather && autoLocation) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.auto_reply_weather),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = autoWeather,
                                    onCheckedChange = {
                                        if (it) {
                                            // Enabling requires a warning: the location is sent to open-meteo.com.
                                            showWeatherWarning = true
                                        } else {
                                            autoWeather = false
                                            com.mailchat.util.SettingsUtils.setAutoWeather(context, mainParticipant, false)
                                        }
                                    },
                                    enabled = autoLocation
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = autoLocation) {
                                        if (autoMap) {
                                            autoMap = false
                                            com.mailchat.util.SettingsUtils.setAutoMap(context, mainParticipant, false)
                                        } else {
                                            // Enabling requires a warning: the exact coordinates are
                                            // sent to OpenStreetMap and the map is unencrypted.
                                            showMapWarning = true
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    LucideIcons.Globe,
                                    contentDescription = null,
                                    tint = if (autoMap && autoLocation) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.auto_reply_map),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = autoMap,
                                    onCheckedChange = {
                                        if (it) {
                                            // Enabling requires a warning: the exact coordinates are
                                            // sent to OpenStreetMap and the map is unencrypted.
                                            showMapWarning = true
                                        } else {
                                            autoMap = false
                                            com.mailchat.util.SettingsUtils.setAutoMap(context, mainParticipant, false)
                                        }
                                    },
                                    enabled = autoLocation
                                )
                            }
                            // Away auto-reply: add/remove this recipient to/from the central
                            // away contact list (the global switch + message live in settings).
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        autoAway = !autoAway
                                        val contacts = com.mailchat.util.SettingsUtils.getAwayAutoReplyContacts(context).toMutableSet()
                                        if (autoAway) contacts.add(mainParticipant) else contacts.remove(mainParticipant)
                                        com.mailchat.util.SettingsUtils.setAwayAutoReplyContacts(context, contacts)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    LucideIcons.Calendar,
                                    contentDescription = null,
                                    tint = if (autoAway) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.auto_reply_away_chat_option),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(checked = autoAway, onCheckedChange = {
                                    autoAway = it
                                    val contacts = com.mailchat.util.SettingsUtils.getAwayAutoReplyContacts(context).toMutableSet()
                                    if (it) contacts.add(mainParticipant) else contacts.remove(mainParticipant)
                                    com.mailchat.util.SettingsUtils.setAwayAutoReplyContacts(context, contacts)
                                })
                            }
                            // Warning shown before the weather option is activated: the location
                            // coordinates are sent to open-meteo.com to fetch the weather.
                            if (showWeatherWarning) {
                                AlertDialog(
                                    onDismissRequest = { showWeatherWarning = false },
                                    icon = {
                                        Icon(
                                            LucideIcons.Cloud,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    title = { Text(stringResource(R.string.weather_warning_title)) },
                                    text = { Text(stringResource(R.string.weather_warning_text)) },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            showWeatherWarning = false
                                            autoWeather = true
                                            com.mailchat.util.SettingsUtils.setAutoWeather(context, mainParticipant, true)
                                        }) {
                                            Text(stringResource(R.string.weather_warning_ok))
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showWeatherWarning = false }) {
                                            Text(stringResource(R.string.cancel))
                                        }
                                    }
                                )
                            }
                            // Warning shown before the map option is activated: the exact
                            // coordinates are sent to OpenStreetMap to fetch the map tiles, and
                            // the map image is attached unencrypted.
                            if (showMapWarning) {
                                AlertDialog(
                                    onDismissRequest = { showMapWarning = false },
                                    icon = {
                                        Icon(
                                            LucideIcons.Globe,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    title = { Text(stringResource(R.string.map_warning_title)) },
                                    text = { Text(stringResource(R.string.map_warning_text)) },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            showMapWarning = false
                                            autoMap = true
                                            com.mailchat.util.SettingsUtils.setAutoMap(context, mainParticipant, true)
                                        }) {
                                            Text(stringResource(R.string.map_warning_ok))
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showMapWarning = false }) {
                                            Text(stringResource(R.string.cancel))
                                        }
                                    }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    // Heading above the recipient block (the list of recipient addresses).
                    Text(
                        text = stringResource(R.string.recipient_address),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setNoReply(!replyProhibited) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.no_reply_prohibit),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = replyProhibited,
                            onCheckedChange = { viewModel.setNoReply(it) }
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    if (isGroup) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.onRecipientSelected(null) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (selectedRecipient == null) LucideIcons.Check else LucideIcons.User,
                                contentDescription = null,
                                // Green checkmark: this is the recipient the reply is sent to.
                                tint = if (selectedRecipient == null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.send_to_all),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    participants.forEach { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.onRecipientSelected(
                                        if (selectedRecipient == p) null else p
                                    )
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (selectedRecipient == p) LucideIcons.Check else LucideIcons.User,
                                contentDescription = null,
                                // Green checkmark: this is the recipient the reply is sent to.
                                tint = if (selectedRecipient == p) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = p,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    photoPickEmail = p
                                    photoPicker.launch("image/*")
                                }
                            ) {
                                Icon(
                                    LucideIcons.Camera,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            // Split a merged chat back apart: move this address' incoming messages
                            // into their own chat. Offered for every address except the chat's own
                            // (main) participant, which stays as the chat's identity.
                            if (!isGroup && p.trim().lowercase() != (uiState.chat?.participantEmail ?: "").trim().lowercase()) {
                                IconButton(
                                    onClick = {
                                        viewModel.splitParticipantFromChat(p)
                                        showMembersDialog = false
                                    }
                                ) {
                                    Icon(
                                        LucideIcons.PhoneCall,
                                        contentDescription = stringResource(R.string.split_hint),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (isGroup && currentMembers.contains(p)) {
                                IconButton(
                                    onClick = {
                                        viewModel.updateGroupMembers(
                                            currentMembers.filter { it != p }
                                        )
                                    }
                                ) {
                                    Icon(
                                        LucideIcons.X,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    // "Add/edit contact": save (or edit) this recipient in the Android contacts app.
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val targetEmail = if (isGroup) {
                                    selectedRecipient?.trim()
                                        ?: participants.firstOrNull()?.trim()
                                        ?: ""
                                } else {
                                    (uiState.chat?.participantEmail ?: "").trim()
                                }
                                // 1:1 chats carry the contact name in the name field; for groups the
                                // name field holds the group name, so leave it to the contacts app.
                                val targetName = if (isGroup) "" else nameText.trim()
                                openContactAddOrEdit(context, targetEmail, targetName)
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            LucideIcons.UserPlus,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.add_edit_contact),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = stringResource(R.string.add_edit_contact_desc),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (isGroup) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.add_member),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = addText,
                            onValueChange = { addText = it },
                            label = { Text(stringResource(R.string.add_recipient)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            trailingIcon = {
                                if (addText.isNotBlank()) {
                                    IconButton(onClick = {
                                        val addr = addText.trim().lowercase()
                                        if (addr.contains("@") && addr !in currentMembers) {
                                            viewModel.updateGroupMembers(currentMembers + addr)
                                        }
                                        addText = ""
                                    }) {
                                        Icon(LucideIcons.Plus, contentDescription = null)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (uiState.contacts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            uiState.contacts.forEach { contact ->
                                if (contact.email.lowercase() in currentMembers) return@forEach
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.updateGroupMembers(
                                                currentMembers + contact.email.lowercase()
                                            )
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (contact.photoUri != null) {
                                        AsyncImage(
                                            model = contact.photoUri,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Icon(
                                            LucideIcons.User,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${contact.name} (${contact.email})",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (nameText.isNotBlank() && nameText != uiState.chat?.participantName) {
                        viewModel.renameChat(nameText)
                    }
                    showMembersDialog = false
                }) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }

    messageToDelete?.let { message ->
        AlertDialog(
            onDismissRequest = { messageToDelete = null },
            title = { Text(stringResource(R.string.delete_message_confirm_title)) },
            text = { Text(stringResource(R.string.delete_message_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    messageToDelete = null
                    viewModel.deleteMessage(message)
                }) {
                    Text(
                        stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { messageToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showEmailAttachDialog) {
        AlertDialog(
            onDismissRequest = { showEmailAttachDialog = false },
            title = { Text(stringResource(R.string.select_emails_to_attach)) },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.height(300.dp)
                ) {
                    items(uiState.messages) { message ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedEmailIds = if (message.id in selectedEmailIds) {
                                        selectedEmailIds - message.id
                                    } else {
                                        selectedEmailIds + message.id
                                    }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (message.id in selectedEmailIds) LucideIcons.CircleCheck else LucideIcons.CircleCheck,
                                contentDescription = null,
                                tint = if (message.id in selectedEmailIds) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = message.subject.ifBlank { message.from },
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = message.body.take(60),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (selectedEmailIds.isNotEmpty()) {
                        val selectedMessages = uiState.messages.filter { it.id in selectedEmailIds }
                        val emailText = selectedMessages.joinToString("\n\n---\n\n") { msg ->
                            buildString {
                                appendLine(msg.subject.ifBlank { msg.from })
                                appendLine("From: ${msg.from}")
                                appendLine()
                                append(msg.bodyFull.ifBlank { msg.body })
                            }
                        }
                        val currentText = uiState.composeText
                        viewModel.onComposeTextChange(
                            if (currentText.isBlank()) emailText else "$currentText\n\n---\n\n$emailText"
                        )
                    }
                    showEmailAttachDialog = false
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmailAttachDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showCompressDialog) {
        CompressPasswordDialog(
            onDismiss = { showCompressDialog = false },
            onConfirm = { password ->
                showCompressDialog = false
                viewModel.createCompressedAttachment(password)
            }
        )
    }

    if (showSizeWarning) {
        val hasImages = uiState.composeAttachments.any { f ->
            val n = f.name.lowercase()
            n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp")
        }
        AlertDialog(
            onDismissRequest = { showSizeWarning = false },
            title = { Text(stringResource(R.string.size_limit_title)) },
            text = { Text(stringResource(R.string.size_limit_message)) },
            confirmButton = {
                if (hasImages) {
                    TextButton(onClick = {
                        showSizeWarning = false
                        viewModel.compressImageAttachments()
                    }) {
                        Text(stringResource(R.string.compress_images))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showSizeWarning = false }) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }
}

@Composable
private fun CompressPasswordDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var passwordConfirm by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.compress)) },
        text = {
            Column {
                Text(stringResource(R.string.compress_desc), style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.password)) },
                    supportingText = {
                        if (password.length < 12) {
                            Text(stringResource(R.string.password_min_length), color = MaterialTheme.colorScheme.error)
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation()
                )
                if (password.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = passwordConfirm,
                        onValueChange = { passwordConfirm = it },
                        label = { Text(stringResource(R.string.password_confirm)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = PasswordVisualTransformation()
                    )
                    if (passwordConfirm.isNotEmpty() && passwordConfirm != password) {
                        Text(
                            stringResource(R.string.password_mismatch),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    stringResource(R.string.compress_warning),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(password) },
                enabled = password.length >= 12 && passwordConfirm == password
            ) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullComposeOverlay(
    fromAddress: String,
    toValue: String,
    subject: String,
    ccValue: String,
    bccValue: String,
    body: String,
    hasQuote: Boolean,
    quoteEnabled: Boolean,
    isSending: Boolean,
    attachments: List<File>,
    isRecording: Boolean,
    recordingSeconds: Long,
    isGeneratingSuggestion: Boolean,
    aiSuggestion: String,
    isSuggestingSubject: Boolean,
    onSuggestSubject: () -> Unit,
    onClose: () -> Unit,
    onSend: () -> Unit,
    onToChange: (String) -> Unit,
    onSubjectChange: (String) -> Unit,
    onCcChange: (String) -> Unit,
    onBccChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onToggleQuote: () -> Unit,
    onRemoveAttachment: (File) -> Unit,
    onPickFile: () -> Unit,
    onCompress: (String) -> Unit,
    onRecordStart: () -> Unit,
    onRecordStop: () -> Unit,
    onGenerateAi: () -> Unit,
    onApplyAi: () -> Unit,
    onClearAi: () -> Unit,
    onGrammarCheck: () -> Unit = {},
    contacts: List<com.mailchat.service.Contact>,
    smtpAccounts: List<com.mailchat.data.model.EmailAccount>,
    fromAccountId: Long,
    onFromChange: (Long) -> Unit,
    templates: List<com.mailchat.util.SettingsUtils.Template>,
    onApplyTemplate: (com.mailchat.util.SettingsUtils.Template) -> Unit
) {
    var showCcBcc by remember { mutableStateOf(ccValue.isNotBlank() || bccValue.isNotBlank()) }
    var contactPickerFor by remember { mutableStateOf<String?>(null) }
    var showCompressDialog by remember { mutableStateOf(false) }
    var showToolbarHelp by remember { mutableStateOf(false) }
    var showTemplateMenu by remember { mutableStateOf(false) }
    // Shared controller so the formatting toolbar (rendered above the keyboard, next to the
    // compress / mic / AI buttons) can drive the rich-text editor.
    val editorController = remember { com.mailchat.ui.component.RichTextEditorController() }

    fun appendContact(field: String, email: String) {
        when (field) {
            "to" -> onToChange(if (toValue.isBlank()) email else "$toValue, $email")
            "cc" -> onCcChange(if (ccValue.isBlank()) email else "$ccValue, $email")
            "bcc" -> onBccChange(if (bccValue.isBlank()) email else "$bccValue, $email")
        }
    }

    if (contactPickerFor != null) {
        val field = contactPickerFor!!
        com.mailchat.ui.component.ContactPickerDialog(
            contacts = contacts,
            onSelect = { contact ->
                appendContact(field, contact.email)
                contactPickerFor = null
            },
            onDismiss = { contactPickerFor = null }
        )
    }
    if (showCompressDialog) {
        CompressPasswordDialog(
            onDismiss = { showCompressDialog = false },
            onConfirm = { password ->
                showCompressDialog = false
                onCompress(password)
            }
        )
    }
    if (showToolbarHelp) {
        AlertDialog(
            onDismissRequest = { showToolbarHelp = false },
            title = { Text(stringResource(R.string.format_help_title)) },
            text = { Text(stringResource(R.string.format_help_text)) },
            confirmButton = {
                TextButton(onClick = { showToolbarHelp = false }) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }
    // Full-screen overlay (NOT a separate Dialog window). A separate dialog window is not
    // edge-to-edge, so when the stretchy editor grows on each keystroke the window re-lays out
    // and briefly hides the status bar (shifting the content). As a full-screen composable the
    // content is part of the activity's edge-to-edge window, so the status bar stays put.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        BackHandler { onClose() }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface
        ) {
            Scaffold(
                topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.compose)) },
                    navigationIcon = {
                        IconButton(onClick = onClose) {
                            Icon(LucideIcons.X, contentDescription = stringResource(R.string.back))
                        }
                    },
                    actions = {
                        // Undo/Redo for the message field (rich-text editor). Uses the WebView's
                        // native editing history via the shared editor controller.
                        IconButton(onClick = { editorController.exec("undo") }) {
                            Icon(LucideIcons.Undo2, contentDescription = stringResource(R.string.undo))
                        }
                        IconButton(onClick = { editorController.exec("redo") }) {
                            Icon(LucideIcons.Redo2, contentDescription = stringResource(R.string.redo))
                        }
                        IconButton(onClick = { showToolbarHelp = true }) {
                            Icon(LucideIcons.HelpCircle, contentDescription = stringResource(R.string.help))
                        }
                        IconButton(onClick = onSend, enabled = !isSending && body.isNotBlank()) {
                            if (isSending) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(LucideIcons.Send, contentDescription = stringResource(R.string.send))
                            }
                        }
                    }
                )
                }
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        // Push the whole compose view (fields, message editor, attachments)
                        // above the soft keyboard when it opens, so nothing is covered.
                        .imePadding()
                ) {
                    // Formatting toolbar, placed at the top (second row) so it is always
                    // visible. The compress / mic / AI-answer actions are built in as icons
                    // at the start of the toolbar.
                    com.mailchat.ui.component.RichTextToolbar(
                        controller = editorController,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        leadingContent = {
                            // Compress (Zip)
                            IconButton(onClick = { showCompressDialog = true }) {
                                Icon(LucideIcons.Minimize2, contentDescription = stringResource(R.string.compress), modifier = Modifier.size(20.dp))
                            }
                            // Mic (long-press to record)
                            Box(
                                modifier = Modifier
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onPress = {
                                                onRecordStart()
                                                tryAwaitRelease()
                                                onRecordStop()
                                            }
                                        )
                                    }
                                    .size(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isRecording) LucideIcons.Square else LucideIcons.Mic,
                                    contentDescription = stringResource(R.string.voice_record),
                                    tint = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp).offset(y = 7.dp)
                                )
                            }
                            // AI answer
                            IconButton(onClick = onGenerateAi, enabled = !isGeneratingSuggestion) {
                                if (isGeneratingSuggestion) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(LucideIcons.Sparkles, contentDescription = stringResource(R.string.ai_reply), modifier = Modifier.size(20.dp))
                                }
                            }
                            // Grammar check (KI-Grammatik-Korrektur) — opens the correction dialog.
                            IconButton(onClick = onGrammarCheck) {
                                Text("✍️", fontSize = 18.sp)
                            }
                            // Separator between the action icons and the formatting buttons.
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp, vertical = 8.dp)
                                    .width(1.dp)
                                    .height(20.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                        }
                    )
                    HorizontalDivider()
                    // AI suggestion (fixed position, below the toolbar) so it is always
                    // visible when generated — the bottom of the dialog is off-screen.
                    if (aiSuggestion.isNotBlank()) {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(stringResource(R.string.ai_reply), style = MaterialTheme.typography.labelMedium)
                                Spacer(modifier = Modifier.height(4.dp))
                                // Scrollable so the full suggestion can be read (max height 160dp).
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 160.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(aiSuggestion, style = MaterialTheme.typography.bodySmall)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = onApplyAi) { Text(stringResource(R.string.ai_apply)) }
                                    TextButton(onClick = onClearAi) { Text(stringResource(R.string.cancel)) }
                                }
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            // IME padding is handled by the outer Column (see above), so the
                            // whole view — not just this body — is pushed above the keyboard.
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp)
                    ) {
                var showFromDropdown by remember { mutableStateOf(false) }
                val selectedFrom = smtpAccounts.firstOrNull { it.id == fromAccountId }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .then(if (smtpAccounts.isNotEmpty()) Modifier.clickable { showFromDropdown = true } else Modifier),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.from), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            selectedFrom?.emailAddress ?: fromAddress,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                    if (smtpAccounts.isNotEmpty()) {
                        Icon(LucideIcons.ChevronDown, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
                if (smtpAccounts.isNotEmpty()) {
                    androidx.compose.material3.DropdownMenu(
                        expanded = showFromDropdown,
                        onDismissRequest = { showFromDropdown = false }
                    ) {
                        smtpAccounts.forEach { acc ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("${acc.emailAddress} · ${if (acc.isEas()) "EAS" else acc.smtpHost}") },
                                onClick = {
                                    showFromDropdown = false
                                    onFromChange(acc.id)
                                }
                            )
                        }
                    }
                }
                    HorizontalDivider()
                    OutlinedTextField(
                        value = toValue,
                        onValueChange = onToChange,
                        label = { Text(stringResource(R.string.to_label)) },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { contactPickerFor = "to" }) {
                                Icon(LucideIcons.Plus, contentDescription = stringResource(R.string.select_contact), modifier = Modifier.size(18.dp))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    )
                    if (showCcBcc) {
                        OutlinedTextField(
                            value = ccValue,
                            onValueChange = onCcChange,
                            label = { Text("CC") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = { contactPickerFor = "cc" }) {
                                    Icon(LucideIcons.Plus, contentDescription = stringResource(R.string.select_contact), modifier = Modifier.size(18.dp))
                                }
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        )
                        OutlinedTextField(
                            value = bccValue,
                            onValueChange = onBccChange,
                            label = { Text("BCC") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = { contactPickerFor = "bcc" }) {
                                    Icon(LucideIcons.Plus, contentDescription = stringResource(R.string.select_contact), modifier = Modifier.size(18.dp))
                                }
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { showCcBcc = !showCcBcc }) {
                            Text(if (showCcBcc) "CC/BCC ▲" else "CC/BCC ▼")
                        }
                    }
                    HorizontalDivider()
                    // Betreff — native EditText (via AndroidView) so the detail-email subject gets
                    // the same red wavy underlines + in-app suggestion popup as the chat subject /
                    // body (independent of Gboard). Trailing icons are overlaid on the right.
                    val fcColorScheme = MaterialTheme.colorScheme
                    val fcDensity = LocalDensity.current
                    val fcContext = LocalContext.current
                    var isFcSubjectFocused by remember { mutableStateOf(false) }
                    val fcSubjectLastReported = remember { mutableStateOf("") }
                    val fcSubjectEditHolder = remember { arrayOfNulls<SpellCheckEditText>(1) }
                    val fcSubjectForSpell by rememberUpdatedState(subject)
                    val fcSubjectSpellEnabled = com.mailchat.util.SettingsUtils.getSpellCheckEnabled(fcContext)
                    LaunchedEffect(subject, fcSubjectSpellEnabled) {
                        val current = subject
                        if (!fcSubjectSpellEnabled || current.isBlank()) {
                            fcSubjectEditHolder[0]?.errorRanges = emptyList()
                            return@LaunchedEffect
                        }
                        delay(300) // debounce — restarts on every keystroke
                        val lang = SpellCheckEngine.detectLanguage(current)
                        withContext(Dispatchers.Default) {
                            SpellCheckEngine.loadDictionary(context = fcContext, lang = lang)
                        }
                        val ranges = withContext(Dispatchers.Default) {
                            SpellCheckEngine.findMisspellings(current, lang).map { it.start until it.end }
                        }
                        fcSubjectEditHolder[0]?.errorRanges = ranges
                    }
                    val fcSubjectTrailingPad = with(fcDensity) { 100.dp.toPx() }.toInt()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .border(
                                width = 1.dp,
                                color = if (isFcSubjectFocused) fcColorScheme.primary else fcColorScheme.onSurfaceVariant,
                                shape = RoundedCornerShape(4.dp)
                            )
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                SpellCheckEditText(ctx).apply {
                                    fcSubjectEditHolder[0] = this
                                    suggestionsProvider = { word ->
                                        val lang = SpellCheckEngine.detectLanguage(fcSubjectForSpell)
                                        SpellCheckEngine.suggest(word, lang)
                                    }
                                    hint = ctx.getString(R.string.subject)
                                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                                    isSingleLine = true
                                    maxLines = 1
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                                    val padH = with(fcDensity) { 12.dp.toPx() }.toInt()
                                    val padV = with(fcDensity) { 10.dp.toPx() }.toInt()
                                    setPadding(padH, padV, padH + fcSubjectTrailingPad, padV)
                                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    setTextColor(fcColorScheme.onSurface.toArgb())
                                    setHintTextColor(fcColorScheme.onSurfaceVariant.toArgb())
                                    addTextChangedListener(object : TextWatcher {
                                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                                        override fun afterTextChanged(s: Editable?) {
                                            val current = s?.toString() ?: ""
                                            if (current != fcSubjectLastReported.value) {
                                                fcSubjectLastReported.value = current
                                                onSubjectChange(current)
                                            }
                                        }
                                    })
                                    setOnFocusChangeListener { _, hasFocus -> isFcSubjectFocused = hasFocus }
                                }
                            },
                            update = { editText ->
                                editText.setTextColor(fcColorScheme.onSurface.toArgb())
                                editText.setHintTextColor(fcColorScheme.onSurfaceVariant.toArgb())
                                // Sync external changes (AI suggestion, template apply, …) into the
                                // EditText without re-triggering the TextWatcher.
                                if (subject != fcSubjectLastReported.value) {
                                    fcSubjectLastReported.value = subject
                                    val sel = editText.selectionStart.coerceIn(0, subject.length)
                                    editText.setText(subject)
                                    editText.setSelection(sel)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        // Trailing icons (templates + AI subject suggestion), overlaid on the right.
                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Templates (Vorlagen): a drop-down menu with the email templates
                            // from Settings. Selecting one mail-merges its subject and body
                            // with the recipient's contact data.
                            Box {
                                IconButton(onClick = { showTemplateMenu = true }) {
                                    Icon(
                                        LucideIcons.StickyNote,
                                        contentDescription = stringResource(R.string.templates),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                DropdownMenu(
                                    expanded = showTemplateMenu,
                                    onDismissRequest = { showTemplateMenu = false }
                                ) {
                                    templates.forEach { template ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    template.subject.ifBlank {
                                                        stringResource(R.string.template_no_subject)
                                                    }
                                                )
                                            },
                                            onClick = {
                                                showTemplateMenu = false
                                                onApplyTemplate(template)
                                            }
                                        )
                                    }
                                }
                            }
                            // KI-Betreff: suggest a subject from the message text (same as the
                            // inline compose bar).
                            IconButton(
                                onClick = onSuggestSubject,
                                enabled = !isSuggestingSubject
                            ) {
                                if (isSuggestingSubject) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        LucideIcons.Sparkles,
                                        contentDescription = stringResource(R.string.ai_suggest_subject),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                    // Rich-text editor — used for the detail-email reply / reply-all / forward.
                    // The formatting toolbar is rendered separately above the keyboard (see
                    // RichTextToolbar below), so it is not shown on top of the editor here.
                    com.mailchat.ui.component.RichTextEditor(
                        initialHtml = body,
                        onHtmlChange = onBodyChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = stringResource(R.string.type_message),
                        controller = editorController,
                        showToolbar = false,
                        spellCheck = com.mailchat.util.SettingsUtils.getSpellCheckEnabled(LocalContext.current)
                    )
                    // Attachment picker (consistent with new email / share): paperclip + label.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onPickFile) {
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
                        // Quote toggle (reply / reply-all only): the quote is part of the
                        // message field (editable); toggling removes / re-inserts it.
                        if (hasQuote) {
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(onClick = onToggleQuote) {
                                Icon(
                                    if (quoteEnabled) LucideIcons.Check else LucideIcons.X,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (quoteEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.quote_toggle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (quoteEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                if (isRecording) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.voice_recording) + " " + String.format("%02d:%02d", recordingSeconds / 60, recordingSeconds % 60),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                if (attachments.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        attachments.forEach { file ->
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Text(
                                    text = file.name.takeLast(12),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.fillMaxWidth().clickable { onRemoveAttachment(file) }.padding(4.dp)
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }
}
}

/** A URL found in a plaintext email body: its character range and the URL itself. */
private data class UrlSpan(val start: Int, val end: Int, val url: String)

/**
 * Builds an [AnnotatedString] from a plaintext email body, marking all http/https URLs with a
 * link-like [SpanStyle] (primary color + underline), and returns the URL ranges separately so a
 * tap gesture can be resolved to a URL via the [TextLayoutResult].
 */
private fun buildClickableText(plain: String, linkColor: androidx.compose.ui.graphics.Color): Pair<AnnotatedString, List<UrlSpan>> {
    val spans = mutableListOf<UrlSpan>()
    val builder = AnnotatedString.Builder()
    val urlRegex = Regex("https?://[^\\s<>\"']+")
    var lastEnd = 0
    for (match in urlRegex.findAll(plain)) {
        val start = match.range.first
        var end = match.range.last + 1
        // Trim trailing punctuation that is unlikely to be part of the URL.
        while (end > start && plain[end - 1] in ".,;:!?)'\">]") {
            end--
        }
        if (end > start) {
            builder.append(plain.substring(lastEnd, start))
            spans.add(UrlSpan(start, end, plain.substring(start, end)))
            builder.pushStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
            builder.append(plain.substring(start, end))
            builder.pop()
            lastEnd = end
        }
    }
    builder.append(plain.substring(lastEnd))
    return builder.toAnnotatedString() to spans
}

/**
 * Removes the email address header (From/To/Cc/Date/Subject lines) from the beginning of [text]
 * so the appointment search starts after it. The header contains the email's received date, which
 * must not be extracted as an appointment. Only leading header lines are removed; the body is kept
 * intact. Works for the German and English labels used by the full-email view.
 */
private fun stripEmailHeader(text: String): String {
    val headerPrefixes = listOf(
        "from:", "to:", "cc:", "bcc:", "date:", "subject:",
        "von:", "an:", "datum:", "betreff:"
    )
    val lines = text.lines()
    var i = 0
    // Skip a leading subject line (the first non-header line, if the next line is a header line).
    if (lines.isNotEmpty() && !lines[0].trim().isBlank()) {
        val firstLower = lines[0].trim().lowercase()
        val nextIsHeader = lines.getOrNull(1)?.trim()?.lowercase()?.let { nl ->
            headerPrefixes.any { nl.startsWith(it) }
        } == true
        if (!headerPrefixes.any { firstLower.startsWith(it) } && nextIsHeader) i = 1
    }
    // Skip the consecutive header lines.
    while (i < lines.size) {
        val lower = lines[i].trim().lowercase()
        if (lower.isBlank()) break
        if (headerPrefixes.any { lower.startsWith(it) }) i++ else break
    }
    return lines.drop(i).joinToString("\n").trim()
}

/**
 * The display name for a chat in the appointment recipient/group picker: the group display name
 * for groups, otherwise the participant name (or the email local-part as a fallback).
 */
private fun apptPickerDisplayName(chat: com.mailchat.data.model.Chat): String {
    val isGroup = com.mailchat.util.EmailGrouping.isGroupKey(chat.participantEmail)
    return if (isGroup) {
        chat.participantName.ifBlank {
            com.mailchat.util.EmailGrouping.groupDisplayName(
                chat.participantEmail.split(";").map { it.trim() }
            )
        }
    } else {
        chat.participantName.ifBlank { chat.participantEmail.substringBefore('@') }
    }
}

/**
 * Opens the system calendar's "insert event" screen pre-filled with [appointment]. Used both for
 * a single detected appointment and after the user picked one from the multi-appointment dialog.
 */
private fun launchCalendarEventInsert(
    context: android.content.Context,
    appointment: com.mailchat.ai.GeminiService.Appointment,
    description: String,
    chooserLabel: String
) {
    val (title, dateStr, timeStr, durationMin, location) = appointment
    val calendarIntent = android.content.Intent(android.content.Intent.ACTION_INSERT).apply {
        data = android.net.Uri.parse("content://com.android.calendar/events")
        putExtra("title", title)
        putExtra("description", description)
        // The official extra is "eventLocation" (CalendarContract.Events.EVENT_LOCATION);
        // "location" is set too for third-party calendar apps that read it.
        if (location.isNotBlank()) {
            putExtra("eventLocation", location)
            putExtra("location", location)
        }
        // The context may be the Application context (not an Activity), so starting an activity
        // from it requires FLAG_ACTIVITY_NEW_TASK.
        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        if (dateStr.isNotBlank()) {
            try {
                val sdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
                val dateTime = sdf.parse("$dateStr $timeStr")
                if (dateTime != null) {
                    putExtra("beginTime", dateTime.time)
                    putExtra("endTime", dateTime.time + (durationMin * 60L * 1000L))
                }
            } catch (_: Exception) { }
        }
    }
    context.startActivity(android.content.Intent.createChooser(calendarIntent, chooserLabel))
}

/**
 * Poll (Umfrage) editor: title, question, a dynamic list of options and a multiple-choice toggle.
 * Shown as a full-screen overlay; [onCreate] is called with the validated poll data.
 */
@Composable
private fun PollEditor(
    isSending: Boolean,
    listMode: Boolean = false,
    // Forwarding a poll: pre-filled with the original poll's data (null = normal creation).
    initial: com.mailchat.data.model.Poll? = null,
    initialAttachments: List<File> = emptyList(),
    onDismiss: () -> Unit,
    onCreate: (title: String, question: String, options: List<String>, optionImages: List<File?>, attachments: List<File>, appearance: PollAppearance, multi: Boolean, numberMode: Boolean, personMode: Boolean) -> Unit
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    // Pre-fill an editable title. Lists use "Liste: ", normal polls keep "Umfrage: "/"Poll: ".
    // A forwarded poll keeps its original title.
    val isGermanUi = com.mailchat.util.SettingsUtils.isGermanUi(context)
    var title by remember {
        mutableStateOf(
            initial?.title?.takeIf { it.isNotBlank() }
                ?: if (listMode) {
                    context.getString(R.string.poll_list_title_default)
                } else {
                    if (isGermanUi) "Umfrage: " else "Poll: "
                }
        )
    }
    var question by remember { mutableStateOf(initial?.question ?: "") }
    var appearance by remember {
        mutableStateOf(PollAppearance.fromJson(initial?.appearance.orEmpty()))
    }
    // IMPORTANT: always replace the list with a NEW instance (never mutate in place) so Compose
    // detects the change and recomposes (in-place mutation of a list in mutableStateOf is not
    // observed → text fields wouldn't update and deleting an option would crash).
    var options by remember {
        mutableStateOf(
            initial?.let { PollFormat.optionsFromJson(it.options) }?.takeIf { it.isNotEmpty() } ?: listOf("", "")
        )
    }
    val newOptionFocusRequester = remember { FocusRequester() }
    var focusNewOptionRequest by remember { mutableStateOf(0) }
    LaunchedEffect(focusNewOptionRequest) {
        if (focusNewOptionRequest > 0) {
            newOptionFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }
    var optionImages by remember {
        mutableStateOf(
            List(options.size) { index ->
                if (listMode) null as File? else {
                    initialAttachments.firstOrNull {
                        it.name.contains("_option_${index}.", ignoreCase = true)
                    }
                }
            }
        )
    }
    var imagePickerIndex by remember { mutableStateOf<Int?>(null) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val index = imagePickerIndex
        imagePickerIndex = null
        if (index != null && uri != null && index in optionImages.indices) {
            val source = copyUriToFile(context, uri)
            val compressed = source?.let { compressImage(it, 500, exactWidth = true) }
            if (compressed != null && compressed != source) {
                val updated = optionImages.toMutableList()
                updated[index] = compressed
                optionImages = updated
            } else {
                source?.delete()
                android.widget.Toast.makeText(
                    context,
                    R.string.poll_image_error,
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // Listen queries use general attachments (for example a PDF or a reference image), not
    // images tied to an individual option. The per-option image picker is only for normal polls.
    var listAttachments by remember {
        mutableStateOf(
            initialAttachments.filter { file ->
                listMode || options.indices.none { index ->
                    file.name.contains("_option_${index}.", ignoreCase = true)
                }
            }
        )
    }
    val listAttachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val source = copyUriToFile(context, uri)
            val mime = context.contentResolver.getType(uri)
            val isImage = mime?.startsWith("image/") == true ||
                source?.name?.lowercase()?.let { name ->
                    listOf(".jpg", ".jpeg", ".png", ".gif", ".webp").any { name.endsWith(it) }
                } == true
            val prepared = if (isImage) {
                source?.let { compressImage(it, 500, exactWidth = true) }?.takeIf { it != source }
            } else {
                source
            }
            if (prepared != null) {
                listAttachments = listAttachments + prepared
            } else {
                source?.delete()
                android.widget.Toast.makeText(
                    context,
                    R.string.poll_list_attachment_error,
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    var multi by remember { mutableStateOf(initial?.multi ?: listMode) }
    // Numeric poll: respondents enter a number per option (summed up). Outside person mode it is
    // mutually exclusive with the multiple-choice toggle (a poll is either a checkbox poll or a
    // numeric poll). In person mode, numbers FORCE multiple choice (a person can fill in several
    // options), so the multi toggle is locked on while numbers is on.
    var numberMode by remember { mutableStateOf(initial?.numberMode ?: false) }
    // Person-related poll: the result is a table (persons × options, bottom row = column sums).
    var personMode by remember { mutableStateOf(initial?.personMode ?: false) }
    val validOptionIndices = options.indices.filter { options[it].isNotBlank() }
    val validOptions = validOptionIndices.map { options[it].trim() }
    val validOptionImages = if (listMode) emptyList() else validOptionIndices.map { optionImages.getOrNull(it) }
    val canSend = title.isNotBlank() && validOptions.size >= 2 && !isSending

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            // decorFitsSystemWindows = false: the dialog window uses WindowInsets instead of the
            // unspecified default (which pans the whole dialog up when the keyboard opens, pushing
            // the text fields off-screen). With false, the window resizes on Android <= 11 and the
            // content applies imePadding() itself on Android 12+ — the fields stay visible above
            // the keyboard in both cases.
            decorFitsSystemWindows = false
        )
    ) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // Edge-to-edge dialog (decorFitsSystemWindows = false): keep clear of the
                    // status/navigation bars, and stay above the keyboard (imePadding is a no-op
                    // when the window was resized by the system instead).
                    .systemBarsPadding()
                    .imePadding()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(
                            if (listMode) R.string.poll_editor_list_title else R.string.poll_editor_title
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(LucideIcons.X, contentDescription = stringResource(R.string.cancel))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.poll_title_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().keepVisibleOnIme()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = {
                            Text(
                                stringResource(
                                    if (listMode) R.string.poll_list_question_label else R.string.poll_question_label
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().keepVisibleOnIme()
                    )
                    Spacer(Modifier.height(8.dp))
                    for (i in options.indices) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = options[i],
                                onValueChange = { newValue ->
                                    val updated = options.toMutableList()
                                    updated[i] = newValue
                                    options = updated
                                },
                                label = {
                                    Text(
                                        stringResource(
                                            if (listMode) R.string.poll_list_option_label else R.string.poll_option_label,
                                            i + 1
                                        )
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f).keepVisibleOnIme().then(
                                    if (i == options.lastIndex) {
                                        Modifier.focusRequester(newOptionFocusRequester)
                                    } else {
                                        Modifier
                                    }
                                )
                            )
                            if (!listMode) {
                                IconButton(onClick = {
                                    imagePickerIndex = i
                                    imagePicker.launch(arrayOf("image/*"))
                                }) {
                                    Icon(
                                        LucideIcons.Image,
                                        contentDescription = stringResource(R.string.poll_add_image),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (options.size > 2) {
                                IconButton(onClick = {
                                    val updatedOptions = options.toMutableList()
                                    updatedOptions.removeAt(i)
                                    options = updatedOptions
                                    val updatedImages = optionImages.toMutableList()
                                    if (i in updatedImages.indices) updatedImages.removeAt(i)
                                    optionImages = updatedImages
                                }) {
                                    Icon(LucideIcons.X, contentDescription = stringResource(R.string.cancel), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (!listMode) {
                            optionImages.getOrNull(i)?.let { image ->
                                Row(
                                    modifier = Modifier.padding(start = 8.dp, top = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = image.absolutePath,
                                        contentDescription = stringResource(R.string.poll_add_image),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        stringResource(R.string.poll_image_attached),
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = {
                                        val updated = optionImages.toMutableList()
                                        updated[i] = null
                                        optionImages = updated
                                    }) {
                                        Icon(LucideIcons.X, contentDescription = stringResource(R.string.remove), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    TextButton(onClick = {
                        if (options.size < 10) {
                            options = options + ""
                            optionImages = optionImages + null
                            focusNewOptionRequest++
                        }
                    }) {
                        Icon(LucideIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            stringResource(
                                if (listMode) R.string.poll_list_add_option else R.string.poll_add_option
                            )
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    if (listMode) {
                        Text(
                            stringResource(R.string.poll_list_attachments),
                            style = MaterialTheme.typography.titleSmall
                        )
                        TextButton(onClick = { listAttachmentPicker.launch(arrayOf("*/*")) }) {
                            Icon(LucideIcons.Paperclip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.poll_list_add_attachment))
                        }
                        listAttachments.forEachIndexed { index, file ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    LucideIcons.Paperclip,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    file.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    listAttachments = listAttachments.filterIndexed { i, _ -> i != index }
                                }) {
                                    Icon(
                                        LucideIcons.X,
                                        contentDescription = stringResource(R.string.remove),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (!listMode) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = multi,
                                // Locked on while a person poll uses numbers (numbers force multiple choice).
                                enabled = !(personMode && numberMode),
                                onCheckedChange = { newMulti ->
                                    multi = newMulti
                                    // Outside person mode, multi and numbers are mutually exclusive.
                                    if (newMulti && !personMode) numberMode = false
                                }
                            )
                            Text(stringResource(R.string.poll_multi_choice), style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = personMode,
                                onCheckedChange = { newPerson ->
                                    personMode = newPerson
                                    if (newPerson) {
                                        if (numberMode) multi = true  // numbers force multi in person mode
                                    } else {
                                        // Turning off person mode: restore mutual exclusivity (multi XOR numbers).
                                        if (multi && numberMode) numberMode = false
                                    }
                                }
                            )
                            Text(stringResource(R.string.poll_person_mode), style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = numberMode,
                                onCheckedChange = { newNumber ->
                                    numberMode = newNumber
                                    if (newNumber) {
                                        if (personMode) multi = true   // numbers force multi in person mode
                                        else multi = false             // mutual exclusivity outside person mode
                                    }
                                }
                            )
                            Text(stringResource(R.string.poll_number_mode), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    PollAppearanceEditor(
                        appearance = appearance,
                        onChange = { appearance = it },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        helpTitle = stringResource(R.string.poll_appearance),
                        helpText = stringResource(R.string.help_appearance_text)
                    )
                    // The send button lives INSIDE the scrollable area so it is always fully
                    // visible (a fixed button at the bottom edge gets clipped when the keyboard
                    // or the screen height is small).
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            onCreate(
                                title.trim(), question.trim(), validOptions, validOptionImages,
                                listAttachments, appearance, multi, numberMode, personMode
                            )
                        },
                        enabled = canSend,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isSending) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Text(
                                stringResource(
                                    if (listMode) R.string.poll_list_send else R.string.poll_send
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

/**
 * Keeps a focused text field visible when the soft keyboard opens. Attach to any text field
 * inside a scrollable container (e.g. the poll/appointment editors). On focus the field is
 * scrolled into view; because the keyboard animates in and shrinks the viewport afterwards,
 * the scroll is repeated briefly so the field stays above the keyboard.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.keepVisibleOnIme(): Modifier {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()
    return this
        .bringIntoViewRequester(bringIntoViewRequester)
        .onFocusEvent { focusState ->
            if (focusState.isFocused) {
                coroutineScope.launch {
                    repeat(4) {
                        bringIntoViewRequester.bringIntoView()
                        delay(90)
                    }
                }
            }
        }
}

/**
 * Pre-fill data for the [AppointmentEditor]: an AI-detected appointment or a forwarded
 * appointment poll (which carries the full start/end + all-day details).
 */
private data class AppointmentInitial(
    val title: String,
    val question: String = "",
    val startDate: String,
    val startTime: String,
    val endDate: String,
    val endTime: String,
    val allDay: Boolean = false,
    val location: String = "",
    val image: File? = null,
    val appearance: PollAppearance = PollAppearance()
)

/** Adds [minutes] to an "HH:mm" time string (wraps around midnight). */
private fun addMinutesToTime(time: String, minutes: Int): String {
    val parts = time.split(":")
    val h = parts.getOrNull(0)?.toIntOrNull() ?: 9
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
    val total = h * 60 + m + minutes
    return "%02d:%02d".format((total / 60) % 24, total % 60)
}

/**
 * TERMIN (appointment) editor: title, question, start/end date+time, all-day toggle and location.
 * Shown as a full-screen overlay; [onCreate] is called with the validated appointment data. When
 * [initial] is set (an AI-detected appointment or a forwarded appointment poll), the fields are
 * pre-filled with it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppointmentEditor(
    isSending: Boolean,
    initial: AppointmentInitial?,
    initialAttachments: List<File> = emptyList(),
    onDismiss: () -> Unit,
    onCreate: (title: String, question: String, startDate: String, startTime: String, endDate: String, endTime: String, allDay: Boolean, location: String, image: File?, attachments: List<File>, appearance: PollAppearance) -> Unit
) {
    val context = LocalContext.current
    val isGermanUi = com.mailchat.util.SettingsUtils.isGermanUi(context)
    val today = java.time.LocalDate.now()
    // Default start time: the next full hour (e.g. 14:23 -> 15:00; exactly on the hour -> the
    // current hour). The end time defaults to start + 1 hour. An AI-detected appointment or a
    // forwarded appointment poll keeps its own times.
    fun nextFullHour(): String {
        val now = java.time.LocalDateTime.now()
        val hour = if (now.minute == 0) now.hour else now.hour + 1
        return "%02d:00".format(hour % 24)
    }
    val defaultStartTime = initial?.startTime?.takeIf { it.isNotBlank() } ?: nextFullHour()
    var title by remember { mutableStateOf(initial?.title?.takeIf { it.isNotBlank() } ?: (if (isGermanUi) "Termin: " else "Appointment: ")) }
    var question by remember { mutableStateOf(initial?.question ?: "") }
    var startDate by remember { mutableStateOf(initial?.startDate?.takeIf { it.isNotBlank() } ?: today.toString()) }
    var startTime by remember { mutableStateOf(defaultStartTime) }
    var endDate by remember { mutableStateOf(initial?.endDate?.takeIf { it.isNotBlank() } ?: today.toString()) }
    var endTime by remember { mutableStateOf(initial?.endTime?.takeIf { it.isNotBlank() } ?: addMinutesToTime(defaultStartTime, 60)) }
    var allDay by remember { mutableStateOf(initial?.allDay ?: false) }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var image by remember { mutableStateOf<File?>(initial?.image) }
    var appointmentAttachments by remember {
        mutableStateOf(initialAttachments.filter { it != initial?.image })
    }
    var appearance by remember { mutableStateOf(initial?.appearance ?: PollAppearance()) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val source = copyUriToFile(context, uri)
            val compressed = source?.let { compressImage(it, 500, exactWidth = true) }
            if (compressed != null && compressed != source) {
                image = compressed
            } else {
                source?.delete()
                android.widget.Toast.makeText(
                    context,
                    R.string.poll_image_error,
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

    val validDates = startDate.isNotBlank() && endDate.isNotBlank() &&
        (allDay || (startTime.isNotBlank() && endTime.isNotBlank())) &&
        (startDate < endDate || (startDate == endDate && (allDay || startTime <= endTime)))
    val canSend = title.isNotBlank() && validDates && !isSending

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            // See PollEditor: insets mode keeps the text fields visible when the keyboard opens
            // (the default unspecified mode pans the whole dialog up).
            decorFitsSystemWindows = false
        )
    ) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding()
                    .padding(16.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.appt_editor_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) {
                        Icon(LucideIcons.X, contentDescription = stringResource(R.string.cancel))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.appt_title_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().keepVisibleOnIme()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = { Text(stringResource(R.string.appt_question_label)) },
                        modifier = Modifier.fillMaxWidth().keepVisibleOnIme()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = allDay, onCheckedChange = { allDay = it })
                        Text(stringResource(R.string.appt_all_day))
                    }
                    Spacer(Modifier.height(8.dp))
                    ApptDateField(stringResource(R.string.appt_start_date), startDate, { showStartDatePicker = true })
                    Spacer(Modifier.height(8.dp))
                    if (!allDay) {
                        ApptTimeField(stringResource(R.string.appt_start_time), startTime, { showStartTimePicker = true })
                        Spacer(Modifier.height(8.dp))
                    }
                    ApptDateField(stringResource(R.string.appt_end_date), endDate, { showEndDatePicker = true })
                    Spacer(Modifier.height(8.dp))
                    if (!allDay) {
                        ApptTimeField(stringResource(R.string.appt_end_time), endTime, { showEndTimePicker = true })
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text(stringResource(R.string.appt_location_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().keepVisibleOnIme()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { imagePicker.launch(arrayOf("image/*")) }) {
                            Icon(LucideIcons.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                stringResource(
                                    if (image == null) R.string.poll_add_image else R.string.poll_change_image
                                )
                            )
                        }
                        if (image != null) {
                            IconButton(onClick = { image = null }) {
                                Icon(LucideIcons.X, contentDescription = stringResource(R.string.remove))
                            }
                        }
                    }
                    image?.let { selectedImage ->
                        AsyncImage(
                            model = selectedImage.absolutePath,
                            contentDescription = stringResource(R.string.poll_add_image),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                    PollAppearanceEditor(
                        appearance = appearance,
                        onChange = { appearance = it },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        helpTitle = stringResource(R.string.poll_appearance),
                        helpText = stringResource(R.string.help_appearance_text)
                    )
                    if (!validDates) {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.appt_date_invalid), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            onCreate(
                                title.trim(), question.trim(), startDate, startTime, endDate, endTime,
                                allDay, location.trim(), image, appointmentAttachments, appearance
                            )
                        },
                        enabled = canSend,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isSending) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Text(stringResource(R.string.appt_send))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    // Date pickers (Material3). The state is created when the picker branch enters composition
    // (i.e. when the picker opens) and discarded when it closes, so it always starts from the
    // current value.
    if (showStartDatePicker) {
        val state = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = apptDateToMillis(startDate)
        )
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val newDate = apptMillisToDate(millis)
                        // Keep the appointment duration: move the end by the same amount the start
                        // moved (the start time is unchanged here, so only the date shifts).
                        apptShiftEndKeepDuration(startDate, startTime, endDate, endTime, newDate, startTime, allDay)
                            ?.let { (newEndDate, newEndTime) ->
                                endDate = newEndDate
                                endTime = newEndTime
                            }
                        startDate = newDate
                    }
                    showStartDatePicker = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) { Text(stringResource(R.string.cancel)) }
            }
        ) {
            androidx.compose.material3.DatePicker(state = state)
        }
    }
    if (showEndDatePicker) {
        val state = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = apptDateToMillis(endDate)
        )
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { endDate = apptMillisToDate(it) }
                    showEndDatePicker = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showEndDatePicker = false }) { Text(stringResource(R.string.cancel)) }
            }
        ) {
            androidx.compose.material3.DatePicker(state = state)
        }
    }
    if (showStartTimePicker) {
        ApptTimePickerDialog(
            initialTime = startTime,
            onDismiss = { showStartTimePicker = false },
            onConfirm = { newTime ->
                // Keep the appointment duration: move the end by the same amount the start moved.
                apptShiftEndKeepDuration(startDate, startTime, endDate, endTime, startDate, newTime, allDay)
                    ?.let { (newEndDate, newEndTime) ->
                        endDate = newEndDate
                        endTime = newEndTime
                    }
                startTime = newTime
                showStartTimePicker = false
            }
        )
    }
    if (showEndTimePicker) {
        ApptTimePickerDialog(
            initialTime = endTime,
            onDismiss = { showEndTimePicker = false },
            onConfirm = { endTime = it; showEndTimePicker = false }
        )
    }
}

/**
 * A time picker dialog (Material3 TimePicker in a plain Dialog with OK/Cancel buttons).
 * [onConfirm] receives the chosen time as "HH:mm".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApptTimePickerDialog(initialTime: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val (h, m) = apptTimeParts(initialTime)
    val state = androidx.compose.material3.rememberTimePickerState(initialHour = h, initialMinute = m)
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                androidx.compose.material3.TimePicker(state = state)
                Spacer(Modifier.height(8.dp))
                Row {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { onConfirm("%02d:%02d".format(state.hour, state.minute)) }) {
                        Text(stringResource(R.string.ok))
                    }
                }
            }
        }
    }
}

/** Converts a "YYYY-MM-DD" date to epoch millis (UTC midnight), or null when invalid. */
private fun apptDateToMillis(date: String): Long? = try {
    java.time.LocalDate.parse(date).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
} catch (_: Exception) {
    null
}

/** Converts epoch millis (UTC) back to a "YYYY-MM-DD" date. */
private fun apptMillisToDate(millis: Long): String =
    java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()

/** Splits an "HH:mm" time into (hour, minute). */
private fun apptTimeParts(time: String): Pair<Int, Int> {
    val parts = time.split(":")
    return (parts.getOrNull(0)?.toIntOrNull() ?: 0) to (parts.getOrNull(1)?.toIntOrNull() ?: 0)
}

/**
 * Computes the new end date/time that keeps the appointment's duration unchanged when the start
 * moves from (oldStartDate, oldStartTime) to (newStartDate, newStartTime). Returns
 * Pair(newEndDate, newEndTime), or null when an input can't be parsed (caller keeps the old end).
 *
 * Handles both modes: the timed case (LocalDateTime, duration in minutes/seconds) and the all-day
 * case (LocalDate, duration in whole days — the time fields are not used and stay untouched).
 */
private fun apptShiftEndKeepDuration(
    oldStartDate: String,
    oldStartTime: String,
    oldEndDate: String,
    oldEndTime: String,
    newStartDate: String,
    newStartTime: String,
    allDay: Boolean
): Pair<String, String>? = try {
    if (allDay) {
        val oldStartD = java.time.LocalDate.parse(oldStartDate)
        val oldEndD = java.time.LocalDate.parse(oldEndDate)
        val days = java.time.temporal.ChronoUnit.DAYS.between(oldStartD, oldEndD)
        val newEndD = java.time.LocalDate.parse(newStartDate).plusDays(days)
        newEndD.toString() to oldEndTime
    } else {
        val oldStart = java.time.LocalDateTime.parse("${oldStartDate}T${oldStartTime}")
        val oldEnd = java.time.LocalDateTime.parse("${oldEndDate}T${oldEndTime}")
        val duration = java.time.Duration.between(oldStart, oldEnd)
        val newStart = java.time.LocalDateTime.parse("${newStartDate}T${newStartTime}")
        val newEnd = newStart.plus(duration)
        newEnd.toLocalDate().toString() to "%02d:%02d".format(newEnd.hour, newEnd.minute)
    }
} catch (_: Exception) {
    null
}

/** A read-only date field that opens a date picker when tapped (trailing icon). */
@Composable
private fun ApptDateField(label: String, value: String, onPick: () -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        singleLine = true,
        trailingIcon = {
            IconButton(onClick = onPick) {
                Icon(LucideIcons.Calendar, contentDescription = label)
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
}

/** A read-only time field that opens a time picker when tapped (trailing icon). */
@Composable
private fun ApptTimeField(label: String, value: String, onPick: () -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        singleLine = true,
        trailingIcon = {
            IconButton(onClick = onPick) {
                Icon(LucideIcons.Clock, contentDescription = label)
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
}

/** Interval for the live re-sync while an open poll is being watched (see PollView). */
private const val POLL_LIVE_RESYNC_INTERVAL_MS = 15_000L

@Composable
private fun PollImageAttachment(attachment: Attachment, contentDescription: String) {
    val context = LocalContext.current
    val file = remember(attachment) {
        com.mailchat.util.AttachmentUtils.resolveFile(context, attachment)
    }
    var imageAspectRatio by remember(attachment) { mutableStateOf(1f) }
    if (file != null) {
        AsyncImage(
            model = file.absolutePath,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(imageAspectRatio)
                .clip(RoundedCornerShape(8.dp)),
            onSuccess = { result ->
                val size = result.painter.intrinsicSize
                if (size.width > 0 && size.height > 0 &&
                    size.width.isFinite() && size.height.isFinite()
                ) {
                    imageAspectRatio = size.width / size.height
                }
            }
        )
    }
}

/**
 * Interactive poll (Umfrage) view: shows the question, the options as checkboxes (when open),
 * an answer button, the results as a bar chart and (for the creator) a close button.
 */
@Composable
private fun PollView(
    message: Message,
    viewModel: ChatDetailViewModel,
    onOpenAttachment: (Attachment) -> Unit = {},
    onOpenImage: (Attachment) -> Unit = {}
) {
    val pollId = message.pollId
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var results by remember { mutableStateOf<ChatDetailViewModel.PollResults?>(null) }
    // Fetch incoming emails ONCE when the poll view is opened (while the poll is still open),
    // so new votes and the result email are processed immediately (results show up right away).
    var pollSyncTriggered by remember(pollId) { mutableStateOf(false) }
    LaunchedEffect(pollId) {
        viewModel.observePollResults(pollId).collect { res ->
            results = res
            if (!pollSyncTriggered && res != null &&
                res.poll.status == com.mailchat.data.model.Poll.STATUS_OPEN
            ) {
                pollSyncTriggered = true
                // Start the fetch window at the poll message (minus 1h for clock skew), so all
                // poll answers — which are replies after the poll email — are covered.
                val periodStart = if (message.timestamp > 0) message.timestamp - 3_600_000 else null
                viewModel.syncChat(periodStartOverride = periodStart)
            }
        }
    }
    // Live re-sync while the poll is open. The one-shot sync above only catches answers that
    // arrived before the view was opened; new votes then depend on the IMAP push (which can miss
    // mail) or the periodic fallback poll — too slow to feel live. Re-syncing every few seconds
    // (an incremental, lightweight UID fetch) makes each new vote appear almost immediately while
    // the creator watches. Stops syncing once every recipient has answered (no more votes can
    // arrive).
    LaunchedEffect(pollId) {
        val periodStart = if (message.timestamp > 0) message.timestamp - 3_600_000 else null
        while (true) {
            delay(POLL_LIVE_RESYNC_INTERVAL_MS)
            val res = results
            if (res != null && res.poll.status == com.mailchat.data.model.Poll.STATUS_OPEN) {
                val allAnswered = res.recipients.isNotEmpty() && res.recipients.all { p ->
                    res.votes.any { it.voterEmail.trim().lowercase() == p.recipientEmail.trim().lowercase() }
                }
                if (!allAnswered) {
                    viewModel.syncChat(periodStartOverride = periodStart)
                }
            }
        }
    }
    val accountEmail = viewModel.uiState.value.accountEmail?.let { it.trim().lowercase() } ?: ""
    var selected by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var comment by remember { mutableStateOf("") }
    // Numeric polls: the number entered per option (aligned to the options, "" = not entered).
    var numberValues by remember { mutableStateOf<List<String>>(emptyList()) }
    var initialized by remember { mutableStateOf(false) }

    val r = results
    if (r == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    val poll = r.poll
    val options = PollFormat.optionsFromJson(poll.options)
    val relevantMessageIds = if (poll.groupId.isNotBlank()) {
        uiState.messages
            .filter {
                !it.isPollAnswer &&
                    (it.id == message.id || it.pollId == poll.groupId || it.pollId == poll.id)
            }
            .map { it.id }
            .toSet()
    } else {
        setOf(message.id)
    }
    val pollAttachments = uiState.attachmentsByMessage
        .filterKeys { it in relevantMessageIds }
        .values
        .flatten()
    val completedOptions = if (poll.numberMode) {
        emptySet()
    } else {
        r.votes.flatMap { PollFormat.indicesFromJson(it.optionIndices) }.toSet()
    }
    // Pre-select the user's existing vote (once, so live updates don't clobber the selection).
    if (!initialized) {
        val myVote = r.votes.firstOrNull { it.voterEmail.trim().lowercase() == accountEmail }
        selected = myVote?.let { PollFormat.indicesFromJson(it.optionIndices).toSet() } ?: emptySet()
        numberValues = if (myVote != null) {
            val vals = PollFormat.valuesFromJson(myVote.values)
            options.indices.map { i ->
                val v = vals.getOrElse(i) { 0.0 }
                if (v == 0.0) "" else fmtPollNum(v)
            }
        } else {
            options.indices.map { "" }
        }
        initialized = true
    }
    val isOpen = poll.status == com.mailchat.data.model.Poll.STATUS_OPEN
    // The poll message is outgoing in the creator's account and incoming in a recipient's.
    val isCreator = !message.isIncoming

    // Who has answered: the creator sees it live (per-recipient polls); a recipient sees the
    // same list from the structured result in the result email (once the poll is closed).
    val displayRecipients: List<Pair<String, Boolean>> = when {
        r.resultData?.recipients?.isNotEmpty() == true -> r.resultData.recipients
        r.recipients.isNotEmpty() -> r.recipients.map { p ->
            p.recipientEmail.trim().lowercase() to r.votes.any {
                it.voterEmail.trim().lowercase() == p.recipientEmail.trim().lowercase()
            }
        }
        else -> emptyList()
    }
    // Contact names for the participant list and the person table (fallback: the email).
    val nameEmails = remember(displayRecipients, r.votes) {
        (displayRecipients.map { it.first } + r.votes.map { it.voterEmail })
            .filter { it.isNotBlank() }.distinct()
    }
    var contactNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(nameEmails) {
        contactNames = viewModel.resolveContactNames(nameEmails)
    }

    PollAppearanceTheme(PollAppearance.fromJson(poll.appearance)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
        Text("📊 ${poll.title}", style = MaterialTheme.typography.titleLarge)
        // Always show the question (also in the result view, so the result stays understandable).
        if (poll.question.isNotBlank()) {
            Text(
                poll.question,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        if (pollAttachments.isNotEmpty()) {
            com.mailchat.ui.component.AttachmentMosaic(
                attachments = pollAttachments,
                isSpam = message.isSpam,
                onAttachmentClick = onOpenAttachment,
                onImageClick = onOpenImage
            )
            Spacer(Modifier.height(12.dp))
        }
        Text(
            if (isOpen) {
                when {
                    poll.personMode -> stringResource(R.string.poll_person_mode)
                    poll.numberMode -> stringResource(R.string.poll_number_mode)
                    poll.multi -> stringResource(R.string.poll_multi)
                    else -> stringResource(R.string.poll_single)
                }
            } else {
                stringResource(R.string.poll_result)
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        Spacer(Modifier.height(16.dp))

        if (isOpen) {
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                label = { Text(stringResource(R.string.poll_comment_label)) },
                modifier = Modifier.fillMaxWidth().keepVisibleOnIme()
            )
            Spacer(Modifier.height(12.dp))
            if (poll.numberMode) {
                // Numeric poll: a number input per option (the numbers are summed up in the result).
                for (i in options.indices) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            options[i],
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = numberValues.getOrElse(i) { "" },
                            onValueChange = { newValue ->
                                // Digits, an optional leading minus and at most one decimal point.
                                if (newValue.isEmpty() || newValue.matches(NUMBER_INPUT_REGEX)) {
                                    val updated = numberValues.toMutableList()
                                    while (updated.size < options.size) updated.add("")
                                    updated[i] = newValue
                                    numberValues = updated
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.width(90.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                val parsedValues = numberValues.map { it.toDoubleOrNull() ?: 0.0 }
                Button(
                    onClick = { viewModel.answerPoll(pollId, emptyList(), parsedValues, comment = comment.trim()) },
                    enabled = numberValues.any { it.isNotBlank() }
                ) {
                    Text(stringResource(R.string.poll_answer))
                }
            } else {
                for (i in options.indices) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = i in selected,
                            onCheckedChange = {
                                if (poll.multi) {
                                    val mutable = selected.toMutableSet()
                                    if (i in mutable) mutable.remove(i) else mutable.add(i)
                                    selected = mutable
                                } else {
                                    selected = if (i in selected) emptySet() else setOf(i)
                                }
                            }
                        )
                        Text(
                            options[i],
                            style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (i in completedOptions) {
                                TextDecoration.LineThrough
                            } else {
                                TextDecoration.None
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { viewModel.answerPoll(pollId, selected.toList(), comment = comment.trim()) },
                    enabled = selected.isNotEmpty()
                ) {
                    Text(stringResource(R.string.poll_answer))
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        // The result: a recipient uses the structured result from the result email (the same
        // aggregated data the creator sees); the creator computes it live from the votes.
        val rd = r.resultData
        if (poll.personMode) {
            // Person-related poll: a table (persons × options, bottom row = column sums), shown
            // live while open and after closing.
            val rows = rd?.rows?.takeIf { it.isNotEmpty() }
                ?: PollFormat.personTableRows(options, r.votes, poll.numberMode)
            val sums = rd?.sums?.takeIf { it.isNotEmpty() }
                ?: PollFormat.personColumnSums(options, r.votes, poll.numberMode)
            PollPersonTable(options = options, rows = rows, sums = sums, contactNames = contactNames)
        } else {
            PollBarChart(
                options = options,
                counts = rd?.counts?.takeIf { it.isNotEmpty() } ?: r.counts,
                totalVotes = rd?.total ?: r.totalVotes,
                numberMode = poll.numberMode
            )
        }

        if (r.votes.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.poll_audit_log), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            val auditDateFormat = remember {
                java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.getDefault())
            }
            r.votes.sortedByDescending { it.answeredAt }.forEach { vote ->
                val voteOptions = PollFormat.indicesFromJson(vote.optionIndices)
                    .map { index -> options.getOrElse(index) { "?" } }
                val voteValues = PollFormat.valuesFromJson(vote.values)
                val timestamp = if (vote.answeredAt > 0) {
                    auditDateFormat.format(java.util.Date(vote.answeredAt))
                } else {
                    ""
                }
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(
                        text = buildString {
                            if (timestamp.isNotBlank()) append(timestamp).append(" · ")
                            append(contactNames[vote.voterEmail.lowercase()] ?: vote.voterEmail)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (voteOptions.isNotEmpty()) {
                        Text(voteOptions.joinToString(", "), style = MaterialTheme.typography.bodySmall)
                    }
                    if (voteValues.isNotEmpty()) {
                        Text(
                            voteValues.joinToString(", ") { fmtPollNum(it) },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (vote.comment.isNotBlank()) {
                        Text(vote.comment, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Who has answered (creator: live per recipient; recipient: from the result email).
        if (displayRecipients.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.poll_recipients), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            for ((email, hasVoted) in displayRecipients) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (hasVoted) "✓" else "○",
                        color = if (hasVoted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(contactNames[email.lowercase()] ?: email, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (isOpen) {
            if (isCreator) {
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { viewModel.sendInterimResults(pollId) }) {
                    Text(stringResource(R.string.poll_send_interim))
                }
                TextButton(onClick = { viewModel.closePoll(pollId) }) {
                    Text(stringResource(R.string.poll_close))
                }
            }
        } else {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.poll_closed),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        }
    }
}

/** Interactive checklist email view: items can be completed and commented, without poll charts. */
@Composable
private fun ChecklistView(
    message: Message,
    viewModel: ChatDetailViewModel,
    onOpenAttachment: (Attachment) -> Unit = {},
    onOpenImage: (Attachment) -> Unit = {}
) {
    val pollId = message.pollId
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var results by remember { mutableStateOf<ChatDetailViewModel.PollResults?>(null) }
    var selected by remember(pollId) { mutableStateOf<Set<Int>>(emptySet()) }
    var itemComments by remember(pollId) { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var expandedComments by remember(pollId) { mutableStateOf<Set<Int>>(emptySet()) }
    var expandedProtocols by remember(pollId) { mutableStateOf<Set<Int>>(emptySet()) }
    var generalProtocolExpanded by remember(pollId) { mutableStateOf(false) }
    var initialized by remember(pollId) { mutableStateOf(false) }

    LaunchedEffect(pollId) {
        viewModel.observePollResults(pollId).collect { results = it }
    }

    val r = results
    if (r == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    val poll = r.poll
    val options = PollFormat.optionsFromJson(poll.options)
    val relevantMessageIds = if (poll.groupId.isNotBlank()) {
        uiState.messages
            .filter {
                !it.isPollAnswer &&
                    (it.id == message.id || it.pollId == poll.groupId || it.pollId == poll.id)
            }
            .map { it.id }
            .toSet()
    } else {
        setOf(message.id)
    }
    val checklistAttachments = uiState.attachmentsByMessage
        .filterKeys { it in relevantMessageIds }
        .values
        .flatten()
    val accountEmail = uiState.accountEmail?.trim()?.lowercase().orEmpty()
    if (!initialized) {
        val myVote = r.votes.firstOrNull { it.voterEmail.trim().lowercase() == accountEmail }
        val myComments = myVote?.let { ChecklistFormat.parseComments(it.comment) }
        selected = myVote?.let { PollFormat.indicesFromJson(it.optionIndices).toSet() } ?: emptySet()
        itemComments = myComments?.items.orEmpty()
        initialized = true
    }
    val savedCompletedOptions = r.votes.flatMap { PollFormat.indicesFromJson(it.optionIndices) }.toSet()
    val completedOptions = savedCompletedOptions + selected
    val allItemsCompleted = ChecklistFormat.allItemsCompleted(options.size, savedCompletedOptions)
    val isCreator = !message.isIncoming
    val auditDateFormat = remember {
        java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.getDefault())
    }
    fun voteTimestamp(vote: PollVote): String = if (vote.answeredAt > 0) {
        auditDateFormat.format(java.util.Date(vote.answeredAt))
    } else {
        ""
    }
    val isOpen = poll.status == com.mailchat.data.model.Poll.STATUS_OPEN
    val nameEmails = remember(r.votes) { r.votes.map { it.voterEmail }.filter { it.isNotBlank() }.distinct() }
    var contactNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(nameEmails) {
        contactNames = viewModel.resolveContactNames(nameEmails)
    }
    fun voteDisplayName(vote: PollVote): String =
        contactNames[vote.voterEmail.lowercase()] ?: vote.voterEmail

    PollAppearanceTheme(PollAppearance.fromJson(poll.appearance)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
        Text("✅ ${poll.title}", style = MaterialTheme.typography.titleLarge)
        if (poll.question.isNotBlank()) {
            Text(poll.question, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
        }
        if (checklistAttachments.isNotEmpty()) {
            com.mailchat.ui.component.AttachmentMosaic(
                attachments = checklistAttachments,
                isSpam = message.isSpam,
                onAttachmentClick = onOpenAttachment,
                onImageClick = onOpenImage
            )
            Spacer(Modifier.height(12.dp))
        }
        Text(
            stringResource(R.string.poll_list_create),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        Spacer(Modifier.height(16.dp))

        options.forEachIndexed { index, option ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = index in selected,
                    onCheckedChange = {
                        selected = if (index in selected) selected - index else selected + index
                    },
                    enabled = isOpen
                )
                Text(
                    option,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (index in completedOptions) TextDecoration.LineThrough else TextDecoration.None,
                    modifier = Modifier.weight(1f)
                )
            }
            val itemVotes = r.votes.filter { vote ->
                index in PollFormat.indicesFromJson(vote.optionIndices) ||
                    ChecklistFormat.parseComments(vote.comment)?.items?.containsKey(index) == true
            }
            val commentExpanded = index in expandedComments
            val protocolExpanded = index in expandedProtocols
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        expandedComments = if (commentExpanded) {
                            expandedComments - index
                        } else {
                            expandedComments + index
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                ) {
                    Text(stringResource(R.string.poll_list_comment))
                    Icon(
                        if (commentExpanded) LucideIcons.ChevronUp else LucideIcons.ChevronDown,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (itemVotes.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            expandedProtocols = if (protocolExpanded) {
                                expandedProtocols - index
                            } else {
                                expandedProtocols + index
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text("${stringResource(R.string.poll_audit_log)} (${itemVotes.size})")
                        Icon(
                            if (protocolExpanded) LucideIcons.ChevronUp else LucideIcons.ChevronDown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            if (isOpen && commentExpanded) {
                OutlinedTextField(
                    value = itemComments[index].orEmpty(),
                    onValueChange = { value ->
                        val updated = itemComments.toMutableMap()
                        if (value.isBlank()) updated.remove(index) else updated[index] = value
                        itemComments = updated
                    },
                    label = { Text(stringResource(R.string.poll_list_item_comment)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 48.dp)
                        .keepVisibleOnIme()
                )
            } else if (!isOpen && commentExpanded) {
                val ownComment = itemComments[index]
                if (!ownComment.isNullOrBlank()) {
                    Text(
                        ownComment,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 48.dp)
                    )
                }
            }
            if (itemVotes.isNotEmpty() && protocolExpanded) {
                itemVotes.sortedByDescending { it.answeredAt }.forEach { vote ->
                    val itemComment = ChecklistFormat.parseComments(vote.comment)?.items?.get(index)
                    Column(modifier = Modifier.padding(start = 48.dp, top = 2.dp, bottom = 2.dp)) {
                        Text(
                            text = buildString {
                                val timestamp = voteTimestamp(vote)
                                if (timestamp.isNotBlank()) append(timestamp).append(" · ")
                                append(voteDisplayName(vote))
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!itemComment.isNullOrBlank()) {
                            Text(itemComment, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (isOpen) {
            val hasComments = itemComments.values.any { it.isNotBlank() }
            Button(
                onClick = {
                    val answerComment = if (hasComments) {
                        ChecklistFormat.buildCommentsMarker(itemComments)
                    } else {
                        ""
                    }
                    viewModel.answerPoll(pollId, selected.toList(), comment = answerComment)
                },
                enabled = selected.isNotEmpty() || hasComments
            ) {
                Text(stringResource(R.string.poll_answer))
            }
        }

        if (isOpen && isCreator) {
            Spacer(Modifier.height(16.dp))
            if (allItemsCompleted) {
                Button(
                    onClick = { viewModel.closePoll(pollId) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.poll_list_close))
                }
            } else {
                Text(
                    stringResource(R.string.poll_list_close_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val generalVotes = r.votes.mapNotNull { vote ->
            val parsed = ChecklistFormat.parseComments(vote.comment)
            val text = parsed?.text ?: vote.comment
            if (text.isBlank()) null else vote to text
        }
        if (generalVotes.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            TextButton(
                onClick = { generalProtocolExpanded = !generalProtocolExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    stringResource(R.string.poll_audit_log),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (generalProtocolExpanded) LucideIcons.ChevronUp else LucideIcons.ChevronDown,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (generalProtocolExpanded) {
                generalVotes.sortedByDescending { it.first.answeredAt }.forEach { (vote, text) ->
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(
                            text = buildString {
                                val timestamp = voteTimestamp(vote)
                                if (timestamp.isNotBlank()) append(timestamp).append(" · ")
                                append(voteDisplayName(vote))
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(text, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        }
    }
}

/**
 * Dispatches a poll message to the right interactive view: an appointment (Termin) poll renders
 * [AppointmentView], everything else renders [PollView]. The mode is read from the poll record
 * (observed once), so a message that is an appointment is never shown as a regular poll.
 */
@Composable
private fun PollOrApptView(
    message: Message,
    viewModel: ChatDetailViewModel,
    onOpenAttachment: (Attachment) -> Unit = {},
    onOpenImage: (Attachment) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val chatId = uiState.chat?.id
    var isAppt by remember { mutableStateOf<Boolean?>(null) }
    var isList by remember(message.pollId) {
        mutableStateOf(ChecklistFormat.isChecklistBody(message.bodyFull.ifBlank { message.body }))
    }
    var loadFailed by remember(message.pollId, chatId) { mutableStateOf(false) }
    var retryCount by remember { mutableStateOf(0) }
    LaunchedEffect(message.pollId, chatId, retryCount) {
        // Widget deep links can open the message before the chat is loaded. observePollResults
        // needs the chat/account context, so wait for it instead of starting a one-shot flow that
        // immediately emits null and leaves the spinner running forever.
        if (chatId == null) return@LaunchedEffect
        isAppt = null
        loadFailed = false
        var receivedPoll = false
        val completed = withTimeoutOrNull(10_000) {
            viewModel.observePollResults(message.pollId).collect { res ->
                if (res != null) {
                    receivedPoll = true
                    isAppt = res.poll.appointmentMode
                    if (res.poll.groupId.startsWith(ChecklistFormat.GROUP_PREFIX)) {
                        isList = true
                    }
                }
            }
            true
        }
        if (isAppt == null && (completed != true || !receivedPoll)) {
            loadFailed = true
        }
    }
    when {
        isAppt == null && !loadFailed ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        isAppt == null -> Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(stringResource(R.string.poll_load_error), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { retryCount++ }) {
                Text(stringResource(R.string.retry))
            }
        }
        isAppt == true -> AppointmentView(message = message, viewModel = viewModel)
        isList -> ChecklistView(
            message = message,
            viewModel = viewModel,
            onOpenAttachment = onOpenAttachment,
            onOpenImage = onOpenImage
        )
        else -> PollView(
            message = message,
            viewModel = viewModel,
            onOpenAttachment = onOpenAttachment,
            onOpenImage = onOpenImage
        )
    }
}

/**
 * A clean card for a POLL / TERMIN ANSWER email ([Message.isPollAnswer]). Answer emails are
 * suppressed in the chat (the poll shows its own result), but they can still be opened — e.g. from
 * the home-screen widget. Instead of the raw body (checkbox lines + the [[appt-answer:...]] /
 * [[poll-answer:...]] machine marker), this shows the SAME information in a readable form: the
 * answered poll/appointment title, the chosen option(s) and the optional comment.
 */
@Composable
private fun PollAnswerCard(message: Message, viewModel: ChatDetailViewModel) {
    val context = LocalContext.current
    val isGerman = SettingsUtils.isGermanUi(context)
    val body = message.bodyFull.ifBlank { message.body }
    // Appointment answer (Ja/Nein/Vielleicht + comment) OR a regular poll answer (options/values).
    val apptAnswer = AppointmentFormat.parseApptAnswerMarker(body)
    val pollAnswer = if (apptAnswer == null) {
        PollFormat.parseAnswerMarker(body) ?: PollFormat.parseAnswerNumMarker(body)
    } else {
        null
    }
    // The poll being answered (title + option labels). Null while loading / when not found — the
    // answer rows below still work without it (appointment labels are fixed).
    var poll by remember { mutableStateOf<com.mailchat.data.model.Poll?>(null) }
    LaunchedEffect(message.pollId) {
        if (message.pollId.isNotBlank()) {
            viewModel.observePollResults(message.pollId).collect { poll = it?.poll }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        poll?.let { p ->
            val icon = when {
                p.appointmentMode -> "📅"
                p.groupId.startsWith(ChecklistFormat.GROUP_PREFIX) -> "✅"
                else -> "📊"
            }
            Text(
                "$icon ${p.title}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))
        }
        when {
            apptAnswer != null -> {
                val labels = listOf(
                    stringResource(R.string.appt_answer_yes),
                    stringResource(R.string.appt_answer_no),
                    stringResource(R.string.appt_answer_maybe)
                )
                PollAnswerRow("✅", "${if (isGerman) "Antwort" else "Answer"}: ${labels.getOrElse(apptAnswer.choice) { "?" }}")
                if (apptAnswer.comment.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    PollAnswerRow("💬", "${if (isGerman) "Kommentar" else "Comment"}: ${apptAnswer.comment}")
                }
            }
            pollAnswer != null -> {
                val options = poll?.let { PollFormat.optionsFromJson(it.options) } ?: emptyList()
                // Prefer the poll's option labels; when the poll isn't loaded (e.g. a cross-account
                // answer whose poll lives in another account/chat) read the X-marked option texts
                // straight from the body instead.
                val selected = if (options.isNotEmpty()) {
                    pollAnswer.optionIndices.map { idx -> options.getOrElse(idx) { "?${idx + 1}" } }
                } else {
                    PollFormat.parseXMarkedOptions(body)
                }
                if (selected.isNotEmpty()) {
                    PollAnswerRow("✅", "${if (isGerman) "Antwort" else "Answer"}: ${selected.joinToString(", ")}")
                }
                if (pollAnswer.values.isNotEmpty()) {
                    PollAnswerRow("🔢", pollAnswer.values.joinToString(", "))
                }
            }
        }
        if (apptAnswer == null) {
            val checklistComments = ChecklistFormat.parseComments(body)
            val answerComment = if (checklistComments != null) {
                buildString {
                    val options = poll?.let { PollFormat.optionsFromJson(it.options) }.orEmpty()
                    checklistComments.items.toSortedMap().forEach { (index, text) ->
                        val label = options.getOrElse(index) { "Listenpunkt ${index + 1}" }
                        append(label).append(": ").append(text).append('\n')
                    }
                    if (checklistComments.text.isNotBlank()) {
                        if (isNotEmpty()) append('\n')
                        append(checklistComments.text)
                    }
                }.trim()
            } else {
                AppointmentFormat.parseApptComment(body)
            }
            if (answerComment.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                PollAnswerRow(
                    "💬",
                    "${if (isGerman) "Kommentar" else "Comment"}: $answerComment"
                )
            }
        }
    }
}

/** One line of the [PollAnswerCard]: a small icon + the answer text. */
@Composable
private fun PollAnswerRow(icon: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(icon, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * Interactive TERMIN (appointment) view: shows the date/time/location, the Ja/Nein/Vielleicht
 * answer (with an optional comment), the responses (creator: live; recipient: the ASCII result
 * once closed), an "Add to calendar" button (ICS share) and (for the creator) a close button.
 */
@Composable
private fun AppointmentView(message: Message, viewModel: ChatDetailViewModel) {
    val context = LocalContext.current
    val pollId = message.pollId
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var results by remember { mutableStateOf<ChatDetailViewModel.PollResults?>(null) }
    var apptSyncTriggered by remember(pollId) { mutableStateOf(false) }
    LaunchedEffect(pollId) {
        viewModel.observePollResults(pollId).collect { res ->
            results = res
            if (!apptSyncTriggered && res != null &&
                res.poll.status == com.mailchat.data.model.Poll.STATUS_OPEN
            ) {
                apptSyncTriggered = true
                val periodStart = if (message.timestamp > 0) message.timestamp - 3_600_000 else null
                viewModel.syncChat(periodStartOverride = periodStart)
            }
        }
    }
    val accountEmail = viewModel.uiState.value.accountEmail?.let { it.trim().lowercase() } ?: ""
    var selectedChoice by remember { mutableStateOf<Int?>(null) }
    var comment by remember { mutableStateOf("") }
    var initialized by remember { mutableStateOf(false) }
    val isGerman = com.mailchat.util.SettingsUtils.isGermanUi(context)

    val r = results
    if (r == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    val poll = r.poll
    val relevantMessageIds = if (poll.groupId.isNotBlank()) {
        uiState.messages
            .filter { it.pollId == poll.groupId && !it.isPollAnswer }
            .map { it.id }
            .toSet()
    } else {
        setOf(message.id)
    }
    val appointmentImage = uiState.attachmentsByMessage
        .filterKeys { it in relevantMessageIds }
        .values
        .flatten()
        .firstOrNull { attachment ->
            attachment.isImage && attachment.fileName.startsWith("mailchat_appt_", ignoreCase = true)
        }
    // Pre-select the user's existing answer (once, so live updates don't clobber the selection).
    if (!initialized) {
        val myVote = r.votes.firstOrNull { it.voterEmail.trim().lowercase() == accountEmail }
        selectedChoice = myVote?.let { PollFormat.indicesFromJson(it.optionIndices).firstOrNull() }
        comment = myVote?.comment ?: ""
        initialized = true
    }
    val isOpen = poll.status == com.mailchat.data.model.Poll.STATUS_OPEN
    val isCreator = !message.isIncoming
    val choiceLabels = listOf(
        stringResource(R.string.appt_answer_yes),
        stringResource(R.string.appt_answer_no),
        stringResource(R.string.appt_answer_maybe)
    )
    val dateLabel = AppointmentFormat.dateLabel(
        poll.startDate, poll.startTime, poll.endDate, poll.endTime, poll.allDay, isGerman
    )
    // Contact names for the response list (fallback: the email). For a closed appointment the
    // recipient sees the structured responses from the result email (not the local votes).
    val responseEmails = remember(r.votes, r.apptResultData) {
        (r.votes.map { it.voterEmail } + (r.apptResultData?.responses?.map { it.email } ?: emptyList()))
            .filter { it.isNotBlank() }.distinct()
    }
    var contactNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(responseEmails) {
        contactNames = viewModel.resolveContactNames(responseEmails)
    }

    PollAppearanceTheme(PollAppearance.fromJson(poll.appearance)) {
        Column(
            Modifier
                .fillMaxSize()
                // imePadding BEFORE verticalScroll: the keyboard shrinks the scrollable viewport
                // (instead of covering it), so the answer fields stay above the keyboard. It is a
                // no-op when the system resized the window instead (adjustResize on older Android).
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
        Text("📅 ${poll.title}", style = MaterialTheme.typography.titleLarge)
        if (poll.question.isNotBlank()) {
            Text(poll.question, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(12.dp))
        // Date + location.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(LucideIcons.Calendar, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(dateLabel, style = MaterialTheme.typography.bodyLarge)
        }
        if (poll.location.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Icon(LucideIcons.MapPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(poll.location, style = MaterialTheme.typography.bodyLarge)
            }
        }
        appointmentImage?.let { image ->
            Spacer(Modifier.height(12.dp))
            PollImageAttachment(image, poll.title)
        }

        if (isOpen) {
            Spacer(Modifier.height(16.dp))
            // Optional comment.
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                label = { Text(stringResource(R.string.appt_comment_label)) },
                // keepVisibleOnIme: scroll the field above the keyboard when it gains focus.
                modifier = Modifier.fillMaxWidth().keepVisibleOnIme()
            )
            Spacer(Modifier.height(12.dp))
            // Annehmen / Ablehnen / Vielleicht — direkte Antwort-Buttons (Einladungs-Karten-Stil).
            // choice: 0=Ja/Annehmen, 1=Nein/Ablehnen, 2=Vielleicht (wie im appt-answer-Marker).
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.answerAppointment(pollId, 0, comment.trim()) },
                    enabled = !uiStateIsSending(viewModel),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.invitation_accept), maxLines = 1)
                }
                OutlinedButton(
                    onClick = { viewModel.answerAppointment(pollId, 1, comment.trim()) },
                    enabled = !uiStateIsSending(viewModel),
                    modifier = Modifier.weight(1f),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.invitation_decline), maxLines = 1)
                }
                OutlinedButton(
                    onClick = { viewModel.answerAppointment(pollId, 2, comment.trim()) },
                    enabled = !uiStateIsSending(viewModel),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.invitation_maybe), maxLines = 1)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        // Responses. Creator: live (from the votes). Recipient (closed): the ASCII result body.
        if (isCreator) {
            val deduped = r.votes
            if (deduped.isNotEmpty()) {
                Text(stringResource(R.string.appt_recipients), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                for (vote in deduped) {
                    val choice = PollFormat.indicesFromJson(vote.optionIndices).firstOrNull()
                    val label = choice?.let { choiceLabels.getOrNull(it) } ?: "—"
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            if (choice != null) "✓" else "○",
                            color = if (choice != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(contactNames[vote.voterEmail.lowercase()] ?: vote.voterEmail, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                buildString {
                                    append(label)
                                    if (vote.comment.isNotBlank()) append(" — ").append(vote.comment)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            } else {
                Text(
                    stringResource(R.string.appt_no_response),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (!isOpen) {
            // Recipient, closed: show the structured result (the same responses the creator
            // sees), rendered like the creator's list. Fallback: the ASCII result body (legacy
            // result emails without the structured payload).
            val responses = r.apptResultData?.responses
            if (!responses.isNullOrEmpty()) {
                Text(stringResource(R.string.appt_recipients), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                for (resp in responses) {
                    val label = choiceLabels.getOrElse(resp.choice) { "—" }
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            "✓",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(contactNames[resp.email.lowercase()] ?: resp.email, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                buildString {
                                    append(label)
                                    if (resp.comment.isNotBlank()) append(" — ").append(resp.comment)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                // Summary line (Ja/Nein/Vielleicht counts).
                val counts = IntArray(3)
                for (resp in responses) if (resp.choice in 0..2) counts[resp.choice]++
                Text(
                    buildString {
                        append(choiceLabels.getOrElse(0) { "Ja" }).append(": ").append(counts[0]).append(" · ")
                        append(choiceLabels.getOrElse(1) { "Nein" }).append(": ").append(counts[1]).append(" · ")
                        append(choiceLabels.getOrElse(2) { "Vielleicht" }).append(": ").append(counts[2])
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            } else {
                val body = message.bodyFull.ifBlank { message.body }
                if (body.isNotBlank()) {
                    Text(
                        body,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        // "Add to calendar" (ICS share) — available to everyone, open or closed.
        OutlinedButton(onClick = { viewModel.shareAppointmentToCalendar(pollId) }, modifier = Modifier.fillMaxWidth()) {
            Icon(LucideIcons.Calendar, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.appt_calendar))
        }

        if (isOpen) {
            if (isCreator) {
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { viewModel.closePoll(pollId) }) {
                    Text(stringResource(R.string.appt_close))
                }
            }
        } else {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.poll_closed),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        }
    }
}

/** Reads the current isSending flag from the ViewModel (for the answer button's enabled state). */
private fun uiStateIsSending(viewModel: ChatDetailViewModel): Boolean = viewModel.uiState.value.isSending

/** A simple horizontal bar chart for the poll results. */
@Composable
private fun PollBarChart(options: List<String>, counts: List<Int>, totalVotes: Int, numberMode: Boolean = false) {
    val maxCount = counts.maxOrNull() ?: 0
    // Numeric polls can have negative values: scale by the largest absolute value and draw a
    // diverging bar (zero line in the middle, positive → right, negative → left in red).
    val maxAbs = counts.maxOfOrNull { abs(it) } ?: 0
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in options.indices) {
            val count = counts.getOrElse(i) { 0 }
            // Highlight the leading option (bold label) in a regular count poll.
            val isLeader = !numberMode && maxCount > 0 && count == maxCount
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    options[i],
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isLeader) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal,
                    modifier = Modifier.widthIn(max = 140.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                if (numberMode) {
                    val fraction = if (maxAbs > 0) abs(count).toFloat() / maxAbs else 0f
                    Box(
                        Modifier
                            .weight(1f)
                            .height(18.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        // Zero line in the middle of the track.
                        Box(
                            Modifier
                                .align(Alignment.Center)
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                        )
                        if (count > 0) {
                            // Positive: bar grows to the right from the zero line.
                            Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.5f)) {
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(fraction)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        } else if (count < 0) {
                            // Negative: red bar grows to the left from the zero line.
                            Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(0.5f)) {
                                Box(
                                    Modifier
                                        .align(Alignment.CenterEnd)
                                        .fillMaxHeight()
                                        .fillMaxWidth(fraction)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.error)
                                )
                            }
                        }
                    }
                } else {
                    val fraction = if (maxCount > 0) count.toFloat() / maxCount else 0f
                    Box(
                        Modifier
                            .weight(1f)
                            .height(18.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        if (fraction > 0f) {
                            Box(
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fraction)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                // Regular count polls: show the percentage of all votes next to the count.
                val countLabel = if (numberMode) {
                    "$count"
                } else {
                    val pct = if (totalVotes > 0) count * 100 / totalVotes else 0
                    "$count ($pct%)"
                }
                Text(
                    countLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isLeader) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(if (numberMode) 44.dp else 72.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(if (numberMode) R.string.poll_total else R.string.poll_votes, totalVotes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * A table for a person-related poll: rows = persons (voters, already deduped — one row per
 * person), columns = options, and a bottom row with the column sums. For a checkbox poll a cell
 * is "✓" when the option was selected; for a numeric poll it is the entered number. The person
 * column shows the contact name when known (else the email).
 */
@Composable
private fun PollPersonTable(
    options: List<String>,
    rows: List<List<String>>,
    sums: List<Int>,
    contactNames: Map<String, String>
) {
    val personWidth = 140.dp
    val optWidth = 84.dp

    Column(Modifier.horizontalScroll(rememberScrollState())) {
        // Header row
        Row {
            PollTableCell(stringResource(R.string.poll_person), personWidth, bold = true)
            for (opt in options) PollTableCell(opt, optWidth, bold = true, centered = true)
        }
        // One row per person (contact name when known, else the email)
        for (row in rows) {
            Row {
                PollTableCell(contactNames[row.first().lowercase()] ?: row.first(), personWidth)
                for (i in options.indices) PollTableCell(row.getOrElse(i + 1) { "" }, optWidth, centered = true)
            }
        }
        // Bottom row: the sum of each column
        Row {
            PollTableCell(stringResource(R.string.poll_sum), personWidth, bold = true)
            for (i in options.indices) PollTableCell(sums.getOrElse(i) { 0 }.toString(), optWidth, bold = true, centered = true)
        }
    }
}

/** A single bordered cell of the person-poll table. */
@Composable
private fun PollTableCell(text: String, width: Dp, bold: Boolean = false, centered: Boolean = false) {
    Box(
        modifier = Modifier
            .width(width)
            .heightIn(min = 34.dp)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}

// Numeric poll input: an optional leading minus, digits and at most one decimal point.
private val NUMBER_INPUT_REGEX = Regex("^-?\\d*\\.?\\d*$")

/** Formats a number without a trailing ".0" for whole values (5.0 → "5", 3.5 → "3.5"). */
private fun fmtPollNum(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()

/**
 * Newsletter unsubscribe dialog: shown when the user taps the green "Newsletter" tag in the full
 * email view. Displays the List-Unsubscribe address (mailto: or https:) found in the email and
 * offers an "Abmelden" action. mailto: sends directly without compose; https: opens the browser.
 * If the email carries no List-Unsubscribe header, the dialog only informs the user.
 */
@Composable
private fun NewsletterUnsubscribeDialog(
    listUnsubscribe: String,
    onDismiss: () -> Unit,
    onMailto: () -> Unit,
    onUrl: (String) -> Unit
) {
    val unsub = listUnsubscribe.trim().trim('<', '>')
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.newsletter_unsubscribe_title)) },
        text = {
            Text(
                if (unsub.isBlank()) {
                    stringResource(R.string.newsletter_unsubscribe_none)
                } else {
                    stringResource(R.string.newsletter_unsubscribe_address, unsub)
                }
            )
        },
        confirmButton = {
            if (unsub.isNotBlank()) {
                TextButton(onClick = {
                    when {
                        unsub.startsWith("mailto:", ignoreCase = true) -> onMailto()
                        unsub.startsWith("http://", ignoreCase = true) ||
                            unsub.startsWith("https://", ignoreCase = true) -> onUrl(unsub)
                    }
                }) {
                    Text(stringResource(R.string.unsubscribe))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullEmailView(
    message: Message,
    toAddress: String,
    attachments: List<Attachment>,
    // All ratings for this message (one per rater, e.g. in group chats), shown in the header as
    // "smiley + who rated". Empty when there are none.
    ratings: List<com.mailchat.data.model.MessageRating> = emptyList(),
    noReply: Boolean,
    onBack: () -> Unit,
    onReplyWithQuote: (Message) -> Unit,
    onReply: (Message) -> Unit,
    onReplyAll: (Message) -> Unit,
    onForward: (Message) -> Unit,
    onForwardPoll: (Message) -> Unit,
    onRecycle: (Message) -> Unit = {},
    isSpamNow: Boolean,
    spamCategory: String = "",
    onShowSpamCategory: () -> Unit,
    // Marks this email as phishing (from the link-confirmation dialog).
    onMarkAsPhishing: (Message) -> Unit = {},
    customTag: String = "",
    isStarredNow: Boolean,
    onToggleStarred: () -> Unit,
    onDeleteMessage: (Message) -> Unit,
    isTodoNow: Boolean,
    onToggleTodo: () -> Unit,
    onShowRawSource: () -> Unit,
    onSaveDecryptedToSent: (Message) -> Unit = {},
    onOpenAttachment: (Attachment) -> Unit,
    onOpenImage: (Attachment) -> Unit = {},
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    viewModel: ChatDetailViewModel,
    // An AI appointment was detected (single result, or one picked from several): the parent
    // shows the choice "send as appointment poll" vs. "add to my calendar".
    onApptAction: (com.mailchat.ai.GeminiService.Appointment, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    // Newsletter unsubscribe dialog: opened when the user taps the "Newsletter" or "Ungewollt" tag.
    var showUnsubDialog by remember { mutableStateOf(false) }
    if (showUnsubDialog) {
        NewsletterUnsubscribeDialog(
            listUnsubscribe = message.listUnsubscribe,
            onDismiss = { showUnsubDialog = false },
            onMailto = {
                showUnsubDialog = false
                viewModel.unsubscribeFromNewsletter(message)
            },
            onUrl = { url ->
                showUnsubDialog = false
                try {
                    context.startActivity(
                        android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(url)
                        )
                    )
                } catch (_: Exception) {
                    android.widget.Toast.makeText(context, url, android.widget.Toast.LENGTH_LONG).show()
                }
            }
        )
    }
    val isHtml = message.bodyFull.contains("<", ignoreCase = true)
    // A poll message (not a poll answer, not a result email) is rendered as an interactive poll
    // instead of the raw body. Result emails show the ASCII bars as a regular email.
    val isPoll = message.pollId.isNotBlank() && !message.isPollAnswer &&
        PollFormat.parseResultMarker(message.bodyFull.ifBlank { message.body }) == null &&
        AppointmentFormat.parseApptResultMarker(message.bodyFull.ifBlank { message.body }) == null
    // Eingehende ICS-Einladung (text/calendar-Anhang, METHOD:REQUEST): wird als Einladungskarte
    // mit Annehmen/Ablehnenshown (sendet eine iTIP-Antwort, RFC 5546).
    val icsInvitation = remember(attachments, message.isIncoming) {
        val att = attachments.firstOrNull {
            it.mimeType.contains("calendar", ignoreCase = true) ||
                it.fileName.endsWith(".ics", ignoreCase = true)
        }
        // Diagnose: warum wird (keine) Einladungskarte gezeigt? Anzahlen + ICS-Fund loggen.
        com.mailchat.ai.AppLogger.log(
            context,
            "ICS check: msg=${message.id} incoming=${message.isIncoming} atts=${attachments.size} " +
                "icsAtt=${att?.fileName ?: "NONE"} mime=${att?.mimeType ?: "-"} uri=${att?.uri ?: "-"}"
        )
        if (att == null || !message.isIncoming) null else try {
            val content = java.io.File(att.uri).readText(Charsets.UTF_8)
            val data = com.mailchat.util.IcsParser.parse(content)
            val ok = data != null && data.method == com.mailchat.util.IcsParser.Method.REQUEST &&
                data.event?.hasDates == true
            com.mailchat.ai.AppLogger.log(
                context,
                "ICS parse: method=${data?.method} hasDates=${data?.event?.hasDates} ok=$ok len=${content.length}"
            )
            if (ok) data.event else null
        } catch (e: Exception) {
            com.mailchat.ai.AppLogger.log(context, "ICS read/parse failed: ${e.javaClass.simpleName}")
            null
        }
    }
    val isPhishingEmail = spamCategory == "phishing"
    // The WebView's client is created once (in the AndroidView factory), so it would capture a
    // stale phishing state. rememberUpdatedState keeps a reference that always reads the current
    // value, so marking/unmarking phishing takes effect immediately (no need to reopen the email).
    val isPhishingEmailRef = rememberUpdatedState(isPhishingEmail)
    val blockImagesForSpam = isSpamNow && spamCategory != "newsletter"
    var loadImages by remember { mutableStateOf(false) }
    var showAttachments by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<android.webkit.WebView?>(null) }
    var isCreatingEvent by remember { mutableStateOf(false) }
    // Tasks / follow-ups detection (on-device): spinner state + the detected tasks
    // (null = no detection pending). Shown in a dialog with calendar + tasks-app actions.
    var isDetectingTasks by remember { mutableStateOf(false) }
    var pendingFollowUps by remember { mutableStateOf<List<com.mailchat.ai.GeminiService.FollowUp>?>(null) }
    // Multiple appointments detected by the AI: shown as a selection dialog before anything is
    // created in the calendar. Null = no selection pending.
    var pendingAppointments by remember { mutableStateOf<List<com.mailchat.ai.GeminiService.Appointment>?>(null) }
    // A link in the email was tapped: shown as a confirmation dialog (full, unmasked URL) before
    // it is opened. The user can also mark the email as phishing from this dialog. Null = none.
    var pendingUrl by remember { mutableStateOf<String?>(null) }
    // Help dialog for the link-confirmation dialog (explains the phishing option).
    var showLinkHelp by remember { mutableStateOf(false) }
    // KI-Übersetzen: one-tap translation of this email (on-device).
    var showTranslation by remember { mutableStateOf(false) }
    val fullEmailUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val htmlForView = remember(message.bodyFull, attachments, loadImages) {
        val selectionCss = "<style>*{-webkit-user-select:text;user-select:text;-webkit-touch-callout:default;} body{margin:0;padding:8px;}</style>"
        var h = message.bodyFull
        // Inline-CID-Bilder liegen lokal vor (mit der E-Mail empfangen) -> immer sofort anzeigen
        val hasCidRefs = h.contains("cid:", ignoreCase = true)
        com.mailchat.ai.AppLogger.log(context, "CID debug: msg=${message.id} totalAtt=${attachments.size} imgAtt=${attachments.count { it.isImage }} hasCid=$hasCidRefs subject=${message.subject.take(40)}")
        val imageAttachments = attachments.filter { it.isImage }
        for (img in imageAttachments) {
            val refs = listOfNotNull(
                img.contentId.takeIf { it.isNotBlank() },
                img.fileName.takeIf { it.isNotBlank() }
            )
            if (refs.isEmpty()) continue
            var file = File(img.uri)
            if (!file.exists()) {
                val attDir = File(context.filesDir, "attachments")
                if (attDir.exists()) {
                    val searchName = img.fileName.ifBlank { img.contentId }
                    file = attDir.listFiles()?.firstOrNull { it.name.endsWith(searchName) } ?: file
                }
            }
            if (!file.exists()) {
                com.mailchat.ai.AppLogger.log(context, "CID NOT FOUND: uri=${img.uri} cid=${img.contentId} name=${img.fileName}")
                continue
            }
            val b64 = android.util.Base64.encodeToString(file.readBytes(), android.util.Base64.NO_WRAP)
            val dataUri = "data:${img.mimeType};base64,$b64"
            var replaced = false
            for (ref in refs) {
                val cid = Regex.escape(ref)
                val before = h.length
                h = h.replace(Regex("cid:<$cid>", RegexOption.IGNORE_CASE), dataUri)
                h = h.replace(Regex("cid:$cid", RegexOption.IGNORE_CASE), dataUri)
                if (h.length != before) replaced = true
            }
            com.mailchat.ai.AppLogger.log(context, "CID replace: cid=${img.contentId} file=${file.name}(${file.length()}b) replaced=$replaced")
        }
        // Noch verbleibende cid:-Referenzen als broken-link-Platzhalter ersetzen
        h = h.replace(Regex("<img[^>]*src\\s*=\\s*[\"']cid:[^\"']*[\"'][^>]*>", RegexOption.IGNORE_CASE), "")
        if (!loadImages) {
            // Nur externe Bild-Referenzen (Download nötig) entfernen, cid-/data-Bilder bleiben
            h = h.replace(Regex("<img[^>]*src\\s*=\\s*[\"'](?!cid:|data:)[^\"']*['\"][^>]*>", RegexOption.IGNORE_CASE), "")
        }
        // Safe message view: strip scripts, iframes, event handlers and dangerous URLs/CSS so
        // the (JS-disabled) WebView can never execute attacker code from the email.
        h = com.mailchat.util.HtmlSanitizer.sanitize(h)
        if (h.contains("<")) {
            selectionCss + h
        } else {
            "<!DOCTYPE html><html><head><meta charset=\"utf-8\">$selectionCss</head><body><pre style=\"white-space:pre-wrap;font-family:sans-serif;\">${android.text.Html.escapeHtml(h)}</pre></body></html>"
        }
    }
    val emailText = buildString {
        if (isHtml) {
            val body = message.bodyFull.cleanInvisible()
            val bodyWithoutWrapper = body
                .replaceFirst(Regex("(?i)<!DOCTYPE[^>]*>\\s*"), "")
                .replaceFirst(Regex("(?i)<html[^>]*>\\s*"), "")
                .replaceFirst(Regex("(?i)</html>\\s*$"), "")
                .replaceFirst(Regex("(?is)<head>.*?</head>\\s*"), "")
                .replaceFirst(Regex("(?i)<body[^>]*>\\s*"), "")
                .replaceFirst(Regex("(?i)\\s*</body>\\s*$"), "")
            append("<html><head><meta charset=\"utf-8\"></head><body>")
            appendLine("<div style=\"margin-bottom:12px;padding-bottom:8px;border-bottom:1px solid #ccc;\">")
            appendLine("<p style=\"margin:4px 0;\"><b>${message.subject.ifBlank { stringResource(R.string.full_email) }}</b></p>")
            appendLine("<p style=\"margin:4px 0;\">${stringResource(R.string.from)}: ${message.from}</p>")
            appendLine("<p style=\"margin:4px 0;\">${stringResource(R.string.to_label)}: $toAddress</p>")
            appendLine("<p style=\"margin:4px 0;\">${stringResource(R.string.date)}: ${DateUtils.formatFull(message.timestamp)}</p>")
            appendLine("</div>")
            append(bodyWithoutWrapper)
            append("</body></html>")
        } else {
            appendLine(message.subject.ifBlank { stringResource(R.string.full_email) })
            appendLine(stringResource(R.string.from) + ": " + message.from)
            appendLine(stringResource(R.string.to_label) + ": " + toAddress)
            appendLine(stringResource(R.string.date) + ": " + DateUtils.formatFull(message.timestamp))
            appendLine()
            append(message.bodyFull.cleanInvisible())
        }
    }
    // ---- PDF export ("Save as PDF") ----
    // Mode-selection dialog (4 encryption modes), password dialog (modes 2/3) and the SAF
    // launcher that writes the final PDF. State lives here so the dropdown menu and the dialogs
    // can share it.
    var showPdfModeDialog by remember { mutableStateOf(false) }
    var showPdfPasswordDialog by remember { mutableStateOf(false) }
    // Encryption mode chosen in the mode dialog (0 = nothing chosen yet).
    var pdfPendingMode by remember { mutableStateOf(0) }
    var pdfPassword1 by remember { mutableStateOf("") }
    var pdfPassword2 by remember { mutableStateOf("") }
    var pdfPasswordError by remember { mutableStateOf<String?>(null) }
    var pdfExporting by remember { mutableStateOf(false) }

    val suggestedPdfName = message.subject.ifBlank {
        context.getString(R.string.full_email)
    }.sanitizeFileName() + ".pdf"

    val pdfLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val scope = kotlinx.coroutines.CoroutineScope(
                kotlinx.coroutines.SupervisorJob() +
                    kotlinx.coroutines.Dispatchers.Main +
                    kotlinx.coroutines.CoroutineExceptionHandler { _, e ->
                        // Safety net: any throwable escaping renderEncryptAndSave (e.g. an Error
                        // from OpenPDF) is logged instead of crashing the app.
                        com.mailchat.ai.AppLogger.log(context, "PDF export uncaught: ${e.javaClass.simpleName}")
                        android.util.Log.e("PdfExport", "PDF export uncaught: ${e.javaClass.simpleName}")
                        pdfExporting = false
                    }
            )
            scope.launch {
                pdfExporting = true
                val exportHtml = com.mailchat.util.PdfExportHelper.buildExportHtml(
                    subject = message.subject,
                    from = message.from,
                    to = toAddress,
                    cc = message.cc,
                    dateStr = DateUtils.formatFull(message.timestamp),
                    bodyHtml = htmlForView,
                    labelFrom = context.getString(R.string.from),
                    labelTo = context.getString(R.string.to_label),
                    labelCc = "CC",
                    labelDate = context.getString(R.string.date)
                )
                val needsPassword = pdfPendingMode == com.mailchat.util.PdfExportHelper.MODE_USER_PASSWORD ||
                    pdfPendingMode == com.mailchat.util.PdfExportHelper.MODE_OWNER_PASSWORD
                val ok = com.mailchat.util.PdfExportHelper.renderEncryptAndSave(
                    context = context,
                    html = exportHtml,
                    loadImages = loadImages,
                    mode = pdfPendingMode,
                    userPassword = if (needsPassword) pdfPassword1 else null,
                    targetUri = uri
                )
                pdfExporting = false
                android.widget.Toast.makeText(
                    context,
                    if (ok) context.getString(R.string.pdf_export_success)
                    else context.getString(R.string.pdf_export_failed),
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // Mode-selection dialog: the four encryption modes.
    if (showPdfModeDialog) {
        AlertDialog(
            onDismissRequest = { showPdfModeDialog = false },
            title = { Text(stringResource(R.string.pdf_export_mode_title)) },
            text = {
                Column {
                    val modes = listOf(
                        com.mailchat.util.PdfExportHelper.MODE_NONE to
                            (R.string.pdf_mode_none to R.string.pdf_mode_none_desc),
                        com.mailchat.util.PdfExportHelper.MODE_USER_PASSWORD to
                            (R.string.pdf_mode_user_password to R.string.pdf_mode_user_password_desc),
                        com.mailchat.util.PdfExportHelper.MODE_OWNER_PASSWORD to
                            (R.string.pdf_mode_owner_password to R.string.pdf_mode_owner_password_desc),
                        com.mailchat.util.PdfExportHelper.MODE_OWNER_RANDOM to
                            (R.string.pdf_mode_owner_random to R.string.pdf_mode_owner_random_desc)
                    )
                    modes.forEach { (mode, labels) ->
                        val (titleRes, descRes) = labels
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    showPdfModeDialog = false
                                    pdfPendingMode = mode
                                    pdfPassword1 = ""
                                    pdfPassword2 = ""
                                    pdfPasswordError = null
                                    when (mode) {
                                        com.mailchat.util.PdfExportHelper.MODE_NONE,
                                        com.mailchat.util.PdfExportHelper.MODE_OWNER_RANDOM ->
                                            pdfLauncher.launch(suggestedPdfName)
                                        com.mailchat.util.PdfExportHelper.MODE_USER_PASSWORD,
                                        com.mailchat.util.PdfExportHelper.MODE_OWNER_PASSWORD ->
                                            showPdfPasswordDialog = true
                                    }
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = stringResource(titleRes),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(descRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPdfModeDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Password dialog (modes 2 and 3): password entered twice, hidden.
    if (showPdfPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showPdfPasswordDialog = false },
            title = {
                Text(
                    stringResource(
                        if (pdfPendingMode == com.mailchat.util.PdfExportHelper.MODE_USER_PASSWORD)
                            R.string.pdf_password_open_title
                        else
                            R.string.pdf_password_owner_title
                    )
                )
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = pdfPassword1,
                        onValueChange = { pdfPassword1 = it },
                        label = { Text(stringResource(R.string.pdf_password_label)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pdfPassword2,
                        onValueChange = { pdfPassword2 = it },
                        label = { Text(stringResource(R.string.pdf_password_confirm_label)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    pdfPasswordError?.let { err ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        pdfPassword1.isBlank() -> pdfPasswordError = context.getString(R.string.pdf_password_empty)
                        pdfPassword1 != pdfPassword2 -> pdfPasswordError = context.getString(R.string.pdf_password_mismatch)
                        else -> {
                            showPdfPasswordDialog = false
                            pdfLauncher.launch(suggestedPdfName)
                        }
                    }
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPdfPasswordDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Progress dialog while the PDF is rendered / encrypted / saved.
    if (pdfExporting) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text(stringResource(R.string.pdf_exporting)) },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            },
            confirmButton = { }
        )
    }
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(message.id, onPrevious, onNext) {
                val threshold = with(density) { 64.dp.toPx() }
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        totalDrag += dragAmount
                        // Only horizontal movement is consumed; vertical email scrolling remains
                        // available in both the WebView and the plain-text view.
                        change.consume()
                    },
                    onDragEnd = {
                        when {
                            // Left → right: back to older mail. Right → left: forward to newer mail.
                            totalDrag >= threshold -> onPrevious()
                            totalDrag <= -threshold -> onNext()
                        }
                    }
                )
            },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.full_email)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            LucideIcons.ArrowLeft,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                actions = {
                    val shareLabel = stringResource(R.string.share)
                    if (isHtml) {
                        IconButton(
                            onClick = { if (!blockImagesForSpam) loadImages = !loadImages },
                            enabled = !blockImagesForSpam
                        ) {
                            Icon(
                                LucideIcons.Image,
                                contentDescription = if (loadImages) stringResource(R.string.block_images) else stringResource(R.string.load_images),
                                tint = if (loadImages) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    // All other first-row actions live in the "Bearbeiten" dropdown.
                    val createEventLabel = stringResource(R.string.create_event)
                    val aiEnabledForEvent = com.mailchat.util.SettingsUtils.getAiEnabled(context)
                    var showEmailEditMenu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { showEmailEditMenu = true }) {
                            Icon(
                                LucideIcons.MoreVertical,
                                contentDescription = stringResource(R.string.edit)
                            )
                        }
                        DropdownMenu(
                            expanded = showEmailEditMenu,
                            onDismissRequest = { showEmailEditMenu = false }
                        ) {
                            if (!message.isIncoming && message.isEncrypted) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.secure_writeback_button)) },
                                    leadingIcon = { Icon(LucideIcons.Save, null) },
                                    onClick = { onSaveDecryptedToSent(message) }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.ai_translate)) },
                                leadingIcon = { Icon(LucideIcons.Languages, null) },
                                onClick = {
                                    showTranslation = true
                                    viewModel.translateMessage(message)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.show_raw_source)) },
                                leadingIcon = { Icon(LucideIcons.FileText, null) },
                                onClick = onShowRawSource
                            )
                            DropdownMenuItem(
                                text = { Text(shareLabel) },
                                leadingIcon = { Icon(LucideIcons.Share2, null) },
                                onClick = {
                                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = if (isHtml) "text/html" else "text/plain"
                                        putExtra(android.content.Intent.EXTRA_SUBJECT, message.subject)
                                        putExtra(android.content.Intent.EXTRA_TEXT, emailText)
                                    }
                                    context.startActivity(android.content.Intent.createChooser(intent, shareLabel))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.recycle_action)) },
                                leadingIcon = { Icon(LucideIcons.Reply, null) },
                                enabled = !message.isPollAnswer,
                                onClick = {
                                    showEmailEditMenu = false
                                    onRecycle(message)
                                }
                            )
                            if (isPoll) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.forward_poll)) },
                                    leadingIcon = { Icon(LucideIcons.ListChecks, null) },
                                    onClick = {
                                        showEmailEditMenu = false
                                        onForwardPoll(message)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.save_as_pdf)) },
                                leadingIcon = { Icon(LucideIcons.FileText, null) },
                                onClick = { showPdfModeDialog = true }
                            )
                            // Opens the spam classification menu (ham / newsletter / unwanted ad /
                            // phishing) for this message — same menu as in the chat header.
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.spam_category)) },
                                leadingIcon = {
                                    Icon(
                                        LucideIcons.Flag,
                                        null,
                                        tint = if (isSpamNow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                onClick = onShowSpamCategory
                            )
                            if (aiEnabledForEvent) {
                                DropdownMenuItem(
                                    text = { Text(createEventLabel) },
                                    leadingIcon = {
                                        if (isCreatingEvent) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(
                                                LucideIcons.Calendar,
                                                null,
                                                tint = if (isPhishingEmail) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f) else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    },
                                    enabled = !isCreatingEvent && !isPhishingEmail,
                                    onClick = {
                            isCreatingEvent = true
                            val scope = kotlinx.coroutines.MainScope()
                            scope.launch {
                                try {
                                    val wv = webViewRef
                                    val selectedText = if (wv != null) {
                                        val deferred = CompletableDeferred<String>()
                                        wv.evaluateJavascript("window.getSelection().toString()") { value ->
                                            val text = value?.removeSurrounding("\"")?.replace("\\n", "\n")?.trim() ?: ""
                                            deferred.complete(text)
                                        }
                                        withTimeoutOrNull(3000) { deferred.await() } ?: ""
                                    } else ""
                                    val useSelection = selectedText.length >= 20
                                    val rawText = if (useSelection) selectedText
                                    else message.bodyFull.stripHtml().normalizeWhitespace()
                                    // Start the appointment search AFTER the address header: the
                                    // header (From/To/Date/Subject) contains the email's received
                                    // date, which must not be extracted as an appointment.
                                    val textToUse = stripEmailHeader(rawText)
                                    com.mailchat.ai.AppLogger.log(context, "Termin: textLen=${textToUse.length} selected=$useSelection")
                                    val initOk = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        com.mailchat.util.AiEngine.configureAndInitialize(context)
                                    }
                                    if (!initOk) {
                                        com.mailchat.ai.AppLogger.log(context, "Termin: AI init failed")
                                        isCreatingEvent = false
                                        return@launch
                                    }
                                    val aiResults = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        com.mailchat.ai.GeminiService.extractAppointments(textToUse)
                                    }
                                    com.mailchat.ai.AppLogger.log(context, "Termin: AI extraction completed (${aiResults.size} results)")
                                    when {
                                        aiResults.isEmpty() -> {
                                            com.mailchat.ai.AppLogger.log(context, "Termin: AI could not extract appointment")
                                            // Kurze Nutzer-Meldung, wenn die AI keinen Termin gefunden hat
                                            // (bisher nur geloggt). Entspricht der Meldung im Compose-Flow.
                                            android.widget.Toast.makeText(context, R.string.ai_appointment_not_found, android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                        aiResults.size == 1 -> {
                                            // Let the user choose: send as appointment poll or add to own calendar.
                                            onApptAction(aiResults[0], message.subject)
                                        }
                                        else -> {
                                            // Multiple appointments: let the user choose before anything
                                            // is created in the calendar.
                                            pendingAppointments = aiResults
                                        }
                                    }
                                } catch (e: Exception) {
                                    com.mailchat.ai.AppLogger.log(context, "Termin error: ${e.message}")
                                }
                                isCreatingEvent = false
                            }
                        }
                                )
                                // Tasks / follow-ups detection (on-device): same text source as the
                                // appointment search (selected text or the full body, header stripped).
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.ai_follow_ups)) },
                                    leadingIcon = {
                                        if (isDetectingTasks) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(
                                                LucideIcons.ListChecks,
                                                null,
                                                tint = if (isPhishingEmail) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f) else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    },
                                    enabled = !isDetectingTasks && !isPhishingEmail,
                                    onClick = {
                            isDetectingTasks = true
                            val scope = kotlinx.coroutines.MainScope()
                            scope.launch {
                                try {
                                    val wv = webViewRef
                                    val selectedText = if (wv != null) {
                                        val deferred = CompletableDeferred<String>()
                                        wv.evaluateJavascript("window.getSelection().toString()") { value ->
                                            val text = value?.removeSurrounding("\"")?.replace("\\n", "\n")?.trim() ?: ""
                                            deferred.complete(text)
                                        }
                                        withTimeoutOrNull(3000) { deferred.await() } ?: ""
                                    } else ""
                                    val useSelection = selectedText.length >= 20
                                    val rawText = if (useSelection) selectedText
                                    else message.bodyFull.stripHtml().normalizeWhitespace()
                                    // Strip the address header (the received date is not a task).
                                    val textToUse = stripEmailHeader(rawText)
                                    com.mailchat.ai.AppLogger.log(context, "Tasks: textLen=${textToUse.length} selected=$useSelection")
                                    val initOk = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        com.mailchat.util.AiEngine.configureAndInitialize(context)
                                    }
                                    if (!initOk) {
                                        com.mailchat.ai.AppLogger.log(context, "Tasks: AI init failed")
                                        isDetectingTasks = false
                                        return@launch
                                    }
                                    val lang = com.mailchat.util.LanguageUtils.getLanguage(context)
                                    val taskResults = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        com.mailchat.ai.GeminiService.extractFollowUps(textToUse, lang)
                                    }
                                    com.mailchat.ai.AppLogger.log(context, "Tasks: results=${taskResults.size}")
                                    pendingFollowUps = taskResults
                                } catch (e: Exception) {
                                    com.mailchat.ai.AppLogger.log(context, "Tasks error: ${e.message}")
                                }
                                isDetectingTasks = false
                            }
                        }
                                )
                            }
                        }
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
            if (isHtml && !loadImages) {
                // For phishing emails the hint also mentions the blocked links (they cannot be
                // loaded anyway); otherwise it only mentions the images.
                Text(
                    text = if (isPhishingEmail) {
                        stringResource(R.string.images_links_blocked_phishing)
                    } else {
                        stringResource(R.string.images_blocked_hint)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = message.subject.ifBlank { stringResource(R.string.full_email) },
                    style = MaterialTheme.typography.titleLarge
                )
                // Top row: show the spam category and the custom tag (if set) as chips.
                // Tapping a chip opens the combined spam/tag dialog (same as the header button).
                val showSpamChip = spamCategory.isNotBlank() && spamCategory != "ham"
                val showTagChip = customTag.isNotBlank()
                if (showSpamChip || showTagChip) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showSpamChip) {
                            val (spamLabel, spamColor) = when (spamCategory) {
                                "phishing" -> stringResource(R.string.spam_phishing) to Color(0xFFD32F2F)
                                "unwanted_ad" -> stringResource(R.string.spam_unwanted) to Color(0xFFF9A825)
                                "newsletter" -> stringResource(R.string.spam_newsletter) to Color(0xFF388E3C)
                                else -> spamCategory to MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = spamColor.copy(alpha = 0.15f),
                                // Tapping the "Newsletter" or "Ungewollt" tag opens the unsubscribe
                                // dialog (List-Unsubscribe); other categories open the spam/tag dialog.
                                modifier = Modifier.clickable {
                                    if (spamCategory == "newsletter" || spamCategory == "unwanted_ad") {
                                        showUnsubDialog = true
                                    } else {
                                        onShowSpamCategory()
                                    }
                                }
                            ) {
                                Text(
                                    text = spamLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = spamColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (showTagChip) Spacer(modifier = Modifier.width(6.dp))
                        }
                        if (showTagChip) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF1565C0).copy(alpha = 0.15f),
                                modifier = Modifier.clickable { onShowSpamCategory() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        LucideIcons.Tag,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = customTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF1565C0)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                HeaderRow(stringResource(R.string.from), message.from)
                if (message.cc.isNotBlank()) {
                    Text(
                        text = "CC: ${message.cc}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                HeaderRow(stringResource(R.string.to_label), toAddress)
                HeaderRow(stringResource(R.string.date), DateUtils.formatFull(message.timestamp))
                // Ratings (one per rater, e.g. in group chats): show who rated this email.
                // Sticky notes / legacy messages without per-rater rows fall back to the single
                // Message.rating field (shown without a rater name).
                val validRatings = ratings.filter { com.mailchat.util.EmailRating.isValid(it.rating) }
                if (validRatings.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(modifier = Modifier.fillMaxWidth()) {
                        validRatings.forEach { r ->
                            val raterLabel = r.raterName.ifBlank { r.raterEmail }
                            Row(
                                modifier = Modifier.padding(vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = r.rating, style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (raterLabel.isNotBlank()) {
                                        stringResource(R.string.rating_by, raterLabel)
                                    } else {
                                        stringResource(R.string.rate_email)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else if (com.mailchat.util.EmailRating.isValid(message.rating)) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = message.rating, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.rate_email),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                // Mailing list: detected via the List-Unsubscribe header. Offer an unsubscribe
                // action: mailto: sends directly without compose; an https: URL opens in the
                // browser (where the list confirms the unsubscribe).
                val listUnsub = message.listUnsubscribe.trim().trim('<', '>')
                if (listUnsub.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Text(
                                text = stringResource(R.string.mailing_list),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = {
                            when {
                                listUnsub.startsWith("mailto:", ignoreCase = true) -> {
                                    viewModel.unsubscribeFromNewsletter(message)
                                }
                                listUnsub.startsWith("http://", ignoreCase = true) ||
                                    listUnsub.startsWith("https://", ignoreCase = true) -> {
                                    try {
                                        context.startActivity(
                                            android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse(listUnsub)
                                            )
                                        )
                                    } catch (_: Exception) {
                                        android.widget.Toast.makeText(
                                            context,
                                            listUnsub,
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        }) {
                            Text(stringResource(R.string.unsubscribe))
                        }
                    }
                }
            }
            if (icsInvitation != null) {
                com.mailchat.ui.component.InvitationCard(
                    event = icsInvitation,
                    isSending = fullEmailUiState.isSending,
                    onAccept = {
                        viewModel.respondToInvitation(message, attachments, com.mailchat.util.IcsParser.PartStat.ACCEPTED)
                    },
                    onDecline = {
                        viewModel.respondToInvitation(message, attachments, com.mailchat.util.IcsParser.PartStat.DECLINED)
                    }
                )
                Spacer(Modifier.height(8.dp))
            }
            if (isPoll) {
                PollOrApptView(
                    message = message,
                    viewModel = viewModel,
                    onOpenAttachment = onOpenAttachment,
                    onOpenImage = onOpenImage
                )
            } else if (message.isPollAnswer) {
                // Poll/termin answer email: show a clean card (chosen option + comment) instead of
                // the raw body with checkbox lines and the machine answer marker.
                PollAnswerCard(message = message, viewModel = viewModel)
            } else if (isHtml) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewRef = this
                            isFocusable = true
                            isFocusableInTouchMode = true
                            isHapticFeedbackEnabled = true
                            settings.apply {
                                // Safe message view: JavaScript is never enabled for email
                                // content (the HTML is sanitized in HtmlSanitizer).
                                javaScriptEnabled = false
                                blockNetworkImage = !loadImages
                                builtInZoomControls = true
                                displayZoomControls = false
                                setSupportZoom(true)
                                textZoom = 100
                            }
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest
                                ): Boolean {
                                    // Read the CURRENT phishing state (the client is created once,
                                    // so a plain capture would be stale after marking/unmarking).
                                    if (isPhishingEmailRef.value) {
                                        // Links in Phishing-E-mails sind gesperrt
                                        android.widget.Toast.makeText(
                                            ctx,
                                            "Links in Phishing-E-mails sind gesperrt",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                        return true
                                    }
                                    // Show the full (unmasked) URL in a confirmation dialog before
                                    // opening it (phishing protection). The user can also mark the
                                    // email as phishing from that dialog.
                                    pendingUrl = request.url.toString()
                                    return true
                                }
                            }
                        }
                    },
                    update = { wv ->
                        wv.settings.blockNetworkImage = !loadImages
                        if (wv.tag != htmlForView) {
                            wv.tag = htmlForView
                            wv.loadDataWithBaseURL(null, htmlForView, "text/html", "UTF-8", null)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    SelectionContainer {
                        val plainText = message.bodyFull.cleanInvisible()
                        if (isPhishingEmail) {
                            // Phishing: keine klickbaren Links
                            Text(
                                text = plainText,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            val linkColor = MaterialTheme.colorScheme.primary
                            val (clickable, urlSpans) = remember(plainText, linkColor) {
                                buildClickableText(plainText, linkColor)
                            }
                            var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
                            Text(
                                text = clickable,
                                style = MaterialTheme.typography.bodyMedium,
                                onTextLayout = { layoutResult = it },
                                modifier = Modifier.pointerInput(urlSpans) {
                                    if (urlSpans.isEmpty()) return@pointerInput
                                    detectTapGestures { offset ->
                                        val layout = layoutResult ?: return@detectTapGestures
                                        val pos = layout.getOffsetForPosition(offset)
                                        val span = urlSpans.firstOrNull { pos in it.start until it.end }
                                        if (span != null) {
                                            // Show the full (unmasked) URL in a confirmation dialog
                                            // before opening it (phishing protection).
                                            pendingUrl = span.url
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
            if (attachments.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAttachments = !showAttachments }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (showAttachments) LucideIcons.ChevronUp else LucideIcons.ChevronDown,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.attachments_count, attachments.size),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (showAttachments) {
                        // The list has a solid background (so file names stay readable) and is
                        // scrollable with a max height (so many attachments don't push the
                        // reply buttons off-screen).
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .heightIn(max = 300.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(8.dp)
                        ) {
                            attachments.forEach { attachment ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = attachment.fileName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                onOpenAttachment(attachment)
                                            }
                                    )
                                    if (attachment.sizeBytes > 0) {
                                        Text(
                                            text = formatFileSize(attachment.sizeBytes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(end = 4.dp)
                                        )
                                    }
                                    IconButton(onClick = {
                                        shareAttachmentFile(context, File(attachment.uri), attachment.mimeType)
                                    }) {
                                        Icon(
                                            LucideIcons.Share2,
                                            contentDescription = stringResource(R.string.share),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!noReply && spamCategory != "phishing") {
                    IconButton(onClick = { onReply(message) }) {
                        Icon(
                            LucideIcons.Reply,
                            contentDescription = stringResource(R.string.reply),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    IconButton(onClick = { onReplyAll(message) }) {
                        ReplyAllIcon(
                            contentDescription = stringResource(R.string.reply_all),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                IconButton(onClick = { onForward(message) }) {
                    Icon(
                        LucideIcons.Forward,
                        contentDescription = stringResource(R.string.forward),
                        modifier = Modifier.size(30.dp)
                    )
                }
                IconButton(onClick = { onDeleteMessage(message) }) {
                    Icon(
                        LucideIcons.Trash2,
                        contentDescription = stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    }

    // KI-Übersetzen: one-tap translation dialog for this email.
    if (showTranslation) {
        AlertDialog(
            onDismissRequest = { showTranslation = false },
            title = { Text(stringResource(R.string.ai_translation)) },
            text = {
                if (fullEmailUiState.isTranslating) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(stringResource(R.string.ai_translating))
                    }
                } else if (fullEmailUiState.translationError.isNotBlank()) {
                    Text(fullEmailUiState.translationError)
                } else if (fullEmailUiState.translationText.isBlank()) {
                    Text(stringResource(R.string.ai_translation_empty))
                } else {
                    // Selectable so the user can mark parts of the translation and copy them,
                    // and scrollable so long translations can be read in full.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        SelectionContainer {
                            Text(fullEmailUiState.translationText)
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    if (fullEmailUiState.translationText.isNotBlank()) {
                        TextButton(onClick = {
                            val cm = android.content.ClipData.newPlainText("translation", fullEmailUiState.translationText)
                            val cmService = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cmService.setPrimaryClip(cm)
                            android.widget.Toast.makeText(context, context.getString(R.string.copied_to_clipboard), android.widget.Toast.LENGTH_SHORT).show()
                        }) { Text(stringResource(R.string.copy)) }
                    }
                    TextButton(onClick = { showTranslation = false }) { Text(stringResource(R.string.close)) }
                }
            }
        )
    }

    // Multiple appointments were detected: let the user pick one before it is created in the
    // calendar. Tapping an entry opens the calendar insert screen for that appointment.
    // Multiple appointments were detected: let the user pick one before it is created in the
    // calendar. Tapping an entry opens the calendar insert screen for that appointment.
    // (An `if` + `for` loop is used instead of `let`/`forEach` because those are regular
    // lambdas and would leave the composable context.)
    val pendingAppointmentsList = pendingAppointments
    if (pendingAppointmentsList != null) {
        AlertDialog(
            onDismissRequest = { pendingAppointments = null },
            title = { Text(stringResource(R.string.select_appointment)) },
            text = {
                Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
                    for (appt in pendingAppointmentsList) {
                        val dateLabel = try {
                            val parsed = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).parse(appt.date)
                            if (parsed != null) {
                                java.text.SimpleDateFormat("d.M.yyyy", java.util.Locale.getDefault()).format(parsed)
                            } else appt.date
                        } catch (_: Exception) { appt.date }
                        ListItem(
                            headlineContent = { Text(appt.title) },
                            supportingContent = {
                                val loc = if (appt.location.isNotBlank()) " · 📍 ${appt.location}" else ""
                                Text("$dateLabel · ${appt.time}$loc")
                            },
                            modifier = Modifier.clickable {
                                pendingAppointments = null
                                // Same choice as for a single detection: send as poll or own calendar.
                                onApptAction(appt, message.subject)
                            }
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pendingAppointments = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Detected tasks / follow-ups: each entry can be sent to the calendar app OR to a tasks app
    // (via the system share sheet). The dialog stays open so several tasks can be handled.
    val pendingFollowUpsList = pendingFollowUps
    if (pendingFollowUpsList != null) {
        AlertDialog(
            onDismissRequest = { pendingFollowUps = null },
            title = { Text(stringResource(R.string.ai_follow_ups)) },
            text = {
                if (pendingFollowUpsList.isEmpty()) {
                    Text(stringResource(R.string.follow_ups_none))
                } else {
                    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
                        for (fu in pendingFollowUpsList) {
                            val whenLabel = buildString {
                                if (fu.date.isNotBlank()) append(fu.date)
                                if (fu.time.isNotBlank()) {
                                    if (isNotEmpty()) append(" · ")
                                    append(fu.time)
                                }
                            }
                            ListItem(
                                headlineContent = { Text(fu.text) },
                                supportingContent = {
                                    if (whenLabel.isNotBlank()) Text(whenLabel)
                                },
                                trailingContent = {
                                    Row {
                                        IconButton(onClick = { viewModel.createFollowUpReminder(fu) }) {
                                            Icon(
                                                LucideIcons.Calendar,
                                                contentDescription = stringResource(R.string.follow_up_reminder)
                                            )
                                        }
                                        IconButton(onClick = { viewModel.shareFollowUpToTasks(fu) }) {
                                            Icon(
                                                LucideIcons.ListChecks,
                                                contentDescription = stringResource(R.string.follow_up_to_tasks)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pendingFollowUps = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Link confirmation: before a link is opened, show the full (unmasked) URL and ask for
    // confirmation. The user can also mark the email as phishing (which blocks all links in
    // this email). The help icon explains the options.
    val pendingUrlValue = pendingUrl
    if (pendingUrlValue != null) {
        AlertDialog(
            onDismissRequest = { pendingUrl = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.link_open_confirm_title), modifier = Modifier.weight(1f))
                    IconButton(onClick = { showLinkHelp = true }) {
                        Icon(LucideIcons.HelpCircle, contentDescription = stringResource(R.string.help), modifier = Modifier.size(18.dp))
                    }
                }
            },
            text = {
                Column {
                    Text(stringResource(R.string.link_open_confirm_text))
                    Spacer(modifier = Modifier.height(8.dp))
                    // Full, unmasked URL (selectable so it can be inspected / copied).
                    SelectionContainer {
                        Text(
                            text = pendingUrlValue,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val url = pendingUrlValue
                    pendingUrl = null
                    try {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                    } catch (_: Exception) { }
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        pendingUrl = null
                        onMarkAsPhishing(message)
                    }) {
                        Text(stringResource(R.string.spam_phishing), color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { pendingUrl = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        )
    }
    // Help for the link-confirmation dialog (explains the phishing option).
    if (showLinkHelp) {
        AlertDialog(
            onDismissRequest = { showLinkHelp = false },
            title = { Text(stringResource(R.string.link_help_title)) },
            text = { Text(stringResource(R.string.link_help_text)) },
            confirmButton = {
                TextButton(onClick = { showLinkHelp = false }) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }
}



@Composable
private fun RawSourceDialog(loading: Boolean, rawSource: String?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.raw_source_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (!rawSource.isNullOrBlank()) {
                        IconButton(onClick = {
                            val clip = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clip.setPrimaryClip(android.content.ClipData.newPlainText("mailchat", rawSource))
                        }) {
                            Icon(LucideIcons.Copy, contentDescription = stringResource(R.string.copy), modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(LucideIcons.X, contentDescription = stringResource(R.string.cancel), modifier = Modifier.size(20.dp))
                    }
                }
                when {
                    loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    rawSource != null -> Text(
                        text = rawSource,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(top = 8.dp)
                    )
                    else -> Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun ReplyAllIcon(
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
    contentDescription: String? = null
) {
    Box(modifier = modifier) {
        Icon(
            imageVector = LucideIcons.Reply,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(22.dp)
        )
        Icon(
            imageVector = LucideIcons.Reply,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(22.dp)
        )
    }
}

private fun shareAttachmentFile(context: android.content.Context, file: File, mimeType: String) {
    try {
        if (!file.exists() || !com.mailchat.util.AttachmentUtils.isShareableFile(context, file)) return
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "application/octet-stream" }
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(android.content.Intent.createChooser(intent, "Teilen"))
    } catch (e: Exception) {
        android.util.Log.w("MailchatShare", "share attachment failed", e)
    }
}

@Composable
private fun HeaderRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(64.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

fun calculateEmailSize(body: String, attachments: List<File>): Long {
    val bodySize = body.toByteArray().size.toLong()
    val attachmentSize = attachments.sumOf { it.length() }
    return bodySize + attachmentSize
}

private fun copyUriToFile(context: android.content.Context, uri: Uri): File? {
    return try {
        val dir = File(context.filesDir, "compose_attachments").apply { mkdirs() }
        var name = (uri.lastPathSegment ?: "attachment_${System.currentTimeMillis()}")
            .substringAfterLast('/')
            .sanitizeFileName()
        val dotIndex = name.lastIndexOf('.')
        val hasExtension = dotIndex > 0 && dotIndex < name.length - 1
        if (!hasExtension) {
            val mime = context.contentResolver.getType(uri)
            val ext = mimeToExtension(mime)
            if (ext.isNotBlank()) name = "$name.$ext"
        }
        val file = File(dir, "${System.currentTimeMillis()}_$name")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        file
    } catch (e: Exception) {
        null
    }
}

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        bytes < 1024 * 1024 * 1024 -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format("%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}

private fun compressImage(source: File, maxWidth: Int, exactWidth: Boolean = false): File? {
    return try {
        val bitmap = android.graphics.BitmapFactory.decodeFile(source.absolutePath) ?: return null
        val width = bitmap.width
        val height = bitmap.height
        // In exact-width mode this is always 500 px (or the requested width), including for
        // images smaller than the target and for widths where floating-point multiplication
        // would otherwise round down to 499 px.
        val (newWidth, newHeight) = ImageScale.dimensions(width, height, maxWidth, exactWidth)
        val scaled = android.graphics.Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
        val dir = File(source.parentFile, "compressed").apply { mkdirs() }
        val out = File(dir, "photo_${System.currentTimeMillis()}.jpg")
        out.outputStream().use { os -> scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 75, os) }
        if (scaled !== bitmap) scaled.recycle()
        bitmap.recycle()
        out
    } catch (_: Exception) {
        source
    }
}

private fun mimeToExtension(mime: String?): String = when {
    mime == null -> ""
    mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
    mime.contains("png") -> "png"
    mime.contains("gif") -> "gif"
    mime.contains("webp") -> "webp"
    mime.contains("pdf") -> "pdf"
    mime.contains("msword") -> "doc"
    mime.contains("ms-excel") -> "xls"
    mime.contains("mspowerpoint") -> "ppt"
    mime.contains("zip") -> "zip"
    mime.contains("plain") -> "txt"
    mime.contains("html") -> "html"
    else -> ""
}

@Composable
private fun ChatHeaderAvatar(
    name: String,
    photoUri: String?,
    accountColor: Int,
    accountColors: List<Int> = emptyList()
) {
    // Pie colors: only when the contact spans more than one account (merged addresses), matching
    // the overview avatar. Empty/single => solid ring/fill.
    val pieColors = if (accountColors.size > 1) accountColors else emptyList()
    if (photoUri != null) {
        Box(modifier = Modifier.size(36.dp)) {
            AsyncImage(
                model = photoUri,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .then(
                        if (pieColors.isNotEmpty()) Modifier
                        else Modifier.border(2.dp, Color(accountColor), CircleShape)
                    )
            )
            if (pieColors.isNotEmpty()) {
                PieRingBorder(colors = pieColors, modifier = Modifier.fillMaxSize())
            }
        }
    } else {
        AccountAvatar(name = name, color = accountColor, size = 36, colors = pieColors)
    }
}

private val memberAvatarPalette = listOf(
    Color(0xFFE57373),
    Color(0xFFF06292),
    Color(0xFFBA68C8),
    Color(0xFF9575CD),
    Color(0xFF7986CB),
    Color(0xFF64B5F6),
    Color(0xFF4DB6AC),
    Color(0xFF81C784),
    Color(0xFFFFB74D),
    Color(0xFFFF8A65)
)

@Composable
private fun GroupMemberAvatars(
    emails: List<String>,
    contactPhotos: Map<String, String?>,
    contactNames: Map<String, String>
) {
    val shown = if (emails.size > 4) emails.take(3) else emails.take(4)
    val extra = emails.size - shown.size
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 2.dp)
    ) {
        shown.forEachIndexed { index, email ->
            if (index > 0) Spacer(modifier = Modifier.width(4.dp))
            SmallMemberAvatar(
                email = email,
                photoUri = contactPhotos[email.lowercase()],
                name = contactNames[email.lowercase()] ?: email
            )
        }
        if (extra > 0) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "+$extra",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SmallMemberAvatar(email: String, photoUri: String?, name: String) {
    if (photoUri != null) {
        AsyncImage(
            model = photoUri,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
        )
    } else {
        val color = memberAvatarPalette[Math.floorMod(email.hashCode(), memberAvatarPalette.size)]
        val initial = (name.firstOrNull() ?: email.firstOrNull())?.uppercase() ?: "?"
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
        }
    }
}

/**
 * A round icon button for the ComposeBar control row: a thin black circle with a transparent
 * background. The send button is the only ComposeBar control that is NOT styled this way.
 * When [enabled] is false the icon is greyed out (used for the clear-text "X" when the field
 * is empty).
 */
@Composable
private fun CircleIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .border(1.dp, Color.Black, CircleShape)
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.3f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ComposeBar(
    text: String,
    onTextChange: (String) -> Unit,
    onClear: () -> Unit,
    subject: String = "",
    attachments: List<File>,
    onRemoveAttachment: (File) -> Unit,
    onRemoveAllAttachments: () -> Unit,
    onSend: () -> Unit,
    isSending: Boolean,
    sendError: String?,
    isRecording: Boolean,
    recordingSeconds: Long,
    onRecordStart: () -> Unit,
    onRecordStop: () -> Unit,
    onRecordCancel: () -> Unit,
    showAiButton: Boolean = false,
    onGenerateAi: () -> Unit = {},
    onGrammarCheck: () -> Unit = {},
    onAiAppointment: () -> Unit = {},
    onAiTranslateCompose: () -> Unit = {},
    onFocusChange: (Boolean) -> Unit = {},
    onShowDrawing: () -> Unit = {},
    onUploadMedia: () -> Unit = {},
    onTakePhoto: () -> Unit = {},
    onAttachContact: () -> Unit = {},
    onAiFollowUps: () -> Unit = {},
    isGeneratingFollowUps: Boolean = false,
    onAttachEmails: () -> Unit = {},
    onCreatePoll: () -> Unit = {},
    onCreateList: () -> Unit = {},
    onCreateAppointment: () -> Unit = {},
    onAddMyLocation: () -> Unit = {},
    onWhereAreYou: () -> Unit = {},
    onAttachLog: () -> Unit = {},
    showAttachLog: Boolean = false,
    onCompress: () -> Unit = {},
    onQuote: () -> Unit = {}
) {
    val context = LocalContext.current
    // Every error shown as a compose status message must also be visible in the app log.
    LaunchedEffect(sendError) {
        if (sendError != null) {
            com.mailchat.ai.AppLogger.log(context, "Chat status error: $sendError")
        }
    }
    var showAddMenuExpanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        if (sendError != null) {
            Text(
                text = sendError,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        if (isRecording) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.voice_recording) + " " +
                        String.format("%02d:%02d", recordingSeconds / 60, recordingSeconds % 60),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onRecordCancel) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
        if (attachments.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                attachments.forEach { file ->
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Text(
                            text = file.name.takeLast(12),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onRemoveAttachment(file) }
                                .padding(4.dp)
                        )
                    }
                }
                IconButton(onClick = onRemoveAllAttachments) {
                    Icon(
                        LucideIcons.Trash2,
                        contentDescription = "Remove all",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        // Text field — its own row, full width.
        // Uses a native EditText (via AndroidView) so we can draw our own red wavy
        // underlines and show an in-app suggestion popup (independent of Gboard).
        val colorScheme = MaterialTheme.colorScheme
        val density = LocalDensity.current
        var isFieldFocused by remember { mutableStateOf(false) }
        val lastReported = remember { mutableStateOf("") }
        // --- In-app spell checking ---
        val spellEditHolder = remember { arrayOfNulls<SpellCheckEditText>(1) }
        val textForSpell by rememberUpdatedState(text)
        val spellCheckEnabled = com.mailchat.util.SettingsUtils.getSpellCheckEnabled(context)
        LaunchedEffect(text, spellCheckEnabled) {
            val current = text
            if (!spellCheckEnabled || current.isBlank()) {
                spellEditHolder[0]?.errorRanges = emptyList()
                return@LaunchedEffect
            }
            delay(300) // debounce — restarts on every keystroke
            val lang = SpellCheckEngine.detectLanguage(current)
            withContext(Dispatchers.Default) {
                SpellCheckEngine.loadDictionary(context, lang)
            }
            val ranges = withContext(Dispatchers.Default) {
                SpellCheckEngine.findMisspellings(current, lang).map { it.start until it.end }
            }
            spellEditHolder[0]?.errorRanges = ranges
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .border(
                    width = 1.dp,
                    color = if (isFieldFocused) colorScheme.primary else colorScheme.onSurfaceVariant,
                    shape = RoundedCornerShape(4.dp)
                )
        ) {
            AndroidView(
                factory = { ctx ->
                    SpellCheckEditText(ctx).apply {
                        spellEditHolder[0] = this
                        suggestionsProvider = { word ->
                            val lang = SpellCheckEngine.detectLanguage(textForSpell)
                            SpellCheckEngine.suggest(word, lang)
                        }
                        hint = ctx.getString(R.string.compose_hint)
                        inputType = InputType.TYPE_CLASS_TEXT or
                            InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                            InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                        isSingleLine = false
                        maxLines = 8
                        setHorizontallyScrolling(false)
                        gravity = Gravity.TOP or Gravity.START
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                        val padH = with(density) { 12.dp.toPx() }.toInt()
                        val padV = with(density) { 10.dp.toPx() }.toInt()
                        setPadding(padH, padV, padH, padV)
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setTextColor(colorScheme.onSurface.toArgb())
                        setHintTextColor(colorScheme.onSurfaceVariant.toArgb())
                        addTextChangedListener(object : TextWatcher {
                            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                            override fun afterTextChanged(s: Editable?) {
                                val current = s?.toString() ?: ""
                                if (current != lastReported.value) {
                                    lastReported.value = current
                                    onTextChange(current)
                                }
                            }
                        })
                        setOnFocusChangeListener { _, hasFocus ->
                            isFieldFocused = hasFocus
                            onFocusChange(hasFocus)
                        }
                    }
                },
                update = { editText ->
                    editText.setTextColor(colorScheme.onSurface.toArgb())
                    editText.setHintTextColor(colorScheme.onSurfaceVariant.toArgb())
                    // Sync external changes (grammar correction, AI suggestion, clear, …) into
                    // the EditText without re-triggering onTextChange.
                    if (text != lastReported.value) {
                        lastReported.value = text
                        val sel = editText.selectionStart.coerceIn(0, text.length)
                        editText.setText(text)
                        editText.setSelection(sel)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Row 2 — control icons evenly distributed, send button pinned to the far right.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icons evenly distributed across the available space (left of the send button).
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Microphone — long-press to record.
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.Black, CircleShape)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                        onRecordStart()
                                        tryAwaitRelease()
                                        onRecordStop()
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val scale by animateFloatAsState(
                        targetValue = if (isRecording) 1.3f else 1f,
                        animationSpec = spring()
                    )
                    Icon(
                        imageVector = if (isRecording) LucideIcons.Square else LucideIcons.Mic,
                        contentDescription = stringResource(R.string.voice_record),
                        tint = when {
                            isRecording -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.scale(scale)
                    )
                }

                // AI button (wand) — opens a menu with all AI functions for the compose text:
                // reply, appointment detection, tasks/to-dos detection, grammar check and
                // translation. The AI entries were moved here out of the "+" menu.
                if (showAiButton) {
                    var showAiMenuExpanded by remember { mutableStateOf(false) }
                    Box {
                        androidx.compose.material3.DropdownMenu(
                            expanded = showAiMenuExpanded,
                            onDismissRequest = { showAiMenuExpanded = false }
                        ) {
                            androidx.compose.material3.DropdownMenuItem(
                                leadingIcon = { Icon(LucideIcons.Sparkles, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                                text = { Text(stringResource(R.string.ai_reply)) },
                                onClick = { showAiMenuExpanded = false; onGenerateAi() }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                leadingIcon = { Text("📅", fontSize = 18.sp) },
                                text = { Text(stringResource(R.string.ai_appointment)) },
                                onClick = { showAiMenuExpanded = false; onAiAppointment() }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                enabled = !isGeneratingFollowUps,
                                leadingIcon = {
                                    if (isGeneratingFollowUps) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("✅", fontSize = 18.sp)
                                    }
                                },
                                text = { Text(stringResource(R.string.ai_follow_ups)) },
                                onClick = { showAiMenuExpanded = false; onAiFollowUps() }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                leadingIcon = { Text("✍️", fontSize = 18.sp) },
                                text = { Text(stringResource(R.string.ai_grammar)) },
                                onClick = { showAiMenuExpanded = false; onGrammarCheck() }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                leadingIcon = { Icon(LucideIcons.Languages, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                text = { Text(stringResource(R.string.ai_translate)) },
                                onClick = { showAiMenuExpanded = false; onAiTranslateCompose() }
                            )
                        }
                        CircleIconButton(
                            onClick = { showAiMenuExpanded = !showAiMenuExpanded },
                            icon = LucideIcons.Sparkles,
                            contentDescription = stringResource(R.string.ai_menu),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Upload media — moved out of the "+" menu into the control row.
                CircleIconButton(
                    onClick = onUploadMedia,
                    icon = LucideIcons.Image,
                    contentDescription = stringResource(R.string.upload_media)
                )

                // Take photo — moved out of the "+" menu into the control row.
                CircleIconButton(
                    onClick = onTakePhoto,
                    icon = LucideIcons.Camera,
                    contentDescription = stringResource(R.string.take_photo)
                )

                // Drawing.
                CircleIconButton(
                    onClick = onShowDrawing,
                    icon = LucideIcons.Pencil,
                    contentDescription = stringResource(R.string.drawing),
                    tint = MaterialTheme.colorScheme.primary
                )

                // "+" dropdown — remaining menu items.
                Box {
                    androidx.compose.material3.DropdownMenu(
                        expanded = showAddMenuExpanded,
                        onDismissRequest = { showAddMenuExpanded = false }
                    ) {
                        androidx.compose.material3.DropdownMenuItem(
                            leadingIcon = { Icon(LucideIcons.User, contentDescription = null) },
                            text = { Text(stringResource(R.string.attach_contact)) },
                            onClick = { showAddMenuExpanded = false; onAttachContact() }
                        )
                        // AI functions (tasks/to-dos, grammar) moved to the AI button menu.
                        androidx.compose.material3.DropdownMenuItem(
                            leadingIcon = { Icon(LucideIcons.Mail, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            text = { Text(stringResource(R.string.attach_emails)) },
                            onClick = { showAddMenuExpanded = false; onAttachEmails() }
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            leadingIcon = { Icon(LucideIcons.ListChecks, contentDescription = null) },
                            text = { Text(stringResource(R.string.poll_create)) },
                            onClick = { showAddMenuExpanded = false; onCreatePoll() }
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            leadingIcon = { Icon(LucideIcons.ListChecks, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            text = { Text(stringResource(R.string.poll_list_create)) },
                            onClick = { showAddMenuExpanded = false; onCreateList() }
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            leadingIcon = { Icon(LucideIcons.Calendar, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            text = { Text(stringResource(R.string.appt_create)) },
                            onClick = { showAddMenuExpanded = false; onCreateAppointment() }
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            leadingIcon = { Icon(LucideIcons.MapPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            text = { Text(stringResource(R.string.add_my_location)) },
                            onClick = { showAddMenuExpanded = false; onAddMyLocation() }
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            leadingIcon = { Icon(LucideIcons.MapPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            text = { Text(stringResource(R.string.where_are_you)) },
                            onClick = { showAddMenuExpanded = false; onWhereAreYou() }
                        )
                        if (showAttachLog) {
                            androidx.compose.material3.DropdownMenuItem(
                                leadingIcon = { Icon(LucideIcons.FileText, contentDescription = null) },
                                text = { Text(stringResource(R.string.attach_log)) },
                                onClick = { showAddMenuExpanded = false; onAttachLog() }
                            )
                        }
                        androidx.compose.material3.DropdownMenuItem(
                            leadingIcon = { Icon(LucideIcons.Minimize2, contentDescription = null) },
                            text = { Text(stringResource(R.string.compress)) },
                            onClick = { showAddMenuExpanded = false; onCompress() }
                        )
                        // One-shot "Zitat" action: inserts the selected messages' five-line
                        // quotes (or the latest incoming reply when nothing is selected) directly
                        // into the editable compose field. No checkmark/toggle state.
                        androidx.compose.material3.DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    LucideIcons.MessageCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            text = { Text(stringResource(R.string.quote_action)) },
                            onClick = { showAddMenuExpanded = false; onQuote() }
                        )
                    }
                    CircleIconButton(
                        onClick = { showAddMenuExpanded = !showAddMenuExpanded },
                        icon = LucideIcons.Plus,
                        contentDescription = stringResource(R.string.compose_options)
                    )
                }

                // Clear text (X) — always visible, greyed out when both the message text AND
                // the subject are empty. Clears the message text AND the subject (onClear), so
                // a fresh compose starts from a clean slate.
                CircleIconButton(
                    onClick = onClear,
                    icon = LucideIcons.X,
                    contentDescription = stringResource(R.string.clear_text),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    enabled = text.isNotEmpty() || subject.isNotEmpty()
                )
            }

            // Send button — pinned to the far right (the only control not in a circle).
            androidx.compose.material3.FilledIconButton(
                onClick = onSend,
                enabled = !isSending && (text.isNotBlank() || attachments.isNotEmpty())
            ) {
                if (isSending) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        LucideIcons.Send,
                        contentDescription = stringResource(R.string.send)
                    )
                }
            }
        }
    }
}

/**
 * Requests a single fresh location fix (GPS first, then network). Each attempt has its own
 * timeout; returns null if all attempts fail or time out. Used by "Mein Standort" when there
 * is no last known location.
 */
private suspend fun requestSingleLocationFix(lm: android.location.LocationManager): android.location.Location? {
    val attempts = listOf(
        android.location.LocationManager.GPS_PROVIDER to 20_000L,
        android.location.LocationManager.NETWORK_PROVIDER to 15_000L
    )
    for ((provider, timeoutMs) in attempts) {
        val available = try {
            lm.getProviders(false).contains(provider)
        } catch (e: Exception) {
            false
        }
        if (!available) continue
        val deferred = kotlinx.coroutines.CompletableDeferred<android.location.Location>()
        val listener = object : android.location.LocationListener {
            override fun onLocationChanged(location: android.location.Location) {
                deferred.complete(location)
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}

            override fun onProviderEnabled(provider: String) {}

            override fun onProviderDisabled(provider: String) {}
        }
        try {
            lm.requestSingleUpdate(provider, listener, android.os.Looper.getMainLooper())
        } catch (e: Exception) {
            continue
        }
        // requestSingleUpdate delivers at most one fix and then removes the listener
        // automatically; if the timeout fires first, a late fix is simply ignored.
        val result = kotlinx.coroutines.withTimeoutOrNull(timeoutMs) { deferred.await() }
        if (result != null) return result
    }
    return null
}

/**
 * Opens the Android contacts app for [email]: if a contact with this address already exists it
 * is opened for editing, otherwise a new contact is created with [name] and the email prefilled.
 * Used by the "Add/edit contact" entry in the recipient-selection dialog.
 */
private fun openContactAddOrEdit(context: android.content.Context, email: String, name: String) {
    val trimmed = email.trim()
    if (trimmed.isBlank()) return
    // Look up an existing contact by email address (case-insensitive).
    var lookupUri: String? = null
    try {
        context.contentResolver.query(
            android.provider.ContactsContract.CommonDataKinds.Email.CONTENT_URI,
            arrayOf(
                android.provider.ContactsContract.Contacts._ID,
                android.provider.ContactsContract.Contacts.LOOKUP_KEY
            ),
            "${android.provider.ContactsContract.CommonDataKinds.Email.ADDRESS} = ? COLLATE NOCASE",
            arrayOf(trimmed),
            null
        )?.use { c ->
            val idIdx = c.getColumnIndex(android.provider.ContactsContract.Contacts._ID)
            val keyIdx = c.getColumnIndex(android.provider.ContactsContract.Contacts.LOOKUP_KEY)
            if (idIdx >= 0 && keyIdx >= 0 && c.moveToFirst()) {
                val id = c.getString(idIdx)?.toLongOrNull()
                val key = c.getString(keyIdx)
                if (id != null && !key.isNullOrBlank()) {
                    lookupUri = android.provider.ContactsContract.Contacts
                        .getLookupUri(id, key)?.toString()
                }
            }
        }
    } catch (_: Exception) {
    }
    val intent = if (lookupUri != null) {
        // Contact exists: open it for editing.
        android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(lookupUri))
    } else {
        // New contact: prefill name + email in the "new contact" screen.
        android.content.Intent(android.provider.ContactsContract.Intents.Insert.ACTION).apply {
            type = android.provider.ContactsContract.RawContacts.CONTENT_TYPE
            if (name.isNotBlank()) {
                putExtra(android.provider.ContactsContract.Intents.Insert.NAME, name)
            }
            putExtra(android.provider.ContactsContract.Intents.Insert.EMAIL, trimmed)
        }
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}

/** Two-column table used by the email details dialog. */
@Composable
private fun DetailTable(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.details_field),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(110.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.details_value),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
        HorizontalDivider()
        content()
    }
}

