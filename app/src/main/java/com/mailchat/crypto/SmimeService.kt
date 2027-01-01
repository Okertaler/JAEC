package com.mailchat.crypto

import android.content.Context
import com.mailchat.data.model.EmailAccount
import com.mailchat.network.BodyFormat
import com.mailchat.network.MimeMessageFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bouncycastle.cert.X509CertificateHolder
import org.bouncycastle.cert.jcajce.JcaCertStore
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509CertificateHolder
import org.bouncycastle.cms.CMSAlgorithm
import org.bouncycastle.cms.CMSEnvelopedData
import org.bouncycastle.cms.SignerInformation
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoGeneratorBuilder
import org.bouncycastle.cms.jcajce.JcaSignerInfoVerifierBuilder
import org.bouncycastle.cms.jcajce.JceCMSContentEncryptorBuilder
import org.bouncycastle.cms.jcajce.JceKeyTransEnvelopedRecipient
import org.bouncycastle.cms.jcajce.JceKeyTransRecipientInfoGenerator
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.mail.smime.SMIMESignedGenerator
import org.bouncycastle.mail.smime.SMIMESignedParser
import org.bouncycastle.mail.smime.SMIMEEnvelopedGenerator
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder
import java.io.ByteArrayInputStream
import java.io.File
import java.security.Security
import java.security.cert.X509Certificate
import java.util.Properties
import javax.mail.Session
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeBodyPart
import javax.mail.internet.MimeMessage
import javax.mail.internet.MimeMultipart

/** S/MIME signing, enveloping, decryption and certificate-based sender verification. */
object SmimeService {

    data class DecryptedMime(
        val message: MimeMessage,
        val signatureStatus: String,
        val signerFingerprint: String = ""
    )

    /** A recipient certificate is absent; this is different from an invalid certificate. */
    class MissingRecipientCertificate(email: String) :
        IllegalStateException("No S/MIME certificate for $email")

    fun ensureProvider() {
        if (Security.getProvider("BC") == null) Security.addProvider(BouncyCastleProvider())
    }

    fun isEnveloped(message: javax.mail.Message): Boolean {
        val type = message.contentType?.lowercase().orEmpty()
        val name = (message as? MimeMessage)?.fileName?.lowercase().orEmpty()
        return (type.contains("application/pkcs7-mime") || type.contains("application/x-pkcs7-mime")) &&
            (type.contains("enveloped-data") || name == "smime.p7m")
    }

    fun encryptedDer(message: javax.mail.Message): ByteArray = message.inputStream.use { it.readBytes() }

    /**
     * Builds and encrypts a complete plaintext MIME entity. The returned value is base64 DER;
     * callers store it in the existing outbox body field and set X-MailChat-Encryption: S/MIME.
     */
    suspend fun encryptForRecipients(
        context: Context,
        account: EmailAccount,
        to: String,
        subject: String,
        body: String,
        attachments: List<File> = emptyList(),
        extraHeaders: Map<String, String> = emptyMap(),
        cc: String = "",
        bcc: String = "",
        bodyFormat: BodyFormat = BodyFormat.PLAIN
    ): String = withContext(Dispatchers.IO) {
        val identity = SmimeKeyService.getIdentityForAccount(context, account.emailAddress)
            ?: throw IllegalStateException("No S/MIME identity for ${account.emailAddress}")
        val recipients = (parseAddresses(to) + parseAddresses(cc) + parseAddresses(bcc))
            .map { SmimeKeyService.normalizeEmail(it) }
            .distinct()
        require(recipients.isNotEmpty()) { "No S/MIME recipients" }
        val certificates = recipients.map { email ->
            // Never trust a separately stored peer certificate for the sender's own address:
            // the signing identity is the authoritative key pair for the Sent-folder copy.
            if (SmimeKeyService.normalizeEmail(email) == SmimeKeyService.normalizeEmail(account.emailAddress)) {
                identity.certificate
            } else {
                SmimeKeyService.getPeerCertificate(context, email)
                    ?: throw MissingRecipientCertificate(email)
            }.also { it.checkValidity() }
        }.toMutableList()
        // The sender must also be a CMS decryption recipient. Otherwise a sent encrypted answer
        // cannot be decrypted when it is fetched back from the Sent folder on another device.
        val senderFingerprint = SmimeKeyService.fingerprint(identity.certificate)
        val senderIncluded = certificates.any {
            SmimeKeyService.fingerprint(it) == senderFingerprint
        }
        if (!senderIncluded) certificates.add(identity.certificate)
        val plainHeaders = extraHeaders.filterKeys { !it.equals("X-MailChat-Encryption", true) }
        val plainMessage = MimeMessageFactory.create(
            account = account,
            to = to,
            subject = subject,
            body = body,
            attachments = attachments,
            extraHeaders = plainHeaders,
            cc = cc,
            bcc = bcc,
            bodyFormat = bodyFormat
        )
        val encrypted = encryptMime(plainMessage, identity, certificates)
        java.util.Base64.getEncoder().encodeToString(encrypted)
    }

