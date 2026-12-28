package com.mailchat.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.mailchat.MainActivity
import com.mailchat.R
import com.mailchat.data.database.MailchatDatabase
import com.mailchat.data.model.EmailAccount
import com.mailchat.network.eas.EasService
import com.mailchat.util.InternalIntents
import com.mailchat.util.Secrets
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.Properties
import javax.mail.Folder
import javax.mail.Session
import javax.mail.Store
import com.sun.mail.imap.IMAPFolder

@AndroidEntryPoint
class ImapPushService : Service() {

    @Inject lateinit var syncEngine: SyncEngine
    @Inject lateinit var easService: EasService

    private var serviceScope: CoroutineScope? = null
    @Volatile private var running = false
    @Volatile private var isSyncing = false
    @Volatile private var foregroundStarted = false
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        try {
            startForeground(NOTIFICATION_ID, buildNotification(getString(R.string.push_active)))
            foregroundStarted = true
            com.mailchat.ai.AppLogger.log(this, "ImapPushService: created, foreground started")
        } catch (e: Exception) {
            // On Android 12+, starting a foreground service from the background can fail with
            // ForegroundServiceStartNotAllowedException ("time limit already exhausted"). Stop the
            // service gracefully instead of crashing the whole app.
            android.util.Log.e("MailchatPush", "startForeground failed: ${e.message} — stopping service")
            com.mailchat.ai.AppLogger.log(this, "ImapPushService: startForeground FAILED: ${e.message} — stopping (SyncWorker fallback active)")
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!foregroundStarted) {
            // The foreground service could not be started (background start restriction).
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        serviceScope?.cancel()
        serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        startIdleLoops()
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        serviceScope?.cancel()
        serviceScope = null
        releaseWakeLock()
        super.onDestroy()
    }

