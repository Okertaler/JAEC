package com.mailchat.crypto

import android.content.Context
import com.mailchat.ai.AppLogger
import com.mailchat.data.model.EmailAccount
import com.mailchat.network.BodyFormat
import com.mailchat.util.SettingsUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Applies the app's encryption and sign-only rules before sending. */
object EncryptionHelper {

    class EncryptionFailed(message: String) : Exception(message)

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
            throw EncryptionFailed("Sign-only requires an OpenPGP identity; nothing was sent")
        }
        return try {
            val signed = withContext(Dispatchers.IO) {
                OpenPgpKeyService.signCleartext(context, body, accountEmail)
            }
            Result(signed, false, mapOf("X-MailChat-Encryption" to "OpenPGP-Signature"))
        } catch (e: Exception) {
            throw EncryptionFailed("Sign-only failed; nothing was sent: ${e.message}")
        }
    }

    /** Shared OpenPGP preparation for message body, subject and every attachment. */
    suspend fun encryptOpenPgp(
        context: Context,
        body: String,
        recipients: List<String>,
        subject: String?,
        accountEmail: String?,
        attachments: List<File> = emptyList()
    ): PreparedOpenPgp {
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

        return try {
            val keySig = SettingsUtils.getEncryptedKeySignatureText(context, accountEmail)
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
                if (subject.isNullOrBlank() || !OpenPgpKeyService.isEncryptSubjectEnabled(context)) {
                    null
                } else {
                    OpenPgpKeyService.encryptSubject(context, subject, pubKeys)
                        ?: throw IllegalStateException("Subject encryption failed")
                }
            }
            val encryptedAttachments = withContext(Dispatchers.IO) {
                if (attachments.isEmpty()) emptyList()
                else OpenPgpKeyService.encryptAttachmentsForRecipients(context, attachments, pubKeys)
            }
            PreparedOpenPgp(
                encrypted,
                encryptedSubject,
                mapOf("X-MailChat-Encryption" to "OpenPGP"),
                encryptedAttachments
            )
        } catch (e: Exception) {
            AppLogger.log(context, "EncryptionHelper: OpenPGP encryption failed: ${e.message}")
            throw EncryptionFailed("OpenPGP: ${e.message}")
        }
    }

    suspend fun encryptForRecipients(
        context: Context,
        body: String,
        recipients: List<String>,
        isGroupChat: Boolean,
        chatEncrypted: Boolean,
        forceUnencrypted: Boolean = false,
        subject: String? = null,
        accountEmail: String? = null,
        account: EmailAccount? = null
    ): Result {
        if (forceUnencrypted) return Result(body, false, emptyMap())
        signOnlyIfRequested(context, body, account?.emailAddress ?: accountEmail)?.let { return it }

        val shouldEncrypt = if (isGroupChat) chatEncrypted else true
        if (!shouldEncrypt) return Result(body, false, emptyMap())
        if (SettingsUtils.getEncryptionMethod(context) == SettingsUtils.ENCRYPTION_SMIME) {
            val smimeAccount = account
                ?: throw EncryptionFailed("S/MIME requires the sending account")
            try {
                val encrypted = SmimeService.encryptForRecipients(
                    context = context,
                    account = smimeAccount,
                    to = recipients.joinToString(","),
                    subject = subject.orEmpty(),
                    body = body,
                    bodyFormat = BodyFormat.PLAIN
                )
                return Result(
                    encrypted,
                    true,
                    mapOf("X-MailChat-Encryption" to "S/MIME"),
                    null
                )
            } catch (e: Exception) {
                throw EncryptionFailed("S/MIME: ${e.message}")
            }
        }

        val prepared = encryptOpenPgp(
            context = context,
            body = body,
            recipients = recipients,
            subject = subject,
            accountEmail = accountEmail,
            attachments = emptyList()
        )
        return Result(
            prepared.body,
            true,
            prepared.headers,
            prepared.subject,
            prepared.attachments
        )
    }
}
