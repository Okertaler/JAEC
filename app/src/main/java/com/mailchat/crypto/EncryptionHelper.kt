package com.mailchat.crypto

import android.content.Context
import com.mailchat.ai.AppLogger
import com.mailchat.data.model.EmailAccount
import com.mailchat.network.BodyFormat
import com.mailchat.util.SettingsUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Applies the app's encryption and sign-only rules before sending. */
object EncryptionHelper {

    enum class Operation {
        SIGN_ONLY,
        SMIME,
        OPENPGP
    }

    class EncryptionFailed(
        message: String,
        val operation: Operation = Operation.OPENPGP,
        /** True only when none of the requested recipients has a stored public key. */
        val missingRecipientKeys: Boolean = false
    ) : Exception(message)

    /** Legacy result used by poll, appointment and other small background senders. */
    data class Result(
        val body: String,
        val isEncrypted: Boolean,
        val headers: Map<String, String>,
        /** The encrypted subject, or null when the subject was not encrypted. */
        val subject: String? = null,
        /** Final attachments, already encrypted when OpenPGP is used. */
        val attachments: List<File> = emptyList()
    )

    data class PreparedOpenPgp(
        val body: String,
        val subject: String?,
        val headers: Map<String, String>,
        val attachments: List<File>
    )

    /** Returns a cleartext signature when sign-only is enabled, otherwise null. */
    suspend fun signOnlyIfRequested(
        context: Context,
        body: String,
        accountEmail: String?
    ): Result? {
        if (!SettingsUtils.isSignOnlyEnabled(context)) return null
        if (accountEmail.isNullOrBlank() || !OpenPgpKeyService.hasIdentity(context)) {
            throw EncryptionFailed(
                "Sign-only requires an OpenPGP identity; nothing was sent",
                Operation.SIGN_ONLY
            )
        }
        return try {
            val signed = withContext(Dispatchers.IO) {
                OpenPgpKeyService.signCleartext(context, body, accountEmail)
            }
            Result(signed, false, mapOf("X-MailChat-Encryption" to "OpenPGP-Signature"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw EncryptionFailed(
                "Sign-only failed; nothing was sent: ${e.message}",
                Operation.SIGN_ONLY
            )
        }
    }

    /** Shared OpenPGP preparation for message body, subject and every attachment. */
    suspend fun encryptOpenPgp(
        context: Context,
        body: String,
        recipients: List<String>,
        subject: String?,
        accountEmail: String?,
        attachments: List<File> = emptyList(),
        encryptSubject: Boolean = true,
        appendKeySignature: Boolean = true,
        dropAttachmentsOnEncryptionFailure: Boolean = false
    ): PreparedOpenPgp {
        // Include the sender's own public key. Besides allowing the sender to read the encrypted
        // copy in the Sent folder, this is required for self-answers and for multi-account setups.
        // The SMTP recipient list remains unchanged; this only adds a decryption recipient.
        val senderEmail = accountEmail?.trim()?.takeIf { it.isNotBlank() }
        val senderKey = senderEmail?.let { email ->
            OpenPgpKeyService.getPublicKeyArmoredForAccount(context, email)
                .takeIf { it.isNotBlank() }
                ?: OpenPgpKeyService.getPublicKeyArmored(context).takeIf {
                    it.isNotBlank() && OpenPgpKeyService.getSecretKeyArmored(context).isNotBlank()
                }
        }
        val requestedRecipients = recipients.filter { it.isNotBlank() }
        val encryptionRecipients = requestedRecipients.toMutableList()
        if (senderEmail != null && !senderKey.isNullOrBlank() &&
            encryptionRecipients.none { it.equals(senderEmail, ignoreCase = true) }
        ) {
            encryptionRecipients.add(senderEmail)
        }
        // Keep one entry per encryption recipient so a missing recipient key can be
        // distinguished from a present key that later fails during encryption. The sender's
        // decryption key must not make a missing recipient key look like a usable key.
        val keysByRecipient = try {
            withContext(Dispatchers.IO) {
                encryptionRecipients.map { email ->
                    if (senderEmail != null && email.equals(senderEmail, ignoreCase = true) &&
                        !senderKey.isNullOrBlank()
                    ) {
                        senderKey.orEmpty()
                    } else {
                        OpenPgpKeyService.currentPeerKey(context, email).orEmpty()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw EncryptionFailed("OpenPGP: ${e.message}")
        }
        val requestedRecipientKeys = keysByRecipient.take(requestedRecipients.size)
        if (requestedRecipients.isNotEmpty() && requestedRecipientKeys.none { it.isNotBlank() }) {
            throw EncryptionFailed(
                "No recipient has a stored OpenPGP public key",
                missingRecipientKeys = true
            )
        }
        if (!OpenPgpKeyService.hasIdentity(context)) {
            throw EncryptionFailed("No OpenPGP identity is available; refusing plaintext send")
        }
        val pubKeys = keysByRecipient.filter { it.isNotBlank() }
        AppLogger.log(
            context,
            "EncryptionHelper: peer keys found=${pubKeys.size}/${encryptionRecipients.size} " +
                "(sender decryption recipient included=${senderKey != null})"
        )
        if (pubKeys.isEmpty() || pubKeys.size != encryptionRecipients.size) {
            throw EncryptionFailed("Not all recipients have verified OpenPGP keys; refusing send")
        }

        return try {
            val keySig = if (appendKeySignature) {
                SettingsUtils.getEncryptedKeySignatureText(context, accountEmail)
            } else {
                ""
            }
            val bodyToEncrypt = if (keySig.isNotBlank()) "$body\n\n$keySig" else body
            val encrypted = withContext(Dispatchers.IO) {
                if (pubKeys.size > 1) {
                    OpenPgpKeyService.signAndEncryptForRecipients(
                        context, bodyToEncrypt, pubKeys, accountEmail
                    )
                } else {
                    OpenPgpKeyService.signAndEncryptForRecipient(
                        context, bodyToEncrypt, pubKeys.first(), accountEmail
                    )
                }
            }
            val encryptedSubject = withContext(Dispatchers.IO) {
                if (!encryptSubject || subject.isNullOrBlank() ||
                    !OpenPgpKeyService.isEncryptSubjectEnabled(context)
                ) {
                    null
                } else {
                    OpenPgpKeyService.encryptSubject(context, subject, pubKeys)
                        ?: throw IllegalStateException("Subject encryption failed")
                }
            }
            val encryptedAttachments = try {
                withContext(Dispatchers.IO) {
                    if (attachments.isEmpty()) emptyList()
                    else OpenPgpKeyService.encryptAttachmentsForRecipients(context, attachments, pubKeys)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!dropAttachmentsOnEncryptionFailure) throw e
                // Location auto-replies treat the map as optional. Never send it in plaintext
                // when its encryption fails; the already encrypted body can still be sent.
                AppLogger.log(
                    context,
                    "EncryptionHelper: optional OpenPGP attachment encryption failed: ${e.message}"
                )
                emptyList()
            }
            PreparedOpenPgp(
                encrypted,
                encryptedSubject,
                mapOf("X-MailChat-Encryption" to "OpenPGP"),
                encryptedAttachments
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.log(context, "EncryptionHelper: OpenPGP encryption failed: ${e.message}")
            throw EncryptionFailed("OpenPGP: ${e.message}")
        }
    }

    /**
     * Prepares one complete outgoing message. If no recipient public key/certificate exists,
     * the original message is sent in plaintext without an unencrypted warning. If a key exists
     * but encryption fails, [EncryptionFailed] is raised so the caller can ask for confirmation.
     */
    suspend fun prepare(
        context: Context,
        message: OutgoingMessage
    ): PreparedOutgoingMessage {
        if (message.forceUnencrypted) return plain(message)

        signOnlyIfRequested(context, message.body, message.senderEmail)?.let { signed ->
            return PreparedOutgoingMessage(
                body = signed.body,
                subject = message.subject,
                attachments = message.attachments,
                headers = message.extraHeaders + signed.headers,
                bodyFormat = BodyFormat.PLAIN,
                method = OutgoingEncryptionMethod.OPENPGP_SIGN_ONLY
            )
        }
        if (!message.shouldEncrypt) return plain(message)

        return try {
            if (SettingsUtils.getEncryptionMethod(context) == SettingsUtils.ENCRYPTION_SMIME) {
                prepareSmime(context, message)
            } else {
                prepareOpenPgp(context, message)
            }
        } catch (e: EncryptionFailed) {
            if (e.missingRecipientKeys) {
                AppLogger.log(
                    context,
                    "EncryptionHelper: no recipient public key/certificate; sending plaintext without warning"
                )
                return plain(message)
            }
            throw e
        }
    }

    private fun plain(message: OutgoingMessage): PreparedOutgoingMessage =
        PreparedOutgoingMessage(
            body = message.body,
            subject = message.subject,
            attachments = message.attachments,
            headers = message.extraHeaders,
            bodyFormat = message.bodyFormat,
            method = OutgoingEncryptionMethod.PLAIN
        )

    private suspend fun prepareSmime(
        context: Context,
        message: OutgoingMessage
    ): PreparedOutgoingMessage {
        val account = message.account
            ?: throw EncryptionFailed("S/MIME requires the sending account", Operation.SMIME)
        try {
            val encrypted = SmimeService.encryptForRecipients(
                context = context,
                account = account,
                to = message.recipients.joinToString(","),
                subject = message.subject.orEmpty(),
                body = message.body,
                attachments = message.attachments,
                extraHeaders = message.extraHeaders,
                cc = message.cc,
                bcc = message.bcc,
                bodyFormat = message.mimeBodyFormat
            )
            return PreparedOutgoingMessage(
                body = encrypted,
                subject = message.subject,
                attachments = emptyList(),
                headers = message.extraHeaders + mapOf("X-MailChat-Encryption" to "S/MIME"),
                bodyFormat = BodyFormat.PLAIN,
                method = OutgoingEncryptionMethod.SMIME
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw EncryptionFailed(
                message = "S/MIME: ${e.message}",
                operation = Operation.SMIME,
                missingRecipientKeys = e is SmimeService.MissingRecipientCertificate
            )
        }
    }

    private suspend fun prepareOpenPgp(
        context: Context,
        message: OutgoingMessage
    ): PreparedOutgoingMessage {
        try {
            val prepared = encryptOpenPgp(
                context = context,
                body = message.body,
                recipients = message.recipients,
                subject = message.subject,
                accountEmail = message.senderEmail,
                attachments = message.attachments,
                encryptSubject = message.encryptSubject,
                appendKeySignature = message.appendKeySignature,
                dropAttachmentsOnEncryptionFailure = message.dropAttachmentsOnEncryptionFailure
            )
            return PreparedOutgoingMessage(
                body = prepared.body,
                subject = prepared.subject ?: message.subject,
                encryptedSubject = prepared.subject,
                attachments = prepared.attachments,
                headers = message.extraHeaders + prepared.headers,
                bodyFormat = BodyFormat.PLAIN,
                method = OutgoingEncryptionMethod.OPENPGP
            )
        } catch (e: EncryptionFailed) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw EncryptionFailed("OpenPGP: ${e.message}", Operation.OPENPGP)
        }
    }

    /**
     * Compatibility wrapper for the older background senders. New UI send paths should use
     * [prepare] with [OutgoingMessage], which also carries attachments and SMTP metadata.
     */
    suspend fun encryptForRecipients(
        context: Context,
        body: String,
        recipients: List<String>,
        isGroupChat: Boolean,
        chatEncrypted: Boolean,
        forceUnencrypted: Boolean = false,
        subject: String? = null,
        accountEmail: String? = null,
        account: EmailAccount? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        attachments: List<File> = emptyList()
    ): Result {
        val prepared = prepare(
            context,
            OutgoingMessage(
                account = account,
                accountEmail = accountEmail,
                recipients = recipients,
                subject = subject,
                body = body,
                bodyFormat = BodyFormat.PLAIN,
                mimeBodyFormat = BodyFormat.PLAIN,
                shouldEncrypt = if (isGroupChat) chatEncrypted else true,
                forceUnencrypted = forceUnencrypted,
                extraHeaders = extraHeaders,
                attachments = attachments
            )
        )
        return Result(
            body = prepared.body,
            isEncrypted = prepared.isEncrypted,
            headers = prepared.headers,
            subject = prepared.encryptedSubject,
            attachments = prepared.attachments
        )
    }
}
