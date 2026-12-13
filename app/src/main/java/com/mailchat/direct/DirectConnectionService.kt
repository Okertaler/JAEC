package com.mailchat.direct

import android.content.Context
import com.mailchat.data.model.EmailAccount
import com.mailchat.network.SmtpService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * High-level service for managing direct connections in the chat context.
 * 
 * Handles:
 * - Connection requests and consent flow
 * - Integration with chat message sending
 * - Connection state management
 * - Timeout handling
 * - Email fallback for internet connections
 */
@Singleton
class DirectConnectionService @Inject constructor(
    private val connectionManager: DirectConnectionManager,
    private val signaling: DirectConnectionSignaling,
    private val smtpService: SmtpService
) {
    
    private val _pendingRequests = MutableStateFlow<Map<String, ConnectionRequest>>(emptyMap())
    val pendingRequests: StateFlow<Map<String, ConnectionRequest>> = _pendingRequests.asStateFlow()
    
    private val _activeConnections = MutableStateFlow<Map<String, ActiveConnection>>(emptyMap())
    val activeConnections: StateFlow<Map<String, ActiveConnection>> = _activeConnections.asStateFlow()
    
    data class ConnectionRequest(
        val connectionId: String,
        val fromEmail: String,
        val toEmail: String,
        val timestamp: Long,
        val host: String,
        val port: Int
    )
    
    data class ActiveConnection(
        val connectionId: String,
        val peerEmail: String,
        val establishedAt: Long,
        val lastActivityAt: Long
    )
    
    companion object {
        const val CONNECTION_TIMEOUT_MS = 15 * 60 * 1000L // 15 minutes
    }
    
    /**
     * Initiates a direct connection request to a peer.
     * Opens a server socket and sends connection info via email.
     * Returns the connection ID.
     */
    suspend fun requestConnection(
        context: Context,
        account: EmailAccount,
        peerEmail: String
    ): Result<String> {
        return try {
            // Check if encryption is enabled (required for direct connections)
            if (!isEncryptionEnabled(context, account)) {
                return Result.failure(Exception("Encryption must be enabled for direct connections"))
            }
            
            val connectionId = UUID.randomUUID().toString()
            
            // Open a server socket
            val port = connectionManager.openServerSocket(context, peerEmail)
            if (port == -1) {
                return Result.failure(Exception("Failed to open server socket"))
            }
            
            // Get local IP address
            val host = connectionManager.getLocalIpAddress()
            
            // Send connection info via email
            val result = signaling.sendConnectionInfo(
                context = context,
                account = account,
                to = peerEmail,
                connectionId = connectionId,
                host = host,
                port = port
            )
            
            result.map { connectionId }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Handles an incoming connection request.
     * Stores it as pending until the user accepts or rejects.
     */
    fun handleIncomingRequest(
        connectionId: String,
        fromEmail: String,
        toEmail: String,
        host: String,
        port: Int
    ) {
        val request = ConnectionRequest(
            connectionId = connectionId,
            fromEmail = fromEmail,
            toEmail = toEmail,
            timestamp = System.currentTimeMillis(),
            host = host,
            port = port
        )
        
        _pendingRequests.value = _pendingRequests.value + (connectionId to request)
    }
    
    /**
     * Accepts a connection request.
     * Connects to the peer's server socket.
     */
    fun acceptConnection(
        context: Context,
        connectionId: String
    ): Result<Unit> {
        return try {
            val request = _pendingRequests.value[connectionId]
                ?: return Result.failure(Exception("Connection request not found"))
            
            // Connect to the peer's server socket
            val connected = connectionManager.connectToPeer(
                context = context,
                peerEmail = request.fromEmail,
                host = request.host,
                port = request.port
            )
            
            if (!connected) {
                return Result.failure(Exception("Failed to connect to peer"))
            }
            
            // Remove from pending requests
            _pendingRequests.value = _pendingRequests.value - connectionId
            
            // Track as active connection
            val activeConnection = ActiveConnection(
                connectionId = connectionId,
                peerEmail = request.fromEmail,
                establishedAt = System.currentTimeMillis(),
                lastActivityAt = System.currentTimeMillis()
            )
            _activeConnections.value = _activeConnections.value + (connectionId to activeConnection)
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Rejects a connection request.
     */
    suspend fun rejectConnection(
        context: Context,
        account: EmailAccount,
        connectionId: String,
        reason: String? = null
    ): Result<Unit> {
        return try {
            val request = _pendingRequests.value[connectionId]
                ?: return Result.failure(Exception("Connection request not found"))
            
            // Send rejection via email
            signaling.sendReject(
                context = context,
                account = account,
                to = request.fromEmail,
                connectionId = connectionId,
                reason = reason
            )
            
            // Remove from pending requests
            _pendingRequests.value = _pendingRequests.value - connectionId
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Sends a message via direct connection.
     * Falls back to email if the connection is not available.
     */
    suspend fun sendMessage(
        context: Context,
        account: EmailAccount,
        peerEmail: String,
        message: String,
        emailFallback: suspend () -> Result<Unit>
    ): Result<Unit> {
        return try {
            // Try to send via direct connection
            if (connectionManager.isConnected(peerEmail)) {
                val sent = connectionManager.sendMessage(peerEmail, message)
                if (sent) {
                    // Update last activity
                    updateLastActivity(peerEmail)
                    return Result.success(Unit)
                }
            }
            
            // Fallback to email
            emailFallback()
        } catch (e: Exception) {
            // Fallback to email on error
            emailFallback()
        }
    }
    
    /**
     * Checks if a direct connection to a peer is available.
     */
    fun isConnectionAvailable(peerEmail: String): Boolean {
        return connectionManager.isConnected(peerEmail)
    }
    
    /**
     * Gets the connection state for a peer.
     */
    fun getConnectionState(peerEmail: String): DirectConnectionManager.ConnectionState {
        return connectionManager.getConnectionState(peerEmail)
    }
    
    /**
     * Cleans up timed-out connections.
     * Should be called periodically.
     */
    fun cleanupTimedOutConnections() {
        connectionManager.cleanupTimedOutConnections()
        
        val now = System.currentTimeMillis()
        val timedOut = _activeConnections.value.filter { 
            now - it.value.lastActivityAt > CONNECTION_TIMEOUT_MS 
        }
        
        timedOut.keys.forEach { connectionId ->
            val connection = _activeConnections.value[connectionId]
            if (connection != null) {
                connectionManager.closeConnection(connection.peerEmail)
            }
        }
        
        _activeConnections.value = _activeConnections.value.filterKeys { 
            now - (_activeConnections.value[it]?.lastActivityAt ?: 0) <= CONNECTION_TIMEOUT_MS 
        }
    }
    
    /**
     * Checks if encryption is enabled for the account.
     * Direct connections require encryption (OpenPGP identity must exist).
     */
    private fun isEncryptionEnabled(context: Context, account: EmailAccount): Boolean {
        // Check if OpenPGP identity exists (required for encryption)
        return com.mailchat.crypto.OpenPgpKeyService.hasIdentity(context)
    }
    
    private fun updateLastActivity(peerEmail: String) {
        val connection = _activeConnections.value.values.find { it.peerEmail == peerEmail }
        if (connection != null) {
            val updated = connection.copy(lastActivityAt = System.currentTimeMillis())
            _activeConnections.value = _activeConnections.value + (connection.connectionId to updated)
        }
    }
}