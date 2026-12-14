package com.mailchat.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Tracks whether the device currently has an internet connection.
 *
 * Initialized once from [com.mailchat.MailchatApp]. When the connection comes back
 * (offline -> online transition), the outbox is flushed (queued emails are sent) and an
 * immediate mail sync is triggered — so "everything syncs as soon as you are back online".
 */
object NetworkMonitor {

    private val _isOnline = MutableStateFlow(true)
    /** True when the device has an internet connection (optimistic until the first callback). */
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private var initialized = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val appContext = context.applicationContext
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return
        _isOnline.value = isCurrentlyOnline(cm)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val wasOffline = !_isOnline.value
                _isOnline.value = true
                if (wasOffline) onBackOnline(appContext)
            }

            override fun onLost(network: Network) {
                // Only mark offline when no other network took over (e.g. wifi -> mobile).
                if (isCurrentlyOnline(cm)) return
                _isOnline.value = false
            }

            override fun onUnavailable() {
                _isOnline.value = false
            }
        }
        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
            // Registration failed (should not happen): stay optimistic-online.
        }
    }

    private fun isCurrentlyOnline(cm: ConnectivityManager): Boolean = try {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: Exception) {
        false
    }

    /** Offline -> online: send the queued emails and pull new mail. */
    private fun onBackOnline(context: Context) {
        scope.launch {
            OutboxManager.flush(context)
            com.mailchat.service.SyncWorker.runImmediateSync(context)
        }
    }
}