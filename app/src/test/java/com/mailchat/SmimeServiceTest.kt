package com.mailchat

import com.mailchat.crypto.SmimeIdentity
import com.mailchat.crypto.SmimeKeyService
import com.mailchat.crypto.SmimeService
import com.mailchat.data.model.EmailAccount
import com.mailchat.network.BodyFormat
import com.mailchat.network.MimeMessageFactory
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.Security
import java.security.cert.X509Certificate
import java.util.Date
import java.util.Properties
import javax.mail.Session
import javax.mail.internet.MimeMessage
import javax.mail.internet.MimeMultipart

class SmimeServiceTest {

    companion object {
        private lateinit var identity: SmimeIdentity
        private lateinit var certificate: X509Certificate

        @BeforeClass
        @JvmStatic
        fun createIdentity() {
            if (Security.getProvider("BC") == null) Security.addProvider(BouncyCastleProvider())
            val generator = KeyPairGenerator.getInstance("RSA")
            generator.initialize(2048)
            val pair = generator.generateKeyPair()
            val now = System.currentTimeMillis()
            val name = X500Name("CN=Test User,emailAddress=test@example.com")
            val builder = JcaX509v3CertificateBuilder(
                name,
                BigInteger.ONE,
                Date(now - 1000),
                Date(now + 86_400_000),
                name,
                pair.public
            )
            val signer = JcaContentSignerBuilder("SHA256withRSA").setProvider("BC").build(pair.private)
            certificate = JcaX509CertificateConverter().getCertificate(builder.build(signer))
            identity = SmimeIdentity("test@example.com", pair.private, listOf(certificate))
        }
    }

    @Test
    fun roundTripEncryptsTextAndAttachmentAndVerifiesSignature() {
        val attachment = File.createTempFile("smime-test", ".txt")
        attachment.writeText("attachment secret")
        attachment.deleteOnExit()
        val account = EmailAccount(
            displayName = "Test",
            emailAddress = "sender@example.com",
            imapHost = "localhost",
            imapPort = 143,
            imapSsl = false,
            username = "sender@example.com",
            passwordEncrypted = ""
        )
        val plain = MimeMessageFactory.create(
            session = Session.getInstance(Properties()),
            account = account,
            to = "test@example.com",
            subject = "Business",
            body = "Hello S/MIME",
            attachments = listOf(attachment),
            bodyFormat = BodyFormat.PLAIN
        )

        val encrypted = SmimeService.encryptMime(plain, identity, listOf(certificate))
        assertTrue(encrypted.isNotEmpty())
        val decrypted = SmimeService.decryptMime(
            encrypted,
            listOf(identity),
            senderEmail = "test@example.com",
            trustedCertificate = certificate
        )

        assertEquals("TRUSTED", decrypted.signatureStatus)
        val multipart = decrypted.message.content as MimeMultipart
        assertEquals(2, multipart.count)
        assertEquals("Hello S/MIME", multipart.getBodyPart(0).content)
        assertEquals(attachment.name, multipart.getBodyPart(1).fileName)
        assertEquals("attachment secret", multipart.getBodyPart(1).content)
    }

    @Test
    fun outerSmtpMessageIsPkcs7MimeAndCanBeDecrypted() {
        val plain = MimeMessage(Session.getInstance(Properties())).apply {
            setText("Hello")
            saveChanges()
        }
        val encrypted = SmimeService.encryptMime(plain, identity, listOf(certificate))
        val account = EmailAccount(
            displayName = "Test",
            emailAddress = "sender@example.com",
            imapHost = "localhost",
            imapPort = 143,
            imapSsl = false,
            username = "sender@example.com",
            passwordEncrypted = ""
        )
        val outer = MimeMessageFactory.createSmime(
            account = account,
            to = "test@example.com",
            subject = "Business",
            encryptedDer = encrypted
        )
        // Transport.send() performs another saveChanges() in JavaMail.
        outer.saveChanges()
        assertTrue(outer.contentType.startsWith("application/pkcs7-mime"))
        assertEquals("base64", outer.encoding)
        assertTrue(SmimeService.isEnveloped(outer))
        val decrypted = SmimeService.decryptMime(
            SmimeService.encryptedDer(outer),
            listOf(identity),
            senderEmail = "test@example.com",
            trustedCertificate = certificate
        )
        assertEquals("Hello", decrypted.message.content)
    }

    @Test
    fun signatureIsVerifiedButNotTrustedWithoutStoredCertificate() {
        val plain = MimeMessage(Session.getInstance(Properties())).apply {
            setText("Hello")
            saveChanges()
        }
        val encrypted = SmimeService.encryptMime(plain, identity, listOf(certificate))
        val decrypted = SmimeService.decryptMime(
            encrypted,
            listOf(identity),
            senderEmail = "test@example.com"
        )
        assertEquals("VERIFIED", decrypted.signatureStatus)
        assertEquals(SmimeKeyService.fingerprint(certificate), decrypted.signerFingerprint)
    }

    @Test
    fun signerEmailMismatchIsInvalid() {
        val plain = MimeMessage(Session.getInstance(Properties())).apply {
            setText("Hello")
            saveChanges()
        }
        val encrypted = SmimeService.encryptMime(plain, identity, listOf(certificate))
        val decrypted = SmimeService.decryptMime(
            encrypted,
            listOf(identity),
            senderEmail = "attacker@example.com",
            trustedCertificate = certificate
        )
        assertEquals("INVALID", decrypted.signatureStatus)
    }
}
