package com.mailchat

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mailchat.data.repository.ChatRepository
import com.mailchat.data.repository.MessageRepository
import com.mailchat.network.SmtpService
import com.mailchat.ui.navigation.ComposeDataStore
import com.mailchat.ui.navigation.MailchatNavHost
import com.mailchat.ui.navigation.PendingCompose
import com.mailchat.ui.navigation.ShareData
import com.mailchat.ui.theme.MailchatTheme
import com.mailchat.util.InternalIntents
import com.mailchat.util.LanguageUtils
import com.mailchat.util.MailtoParser
import com.mailchat.util.NotificationHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var smtpService: SmtpService
    @Inject lateinit var chatRepository: ChatRepository
    @Inject lateinit var messageRepository: MessageRepository
    @Inject lateinit var contactService: com.mailchat.service.ContactService
    @Inject lateinit var draftDao: com.mailchat.data.dao.DraftDao
    private val pendingChatId = mutableStateOf<Long?>(null)
    private val pendingShare = mutableStateOf<com.mailchat.ui.navigation.ShareData?>(null)
    private val pendingSettings = mutableStateOf(false)
    /**
     * True while the app is unlocked (security feature "device lock for the app").
     * Reset in [onStop] so the device lock is asked again whenever the app is opened
     * from the background. Observable so the UI can hide the app content (and show the
     * neutral splash screen) while the app is locked.
     */
    private val appUnlocked = mutableStateOf(false)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageUtils.applyLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Security feature "block screenshots": no screenshots, no screen recording and no
        // app preview in the recent-apps list. This blocks other apps and AI systems from
        // reading the screen content.
        if (com.mailchat.util.SettingsUtils.isBlockScreenshotsEnabled(this)) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
        // Enable edge-to-edge so the status bar is transparent and its icon
        // appearance adapts to the theme. This fixes Samsung devices where the
        // fixed theme status-bar color was being overridden.
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        smtpService.setContext(applicationContext)
        NotificationHelper.createChannel(this)
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }
        val trustedIntent = InternalIntents.isTrusted(this, intent)
        if (trustedIntent) {
            handleChatShortcut(intent)
            intent?.getLongExtra("message_id", -1L)?.let {
                if (it > 0) com.mailchat.ui.navigation.PendingMessageStore.messageId = it
            }
            // Three-dot menu in the home-screen widget: open the settings on the widget section.
            if (intent?.getBooleanExtra("open_widget_settings", false) == true) {
                com.mailchat.ui.navigation.PendingSettingsStore.openWidgetSection = true
                pendingSettings.value = true
            }
        }
        handleShareIntent(intent, trustedIntent)
        handleMailtoIntent(intent)
        com.mailchat.service.ImapPushService.startIfEnabled(applicationContext)
        // Refresh the home-screen widget on app launch so its PendingIntents and data are always
        // up to date (e.g. after an app update). Safe: does nothing if no widget is placed.
        com.mailchat.widget.MailWidgetProvider.refreshAll(applicationContext)
        // Publish dynamic shortcuts so JAEC appears in the share sheet's direct-share row
        // (the favorites row at the top, like WhatsApp's recent chats).
        lifecycleScope.launch {
            com.mailchat.util.ShortcutHelper.refreshShortcuts(applicationContext, chatRepository, contactService)
        }
        var showSplash by mutableStateOf(true)
        setContent {
            MailchatTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // While the app is locked (device lock for the app), keep showing the
                    // neutral splash screen so the app content (chats) is not visible
                    // behind the unlock prompt.
                    val locked = com.mailchat.util.SettingsUtils.isLockAppEnabled(this) && !appUnlocked.value
                    if (showSplash || locked) {
                        val splashScale = remember { mutableStateOf(0.3f) }
                        LaunchedEffect(Unit) {
                            val start = System.currentTimeMillis()
                            while (System.currentTimeMillis() - start < 1000) {
                                val progress = ((System.currentTimeMillis() - start).toFloat() / 1000f).coerceIn(0f, 1f)
                                splashScale.value = 0.3f + (2.7f) * progress
                                kotlinx.coroutines.delay(16)
                            }
                            showSplash = false
                        }
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(160.dp)
                                    .scale(splashScale.value),
                                contentScale = ContentScale.Fit
                            )
                        }
                    } else {
                        MailchatNavHost(
                            pendingChatId = pendingChatId,
                            pendingShare = pendingShare,
                            pendingSettings = pendingSettings
                        )
                    }
                }
            }
        }
    }

    /** Opens external mailto links in JAEC's compose flow with validated fields. */
    private fun handleMailtoIntent(intent: Intent?) {
        if (intent == null ||
            (intent.action != Intent.ACTION_VIEW && intent.action != Intent.ACTION_SENDTO)
        ) return

        MailtoParser.parse(intent.data?.toString())?.let { parsed ->
            pendingShare.value = ShareData(
                uri = null,
                text = parsed.body,
                mimeType = null,
                recipient = parsed.recipient,
                subject = parsed.subject
            )
            return
        }

        // Some launchers put the fields in extras instead of the mailto URI.
        val recipients = intent.getStringArrayExtra(Intent.EXTRA_EMAIL)?.joinToString(",").orEmpty()
        val recipient = if (recipients.isBlank()) {
            ""
        } else {
            MailtoParser.parse("mailto:$recipients")?.recipient ?: return
        }
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
        if (subject.contains('\r') || subject.contains('\n') || subject.length > 500) return
        val body = normalizeSharedText(intent.getStringExtra(Intent.EXTRA_TEXT)).orEmpty()
        if (recipient.isNotBlank() || subject.isNotBlank() || body.isNotBlank()) {
            pendingShare.value = ShareData(
                uri = null,
                text = body,
                mimeType = null,
                recipient = recipient,
                subject = subject
            )
        }
    }

    private fun handleShareIntent(intent: Intent?, trustedIntent: Boolean) {
        if (intent == null) return
        // Only an app-internal direct-share shortcut may write text into an existing chat.
        // External ACTION_SEND intents always use the empty compose flow below.
        val shortcutId = intent.getStringExtra("android.intent.extra.shortcut.ID")
        if (trustedIntent && shortcutId != null && shortcutId.startsWith("chat_")) {
            val chatId = shortcutId.removePrefix("chat_").toLongOrNull()
            val text = normalizeSharedText(intent.getStringExtra(Intent.EXTRA_TEXT))
            if (chatId != null && chatId > 0 && !text.isNullOrBlank()) {
                lifecycleScope.launch {
                    draftDao.saveDraft(com.mailchat.data.model.Draft(chatId = chatId, body = text))
                    pendingChatId.value = chatId
                }
                return
            }
        }
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                    .takeIf(::isShareUriAllowed)
                val text = normalizeSharedText(intent.getStringExtra(Intent.EXTRA_TEXT))
                val mimeType = intent.type
                if (uri != null || !text.isNullOrBlank()) {
                    pendingShare.value = com.mailchat.ui.navigation.ShareData(uri, text, mimeType)
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                @Suppress("DEPRECATION")
                val uris = (intent.getParcelableArrayExtra(Intent.EXTRA_STREAM) as? Array<Uri>)
                    ?.filter(::isShareUriAllowed)
                val text = normalizeSharedText(intent.getStringExtra(Intent.EXTRA_TEXT))
                val mimeType = intent.type
                if (!uris.isNullOrEmpty() || !text.isNullOrBlank()) {
                    pendingShare.value = com.mailchat.ui.navigation.ShareData(
                        uri = uris?.firstOrNull(),
                        text = text,
                        mimeType = mimeType
                    )
                }
            }
        }
        // Compose shortcuts are internal navigation, not a reason to trust other extras.
        if (trustedIntent && intent.getBooleanExtra("shortcut_compose", false)) {
            val uri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                .takeIf(::isShareUriAllowed)
            val text = normalizeSharedText(intent.getStringExtra(Intent.EXTRA_TEXT))
            pendingShare.value = com.mailchat.ui.navigation.ShareData(uri, text, intent.type)
        }
    }

    private fun normalizeSharedText(text: String?): String? {
        val value = text ?: return null
        // Bound external input before it is persisted as a draft or placed in the composer.
        return value.takeIf { it.length <= 1_000_000 }
    }

    private fun isShareUriAllowed(uri: Uri?): Boolean {
        if (uri == null || uri.scheme?.equals("content", ignoreCase = true) != true) return false
        val name = uri.lastPathSegment ?: return true
        return name.isNotBlank() && name != "." && name != ".." &&
            !name.contains('/') && !name.contains('\\') && name.none { it.isISOControl() }
    }

    /**
     * Handles a chat shortcut tap (from the launcher long-press menu or the share sheet's
     * direct-share row). Opens the chat; when the shortcut was tapped from the share sheet,
     * the shared text is pre-filled into the chat's compose field (saved as a draft first so
     * the chat opens with it ready).
     */
    private fun handleChatShortcut(intent: Intent?) {
        if (intent == null || !InternalIntents.isTrusted(this, intent)) return
        val chatId = intent.getLongExtra("chat_id", -1L)
        if (chatId <= 0) return
        val text = normalizeSharedText(intent.getStringExtra(Intent.EXTRA_TEXT))
        if (!text.isNullOrBlank()) {
            // Save the shared text as a draft, then open the chat (the chat loads the draft
            // into its compose field when it opens).
            lifecycleScope.launch {
                draftDao.saveDraft(com.mailchat.data.model.Draft(chatId = chatId, body = text))
                pendingChatId.value = chatId
            }
        } else {
            pendingChatId.value = chatId
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val trustedIntent = InternalIntents.isTrusted(this, intent)
        if (trustedIntent) {
            handleChatShortcut(intent)
            val messageId = intent.getLongExtra("message_id", -1L)
            if (messageId > 0) com.mailchat.ui.navigation.PendingMessageStore.messageId = messageId
            if (intent.getBooleanExtra("open_widget_settings", false)) {
                com.mailchat.ui.navigation.PendingSettingsStore.openWidgetSection = true
                pendingSettings.value = true
            }
        }
        handleShareIntent(intent, trustedIntent)
        handleMailtoIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        // Security feature "device lock for the app": ask for the device lock (PIN, pattern,
        // biometrics) when the app is opened. A cancelled lock closes the app.
        if (com.mailchat.util.SettingsUtils.isLockAppEnabled(this) && !appUnlocked.value) {
            com.mailchat.util.DeviceLock.showLockPrompt(
                this,
                getString(R.string.lock_prompt_title),
                getString(R.string.lock_prompt_app_desc),
                onSuccess = { appUnlocked.value = true },
                onCancel = { finish() }
            )
        }
        // Clean up stale email notifications whenever the app comes to the foreground:
        // dismiss the notification of any chat that no longer has unread emails, and update
        // (or dismiss) the "N new emails" summary so it always reflects the current state.
        // This guarantees a notification goes away as soon as its email has been read in the
        // app, no matter how the user got here.
        lifecycleScope.launch {
            try {
                // Dismiss the notification of every chat that no longer has unread emails
                // (based on the actual unread messages, not the denormalized counter).
                val unreadChatIds = messageRepository.getChatIdsWithUnreadMessages().toSet()
                val chats = chatRepository.getAllChats().first()
                for (chat in chats) {
                    if (chat.id !in unreadChatIds) {
                        NotificationHelper.cancelChatNotification(applicationContext, chat.id)
                    }
                }
                if (NotificationHelper.isSummaryActive(applicationContext)) {
                    val unreadCount = messageRepository.getTotalUnreadCount()
                    val unreadMessages = messageRepository.getUnreadMessages(5)
                    val emails = unreadMessages.map { msg ->
                        NotificationHelper.NewEmailInfo(
                            chatId = msg.chatId,
                            sender = msg.from,
                            subject = msg.subject,
                            preview = com.mailchat.util.EmailStatusText.preview(applicationContext, msg),
                            timestamp = msg.timestamp
                        )
                    }
                    NotificationHelper.updateSummaryNotification(applicationContext, unreadCount, emails)
                }
            } catch (e: Exception) {
                android.util.Log.w("Mailchat", "Notification cleanup failed", e)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // The app went to the background: re-lock it so the device lock is asked again
        // the next time the app is opened.
        appUnlocked.value = false
    }
}