    private fun parseAddresses(value: String): List<String> {
        if (value.isBlank()) return emptyList()
        return InternetAddress.parse(value, false).mapNotNull { address ->
            (address as? InternetAddress)?.address
        }
    }

    /** Signs and encrypts [plainMessage] for every supplied certificate. */
    fun encryptMime(
        plainMessage: MimeMessage,
        identity: SmimeIdentity,
        recipientCertificates: List<X509Certificate>
    ): ByteArray {
        require(recipientCertificates.isNotEmpty()) { "No S/MIME recipients" }
        require(identity.chain.isNotEmpty()) { "Missing signing certificate" }
        identity.certificate.checkValidity()
        ensureProvider()
        val signatureAlgorithm = when (identity.privateKey.algorithm.uppercase()) {
            "RSA" -> "SHA256withRSA"
            "EC", "ECDSA" -> "SHA256withECDSA"
            "DSA" -> "SHA256withDSA"
            else -> throw IllegalArgumentException("Unsupported S/MIME private key: ${identity.privateKey.algorithm}")
        }
        val signed = SMIMESignedGenerator()
        signed.addSignerInfoGenerator(
            JcaSimpleSignerInfoGeneratorBuilder().setProvider("BC")
                .build(signatureAlgorithm, identity.privateKey, identity.certificate)
        )
        // Include the chain so recipients can verify without first importing our certificate.
        signed.addCertificates(
            JcaCertStore(identity.chain.map { JcaX509CertificateHolder(it) })
        )
        val signedMultipart = signed.generate(plainMessage)
        val signedPart = MimeBodyPart()
        signedPart.setContent(signedMultipart)

        val enveloped = SMIMEEnvelopedGenerator()
        recipientCertificates.forEach { certificate ->
            enveloped.addRecipientInfoGenerator(
                JceKeyTransRecipientInfoGenerator(certificate).setProvider("BC")
            )
        }
        val encryptor = JceCMSContentEncryptorBuilder(CMSAlgorithm.AES256_CBC)
            .setProvider("BC")
            .build()
        val encryptedPart = enveloped.generate(signedPart, encryptor)
        // JavaMail decodes the base64 transfer encoding here, yielding the actual CMS DER.
        return encryptedPart.inputStream.use { it.readBytes() }
    }

    /** Decrypts with any stored identity and applies Android trust/revocation checks. */
    fun decryptMime(
        context: Context,
        encryptedDer: ByteArray,
        senderEmail: String = ""
    ): DecryptedMime {
        val identities = SmimeKeyService.getIdentityEmails(context)
            .mapNotNull { SmimeKeyService.getIdentityForAccount(context, it) }
        val trustedCertificate = if (senderEmail.isBlank()) null
        else SmimeKeyService.getPeerCertificate(context, senderEmail)
        return decryptMimeInternal(encryptedDer, identities, senderEmail, trustedCertificate, context)
    }

    /**
     * Pure decrypt/verify entry point, also usable from local JVM tests. A valid signature is
     * TRUSTED only when its certificate matches the explicitly stored recipient certificate.
     */
    fun decryptMime(
        encryptedDer: ByteArray,
        identities: List<SmimeIdentity>,
        senderEmail: String = "",
        trustedCertificate: X509Certificate? = null
    ): DecryptedMime = decryptMimeInternal(
        encryptedDer, identities, senderEmail, trustedCertificate, null
    )

