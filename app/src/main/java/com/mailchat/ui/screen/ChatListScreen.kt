package com.mailchat.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Switch
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.mailchat.R
import com.mailchat.data.model.Chat
import com.mailchat.ui.component.ChatListItem
import com.mailchat.ui.component.HelpIcon
import com.mailchat.ui.component.PinnedChatRow
import com.mailchat.ui.component.SpinningRefreshButton
import com.mailchat.ui.viewmodel.ChatListViewModel
import com.mailchat.util.EmailGrouping
import com.mailchat.util.SettingsUtils
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.ContextCompat
import com.mailchat.ui.component.LucideIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    onChatClick: (Long) -> Unit,
    onAccountSetup: () -> Unit,
    onSettings: () -> Unit,
    onHelp: () -> Unit = {},
    onAssistant: () -> Unit = {},
    onComposeNewEmail: () -> Unit = {},
    onMailMerge: (List<Long>) -> Unit = {},
    onToggleSplit: (() -> Unit)? = null,
    splitActive: Boolean = false,
    modifier: Modifier = Modifier,
    viewModel: ChatListViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var activeChatId by remember { mutableStateOf(SettingsUtils.getActiveChatId(context).takeIf { it != 0L }) }
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val listScope = rememberCoroutineScope()
    var showMergeDialog by remember { mutableStateOf(false) }
    var mergePhotoOptions by remember { mutableStateOf<List<Triple<String, String, String>>>(emptyList()) }
    var mergeSelectedPhoto by remember { mutableStateOf(0) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showSpamDialog by remember { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showCustomTagDialog by remember { mutableStateOf(false) }
    var chatToDelete by remember { mutableStateOf<com.mailchat.data.model.Chat?>(null) }
    var showNewEmailDialog by remember { mutableStateOf(false) }
    var showNewChatDialog by remember { mutableStateOf(false) }
    var newEmailRecipient by remember { mutableStateOf("") }
    var newEmailSubject by remember { mutableStateOf("") }
    var newEmailBody by remember { mutableStateOf("") }
    var newEmailIsGroup by remember { mutableStateOf(false) }
    var newEmailGroupName by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    // Focus target for the search field: tapping the magnifying glass gives the field cursor
    // focus AND raises the soft keyboard (see the LaunchedEffect(showSearch) below — a focused
    // field does not always raise the keyboard on its own, so it is shown explicitly).
    val searchFocusRequester = remember { FocusRequester() }
    val searchKeyboardController = LocalSoftwareKeyboardController.current
    var showFavoritesOnly by remember { mutableStateOf(false) }
    var showTodoOnly by remember { mutableStateOf(false) }
    var showProcessedOnly by remember { mutableStateOf(false) }
    var showHiddenOnly by remember { mutableStateOf(false) }
    var filterPhishing by remember { mutableStateOf(false) }
    var filterUnwanted by remember { mutableStateOf(false) }
    var filterNewsletter by remember { mutableStateOf(false) }
    // Selected sticky-note colors for the filter (empty = no color filter).
    var filterStickyNoteColors by remember { mutableStateOf<Set<String>>(emptySet()) }
    var filterCustomTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showUnreadOnly by remember { mutableStateOf(false) }
    var showGroupOnly by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showAiWarningDialog by remember { mutableStateOf(false) }
    // AI menu (overview): when true, the summary warning runs on ALL chats instead of the selection.
    var aiWarningRunAll by remember { mutableStateOf(false) }
    var showAiMenu by remember { mutableStateOf(false) }
    var showMergeSuggestionsDialog by remember { mutableStateOf(false) }
    var mergeSuggestions by remember { mutableStateOf<List<List<com.mailchat.data.model.Chat>>>(emptyList()) }
    var chatToRename by remember { mutableStateOf<com.mailchat.data.model.Chat?>(null) }
    var showEmptyImportPicker by remember { mutableStateOf(false) }
    var emptyImportPassword by remember { mutableStateOf("") }
    var pendingImportFile by remember { mutableStateOf<File?>(null) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    // One-time location permission prompt (the location permission was added after the first
    // launch dialog existed, so existing installs were never asked for it).
    var showLocationPermissionDialog by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    // ---- Business-card scan (AI menu → "Scan business card") ----
    // Source picker (camera / gallery), the two capture launchers, and the WRITE_CONTACTS
    // permission request for the "create phone contact" option.
    var showBusinessCardSourceDialog by remember { mutableStateOf(false) }
    val businessCardCameraFile = remember {
        java.io.File(context.cacheDir, "business_card/business_card_capture.jpg").apply { parentFile?.mkdirs() }
    }
    val businessCardCameraUri = remember {
        androidx.core.content.FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", businessCardCameraFile
        )
    }
    val businessCardCameraLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        if (success) {
            val bmp = decodeScaledBitmap(businessCardCameraFile.absolutePath, 1600)
            if (bmp != null) viewModel.scanBusinessCard(bmp)
        }
    }
    val businessCardGalleryLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { picked ->
            val bmp = decodeScaledBitmapFromUri(context, picked, 1600)
            if (bmp != null) viewModel.scanBusinessCard(bmp)
        }
    }
    val writeContactsLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        // On grant, create the contact; on denial the result dialog stays so the user can still
        // choose "import to app only" or cancel.
        if (granted) viewModel.createPhoneContactFromBusinessCard()
    }

    // Persist the chat-list filter settings so they survive navigation / app restarts
    // (previously they were reset to defaults every time the screen was recreated).
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("mailchat_prefs", android.content.Context.MODE_PRIVATE)
        showFavoritesOnly = prefs.getBoolean("filter_favorites", false)
        showTodoOnly = prefs.getBoolean("filter_todo", false)
        showProcessedOnly = prefs.getBoolean("filter_processed", false)
        showHiddenOnly = prefs.getBoolean("filter_hidden", false)
        filterPhishing = prefs.getBoolean("filter_phishing", false)
        filterUnwanted = prefs.getBoolean("filter_unwanted", false)
        filterNewsletter = prefs.getBoolean("filter_newsletter", false)
        filterStickyNoteColors = prefs.getStringSet("filter_sticky_note_colors", emptySet()) ?: emptySet()
        // Migration: the old single "sticky notes" filter -> all four colors.
        if (filterStickyNoteColors.isEmpty() && prefs.getBoolean("filter_sticky_notes", false)) {
            filterStickyNoteColors = com.mailchat.util.StickyNoteColors.ALL.map { it.key }.toSet()
        }
        showUnreadOnly = prefs.getBoolean("filter_unread", false)
        showGroupOnly = prefs.getBoolean("filter_group", false)
        filterCustomTags = prefs.getStringSet("filter_custom_tags", emptySet()) ?: emptySet()
    }
    LaunchedEffect(
        showFavoritesOnly, showTodoOnly, showProcessedOnly, showHiddenOnly,
        filterPhishing, filterUnwanted, filterNewsletter, filterStickyNoteColors,
        showUnreadOnly, showGroupOnly, filterCustomTags
    ) {
        val prefs = context.getSharedPreferences("mailchat_prefs", android.content.Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("filter_favorites", showFavoritesOnly)
            .putBoolean("filter_todo", showTodoOnly)
            .putBoolean("filter_processed", showProcessedOnly)
            .putBoolean("filter_hidden", showHiddenOnly)
            .putBoolean("filter_phishing", filterPhishing)
            .putBoolean("filter_unwanted", filterUnwanted)
            .putBoolean("filter_newsletter", filterNewsletter)
            .putStringSet("filter_sticky_note_colors", filterStickyNoteColors)
            .putBoolean("filter_unread", showUnreadOnly)
            .putBoolean("filter_group", showGroupOnly)
            .putStringSet("filter_custom_tags", filterCustomTags)
            .apply()
    }

    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("mailchat_prefs", android.content.Context.MODE_PRIVATE)
        val locationGranted = androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!prefs.getBoolean("permissions_prompted", false)) {
            val contactsGranted = androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.READ_CONTACTS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            val audioGranted = androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!contactsGranted || !audioGranted || !locationGranted) {
                showPermissionDialog = true
            }
            // Mark both flags so the one-time location prompt below does not fire again for a
            // fresh install.
            prefs.edit()
                .putBoolean("permissions_prompted", true)
                .putBoolean("location_prompted", true)
                .apply()
        } else if (!prefs.getBoolean("location_prompted", false) && !locationGranted) {
            // Existing install: the location permission was added later, so prompt once.
            showLocationPermissionDialog = true
            prefs.edit().putBoolean("location_prompted", true).apply()
        }
    }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            title = { Text("Berechtigungen") },
            text = {
                Text("MailChat benötigt Zugriff auf Kontakte (für Namen und Fotos), Mikrofon (für Sprachnachrichten) und Standort (für die „Wo bist Du?“-Auto-Antwort). Diese Berechtigungen sind optional.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showPermissionDialog = false
                    permissionLauncher.launch(
                        arrayOf(
                            android.Manifest.permission.READ_CONTACTS,
                            android.Manifest.permission.RECORD_AUDIO,
                            android.Manifest.permission.ACCESS_FINE_LOCATION
                        )
                    )
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) { Text("Später") }
            }
        )
    }

    // One-time location permission prompt for existing installs (the location permission was
    // added after the first-launch dialog existed, so those devices were never asked for it).
    if (showLocationPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showLocationPermissionDialog = false },
            title = { Text("Standort-Berechtigung") },
            text = {
                Text("MailChat benötigt die Standort-Berechtigung für die „Wo bist Du?“-Auto-Antwort (sendet deinen Standort, wenn ein Kontakt fragt). Diese Berechtigung ist optional.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showLocationPermissionDialog = false
                    permissionLauncher.launch(
                        arrayOf(
                            android.Manifest.permission.ACCESS_FINE_LOCATION
                        )
                    )
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showLocationPermissionDialog = false }) { Text("Später") }
            }
        )
    }

    val emptyImportPicker = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null) {
                    val tmpFile = File(context.cacheDir, "import_config.enc")
                    tmpFile.writeBytes(bytes)
                    pendingImportFile = tmpFile
                    showEmptyImportPicker = true
                }
            } catch (_: Exception) {}
        }
    }

    val chatListSortAscending = SettingsUtils.isChatListSortAscending(context)
    val chatAppearanceVersion = SettingsUtils.chatAppearanceVersion.value
    val filteredChats = remember(
        uiState.chats,
        chatListSortAscending,
        chatAppearanceVersion,
        uiState.hiddenChats,
        searchQuery,
        showFavoritesOnly,
        showTodoOnly,
        showProcessedOnly,
        showHiddenOnly,
        filterPhishing,
        filterUnwanted,
        filterNewsletter,
        filterStickyNoteColors,
        filterCustomTags,
        showUnreadOnly,
        showGroupOnly,
        uiState.spamCategories,
        uiState.chatCustomTags,
        uiState.todoCounts,
        uiState.processedCounts,
        uiState.stickyNoteColorCounts,
        uiState.contactNames
    ) {
        val sourceList = if (showHiddenOnly) uiState.hiddenChats else uiState.chats
        sourceList.filter { chat ->
            val spamCat = uiState.spamCategories[chat.id] ?: ""
            val anySpamFilter = filterPhishing || filterUnwanted || filterNewsletter
            val spamMatch = if (!anySpamFilter) true else when (spamCat) {
                "phishing" -> filterPhishing
                "unwanted_ad" -> filterUnwanted
                "newsletter" -> filterNewsletter
                else -> false
            }
            val customTag = uiState.chatCustomTags[chat.id] ?: ""
            val tagList = customTag.split(",").map { it.trim() }.filter { it.isNotBlank() }
            val customTagMatch = if (filterCustomTags.isEmpty()) true else tagList.any { it in filterCustomTags }
            // Sticky-note color filter: the chat must contain at least one note of a selected color.
            val stickyColorCounts = uiState.stickyNoteColorCounts[chat.id] ?: emptyMap()
            val stickyMatch = if (filterStickyNoteColors.isEmpty()) true
                else filterStickyNoteColors.any { color -> (stickyColorCounts[color] ?: 0) > 0 }
            (!showFavoritesOnly || chat.favorite || chat.important) &&
                (!showTodoOnly || (uiState.todoCounts[chat.id] ?: 0) > 0) &&
                (!showProcessedOnly || (uiState.processedCounts[chat.id] ?: 0) > 0) &&
                stickyMatch &&
                (!showUnreadOnly || chat.unreadCount > 0) &&
                (!showGroupOnly || chat.participantEmail.contains(";")) &&
                spamMatch && customTagMatch
        }.let { base ->
            if (searchQuery.isBlank()) base else base.filter { chat ->
                chat.participantName.contains(searchQuery, ignoreCase = true) ||
                    chat.participantEmail.contains(searchQuery, ignoreCase = true) ||
                    chat.aliasEmails.contains(searchQuery, ignoreCase = true) ||
                    (uiState.contactNames[chat.participantEmail.lowercase()] ?: "").contains(searchQuery, ignoreCase = true) ||
                    chat.lastMessageBody.contains(searchQuery, ignoreCase = true)
            }
        }
    }
    val chatSections = remember(filteredChats, chatListSortAscending, showHiddenOnly) {
        com.mailchat.data.model.sortChatListForOverview(
            chats = filteredChats,
            ascending = chatListSortAscending,
            includePinned = !showHiddenOnly
        )
    }
    val favoriteChats = chatSections.favorites
    val importantChats = chatSections.important
    val overviewChats = chatSections.regular

    // Source list for selection actions: in the "Hidden" filter only the hidden
    // chats are selectable, so "select all" / "reverse" / "select last" must not
    // reach into the non-hidden chats (would be dangerous for destructive actions).
    val selectionSourceChats = if (showHiddenOnly) uiState.hiddenChats else uiState.chats

    LaunchedEffect(Unit) {
        viewModel.syncAll()
        viewModel.loadAiSummaries()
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

    BackHandler(enabled = uiState.selectionMode) {
        viewModel.exitSelectionMode()
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let { error ->
            snackbarHostState.showSnackbar(error)
        }
    }

    LaunchedEffect(uiState.newEmailError) {
        uiState.newEmailError?.let { error ->
            snackbarHostState.showSnackbar(error)
        }
    }

    // Navigate to a chat that was just created/opened via the "+" button.
    LaunchedEffect(uiState.createdChatId) {
        uiState.createdChatId?.let { chatId ->
            onChatClick(chatId)
            viewModel.clearCreatedChatId()
        }
    }

    // One-shot: after a business-card contact was created, open it in the system contacts app so
    // the user can review/edit it. If no contacts app handles the URI, the contact still exists.
    LaunchedEffect(uiState.contactUriToOpen) {
        uiState.contactUriToOpen?.let { uriString ->
            try {
                val intent = android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(uriString)
                )
                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            } catch (e: Exception) {
                com.mailchat.ai.AppLogger.log(context, "openContact: ${e.message}")
            }
            viewModel.clearContactUriToOpen()
        }
    }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            if (!uiState.selectionMode) {
                FloatingActionButton(
                    modifier = Modifier.offset(y = (-72).dp),
                    onClick = {
                        // Load contacts (this screen does not load them on its own) and open
                        // the create/open chat dialog. No email is sent.
                        viewModel.loadContacts()
                        showNewChatDialog = true
                    }
                ) {
                    Icon(LucideIcons.Plus, contentDescription = stringResource(R.string.new_chat))
                }
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    if (uiState.selectionMode) {
                        Text(
                            text = stringResource(R.string.select_chats),
                            style = MaterialTheme.typography.titleLarge
                        )
                    } else {
                        val iconBitmap = remember {
                            val drawable = androidx.core.content.ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
                            val bmp = android.graphics.Bitmap.createBitmap(192, 192, android.graphics.Bitmap.Config.ARGB_8888)
                            val canvas = android.graphics.Canvas(bmp)
                            drawable?.setBounds(0, 0, 192, 192)
                            drawable?.draw(canvas)
                            bmp.asImageBitmap()
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                bitmap = iconBitmap,
                                contentDescription = stringResource(R.string.help),
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                                    .clickable { onHelp() }
                            )
                            // Split-view toggle: right next to the JAEC icon (large displays only,
                            // onToggleSplit != null). Tapping it collapses/expands the two-pane layout.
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
                        }
                    }
                },
                navigationIcon = {
                    if (uiState.selectionMode) {
                        IconButton(onClick = { viewModel.exitSelectionMode() }) {
                            Icon(
                                LucideIcons.ArrowLeft,
                                contentDescription = stringResource(R.string.cancel)
                            )
                        }
                    }
                },
                actions = {
                    if (uiState.selectionMode) {
                        if (uiState.selectedChatIds.isNotEmpty()) {
                            val allSelected = selectionSourceChats.isNotEmpty() && uiState.selectedChatIds.size >= selectionSourceChats.size
                            val aiEnabled = SettingsUtils.getAiEnabled(context)
                            val selectedChats = selectionSourceChats.filter { it.id in uiState.selectedChatIds }
                            val allNoReply = selectedChats.isNotEmpty() &&
                                selectedChats.all { EmailGrouping.isNoReply(it) }
                            Box {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { showEditSheet = true }) {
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
                                    expanded = showEditSheet,
                                    onDismissRequest = { showEditSheet = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.mail_merge)) },
                                        leadingIcon = {
                                            Icon(LucideIcons.Mail, contentDescription = null)
                                        },
                                        onClick = {
                                            showEditSheet = false
                                            val chatIds = selectionSourceChats
                                                .filter { it.id in uiState.selectedChatIds }
                                                .map { it.id }
                                            if (chatIds.isNotEmpty()) onMailMerge(chatIds)
                                        }
                                    )
                                    androidx.compose.material3.HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(stringResource(if (allSelected) R.string.deselect_all else R.string.select_all)) },
                                        leadingIcon = { Icon(if (allSelected) LucideIcons.Square else LucideIcons.CheckCheck, contentDescription = null) },
                                        onClick = { viewModel.toggleSelectAllChats(selectionSourceChats) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.reverse_selection)) },
                                        leadingIcon = { Icon(LucideIcons.ArrowLeftRight, contentDescription = null) },
                                        onClick = { viewModel.reverseChatSelection(selectionSourceChats) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.select_last_chat)) },
                                        leadingIcon = { Icon(LucideIcons.Clock, contentDescription = null) },
                                        onClick = { viewModel.selectLastChat(selectionSourceChats) }
                                    )
                                    androidx.compose.material3.HorizontalDivider()
                                    if (aiEnabled) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.real_names)) },
                                            leadingIcon = { Icon(LucideIcons.Tag, contentDescription = null) },
                                            onClick = { viewModel.extractRealNamesForSelected() }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.ai_summarize)) },
                                            leadingIcon = { Icon(LucideIcons.Sparkles, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                            onClick = {
                                                aiWarningRunAll = false
                                                showAiWarningDialog = true
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.merge)) },
                                        leadingIcon = { Icon(LucideIcons.GitMerge, contentDescription = null) },
                                        onClick = { showMergeDialog = true }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(if (allNoReply) R.string.no_reply_allow else R.string.no_reply_prohibit)) },
                                        leadingIcon = { Icon(LucideIcons.ShieldAlert, contentDescription = null) },
                                        onClick = { viewModel.toggleNoReplyOnSelected() }
                                    )
                                    if (showHiddenOnly) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.show)) },
                                            leadingIcon = { Icon(LucideIcons.Eye, contentDescription = null) },
                                            onClick = { viewModel.showSelectedChats() }
                                        )
                                    } else {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.hide)) },
                                            leadingIcon = { Icon(LucideIcons.EyeOff, contentDescription = null) },
                                            onClick = { viewModel.hideSelectedChats() }
                                        )
                                    }
                                    androidx.compose.material3.HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.mark_read)) },
                                        leadingIcon = { Icon(LucideIcons.MailOpen, contentDescription = null) },
                                        onClick = { viewModel.markSelectedAsRead() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.favorite)) },
                                        leadingIcon = { Icon(LucideIcons.Star, contentDescription = null) },
                                        onClick = { viewModel.favoriteSelectedChats() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.important)) },
                                        leadingIcon = { Icon(LucideIcons.StarHalf, contentDescription = null) },
                                        onClick = { viewModel.importantSelectedChats() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.spam_category)) },
                                        leadingIcon = { Icon(LucideIcons.Flag, contentDescription = null) },
                                        onClick = { showSpamDialog = true }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.set_custom_tag)) },
                                        leadingIcon = { Icon(LucideIcons.Tag, contentDescription = null) },
                                        onClick = { showCustomTagDialog = true }
                                    )
                                    androidx.compose.material3.HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.delete_chats)) },
                                        leadingIcon = { Icon(LucideIcons.Trash2, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                        onClick = { showDeleteDialog = true }
                                    )
                                }
                            }
                        }
                    } else {
                        // Comic-style "NEW" button: shown whenever there are unread emails.
                        // Tapping it smoothly scrolls the list to the newest unread chat.
                        if (uiState.chats.any { it.unreadCount > 0 }) {
                            ComicNewButton(onClick = {
                                // LazyColumn renders overviewChats (sorted by the overview
                                // section order), not filteredChats. Using the latter index can
                                // scroll to a different chat or to a position hidden by the
                                // pinned rows.
                                val idx = overviewChats.indexOfFirst { it.unreadCount > 0 }
                                if (idx >= 0) {
                                    listScope.launch {
                                        // Slow, smooth slide to the newest unread chat. We step through
                                        // the first-visible index over ~750 ms with an ease-out curve
                                        // (the foundation version here has no animationSpec parameter on
                                        // animateScrollToItem, so we drive the scroll manually).
                                        val startIndex = listState.firstVisibleItemIndex
                                        if (startIndex != idx) {
                                            val steps = 30
                                            val durationMs = 750L
                                            for (i in 1..steps) {
                                                val progress = i.toFloat() / steps
                                                val eased = 1f - (1f - progress) * (1f - progress)
                                                val current = (startIndex + (idx - startIndex) * eased).toInt()
                                                listState.scrollToItem(current)
                                                kotlinx.coroutines.delay(durationMs / steps)
                                            }
                                            listState.scrollToItem(idx)
                                        }
                                    }
                                }
                            })
                        }
                        SpinningRefreshButton(isSpinning = uiState.isSyncing || uiState.isAiProcessing, onClick = { viewModel.syncAll() })
                        IconButton(onClick = {
                            showSearch = !showSearch
                            if (!showSearch) searchQuery = ""
                        }) {
                            Icon(LucideIcons.Search, contentDescription = stringResource(R.string.search))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            IconButton(onClick = { showFilterSheet = !showFilterSheet }) {
                            val activeFilterCount = listOf(
                                showFavoritesOnly, showTodoOnly, showProcessedOnly,
                                showHiddenOnly, filterPhishing, filterUnwanted, filterNewsletter,
                                showUnreadOnly, showGroupOnly
                            ).count { it } + filterStickyNoteColors.size + filterCustomTags.size
                                Box(contentAlignment = Alignment.TopEnd) {
                                    Icon(
                                        LucideIcons.Filter,
                                        contentDescription = stringResource(R.string.filter_title),
                                        tint = if (activeFilterCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (activeFilterCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFD32F2F))
                                                .align(Alignment.TopCenter)
                                                .offset(y = (-1).dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = activeFilterCount.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontSize = androidx.compose.ui.unit.TextUnit(8f, androidx.compose.ui.unit.TextUnitType.Sp),
                                                modifier = Modifier.offset(y = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            DropdownMenu(
                                expanded = showFilterSheet,
                                onDismissRequest = { showFilterSheet = false }
                            ) {
                                // "Filter löschen" at the very top: resets all filter settings.
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.filter_clear)) },
                                    leadingIcon = {
                                        Icon(
                                            LucideIcons.X,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showFavoritesOnly = false
                                        showTodoOnly = false
                                        showProcessedOnly = false
                                        showHiddenOnly = false
                                        filterPhishing = false
                                        filterUnwanted = false
                                        filterNewsletter = false
                                        filterStickyNoteColors = emptySet()
                                        showUnreadOnly = false
                                        showGroupOnly = false
                                        filterCustomTags = emptySet()
                                    }
                                )
                                androidx.compose.material3.HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.filter_favorites)) },
                                    leadingIcon = {
                                        Icon(
                                            LucideIcons.Star,
                                            contentDescription = null,
                                            tint = if (showFavoritesOnly) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    trailingIcon = {
                                        if (showFavoritesOnly) Icon(LucideIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    onClick = { showFavoritesOnly = !showFavoritesOnly }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.filter_unread)) },
                                    leadingIcon = {
                                        Icon(
                                            LucideIcons.Mail,
                                            contentDescription = null,
                                            tint = if (showUnreadOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    trailingIcon = {
                                        if (showUnreadOnly) Icon(LucideIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    onClick = { showUnreadOnly = !showUnreadOnly }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.filter_group)) },
                                    leadingIcon = {
                                        Icon(
                                            LucideIcons.Users,
                                            contentDescription = null,
                                            tint = if (showGroupOnly) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    trailingIcon = {
                                        if (showGroupOnly) Icon(LucideIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    onClick = { showGroupOnly = !showGroupOnly }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.filter_processed)) },
                                    leadingIcon = {
                                        Icon(
                                            LucideIcons.CircleCheck,
                                            contentDescription = null,
                                            tint = if (showProcessedOnly) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    trailingIcon = {
                                        if (showProcessedOnly) Icon(LucideIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    onClick = { showProcessedOnly = !showProcessedOnly }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.filter_todo)) },
                                    leadingIcon = {
                                        Icon(
                                            LucideIcons.Flag,
                                            contentDescription = null,
                                            tint = if (showTodoOnly) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    trailingIcon = {
                                        if (showTodoOnly) Icon(LucideIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    onClick = { showTodoOnly = !showTodoOnly }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.filter_hidden)) },
                                    leadingIcon = {
                                        Icon(
                                            LucideIcons.EyeOff,
                                            contentDescription = null,
                                            tint = if (showHiddenOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    trailingIcon = {
                                        if (showHiddenOnly) Icon(LucideIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    onClick = { showHiddenOnly = !showHiddenOnly }
                                )
                                // Sticky-note color filter block (separated by lines).
                                androidx.compose.material3.HorizontalDivider()
                                com.mailchat.util.StickyNoteColors.ALL.forEach { color ->
                                    val colorSelected = color.key in filterStickyNoteColors
                                    val colorLabelRes = when (color.key) {
                                        com.mailchat.util.StickyNoteColors.YELLOW -> R.string.filter_sticky_yellow
                                        com.mailchat.util.StickyNoteColors.PINK -> R.string.filter_sticky_pink
                                        com.mailchat.util.StickyNoteColors.ORANGE -> R.string.filter_sticky_orange
                                        else -> R.string.filter_sticky_purple
                                    }
                                    DropdownMenuItem(
                                        text = { Text(stringResource(colorLabelRes)) },
                                        leadingIcon = {
                                            Icon(
                                                LucideIcons.FileText,
                                                contentDescription = null,
                                                tint = if (colorSelected) color.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        },
                                        trailingIcon = {
                                            if (colorSelected) Icon(LucideIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        },
                                        onClick = {
                                            filterStickyNoteColors = if (colorSelected) {
                                                filterStickyNoteColors - color.key
                                            } else {
                                                filterStickyNoteColors + color.key
                                            }
                                        }
                                    )
                                }
                                // Spam-category filter block (separated by lines).
                                androidx.compose.material3.HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.spam_phishing)) },
                                    leadingIcon = {
                                        Icon(
                                            LucideIcons.Flag,
                                            contentDescription = null,
                                            tint = if (filterPhishing) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    trailingIcon = {
                                        if (filterPhishing) Icon(LucideIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    onClick = { filterPhishing = !filterPhishing }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.spam_unwanted)) },
                                    leadingIcon = {
                                        Icon(
                                            LucideIcons.Flag,
                                            contentDescription = null,
                                            tint = if (filterUnwanted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    trailingIcon = {
                                        if (filterUnwanted) Icon(LucideIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    onClick = { filterUnwanted = !filterUnwanted }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.spam_newsletter)) },
                                    leadingIcon = {
                                        Icon(
                                            LucideIcons.Flag,
                                            contentDescription = null,
                                            tint = if (filterNewsletter) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    trailingIcon = {
                                        if (filterNewsletter) Icon(LucideIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    onClick = { filterNewsletter = !filterNewsletter }
                                )
                                val customTags = remember { SettingsUtils.getCustomTags(context).filter { it.name.isNotBlank() } }
                                if (customTags.isNotEmpty()) {
                                    androidx.compose.material3.HorizontalDivider()
                                    customTags.forEach { tag ->
                                        DropdownMenuItem(
                                            text = { Text(tag.name) },
                                            leadingIcon = {
                                                Icon(
                                                    LucideIcons.Flag,
                                                    contentDescription = null,
                                                    tint = if (tag.name in filterCustomTags) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            },
                                            trailingIcon = {
                                                if (tag.name in filterCustomTags) Icon(LucideIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            },
                                            onClick = {
                                                filterCustomTags = if (tag.name in filterCustomTags) {
                                                    filterCustomTags - tag.name
                                                } else {
                                                    filterCustomTags + tag.name
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        }
                        Box {
                            IconButton(onClick = { showAiMenu = true }) {
                                Icon(
                                    LucideIcons.Sparkles,
                                    contentDescription = stringResource(R.string.ai_menu_title),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            DropdownMenu(
                                expanded = showAiMenu,
                                onDismissRequest = { showAiMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.assistant_title)) },
                                    leadingIcon = { Icon(LucideIcons.Sparkles, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                    onClick = {
                                        showAiMenu = false
                                        onAssistant()
                                    }
                                )
                                if (SettingsUtils.getAiEnabled(context)) {
                                    androidx.compose.material3.HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.ai_merge_suggestions)) },
                                        leadingIcon = { Icon(LucideIcons.GitMerge, contentDescription = null) },
                                        onClick = {
                                            showAiMenu = false
                                            mergeSuggestions = viewModel.computeMergeSuggestions()
                                            showMergeSuggestionsDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.real_names)) },
                                        leadingIcon = { Icon(LucideIcons.Tag, contentDescription = null) },
                                        onClick = {
                                            showAiMenu = false
                                            viewModel.extractRealNamesForAll()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.business_card_scan)) },
                                        leadingIcon = { Icon(LucideIcons.Briefcase, contentDescription = null) },
                                        onClick = {
                                            showAiMenu = false
                                            showBusinessCardSourceDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.ai_summarize)) },
                                        leadingIcon = { Icon(LucideIcons.Sparkles, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                        onClick = {
                                            showAiMenu = false
                                            aiWarningRunAll = true
                                            showAiWarningDialog = true
                                        }
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onSettings) {
                            // Gear icon: opens the settings screen.
                            Icon(LucideIcons.Settings, contentDescription = stringResource(R.string.settings))
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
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
                    placeholder = { Text(stringResource(R.string.search_chats)) },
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
                    // Stop button: cancel the running AI batch processing.
                    TextButton(onClick = { viewModel.stopAiProcessing() }) {
                        Text(
                            text = stringResource(R.string.ai_stop),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            // Offline mode: banner when there is no connection (emails are queued and sent
            // automatically once back online) or while queued emails are still waiting to go out.
            if (!uiState.isOnline || uiState.outboxCount > 0) {
                val offline = !uiState.isOnline
                val bannerColor = if (offline) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bannerColor)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        LucideIcons.CloudOff,
                        contentDescription = null,
                        tint = if (offline) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            offline && uiState.outboxCount > 0 ->
                                stringResource(R.string.offline_banner, uiState.outboxCount)
                            offline ->
                                stringResource(R.string.offline_banner_empty)
                            else ->
                                stringResource(R.string.offline_sending, uiState.outboxCount)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (offline) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            // Sync progress: "x of y emails loaded…" with a determinate progress bar. Shown while
            // emails are being downloaded/processed (isSyncing) once a concrete count is known.
            val syncProgress = uiState.syncProgress
            if (uiState.isSyncing && syncProgress != null && syncProgress.total > 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.sync_loading_progress,
                            syncProgress.current,
                            syncProgress.total
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = {
                            (syncProgress.current.toFloat() / syncProgress.total.toFloat()).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            // Pull-to-refresh: dragging the list down starts a manual sync (in addition to the
            // refresh button in the top bar). No separate pull indicator is drawn (empty
            // indicator) — the spinning refresh button in the top bar is the only feedback.
            // PullToRefreshBox never offsets the content, so an empty indicator leaves no gap.
            val onPinnedChatClick: (Chat) -> Unit = { chat ->
                activeChatId = chat.id
                SettingsUtils.setActiveChatId(context, chat.id)
                onChatClick(chat.id)
            }
            val onPinnedLongClick: (Chat) -> Unit = { chat ->
                if (uiState.selectionMode) {
                    viewModel.exitSelectionMode()
                } else {
                    viewModel.enterSelectionMode()
                    viewModel.toggleChatSelection(chat.id)
                }
            }
            if (!showHiddenOnly && favoriteChats.isNotEmpty()) {
                PinnedChatRow(
                    chats = favoriteChats,
                    accountColors = uiState.accounts.associate { it.id to it.avatarColor },
                    contactPhotos = uiState.contactPhotos,
                    contactNames = uiState.contactNames,
                    selectionMode = uiState.selectionMode,
                    selectedChatIds = uiState.selectedChatIds,
                    activeChatId = activeChatId,
                    onChatClick = onPinnedChatClick,
                    onLongClick = onPinnedLongClick,
                    onSelectionToggle = { viewModel.toggleChatSelection(it.id) },
                    swipeUpToUnpin = false,
                    onVerticalSwipe = { viewModel.unpinFavoriteChat(it.id) }
                )
            }
            PullToRefreshBox(
                isRefreshing = uiState.isSyncing,
                onRefresh = { viewModel.syncAll() },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                indicator = {}
            ) {
                if (uiState.chats.isEmpty() && !uiState.isSyncing) {
                    EmptyState(
                        onAddAccount = onAccountSetup,
                        onImportConfig = { emptyImportPicker.launch(arrayOf("*/*")) }
                    )
                } else if (overviewChats.isEmpty() && favoriteChats.isEmpty() && importantChats.isEmpty()) {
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
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(
                            items = overviewChats,
                            key = { it.id }
                        ) { chat ->
                            val account = uiState.accounts.find { it.id == chat.accountId }
                            // Pie colors: every account this contact spans (merged addresses), in a
                            // stable accountId order. Empty/single => solid ring (normal chat).
                            val involvedAccountIds = (if (chat.accountIdList.isNotEmpty()) chat.accountIdList else listOf(chat.accountId))
                                .distinct().sorted()
                            val pieAccountColors = involvedAccountIds.mapNotNull { id ->
                                uiState.accounts.find { it.id == id }?.avatarColor
                            }
                            val dismissState = androidx.compose.material3.rememberSwipeToDismissBoxState(
                                positionalThreshold = { total -> total * 0.3f },
                                confirmValueChange = { value ->
                                    when (value) {
                                        SwipeToDismissBoxValue.EndToStart -> {
                                            if (uiState.selectionMode) {
                                                viewModel.deselectChat(chat.id)
                                            } else {
                                                chatToDelete = chat
                                                showDeleteDialog = true
                                            }
                                        }
                                        SwipeToDismissBoxValue.StartToEnd -> {
                                            if (uiState.selectionMode) {
                                                viewModel.selectChat(chat.id)
                                            } else {
                                                kotlinx.coroutines.MainScope().launch {
                                                    kotlinx.coroutines.delay(350)
                                                    viewModel.cycleChatPinState(chat.id)
                                                }
                                            }
                                        }
                                        else -> {}
                                    }
                                    false
                                }
                            )
                            SwipeToDismissBox(
                                state = dismissState,
                                enableDismissFromStartToEnd = true,
                                enableDismissFromEndToStart = true,
                                backgroundContent = {
                                    val active = dismissState.targetValue != SwipeToDismissBoxValue.Settled ||
                                        dismissState.currentValue != SwipeToDismissBoxValue.Settled
                                    if (active) {
                                        val isRightSwipe = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd ||
                                            (dismissState.targetValue == SwipeToDismissBoxValue.Settled && dismissState.currentValue == SwipeToDismissBoxValue.StartToEnd)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(if (isRightSwipe) Color(0xFF4CAF50).copy(alpha = 0.15f) else Color(0xFF9E9E9E).copy(alpha = 0.1f))
                                                .padding(horizontal = 12.dp),
                                            contentAlignment = if (isRightSwipe) Alignment.CenterStart else Alignment.CenterEnd
                                        ) {
                                            if (uiState.selectionMode) {
                                                Icon(
                                                    imageVector = if (isRightSwipe) LucideIcons.Check else LucideIcons.X,
                                                    contentDescription = null,
                                                    tint = if (isRightSwipe) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = if (isRightSwipe) LucideIcons.Star else LucideIcons.Trash2,
                                                    contentDescription = null,
                                                    tint = if (isRightSwipe) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            ) {
                            Box(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                            ChatListItem(
                                chat = chat,
                                avatarColor = account?.avatarColor ?: 0xFF128C7E.toInt(),
                                onClick = {
                                    activeChatId = chat.id
                                    SettingsUtils.setActiveChatId(context, chat.id)
                                    onChatClick(chat.id)
                                },
                                selectionMode = uiState.selectionMode,
                                selected = chat.id in uiState.selectedChatIds,
                                onLongClick = {
                                    if (uiState.selectionMode) {
                                        viewModel.exitSelectionMode()
                                    } else {
                                        viewModel.enterSelectionMode()
                                        viewModel.toggleChatSelection(chat.id)
                                    }
                                },
                                onSelectionToggle = { viewModel.toggleChatSelection(chat.id) },
                                isActive = activeChatId == chat.id,
                                photoUri = uiState.contactPhotos[chat.participantEmail],
                                messageCount = uiState.messageCounts[chat.id] ?: 0,
                                spamCategory = uiState.spamCategories[chat.id] ?: "",
                                noReply = EmailGrouping.isNoReply(chat),
                                displayName = if (chat.participantName == chat.participantEmail) {
                                    uiState.contactNames[chat.participantEmail.lowercase()]
                                } else {
                                    null
                                },
                                encryptionType = when {
                                    com.mailchat.crypto.OpenPgpKeyService.getPeer(context, chat.participantEmail) != null -> "openpgp"
                                    com.mailchat.crypto.CryptoService.getPeers(context)
                                        .any { it.email.lowercase() == chat.participantEmail.lowercase() && it.pinVerified } -> "legacy"
                                    else -> ""
                                },
                                customTag = chat.customTag.ifBlank { uiState.chatCustomTags[chat.id] ?: "" },
                                avatarColors = pieAccountColors
                            )
                            }
                            }
                        }
                    }
                }
            }
            if (!showHiddenOnly && importantChats.isNotEmpty()) {
                PinnedChatRow(
                    chats = importantChats,
                    accountColors = uiState.accounts.associate { it.id to it.avatarColor },
                    contactPhotos = uiState.contactPhotos,
                    contactNames = uiState.contactNames,
                    selectionMode = uiState.selectionMode,
                    selectedChatIds = uiState.selectedChatIds,
                    activeChatId = activeChatId,
                    onChatClick = onPinnedChatClick,
                    onLongClick = onPinnedLongClick,
                    onSelectionToggle = { viewModel.toggleChatSelection(it.id) },
                    swipeUpToUnpin = true,
                    onVerticalSwipe = { viewModel.unpinImportantChat(it.id) }
                )
            }
        }
    }

    if (showEmptyImportPicker && pendingImportFile != null) {
        AlertDialog(
            onDismissRequest = { showEmptyImportPicker = false; pendingImportFile = null },
            title = { Text(stringResource(R.string.backup_import)) },
            text = {
                OutlinedTextField(
                    value = emptyImportPassword,
                    onValueChange = { emptyImportPassword = it },
                    label = { Text(stringResource(R.string.backup_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val file = pendingImportFile ?: return@TextButton
                        if (emptyImportPassword.isBlank()) return@TextButton
                        showEmptyImportPicker = false
                        MainScope().launch {
                            val result = com.mailchat.util.ConfigBackupUtils.importConfig(context, file, emptyImportPassword)
                            file.delete()
                            emptyImportPassword = ""
                            pendingImportFile = null
                            if (result.isSuccess) {
                                snackbarHostState.showSnackbar(context.getString(R.string.import_success))
                                if (result.getOrThrow().needsRestart) {
                                    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                                    intent?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                    context.startActivity(intent)
                                    android.os.Process.killProcess(android.os.Process.myPid())
                                } else {
                                    viewModel.syncAll()
                                }
                            } else {
                                snackbarHostState.showSnackbar(context.getString(R.string.import_error, result.exceptionOrNull()?.message ?: ""))
                            }
                        }
                    }
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyImportPicker = false; pendingImportFile = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    chatToRename?.let { chat ->
        var renameText by remember { mutableStateOf(chat.participantName) }
        AlertDialog(
            onDismissRequest = { chatToRename = null },
            title = { Text(stringResource(R.string.rename_group)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text(stringResource(R.string.group_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameText.isNotBlank()) {
                            viewModel.renameChat(chat.id, renameText)
                        }
                        chatToRename = null
                    }
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { chatToRename = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showMergeDialog) {
        val selectedChats = uiState.chats.filter { it.id in uiState.selectedChatIds }
        val photoOptions = selectedChats.mapNotNull { chat ->
            val photo = uiState.contactPhotos[chat.participantEmail.lowercase()]
            if (photo != null) Triple(chat.participantEmail, chat.participantName, photo) else null
        }.distinct()
        AlertDialog(
            onDismissRequest = { showMergeDialog = false },
            title = { Text(stringResource(R.string.merge_confirm_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.merge_confirm_message))
                    if (photoOptions.size > 1) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            stringResource(R.string.merge_select_photo),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        photoOptions.forEachIndexed { index, (email, name, photoUri) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (mergeSelectedPhoto == index)
                                            MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable { mergeSelectedPhoto = index }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AsyncImage(
                                    model = photoUri,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                )
                                Column {
                                    Text(name, style = MaterialTheme.typography.bodyMedium)
                                    Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showMergeDialog = false
                    val selectedEmail = if (photoOptions.size > 1) photoOptions[mergeSelectedPhoto.coerceIn(0, photoOptions.size - 1)].first else null
                    viewModel.mergeSelectedChats(selectedEmail)
                }) {
                    Text(stringResource(R.string.merge))
                }
            },
            dismissButton = {
                TextButton(onClick = { showMergeDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showCustomTagDialog) {
        val customTags = com.mailchat.util.SettingsUtils.getCustomTags(context).filter { it.name.isNotBlank() }
        AlertDialog(
            onDismissRequest = { showCustomTagDialog = false },
            title = { Text(stringResource(R.string.set_custom_tag)) },
            text = {
                Column {
                    customTags.forEach { tag ->
                        Text(
                            text = tag.name,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    viewModel.setCustomTagOnSelected(tag.name)
                                    showCustomTagDialog = false
                                }
                                .padding(12.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.clear_custom_tag),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                viewModel.setCustomTagOnSelected("")
                                showCustomTagDialog = false
                            }
                            .padding(12.dp)
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showCustomTagDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    chatToDelete?.let { chat ->
        AlertDialog(
            onDismissRequest = { chatToDelete = null },
            title = { Text(stringResource(R.string.delete_chats_confirm_title)) },
            text = { Text(stringResource(R.string.delete_chats_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    chatToDelete = null
                    viewModel.deleteSingleChat(chat)
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { chatToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showAiWarningDialog) {
        AlertDialog(
            onDismissRequest = { showAiWarningDialog = false },
            title = { Text(stringResource(R.string.ai_summarize)) },
            text = { Text(stringResource(R.string.ai_summarize_warning)) },
            confirmButton = {
                TextButton(onClick = {
                    showAiWarningDialog = false
                    showEditSheet = false
                    if (aiWarningRunAll) viewModel.processAllWithAi() else viewModel.processSelectedWithAi()
                    aiWarningRunAll = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showAiWarningDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    // ---- Business-card scan dialogs ----
    if (showBusinessCardSourceDialog) {
        AlertDialog(
            onDismissRequest = { showBusinessCardSourceDialog = false },
            title = { Text(stringResource(R.string.business_card_source_title)) },
            text = {
                Column {
                    TextButton(onClick = {
                        showBusinessCardSourceDialog = false
                        businessCardCameraLauncher.launch(businessCardCameraUri)
                    }) {
                        Text(stringResource(R.string.business_card_camera))
                    }
                    TextButton(onClick = {
                        showBusinessCardSourceDialog = false
                        businessCardGalleryLauncher.launch("image/*")
                    }) {
                        Text(stringResource(R.string.business_card_gallery))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBusinessCardSourceDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (uiState.isScanningBusinessCard) {
        AlertDialog(
            onDismissRequest = { },
            confirmButton = { },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.business_card_scanning))
                }
            }
        )
    }

    uiState.businessCardScan?.let { scan ->
        val data = scan.data
        val hasAnyData = data.name.isNotBlank() || data.email.isNotBlank() ||
            data.phone.isNotBlank() || data.company.isNotBlank() || data.title.isNotBlank() ||
            data.address.isNotBlank() || data.website.isNotBlank()
        val hasWriteContacts = ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.WRITE_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        // Custom dialog (not AlertDialog): the action buttons are stacked vertically below the
        // content, so all choices stay visible on narrow screens instead of sliding out of the
        // button row.
        Dialog(onDismissRequest = { viewModel.clearBusinessCardScan() }) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier.widthIn(min = 280.dp, max = 400.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = stringResource(R.string.business_card_result_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(Modifier.height(16.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    ) {
                        // Contact-photo preview: the cropped photo/logo of the card (or full card).
                        scan.photo?.let { photo ->
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Image(
                                    bitmap = photo.asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        if (!hasAnyData) {
                            Text(stringResource(R.string.business_card_no_data))
                        } else {
                            val fields = listOf(
                                stringResource(R.string.business_card_name) to data.name,
                                stringResource(R.string.business_card_email) to data.email,
                                stringResource(R.string.business_card_phone) to data.phone,
                                stringResource(R.string.business_card_company) to data.company,
                                stringResource(R.string.business_card_title_label) to data.title,
                                stringResource(R.string.business_card_address) to data.address,
                                stringResource(R.string.business_card_website) to data.website
                            )
                            fields.forEach { (label, value) ->
                                if (value.isNotBlank()) {
                                    Text(
                                        "$label: $value",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    // Option (b): create a phone contact in the system address book.
                    if (hasAnyData) {
                        Button(
                            onClick = {
                                if (hasWriteContacts) {
                                    viewModel.createPhoneContactFromBusinessCard()
                                } else {
                                    writeContactsLauncher.launch(android.Manifest.permission.WRITE_CONTACTS)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.business_card_create_contact))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    // Option (a): import into the app only (needs an email address).
                    if (data.email.isNotBlank()) {
                        OutlinedButton(
                            onClick = { viewModel.importBusinessCardToApp() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.business_card_import_to_app))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    TextButton(
                        onClick = { viewModel.clearBusinessCardScan() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        }
    }

    if (showMergeSuggestionsDialog) {
        AlertDialog(
            onDismissRequest = { showMergeSuggestionsDialog = false },
            title = { Text(stringResource(R.string.ai_merge_suggestions)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (mergeSuggestions.isEmpty()) {
                        Text(stringResource(R.string.ai_merge_suggest_none))
                    } else {
                        Text(stringResource(R.string.ai_merge_suggest_text))
                        Spacer(modifier = Modifier.height(8.dp))
                        mergeSuggestions.forEach { group ->
                            val names = group.map { it.participantName.ifBlank { it.participantEmail } }.distinct()
                            val emails = group.map { it.participantEmail }.distinct()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(names.joinToString(", "), style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        emails.joinToString(", "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = {
                                    showMergeSuggestionsDialog = false
                                    viewModel.mergeChatsFromSuggestions(group)
                                }) { Text(stringResource(R.string.merge)) }
                            }
                            androidx.compose.material3.HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMergeSuggestionsDialog = false }) { Text(stringResource(R.string.close)) }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false; chatToDelete = null },
            title = { Text(stringResource(R.string.delete_chats_confirm_title)) },
            text = { Text(stringResource(R.string.delete_chats_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    chatToDelete?.let { viewModel.deleteSingleChat(it) }
                        ?: viewModel.deleteSelectedChats()
                    chatToDelete = null
                }) {
                    Text(
                        stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false; chatToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showSpamDialog) {
        val spamOptions = listOf(
            Triple("", stringResource(R.string.spam_none), MaterialTheme.colorScheme.onSurfaceVariant),
            Triple("newsletter", stringResource(R.string.spam_newsletter), Color(0xFF388E3C)),
            Triple("unwanted_ad", stringResource(R.string.spam_unwanted), Color(0xFFF9A825)),
            Triple("phishing", stringResource(R.string.spam_phishing), Color(0xFFD32F2F))
        )
        AlertDialog(
            onDismissRequest = { showSpamDialog = false },
            title = { Text(stringResource(R.string.spam_category)) },
            text = {
                Column {
                    Text(stringResource(R.string.spam_category_info), style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(12.dp))
                    spamOptions.forEach { (cat, label, color) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showSpamDialog = false
                                    viewModel.setSpamCategoryOnSelected(cat)
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                LucideIcons.Flag,
                                contentDescription = null,
                                tint = color,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(text = label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSpamDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showNewEmailDialog) {
        var selectedAccountId by remember { mutableStateOf(uiState.accounts.firstOrNull()?.id ?: 0L) }
        NewEmailDialog(
            accounts = uiState.accounts,
            selectedAccountId = selectedAccountId,
            onAccountSelected = { selectedAccountId = it },
            contacts = uiState.contacts,
            recipient = newEmailRecipient,
            onRecipientChange = { newEmailRecipient = it },
            subject = newEmailSubject,
            onSubjectChange = { newEmailSubject = it },
            body = newEmailBody,
            onBodyChange = { newEmailBody = it },
            isGroupChat = newEmailIsGroup,
            onGroupChatChange = { newEmailIsGroup = it },
            groupName = newEmailGroupName,
            onGroupNameChange = { newEmailGroupName = it },
            isSending = uiState.isSendingNewEmail,
            onDismiss = { showNewEmailDialog = false },
            onSend = {
                showNewEmailDialog = false
                val groupName = if (newEmailIsGroup) newEmailGroupName else ""
                viewModel.sendNewEmail(newEmailRecipient, newEmailSubject, newEmailBody, groupName, selectedAccountId)
            }
        )
    }

    if (showNewChatDialog) {
        var selectedAccountId by remember { mutableStateOf(uiState.accounts.firstOrNull()?.id ?: 0L) }
        NewChatDialog(
            accounts = uiState.accounts,
            selectedAccountId = selectedAccountId,
            onAccountSelected = { selectedAccountId = it },
            contacts = uiState.contacts,
            onDismiss = { showNewChatDialog = false },
            onCreate = { recipients, groupName, encrypted ->
                showNewChatDialog = false
                viewModel.createOrOpenChat(recipients, groupName, selectedAccountId, encrypted)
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
                    viewModel.retrySendNewEmailUnencrypted()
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
}

/**
 * Dialog opened by the "+" button on the overview page. It creates (or opens, if it already
 * exists) a 1:1 chat or a group chat — no email is sent. Selected contacts are shown vertically;
 * when two or more contacts are selected a group name is requested.
 */
@Composable
private fun NewChatDialog(
    accounts: List<com.mailchat.data.model.EmailAccount>,
    selectedAccountId: Long,
    onAccountSelected: (Long) -> Unit,
    contacts: List<com.mailchat.service.Contact>,
    onDismiss: () -> Unit,
    onCreate: (recipients: List<String>, groupName: String, encrypted: Boolean) -> Unit
) {
    // NOTE: must be updated immutably (selectedEmails = selectedEmails + x) so Compose
    // detects the change; mutating a Set in place does NOT trigger recomposition.
    var selectedEmails by remember { mutableStateOf<Set<String>>(emptySet()) }
    var groupName by remember { mutableStateOf("") }
    var isEncrypted by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var showAccountPicker by remember { mutableStateOf(false) }
    val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId }

    val filteredContacts = remember(contacts, searchQuery) {
        if (searchQuery.isBlank()) contacts
        else contacts.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.email.contains(searchQuery, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.new_chat), modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(8.dp))
                HelpIcon(
                    title = stringResource(R.string.help_new_chat_title),
                    text = stringResource(R.string.help_new_chat_text)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // Push the content up when the keyboard appears so the focused input
                    // field (group name / email) is not covered by the IME.
                    .imePadding()
                    .verticalScroll(rememberScrollState())
            ) {
                if (accounts.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { showAccountPicker = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedAccount?.emailAddress ?: "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "▼",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Selected contacts, shown vertically (one below the other).
                if (selectedEmails.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.selected_contacts),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    selectedEmails.forEach { email ->
                        val contact = contacts.firstOrNull { it.email.equals(email, ignoreCase = true) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = contact?.name ?: email,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = email,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { selectedEmails = selectedEmails - email },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    LucideIcons.X,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Group name is only requested for group chats (2+ contacts).
                if (selectedEmails.size >= 2) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = { Text(stringResource(R.string.group_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    // Encryption option for group chats.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.group_encrypt),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = isEncrypted, onCheckedChange = { isEncrypted = it })
                    }
                    if (isEncrypted) {
                        Text(
                            text = stringResource(R.string.group_encrypt_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Text(
                    text = stringResource(R.string.select_recipient),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                // Allow adding email addresses that are not in the contacts (press Enter / tap +).
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = { Text(stringResource(R.string.add_email_address)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            val addr = emailInput.trim()
                            if (addr.contains("@") && addr.contains(".")) {
                                selectedEmails = selectedEmails + addr.lowercase()
                                emailInput = ""
                            }
                        }
                    ),
                    trailingIcon = {
                        if (emailInput.isNotBlank()) {
                            IconButton(onClick = {
                                val addr = emailInput.trim()
                                if (addr.contains("@") && addr.contains(".")) {
                                    selectedEmails = selectedEmails + addr.lowercase()
                                    emailInput = ""
                                }
                            }) {
                                Icon(LucideIcons.Plus, contentDescription = null)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text(stringResource(R.string.search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (filteredContacts.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_contacts),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    filteredContacts.forEach { contact ->
                        val isSelected = selectedEmails.any { it.equals(contact.email, ignoreCase = true) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedEmails = if (isSelected) selectedEmails - contact.email
                                    else selectedEmails + contact.email
                                }
                                .padding(vertical = 6.dp),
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
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = contact.name,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = contact.email,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = LucideIcons.CircleCheck,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (selectedEmails.isNotEmpty()) {
                        val gName = if (selectedEmails.size >= 2) groupName else ""
                        val enc = if (selectedEmails.size >= 2) isEncrypted else false
                        onCreate(selectedEmails.toList(), gName, enc)
                    }
                },
                enabled = selectedEmails.isNotEmpty()
            ) {
                Text(stringResource(R.string.create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )

    if (showAccountPicker) {
        AlertDialog(
            onDismissRequest = { showAccountPicker = false },
            title = { Text(stringResource(R.string.select_account)) },
            text = {
                Column {
                    accounts.forEach { account ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAccountSelected(account.id)
                                    showAccountPicker = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                LucideIcons.Mail,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(text = account.displayName, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = account.emailAddress,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAccountPicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewEmailDialog(
    accounts: List<com.mailchat.data.model.EmailAccount>,
    selectedAccountId: Long,
    onAccountSelected: (Long) -> Unit,
    contacts: List<com.mailchat.service.Contact>,
    recipient: String,
    onRecipientChange: (String) -> Unit,
    subject: String,
    onSubjectChange: (String) -> Unit,
    body: String,
    onBodyChange: (String) -> Unit,
    isGroupChat: Boolean,
    onGroupChatChange: (Boolean) -> Unit,
    groupName: String,
    onGroupNameChange: (String) -> Unit,
    isSending: Boolean,
    onDismiss: () -> Unit,
    onSend: () -> Unit
) {
    var showAccountPicker by remember { mutableStateOf(false) }
    val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_email)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (accounts.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { showAccountPicker = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedAccount?.emailAddress ?: "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "▼",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                } else if (selectedAccount != null) {
                    Text(
                        text = "${stringResource(R.string.from_label)}: ${selectedAccount.emailAddress}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                val recipientList = remember(recipient) {
                    recipient.split(",", ";").map { it.trim() }.filter { it.isNotBlank() }
                }
                if (recipientList.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        recipientList.forEach { email ->
                            val contactName = contacts.firstOrNull {
                                it.email.equals(email, ignoreCase = true)
                            }?.name
                            Row(
                                modifier = Modifier
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .clickable {
                                        onRecipientChange(
                                            recipientList.filter { it != email }.joinToString(", ")
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = contactName ?: email,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    LucideIcons.X,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                var inputText by remember { mutableStateOf("") }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text(stringResource(R.string.add_recipient)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    trailingIcon = {
                        if (inputText.isNotBlank()) {
                            IconButton(onClick = {
                                val addr = inputText.trim()
                                if (addr.contains("@") && addr !in recipientList) {
                                    onRecipientChange((recipientList + addr).joinToString(", "))
                                }
                                inputText = ""
                            }) {
                                Icon(LucideIcons.Plus, contentDescription = null)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.group_chat),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = isGroupChat, onCheckedChange = onGroupChatChange)
                }
                if (isGroupChat) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = onGroupNameChange,
                        label = { Text(stringResource(R.string.group_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = subject,
                    onValueChange = onSubjectChange,
                    label = { Text(stringResource(R.string.subject)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = body,
                    onValueChange = onBodyChange,
                    label = { Text(stringResource(R.string.compose_hint)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (contacts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.select_recipient),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    contacts.forEach { contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (contact.email !in recipientList) {
                                        onRecipientChange(
                                            (recipientList + contact.email).joinToString(", ")
                                        )
                                    }
                                }
                                .padding(vertical = 6.dp),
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
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = contact.name,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = contact.email,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSend, enabled = recipient.isNotBlank() && body.isNotBlank() && !isSending) {
                if (isSending) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(stringResource(R.string.send))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
    if (showAccountPicker) {
        AlertDialog(
            onDismissRequest = { showAccountPicker = false },
            title = { Text(stringResource(R.string.select_account)) },
            text = {
                Column {
                    accounts.forEach { account ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAccountSelected(account.id)
                                    showAccountPicker = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (account.id == selectedAccountId) LucideIcons.Check else LucideIcons.Mail,
                                contentDescription = null,
                                tint = if (account.id == selectedAccountId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = account.emailAddress,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
fun EmptyState(
    onAddAccount: () -> Unit,
    onImportConfig: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.welcome_title),
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.welcome_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp)
        )
        androidx.compose.material3.Button(
            onClick = onAddAccount,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 32.dp)
        ) {
            Text(stringResource(R.string.add_account))
        }
        androidx.compose.material3.OutlinedButton(
            onClick = onImportConfig,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        ) {
            Text(stringResource(R.string.backup_import))
        }
    }
}

/**
 * Comic-style "NEW" button for the top bar: white background, yellow star-shaped border
 * (12-point starburst) and bold red "NEW" text. Shown whenever unread emails exist; tapping
 * it smoothly scrolls the chat list to the newest unread chat.
 */
@Composable
private fun ComicNewButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(width = 62.dp, height = 34.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(width = 62.dp, height = 34.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val rx = size.width / 2f - 2f
            val ry = size.height / 2f - 2f
            val n = 12 // 12-point starburst
            val path = Path().apply {
                for (i in 0 until n * 2) {
                    val angle = Math.PI * i / n - Math.PI / 2
                    val r = if (i % 2 == 0) 1f else 0.74f
                    val x = cx + (r * cos(angle).toFloat()) * rx
                    val y = cy + (r * sin(angle).toFloat()) * ry
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            drawPath(path, Color.White)
            drawPath(path, Color(0xFFFFD500), style = Stroke(width = 6f))
        }
        Text(
            text = stringResource(R.string.new_button),
            color = Color(0xFFD32F2F),
            fontWeight = FontWeight.Black,
            fontSize = 12.sp
        )
    }
}

/**
 * Decodes the image at [path] downscaled so its longest side is at most [maxDim] pixels (via
 * [BitmapFactory.Options.inSampleSize]), so a full-resolution camera photo does not blow up memory
 * when it is sent to the on-device AI. Returns null when the file cannot be decoded.
 */
private fun decodeScaledBitmap(path: String, maxDim: Int): android.graphics.Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxSide > 0 && maxSide / sample > maxDim && sample < 32) sample *= 2
        val opts = BitmapFactory.Options().apply { if (sample > 1) inSampleSize = sample }
        BitmapFactory.decodeFile(path, opts)
    } catch (_: Exception) {
        null
    }
}

/** Same as [decodeScaledBitmap] but for a content [uri] (gallery pick). The stream is read twice
 *  (bounds pass + decode pass), matching the pattern used in DrawingScreen. */
private fun decodeScaledBitmapFromUri(
    context: Context,
    uri: Uri,
    maxDim: Int
): android.graphics.Bitmap? {
    return try {
        var outWidth = 0
        var outHeight = 0
        context.contentResolver.openInputStream(uri)?.use { input ->
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(input, null, bounds)
            outWidth = bounds.outWidth
            outHeight = bounds.outHeight
        }
        var sample = 1
        val maxSide = maxOf(outWidth, outHeight)
        while (maxSide > 0 && maxSide / sample > maxDim && sample < 32) sample *= 2
        context.contentResolver.openInputStream(uri)?.use { input ->
            val opts = BitmapFactory.Options().apply { if (sample > 1) inSampleSize = sample }
            BitmapFactory.decodeStream(input, null, opts)
        }
    } catch (_: Exception) {
        null
    }
}
