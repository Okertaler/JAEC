package com.mailchat.direct

import android.content.Context
import com.mailchat.data.model.EmailAccount
import com.mailchat.network.ImapService
import com.mailchat.network.SmtpService
import com.mailchat.util.SettingsUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles WebRTC signaling via email.
 * 
 * SDP offers, answers, and ICE candidates are exchanged via email with special headers:
 * - X-MailChat-DirectConnect: offer|answer|ice
 * - X-MailChat-DirectConnect-Id: unique connection identifier
 * - X-MailChat-DirectConnect-From: sender email
 * - X-MailChat-DirectConnect-To: recipient email
 */
@Singleton
class DirectConnectionSignaling @Inject constructor(
    private val smtpService: SmtpService,
    private val imapService: ImapService
) {
    
    companion object {
        const val HEADER_SIGNALING_TYPE = "X-MailChat-DirectConnect"
        const val HEADER_CONNECTION_ID = "X-MailChat-DirectConnect-Id"
        const val HEADER_FROM = "X-MailChat-DirectConnect-From"
        const val HEADER_TO = "X-MailChat-DirectConnect-To"
        const val HEADER_TIMESTAMP = "X-MailChat-DirectConnect-Timestamp"
        
        const val TYPE_OFFER = "offer"
        const val TYPE_ANSWER = "answer"
        const val TYPE_ICE = "ice"
        const val TYPE_CONSENT = "consent"
        const val TYPE_REJECT = "reject"
        const val TYPE_CONNECTION_INFO = "connection-info"
    }
    
    /**
     * Sends a signaling message via email.
     */
    suspend fun sendSignalingMessage(
        context: Context,
        account: EmailAccount,
        to: String,
        type: String,
        connectionId: String,
        sdp: String? = null,
        iceCandidate: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val from = account.emailAddress
            
            val headers = mapOf(
                HEADER_SIGNALING_TYPE to type,
                HEADER_CONNECTION_ID to connectionId,
                HEADER_FROM to from,
                HEADER_TO to to,
                HEADER_TIMESTAMP to System.currentTimeMillis().toString()
            )
            
            val subject = "Direct Connection: $type"
            val body = sdp ?: iceCandidate ?: ""
            
            val messageId = smtpService.sendEmail(
                account = account,
                to = to,
                subject = subject,
                body = body,
                extraHeaders = headers
            )
            
            Result.success(messageId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Sends an SDP offer to initiate a direct connection.
     */
    suspend fun sendOffer(
        context: Context,
        account: EmailAccount,
        to: String,
        connectionId: String,
        sdpOffer: String
    ): Result<String> {
        return sendSignalingMessage(
            context = context,
            account = account,
            to = to,
            type = TYPE_OFFER,
            connectionId = connectionId,
            sdp = sdpOffer
        )
    }
    
    /**
     * Sends an SDP answer in response to an offer.
     */
    suspend fun sendAnswer(
        context: Context,
        account: EmailAccount,
        to: String,
        connectionId: String,
        sdpAnswer: String
    ): Result<String> {
        return sendSignalingMessage(
            context = context,
            account = account,
            to = to,
            type = TYPE_ANSWER,
            connectionId = connectionId,
            sdp = sdpAnswer
        )
    }
    
    /**
     * Sends an ICE candidate.
     */
    suspend fun sendIceCandidate(
        context: Context,
        account: EmailAccount,
        to: String,
        connectionId: String,
        iceCandidate: String
    ): Result<String> {
        return sendSignalingMessage(
            context = context,
            account = account,
            to = to,
            type = TYPE_ICE,
            connectionId = connectionId,
            iceCandidate = iceCandidate
        )
    }
    
    /**
     * Sends a consent message (accepting a direct connection request).
     */
    suspend fun sendConsent(
        context: Context,
        account: EmailAccount,
        to: String,
        connectionId: String
    ): Result<String> {
        return sendSignalingMessage(
            context = context,
            account = account,
            to = to,
            type = TYPE_CONSENT,
            connectionId = connectionId
        )
    }
    
    /**
     * Sends a rejection message (declining a direct connection request).
     */
    suspend fun sendReject(
        context: Context,
        account: EmailAccount,
        to: String,
        connectionId: String,
        reason: String? = null
    ): Result<String> {
        return sendSignalingMessage(
            context = context,
            account = account,
            to = to,
            type = TYPE_REJECT,
            connectionId = connectionId,
            sdp = reason
        )
    }
    
    /**
     * Sends connection info (host:port) to initiate a direct connection.
     */
    suspend fun sendConnectionInfo(
        context: Context,
        account: EmailAccount,
        to: String,
        connectionId: String,
        host: String,
        port: Int
    ): Result<String> {
        return try {
            val from = account.emailAddress
            
            val headers = mapOf(
                HEADER_SIGNALING_TYPE to TYPE_CONNECTION_INFO,
                HEADER_CONNECTION_ID to connectionId,
                HEADER_FROM to from,
                HEADER_TO to to,
                HEADER_TIMESTAMP to System.currentTimeMillis().toString()
            )
            
            val subject = "Direct Connection: ${host}:$port"
            val body = "$host:$port"
            
            val messageId = smtpService.sendEmail(
                account = account,
                to = to,
                subject = subject,
                body = body,
                extraHeaders = headers
            )
            
            Result.success(messageId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Parses a signaling message from an email.
     * Returns null if the email is not a signaling message.
     */
    data class SignalingMessage(
        val type: String,
        val connectionId: String,
        val from: String,
        val to: String,
        val timestamp: Long,
        val sdp: String?,
        val iceCandidate: String?
    )
    
    fun parseSignalingMessage(
        headers: Map<String, String>,
        body: String
    ): SignalingMessage? {
        val type = headers[HEADER_SIGNALING_TYPE] ?: return null
        val connectionId = headers[HEADER_CONNECTION_ID] ?: return null
        val from = headers[HEADER_FROM] ?: return null
        val to = headers[HEADER_TO] ?: return null
        val timestamp = headers[HEADER_TIMESTAMP]?.toLongOrNull() ?: System.currentTimeMillis()
        
        val sdp = if (type == TYPE_OFFER || type == TYPE_ANSWER) body else null
        val iceCandidate = if (type == TYPE_ICE) body else null
        
        return SignalingMessage(
            type = type,
            connectionId = connectionId,
            from = from,
            to = to,
            timestamp = timestamp,
            sdp = sdp,
            iceCandidate = iceCandidate
        )
    }
    
    /**
     * Checks if an email is a direct connection signaling message.
     */
    fun isSignalingMessage(headers: Map<String, String>): Boolean {
        return headers.containsKey(HEADER_SIGNALING_TYPE)
    }
}