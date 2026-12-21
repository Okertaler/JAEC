package com.mailchat

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class MailchatApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var smtpService: com.mailchat.network.SmtpService

    @Inject
    lateinit var imapService: com.mailchat.network.ImapService

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        // Version + Build als erste Zeile in den App-Log schreiben (Einstellungen → App-Log),
        // damit sich Diagnosen eindeutig einem Build zuordnen lassen.
        val buildInfo = if (BuildConfig.DEBUG) "DEBUG-Build ${BuildConfig.BUILD_TAG}" else "Release"
        com.mailchat.ai.AppLogger.init(this, "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) $buildInfo")
        installCrashLogger()
        com.mailchat.service.SyncWorker.runImmediateSync(this)
        // Offline mode: track connectivity; when the connection comes back the outbox is
        // flushed (queued emails are sent) and a mail sync is triggered (NetworkMonitor).
        com.mailchat.util.OutboxManager.setServices(smtpService, imapService)
        com.mailchat.util.NetworkMonitor.init(this)
        // Flush emails queued while offline (e.g. the app was killed and restarted).
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            com.mailchat.util.OutboxManager.flush(this@MailchatApp)
        }
    }

    /**
     * Logs uncaught exceptions (crashes) to the app log file (Settings -> App log) so the next
     * crash can be diagnosed. Delegates to the default handler afterwards, so the normal crash
     * behaviour is unchanged.
     */
    private fun installCrashLogger() {
        val default = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sb = StringBuilder()
                sb.append("CRASH on thread ").append(thread.name).append(": ").append(throwable)
                for (element in throwable.stackTrace) {
                    sb.append("\n    at ").append(element)
                }
                var cause = throwable.cause
                var depth = 0
                while (cause != null && depth < 5) {
                    sb.append("\nCaused by: ").append(cause)
                    for (element in cause.stackTrace) {
                        sb.append("\n    at ").append(element)
                    }
                    cause = cause.cause
                    depth++
                }
                com.mailchat.ai.AppLogger.log(this, sb.toString())
            } catch (_: Throwable) {
                // Never crash while logging a crash.
            }
            if (default != null) {
                default.uncaughtException(thread, throwable)
            }
        }
    }
}