    /**
     * Hold a partial wake lock for the duration of a single sync (with a safety timeout), so the
     * CPU doesn't sleep in the middle of a fetch. It is NOT held continuously: between syncs the
     * CPU can go to deep sleep, and the open IMAP IDLE connection still wakes it when mail
     * arrives (incoming network data is a hardware wake source). Holding this lock 24/7 was the
     * main cause of the high battery drain.
     */
    private fun acquireWakeLock() {
        if (wakeLock != null) return
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Mailchat:ImapPush")
            wl.acquire(WAKE_LOCK_TIMEOUT_MS)
            wakeLock = wl
            com.mailchat.ai.AppLogger.log(this, "IMAP Push: wake lock acquired (sync)")
        } catch (e: Exception) {
            com.mailchat.ai.AppLogger.log(this, "IMAP Push: failed to acquire wake lock: ${e.message}")
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
        } catch (_: Exception) {
        }
        wakeLock = null
    }

    private fun startIdleLoops() {
        val scope = serviceScope ?: return
        scope.launch {
            val accounts = try {
                val db = MailchatDatabase.getInstance(this@ImapPushService)
                db.accountDao().getAllAccounts().first()
            } catch (e: Exception) {
                emptyList()
            }
            accounts.forEach { account ->
                scope.launch {
                    if (account.isEas()) easPingLoop(account) else idleLoop(account)
                }
            }
        }
        // Fallback: poll periodically in case IDLE misses mail (stale connection, server not
        // sending EXISTS updates). This guarantees mail is picked up even when the IDLE loop is
        // not detecting it, so emails load in every screen (chat, settings) and in the background.
        // The FIRST sync runs immediately on start (not after waiting for the first interval
        // tick): the IDLE loop only reacts to NEW mail and never fetches messages that already
        // arrived while the service was stopped. Without this immediate catch-up, mail that came
        // in overnight (app killed / phone off) would stay un-fetched — and therefore un-summarized
        // and un-classified (no phishing warning) — until the first periodic tick.
        // The fallback poll interval is user-configurable (Settings -> Mail -> Automatic sync) so
        // battery/data-usage trade-offs can be tested directly. 0 disables the periodic fallback
        // poll entirely (mail then relies solely on the IDLE push channel). The value is read once
        // per loop iteration so a change takes effect on the next tick without restarting the
        // service. The immediate catch-up above always runs once regardless of the setting, so mail
        // that arrived while the service was stopped is still fetched.
        scope.launch {
            // Immediate catch-up: fetch mail that arrived while the service was stopped (the IDLE
            // loop only reacts to NEW mail and never fetches messages that already arrived).
            triggerSync()
            while (running) {
                val intervalMinutes = com.mailchat.util.SettingsUtils.getImapFallbackIntervalMinutes(this@ImapPushService)
                if (intervalMinutes <= 0) {
                    // Fallback polling disabled: wait and re-check the setting periodically so the
                    // user can re-enable it without restarting the service.
                    delay(FALLBACK_SETTING_RECHECK_MS)
                    continue
                }
                delay(intervalMinutes * 60 * 1000L)
                triggerSync()
            }
        }
    }

    /** EAS direct push: a long-lived Ping request wakes JAEC when the server reports changes. */
    private suspend fun easPingLoop(account: EmailAccount) {
        var retryDelay = 5000L
        while (running) {
            try {
                val password = Secrets.getSecret(this@ImapPushService, Secrets.accountPasswordKey(account.id))
                    ?: account.passwordEncrypted
                if (password.isBlank()) {
                    delay(60000)
                    continue
                }
                val client = easService.createClient(account, password)
                val folders = client.listFolders()
                val inbox = folders.firstOrNull { it.type == 2 }
                    ?: folders.firstOrNull { it.name.equals("Inbox", ignoreCase = true) }
                if (inbox == null) {
                    com.mailchat.ai.AppLogger.log(this@ImapPushService, "EAS Push: Inbox not found for ${account.emailAddress}")
                    delay(retryDelay)
                    continue
                }
                com.mailchat.ai.AppLogger.log(this@ImapPushService, "EAS Push: connected ${account.emailAddress}")
                var fastPingStreak = 0
                while (running) {
                    val started = System.currentTimeMillis()
                    val result = client.ping(listOf(inbox.id), heartbeatSeconds = 60, timeoutMs = 90_000)
                    val elapsed = System.currentTimeMillis() - started
                    if (result.changedFolderIds.isNotEmpty()) triggerSync()
                    if (elapsed < 5000L) {
                        fastPingStreak++
                        val backoff = (5000L * (1L shl (fastPingStreak - 1).coerceAtMost(6)))
                            .coerceAtMost(300_000L)
                        delay(backoff)
                    } else {
                        fastPingStreak = 0
                        delay(1000L)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!running) return
                com.mailchat.ai.AppLogger.log(
                    this@ImapPushService,
                    "EAS Push error for ${account.emailAddress}: ${e.message}; retry in ${retryDelay}ms"
                )
                delay(retryDelay)
                retryDelay = (retryDelay * 2).coerceAtMost(300_000L)
            }
        }
    }

    private suspend fun idleLoop(account: EmailAccount) {
        var retryDelay = 5000L
        while (running) {
            try {
                val password = Secrets.getSecret(this@ImapPushService, Secrets.accountPasswordKey(account.id))
                    ?: account.passwordEncrypted
                if (password.isBlank()) {
                    delay(60000)
                    continue
                }
                val props = Properties().apply {
                    put("mail.store.protocol", "imaps")
                    put("mail.imaps.ssl.enable", "true")
                    put("mail.imaps.connectiontimeout", "15000")
                    put("mail.imaps.timeout", "3600000")
                    put("mail.imaps.writetimeout", "30000")
                    put("mail.imaps.idle", "true")
                }
                val session = Session.getInstance(props)
                val store: Store = session.getStore("imaps")
                store.connect(account.imapHost, account.imapPort, account.username, password)
                com.mailchat.ai.AppLogger.log(this@ImapPushService, "IMAP Push: connected ${account.emailAddress}")

                val folder = store.getFolder("INBOX")
                folder.open(Folder.READ_ONLY)
                val imapFolder = folder as? IMAPFolder

                if (imapFolder != null) {
                    // Track how long each IDLE session lasted. A healthy IDLE blocks for minutes
                    // (server timeout is typically ~29 min). If the server ends IDLE almost
                    // immediately (IDLE not really supported, a proxy/gateway in between, or a
                    // flaky connection), reconnecting right away would turn this into a
                    // reconnect+sync storm (~1x/second) — a major CPU/battery drain. In that case
                    // back off exponentially instead; the periodic fallback poll still picks up
                    // mail in the meantime, and a healthy long IDLE resets the backoff.
                    var fastIdleStreak = 0
                    while (running) {
                        val idleStart = System.currentTimeMillis()
                        imapFolder.idle()
                        val idleMs = System.currentTimeMillis() - idleStart
                        com.mailchat.ai.AppLogger.log(this@ImapPushService, "IMAP Push: idle ended for ${account.emailAddress} after ${idleMs / 1000}s, triggering sync")
                        triggerSync()
                        if (idleMs < MIN_HEALTHY_IDLE_MS) {
                            fastIdleStreak++
                            val backoff = (IDLE_FAST_BACKOFF_BASE_MS * (1L shl (fastIdleStreak - 1).coerceAtMost(6)))
                                .coerceAtMost(IDLE_FAST_BACKOFF_MAX_MS)
                            com.mailchat.ai.AppLogger.log(this@ImapPushService, "IMAP Push: IDLE ended too fast (${idleMs}ms) for ${account.emailAddress} — backing off ${backoff / 1000}s")
                            delay(backoff)
                        } else {
                            fastIdleStreak = 0
                            delay(1000)
                        }
                    }
                }

                try { folder.close() } catch (_: Exception) {}
                try { store.close() } catch (_: Exception) {}
                if (imapFolder == null) {
                    // The folder is not an IMAPFolder (should not happen with imaps): reconnecting
                    // immediately would spin in a tight loop. Wait before retrying.
                    com.mailchat.ai.AppLogger.log(this@ImapPushService, "IMAP Push: folder for ${account.emailAddress} is not an IMAPFolder — retrying in ${retryDelay}ms")
                    delay(retryDelay)
                    retryDelay = (retryDelay * 2).coerceAtMost(300000L)
                    continue
                }
                retryDelay = 5000L
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!running) return
                com.mailchat.ai.AppLogger.log(this@ImapPushService, "IMAP Push error for ${account.emailAddress}: ${e.message}; retry in ${retryDelay}ms")
                delay(retryDelay)
                retryDelay = (retryDelay * 2).coerceAtMost(300000L)
            }
        }
    }

    /**
     * Run the sync directly in this (foreground) service instead of via WorkManager. WorkManager
     * jobs are not reliably executed in the background (Doze / battery optimizations can defer
     * them), which is why mail was only picked up on the overview page (whose sync runs in the
     * foreground). The service holds a wake lock, so the sync runs reliably regardless of which
     * screen is visible or whether the app is in the background.
     */
    private fun triggerSync() {
        if (isSyncing) return
        if (!::syncEngine.isInitialized) return
        val scope = serviceScope ?: return
        isSyncing = true
        // Hold a wake lock only while the sync runs (released in the finally block), so the CPU
        // doesn't sleep mid-fetch. Between syncs the CPU can sleep (see acquireWakeLock).
        acquireWakeLock()
        scope.launch {
            try {
                com.mailchat.ai.AppLogger.log(this@ImapPushService, "IMAP Push: running direct sync")
                // Offline mode: flush the persistent outbox (emails queued while offline) on every
                // sync tick. This is the reliable trigger that sends queued emails as soon as the
                // connection is back — even when no offline->online transition fired (e.g. the WiFi
                // stayed connected while the internet was down, so isOnline never went false and
                // NetworkMonitor.onBackOnline never ran). The flush is a no-op when offline or when
                // the outbox is empty; items that fail stay queued for the next tick.
                com.mailchat.util.OutboxManager.flush(this@ImapPushService)
                val result = syncEngine.syncAll()
                if (result.errorDetails.isNotEmpty()) {
                    com.mailchat.ai.AppLogger.log(
                        this@ImapPushService,
                        "IMAP Push: sync errors: ${result.errorDetails.joinToString("; ").take(200)}"
                    )
                }
            } catch (e: Exception) {
                com.mailchat.ai.AppLogger.log(this@ImapPushService, "IMAP Push: direct sync failed: ${e.message}")
            } finally {
                releaseWakeLock()
                isSyncing = false
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.push_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.push_channel_desc)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val intent = InternalIntents.protect(
            this,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        )
        val pi = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, ImapPushService::class.java).apply { action = ACTION_STOP }
        val stopPi = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .addAction(0, getString(R.string.push_stop), stopPi)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "imap_push"
        private const val NOTIFICATION_ID = 2001
        const val ACTION_STOP = "com.mailchat.service.IMAP_PUSH_STOP"
        // The fallback poll interval (in case IDLE misses incoming mail) is user-configurable via
        // SettingsUtils.getImapFallbackIntervalMinutes (Settings -> Mail -> Automatic sync). The
        // default (3 minutes) lives in SettingsUtils.DEFAULT_IMAP_FALLBACK_INTERVAL_MINUTES. Every
        // tick opens a fresh IMAP-TLS connection per account, so shorter intervals mean fresher mail
        // for push-weak providers but more battery/data usage.
        /** How long the fallback loop waits before re-reading the (possibly disabled/changed)
         *  interval setting when polling is currently off, so a re-enable takes effect promptly. */
        private const val FALLBACK_SETTING_RECHECK_MS = 60 * 1000L
        /** Safety timeout for the sync wake lock (released early when the sync completes). */
        private const val WAKE_LOCK_TIMEOUT_MS = 10 * 60 * 1000L
        /** An IDLE session lasting at least this long counts as healthy (server timeout is
         *  typically ~29 min). Shorter sessions trigger the fast-IDLE backoff below. */
        private const val MIN_HEALTHY_IDLE_MS = 60 * 1000L
        /** Base/maximum backoff when IDLE ends too fast (5s doubling up to 5 min). */
        private const val IDLE_FAST_BACKOFF_BASE_MS = 5 * 1000L
        private const val IDLE_FAST_BACKOFF_MAX_MS = 5 * 60 * 1000L

        fun start(context: android.content.Context) {
            val intent = Intent(context, ImapPushService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        /** Startet den Push-Loop nur, wenn die Funktion aktiviert ist. Fehler (z. B. die
         *  Background-Start-Beschränkung auf Android 12+) werden geloggt, nicht verschluckt —
         *  der SyncWorker ist in dem Fall der Fallback. */
        fun startIfEnabled(context: android.content.Context) {
            if (!com.mailchat.util.SettingsUtils.isImapPushEnabled(context)) {
                com.mailchat.ai.AppLogger.log(context, "ImapPushService: push disabled in settings — not starting")
                return
            }
            try {
                start(context)
                com.mailchat.ai.AppLogger.log(context, "ImapPushService: start requested")
            } catch (e: Exception) {
                com.mailchat.ai.AppLogger.log(context, "ImapPushService: start FAILED: ${e.message} (SyncWorker fallback active)")
            }
        }

        fun stop(context: android.content.Context) {
            val intent = Intent(context, ImapPushService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }

        /** Whether the app is exempt from battery optimizations (Doze). */
        fun isIgnoringBatteryOptimizations(context: android.content.Context): Boolean {
            return try {
                val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                pm.isIgnoringBatteryOptimizations(context.packageName)
            } catch (e: Exception) {
                false
            }
        }

        /**
         * Open the system dialog that lets the user exempt the app from battery optimizations.
         * Falls back to the app's details settings if the direct intent is unavailable.
         */
        fun requestIgnoreBatteryOptimizations(context: android.content.Context) {
            val pkg = context.packageName
            try {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:$pkg"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            } catch (e: Exception) {
                try {
                    val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.parse("package:$pkg"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(fallback)
                } catch (_: Exception) {
                }
            }
        }
    }
}
