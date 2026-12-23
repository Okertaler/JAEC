package com.mailchat.crypto

import android.content.Context
import com.mailchat.ai.AppLogger
import com.mailchat.util.SettingsUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Applies the app's encryption rules to a body before sending.
 *
 * OpenPGP is required whenever encryption is requested. Plaintext is returned only for an
 * explicitly unencrypted group chat or for forceUnencrypted, which represents the user's explicit
 * confirmation in the encryption-error dialog. Legacy MAILCHAT_ENC is decrypt-only and is never
 * used for new sends.
 */
object EncryptionHelper {

    /** Thrown when encryption was requested but could not be completed safely. */
    class EncryptionFailed(message: String) : Exception(message)

    data class Result(
        val body: String,
        val isEncrypted: Boolean,
        val headers: Map<String, String>,
        /** The encrypted subject, or null when the subject was not encrypted. */
        val subject: String? = null
    )

    suspend fun encryptForRecipients(
        context: Context,
        body: String,
        recipients: List<String>,
        isGroupChat: Boolean,
        chatEncrypted: Boolean,
        forceUnencrypted: Boolean = false,
        subject: String? = null,
        accountEmail: String? = null
    ): Result {
        if (forceUnencrypted) return Result(body, false, emptyMap())

        val shouldEncrypt = if (isGroupChat) chatEncrypted else true
        if (!shouldEncrypt) return Result(body, false, emptyMap())
        if (!OpenPgpKeyService.hasIdentity(context)) {
            throw EncryptionFailed("No OpenPGP identity is available; refusing plaintext send")
        }

        val pubKeys = try {
            withContext(Dispatchers.IO) {
                recipients.mapNotNull { OpenPgpKeyService.currentPeerKey(context, it) }
            }
        } catch (e: Exception) {
            throw EncryptionFailed("OpenPGP: ${e.message}")
        }
        AppLogger.log(context, "EncryptionHelper: peer keys found=${pubKeys.size}/${recipients.size}")
        if (pubKeys.isEmpty() || pubKeys.size != recipients.size) {
            throw EncryptionFailed("Not all recipients have verified OpenPGP keys; refusing send")
        }

        try {
            val keySig = SettingsUtils.getEncryptedKeySignatureText(context, accountEmail)
            val bodyToEncrypt = if (keySig.isNotBlank()) "$body\n\n$keySig" else body
            val encrypted = withContext(Dispatchers.IO) {
                if (pubKeys.size > 1) {
                    OpenPgpKeyService.signAndEncryptForRecipients(context, bodyToEncrypt, pubKeys, accountEmail)
                } else {
                    OpenPgpKeyService.signAndEncryptForRecipient(context, bodyToEncrypt, pubKeys.first(), accountEmail)
                }
            }
            val encryptedSubject = withContext(Dispatchers.IO) {
                if (subject.isNullOrBlank() || !OpenPgpKeyService.isEncryptSubjectEnabled(context)) {
                    null
                } else {
                    OpenPgpKeyService.encryptSubject(context, subject, pubKeys)
                        ?: throw IllegalStateException("Subject encryption failed")
                }
            }
            return Result(
                encrypted,
                true,
                mapOf("X-MailChat-Encryption" to "OpenPGP"),
                encryptedSubject
            )
        } catch (e: Exception) {
            AppLogger.log(context, "EncryptionHelper: OpenPGP encryption failed: ${e.message}")
            throw EncryptionFailed("OpenPGP: ${e.message}")
        }
    }
}
