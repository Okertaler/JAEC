package com.mailchat.direct

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.*
import java.net.*
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages direct P2P connections between devices using TCP sockets.
 * 
 * This is a simpler alternative to WebRTC that works for:
 * - Devices on the same network (LAN)
 * - Devices with port forwarding or UPnP
 * 
 * For devices behind NAT without port forwarding, email fallback is used.
 * 
 * Connection lifecycle:
 * 1. Sender opens a temporary server socket
 * 2. Sender sends connection info (IP:port) via email
 * 3. Receiver connects to the sender's socket
 * 4. Messages are exchanged via the socket
 * 5. Connection auto-closes after 15 minutes of inactivity
 */
@Singleton
class DirectConnectionManager @Inject constructor() {
    
    private val serverSockets = ConcurrentHashMap<String, ServerSocket>()
    private val clientSockets = ConcurrentHashMap<String, Socket>()
    private val connectionTimestamps = ConcurrentHashMap<String, Long>()
    private val connectionPorts = ConcurrentHashMap<String, Int>()
    
    private val _connectionState = MutableStateFlow<Map<String, ConnectionState>>(emptyMap())
    val connectionState: StateFlow<Map<String, ConnectionState>> = _connectionState.asStateFlow()
    
    private val _incomingMessages = MutableStateFlow<Map<String, String>>(emptyMap())
    val incomingMessages: StateFlow<Map<String, String>> = _incomingMessages.asStateFlow()
    
    enum class ConnectionState {
        DISCONNECTED,
        CONNECTING,
        CONNECTED,
        ERROR
    }
    
    companion object {
        const val CONNECTION_TIMEOUT_MS = 15 * 60 * 1000L // 15 minutes
        const val SIGNALING_HEADER = "X-MailChat-DirectConnect"
        const val DEFAULT_PORT = 0 // 0 = auto-assign
    }
    
    /**
     * Opens a server socket for incoming connections.
     * Returns the port number the server is listening on.
     */
    fun openServerSocket(context: Context, peerEmail: String, port: Int = DEFAULT_PORT): Int {
        try {
            // Close existing server socket if any
            serverSockets[peerEmail]?.close()
            
            val serverSocket = ServerSocket(port)
            serverSockets[peerEmail] = serverSocket
            connectionPorts[peerEmail] = serverSocket.localPort
            
            updateConnectionState(peerEmail, ConnectionState.CONNECTING)
            
            // Start accepting connections in a background thread
            Thread {
                acceptConnections(context, peerEmail, serverSocket)
            }.start()
            
            return serverSocket.localPort
        } catch (e: Exception) {
            updateConnectionState(peerEmail, ConnectionState.ERROR)
            return -1
        }
    }
    
    /**
     * Accepts incoming connections from a peer.
     */
    private fun acceptConnections(context: Context, peerEmail: String, serverSocket: ServerSocket) {
        try {
            while (!serverSocket.isClosed) {
                val socket = serverSocket.accept()
                
                // Close existing client socket if any
                clientSockets[peerEmail]?.close()
                
                clientSockets[peerEmail] = socket
                connectionTimestamps[peerEmail] = System.currentTimeMillis()
                updateConnectionState(peerEmail, ConnectionState.CONNECTED)
                
                // Start reading messages in a background thread
                Thread {
                    readMessages(context, peerEmail, socket)
                }.start()
            }
        } catch (e: Exception) {
            if (!serverSocket.isClosed) {
                updateConnectionState(peerEmail, ConnectionState.ERROR)
            }
        }
    }
    