    private fun decryptMimeInternal(
        encryptedDer: ByteArray,
        identities: List<SmimeIdentity>,
        senderEmail: String,
        trustedCertificate: X509Certificate?,
        context: Context?
    ): DecryptedMime {
        require(identities.isNotEmpty()) { "No S/MIME identity" }
        ensureProvider()
        val enveloped = CMSEnvelopedData(encryptedDer)
        var lastError: Exception? = null
        for (identity in identities) {
            for (recipient in enveloped.recipientInfos.recipients) {
                try {
                    val content = recipient.getContent(
                        JceKeyTransEnvelopedRecipient(identity.privateKey).setProvider("BC")
                    )
                    return parseDecryptedContent(content, senderEmail, trustedCertificate, context)
                } catch (e: Exception) {
                    lastError = e
                }
            }
        }
        throw lastError ?: IllegalStateException("S/MIME decryption failed")
    }

    private fun parseDecryptedContent(
        content: ByteArray,
        senderEmail: String,
        trustedCertificate: X509Certificate?,
        context: Context?
    ): DecryptedMime {
        val part = MimeBodyPart(ByteArrayInputStream(content))
        val type = part.contentType?.lowercase().orEmpty()
        if (!type.startsWith("multipart/signed")) {
            return DecryptedMime(messageFromPart(part), "NOT_SIGNED")
        }
        val multipart = part.content as? MimeMultipart
            ?: throw IllegalArgumentException("Invalid S/MIME signed content")
        val digestProvider = JcaDigestCalculatorProviderBuilder().setProvider("BC").build()
        val parser = SMIMESignedParser(digestProvider, multipart)
        val message = messageFromPart(parser.content)
        val signers = parser.signerInfos.signers
        if (signers.isEmpty()) return DecryptedMime(message, "NOT_SIGNED")

        var allValid = true
        var signerCertificate: X509Certificate? = null
        var primarySigner: SignerInformation? = null
        var signerEmail = ""
        for (signer in signers) {
            val matches = parser.certificates.getMatches(signer.sid) as? Collection<*>
            val holder = matches?.firstOrNull() as? X509CertificateHolder
                ?: return DecryptedMime(message, "NO_KEY")
            val certificate = JcaX509CertificateConverter().getCertificate(holder)
            val verifier = JcaSignerInfoVerifierBuilder(digestProvider).setProvider("BC").build(holder)
            if (!signer.verify(verifier)) allValid = false
            if (signerCertificate == null) {
                signerCertificate = certificate
                primarySigner = signer
                signerEmail = SmimeKeyService.extractEmail(certificate).orEmpty()
            }
        }
        val fingerprint = signerCertificate?.let { SmimeKeyService.fingerprint(it) }.orEmpty()
        if (!allValid) return DecryptedMime(message, "INVALID", fingerprint)
        if (senderEmail.isNotBlank() && signerEmail.isNotBlank() &&
            SmimeKeyService.normalizeEmail(senderEmail) != SmimeKeyService.normalizeEmail(signerEmail)
        ) {
            return DecryptedMime(message, "INVALID", fingerprint)
        }
        if (context != null) {
            val leaf = signerCertificate ?: return DecryptedMime(message, "NO_KEY", fingerprint)
            val signer = primarySigner ?: return DecryptedMime(message, "NO_KEY", fingerprint)
            val chain = parser.certificates.getMatches(null).mapNotNull { item ->
                (item as? X509CertificateHolder)?.let {
                    runCatching { JcaX509CertificateConverter().getCertificate(it) }.getOrNull()
                }
            }
            val status = SmimeTrustService.evaluate(
                context, leaf, chain, signer, trustedCertificate
            )
            return DecryptedMime(message, status, fingerprint)
        }
        val trusted = trustedCertificate != null && signerCertificate != null &&
            SmimeKeyService.fingerprint(trustedCertificate) == fingerprint
        return DecryptedMime(message, if (trusted) "TRUSTED" else "VERIFIED", fingerprint)
    }

    /** Converts a decrypted MIME body part into the message shape used by ImapService. */
    private fun messageFromPart(part: MimeBodyPart): MimeMessage {
        val message = MimeMessage(Session.getInstance(Properties()))
        message.setDataHandler(part.dataHandler)
        val headers = part.allHeaders
        while (headers.hasMoreElements()) {
            val header = headers.nextElement()
            if (header.name.startsWith("Content-", ignoreCase = true)) {
                message.setHeader(header.name, header.value)
            }
        }
        return message
    }
}
