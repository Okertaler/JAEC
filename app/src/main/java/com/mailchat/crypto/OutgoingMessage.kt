package com.mailchat.crypto

import com.mailchat.data.model.EmailAccount
import com.mailchat.network.BodyFormat
import java.io.File

/**
 * A complete outgoing message before encryption.
 *
 * Keeping the body, subject, recipients and attachments in one value prevents callers from
 * accidentally encrypting only one of them. [bodyFormat] is used for an unencrypted SMTP body;
 * [mimeBodyFormat] is used when S/MIME builds its plaintext MIME entity. The two can differ for
 * legacy compose flows, but new code should normally use the same value for both.
 */
data class OutgoingMessage(
    val recipients: List<String>,
    val subject: String?,
    val body: String,
    /** Required for S/MIME; OpenPGP can also use [accountEmail] for legacy callers. */
    val account: EmailAccount? = null,
    val accountEmail: String? = null,
    val attachments: List<File> = emptyList(),
    val cc: String = "",
    val bcc: String = "",
    val extraHeaders: Map<String, String> = emptyMap(),
    val bodyFormat: BodyFormat = BodyFormat.PLAIN,
    val mimeBodyFormat: BodyFormat = bodyFormat,
    val shouldEncrypt: Boolean = true,
    val forceUnencrypted: Boolean = false,
    /** Auto-replies historically leave the subject readable even when OpenPGP subject encryption is enabled. */
    val encryptSubject: Boolean = true,
    /** QuickReply historically signs the body without appending the sender's key signature. */
    val appendKeySignature: Boolean = true,
    /** Only for optional attachments in auto-replies: omit them if OpenPGP cannot encrypt them. */
    val dropAttachmentsOnEncryptionFailure: Boolean = false,
    /**
     * Explicit forward flows may send plaintext when no recipient public key exists. This is
     * deliberately opt-in: sign-only, automatic replies and all other sends remain fail-closed.
     * A present but unusable/incomplete recipient key still raises an encryption error.
     */
    val allowPlaintextWithoutRecipientKey: Boolean = false
) {
    val senderEmail: String?
        get() = account?.emailAddress ?: accountEmail
}

enum class OutgoingEncryptionMethod {
    PLAIN,
    OPENPGP,
    OPENPGP_SIGN_ONLY,
    SMIME
}

/** The exact message to pass to SMTP after the encryption policy has been applied. */
data class PreparedOutgoingMessage(
    val body: String,
    /** Final subject to send; this is the original subject when it was not encrypted. */
    val subject: String?,
    val attachments: List<File>,
    val headers: Map<String, String>,
    val bodyFormat: BodyFormat,
    val method: OutgoingEncryptionMethod,
    /** Non-null only when OpenPGP actually encrypted the subject. */
    val encryptedSubject: String? = null
) {
    val isEncrypted: Boolean
        get() = method == OutgoingEncryptionMethod.OPENPGP ||
            method == OutgoingEncryptionMethod.SMIME
    val isSignOnly: Boolean
        get() = method == OutgoingEncryptionMethod.OPENPGP_SIGN_ONLY
    val isSmime: Boolean
        get() = method == OutgoingEncryptionMethod.SMIME
}