    /**
     * Reads messages from a connected socket.
     */
    private fun readMessages(context: Context, peerEmail: String, socket: Socket) {
        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
            
            while (!socket.isClosed && _connectionState.value[peerEmail] == ConnectionState.CONNECTED) {
                val line = reader.readLine() ?: break
                
                // Store the incoming message
                _incomingMessages.value = _incomingMessages.value + (peerEmail to line)
                
                // Update last activity
                connectionTimestamps[peerEmail] = System.currentTimeMillis()
            }
        } catch (e: Exception) {
            if (!socket.isClosed) {
                updateConnectionState(peerEmail, ConnectionState.DISCONNECTED)
            }
        }
    }
    
    /**
     * Connects to a peer's server socket.
     */
    fun connectToPeer(context: Context, peerEmail: String, host: String, port: Int): Boolean {
        return try {
            // Close existing connection if any
            clientSockets[peerEmail]?.close()
            
            val socket = Socket(host, port)
            clientSockets[peerEmail] = socket
            connectionTimestamps[peerEmail] = System.currentTimeMillis()
            updateConnectionState(peerEmail, ConnectionState.CONNECTED)
            
            // Start reading messages in a background thread
            Thread {
                readMessages(context, peerEmail, socket)
            }.start()
            
            true
        } catch (e: Exception) {
            updateConnectionState(peerEmail, ConnectionState.ERROR)
            false
        }
    }
    
    /**
     * Sends a message to a peer via the connected socket.
     * Returns true if the message was sent successfully.
     */
    fun sendMessage(peerEmail: String, message: String): Boolean {
        val socket = clientSockets[peerEmail] ?: return false
        
        if (_connectionState.value[peerEmail] != ConnectionState.CONNECTED) {
            return false
        }
        
        return try {
            val writer = PrintWriter(
                OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8),
                true
            )
            writer.println(message)
            writer.flush()
            
            // Update last activity
            connectionTimestamps[peerEmail] = System.currentTimeMillis()
            
            true
        } catch (e: Exception) {
            updateConnectionState(peerEmail, ConnectionState.ERROR)
            false
        }
    }
    
    /**
     * Checks if a direct connection to a peer is established.
     */
    fun isConnected(peerEmail: String): Boolean {
        return _connectionState.value[peerEmail] == ConnectionState.CONNECTED
    }
    
    /**
     * Gets the current connection state for a peer.
     */
    fun getConnectionState(peerEmail: String): ConnectionState {
        return _connectionState.value[peerEmail] ?: ConnectionState.DISCONNECTED
    }
    
    /**
     * Gets the port number the server socket is listening on.
     */
    fun getServerPort(peerEmail: String): Int {
        return connectionPorts[peerEmail] ?: -1
    }
    
    /**
     * Closes the connection to a peer.
     */
    fun closeConnection(peerEmail: String) {
        clientSockets[peerEmail]?.close()
        clientSockets.remove(peerEmail)
        
        serverSockets[peerEmail]?.close()
        serverSockets.remove(peerEmail)
        
        connectionTimestamps.remove(peerEmail)
        connectionPorts.remove(peerEmail)
        updateConnectionState(peerEmail, ConnectionState.DISCONNECTED)
    }
    
    /**
     * Checks for timed-out connections and closes them.
     * Should be called periodically.
     */
    fun cleanupTimedOutConnections() {
        val now = System.currentTimeMillis()
        val timedOut = connectionTimestamps.filter { now - it.value > CONNECTION_TIMEOUT_MS }
        
        timedOut.keys.forEach { peerEmail ->
            closeConnection(peerEmail)
        }
    }
    
    /**
     * Consumes an incoming message from a peer (removes it from the map).
     */
    fun consumeIncomingMessage(peerEmail: String): String? {
        val message = _incomingMessages.value[peerEmail]
        if (message != null) {
            _incomingMessages.value = _incomingMessages.value - peerEmail
        }
        return message
    }
    
    /**
     * Gets the local IP address of the device.
     */
    fun getLocalIpAddress(): String {
        try {
            val networkInterface = NetworkInterface.getByInetAddress(InetAddress.getLocalHost())
            val interfaceAddresses = networkInterface.inetAddresses
            for (addr in interfaceAddresses) {
                if (!addr.isLoopbackAddress && addr is Inet4Address) {
                    return addr.hostAddress ?: "127.0.0.1"
                }
            }
        } catch (e: Exception) {
            // Ignore
        }
        return "127.0.0.1"
    }
    
    private fun updateConnectionState(peerEmail: String, state: ConnectionState) {
        _connectionState.value = _connectionState.value + (peerEmail to state)
    }
}