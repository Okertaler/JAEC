package com.mailchat.crypto

import android.content.Context
import com.mailchat.util.Secrets
import java.io.ByteArrayInputStream
import java.security.KeyFactory
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Collections
import java.util.Locale
import javax.security.auth.x500.X500Principal

/** A private key and its certificate chain for one mail account. */
data class SmimeIdentity(
    val accountEmail: String,
    val privateKey: PrivateKey,
    val chain: List<X509Certificate>
) {
    val certificate: X509Certificate get() = chain.first()
}

data class SmimeCertificateInfo(
    val email: String,
    val certificate: X509Certificate,
    val fingerprint: String,
    val subject: String,
    val valid: Boolean
)

/**
 * Certificate storage for S/MIME. Public recipient certificates are ordinary preferences;
 * private keys and their chains are stored only through [Secrets], which uses Android's
 * encrypted preference storage. The PKCS#12 password is used at import and is not retained.
 */
object SmimeKeyService {

    private const val PREFS = "mailchat_smime"
    private const val IDENTITY_INDEX = "identity_index"
    private const val IDENTITY_PREFIX = "identity_"
    private const val PEER_PREFIX = "peer_"
    private const val CA_PREFIX = "ca_"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun normalizeEmail(email: String): String = email.trim().lowercase(Locale.ROOT)

    private fun identityKey(email: String) = IDENTITY_PREFIX + normalizeEmail(email)
    private fun peerKey(email: String) = PEER_PREFIX + normalizeEmail(email)

    private fun encode(value: ByteArray): String = java.util.Base64.getEncoder().encodeToString(value)
    private fun decode(value: String): ByteArray = java.util.Base64.getDecoder().decode(value)

    private fun certificateFromDer(data: ByteArray): X509Certificate =
        CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(data)) as X509Certificate

    fun fingerprint(certificate: X509Certificate): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(certificate.encoded)
        return digest.joinToString("") { "%02X".format(it.toInt() and 0xff) }
    }

    /** Extracts an RFC822 email from subjectAltName or the subject DN. */
    fun extractEmail(certificate: X509Certificate): String? {
        try {
            certificate.subjectAlternativeNames?.forEach { entry ->
                if (entry.size >= 2 && (entry[0] as? Number)?.toInt() == 1) {
                    val value = entry[1]?.toString()?.trim()
                    if (!value.isNullOrBlank() && value.contains('@')) return value
                }
            }
        } catch (_: Exception) {
            // A malformed SAN must not prevent reading the subject DN fallback.
        }
        val names = listOfNotNull(
            runCatching { certificate.subjectX500Principal.getName(X500Principal.RFC2253) }.getOrNull(),
            runCatching { certificate.subjectDN.name }.getOrNull()
        )
        for (name in names) {
            val match = Regex("(?i)(?:emailaddress|e)=([^,+]+)").find(name)
            val value = match?.groupValues?.get(1)?.trim()
            if (!value.isNullOrBlank() && value.contains('@')) return value
        }
        return null
    }

    fun info(email: String, certificate: X509Certificate): SmimeCertificateInfo {
        val valid = runCatching { certificate.checkValidity(); true }.getOrDefault(false)
        return SmimeCertificateInfo(
            email = normalizeEmail(email),
            certificate = certificate,
            fingerprint = fingerprint(certificate),
            subject = certificate.subjectX500Principal.getName(X500Principal.RFC2253),
            valid = valid
        )
    }

    /** Verifies that the private key and leaf certificate form a usable signing pair. */
    private fun validateSigningPair(privateKey: PrivateKey, certificate: X509Certificate) {
        val algorithm = when (privateKey.algorithm.uppercase()) {
            "RSA" -> "SHA256withRSA"
            "EC", "ECDSA" -> "SHA256withECDSA"
            "DSA" -> "SHA256withDSA"
            else -> throw IllegalArgumentException("Unsupported S/MIME private key")
        }
        val data = byteArrayOf(0x4d, 0x61, 0x69, 0x6c)
        val signature = Signature.getInstance(algorithm)
        signature.initSign(privateKey)
        signature.update(data)
        val signed = signature.sign()
        signature.initVerify(certificate.publicKey)
        signature.update(data)
        require(signature.verify(signed)) { "Private key does not match the certificate" }
    }

    /** Imports a PKCS#12/PFX private key and certificate chain for an account. */
    fun importPkcs12(
        context: Context,
        data: ByteArray,
        password: String,
        accountEmail: String = ""
    ): SmimeCertificateInfo {
        require(data.isNotEmpty()) { "Empty PKCS#12 file" }
        val keyStore = KeyStore.getInstance("PKCS12")
        keyStore.load(ByteArrayInputStream(data), password.toCharArray())
        val alias = Collections.list(keyStore.aliases()).firstOrNull { name ->
            runCatching { keyStore.isKeyEntry(name) && keyStore.getCertificate(name) is X509Certificate }.getOrDefault(false)
        } ?: throw IllegalArgumentException("PKCS#12 contains no private key certificate")
        val privateKey = keyStore.getKey(alias, password.toCharArray()) as? PrivateKey
            ?: throw IllegalArgumentException("PKCS#12 key is not a private key")
        val chain = keyStore.getCertificateChain(alias)
            ?.filterIsInstance<X509Certificate>()
            ?.takeIf { it.isNotEmpty() }
            ?: throw IllegalArgumentException("PKCS#12 contains no certificate chain")
        val certificateEmail = extractEmail(chain.first())
        val target = accountEmail.trim().ifBlank { certificateEmail.orEmpty() }
        require(target.isNotBlank()) { "No email address in certificate or account" }
        if (certificateEmail != null && accountEmail.isNotBlank() &&
            normalizeEmail(certificateEmail) != normalizeEmail(accountEmail)
        ) {
            throw IllegalArgumentException("Certificate email does not match the account")
        }
        chain.first().checkValidity()
        validateSigningPair(privateKey, chain.first())
        val identity = SmimeIdentity(normalizeEmail(target), privateKey, chain)
        val payload = buildList {
            add("1")
            add(privateKey.algorithm)
            add(encode(privateKey.encoded))
            chain.forEach { add(encode(it.encoded)) }
        }.joinToString("\n")
        Secrets.putSecretSync(context, identityKey(target), payload)
        val index = prefs(context).getStringSet(IDENTITY_INDEX, emptySet())?.toMutableSet() ?: mutableSetOf()
        index.add(normalizeEmail(target))
        if (!prefs(context).edit().putStringSet(IDENTITY_INDEX, index).commit()) {
            Secrets.removeSecret(context, identityKey(target))
            throw IllegalStateException("Could not persist S/MIME identity index")
        }
        return info(target, chain.first())
    }

    /** Imports an X.509 DER or PEM certificate for a recipient. */
    fun importCertificate(
        context: Context,
        data: ByteArray,
        email: String = ""
    ): SmimeCertificateInfo {
        require(data.isNotEmpty()) { "Empty certificate file" }
        val certificates = CertificateFactory.getInstance("X.509")
            .generateCertificates(ByteArrayInputStream(data))
            .filterIsInstance<X509Certificate>()
        val certificate = certificates.firstOrNull()
            ?: throw IllegalArgumentException("No X.509 certificate found")
        val certificateEmail = extractEmail(certificate)
        val target = email.trim().ifBlank { certificateEmail.orEmpty() }
        require(target.isNotBlank()) { "Enter the recipient email address" }
        if (certificateEmail != null && email.isNotBlank() &&
            normalizeEmail(certificateEmail) != normalizeEmail(email)
        ) {
            throw IllegalArgumentException("Certificate email does not match the recipient")
        }
        certificate.checkValidity()
        if (!prefs(context).edit().putString(peerKey(target), encode(certificate.encoded)).commit()) {
            throw IllegalStateException("Could not persist S/MIME certificate")
        }
        return info(target, certificate)
    }

    fun hasIdentityForAccount(context: Context, accountEmail: String): Boolean =
        Secrets.getSecret(context, identityKey(accountEmail)) != null

    fun getIdentityForAccount(context: Context, accountEmail: String): SmimeIdentity? {
        val email = normalizeEmail(accountEmail)
        val payload = Secrets.getSecret(context, identityKey(email)) ?: return null
        return runCatching { decodeIdentity(email, payload) }.getOrNull()
    }

    private fun decodeIdentity(email: String, payload: String): SmimeIdentity {
        val lines = payload.split('\n')
        require(lines.size >= 4 && lines[0] == "1") { "Invalid S/MIME identity" }
        val algorithm = lines[1]
        val privateKey = KeyFactory.getInstance(algorithm).generatePrivate(
            PKCS8EncodedKeySpec(decode(lines[2]))
        )
        val chain = lines.drop(3).map { certificateFromDer(decode(it)) }
        require(chain.isNotEmpty()) { "Missing S/MIME certificate chain" }
        return SmimeIdentity(email, privateKey, chain)
    }

    fun getIdentityEmails(context: Context): List<String> =
        prefs(context).getStringSet(IDENTITY_INDEX, emptySet())?.toList().orEmpty().sorted()

    fun getAnyIdentity(context: Context): SmimeIdentity? =
        getIdentityEmails(context).firstNotNullOfOrNull { getIdentityForAccount(context, it) }

    fun deleteIdentity(context: Context, accountEmail: String) {
        val email = normalizeEmail(accountEmail)
        Secrets.removeSecret(context, identityKey(email))
        val index = prefs(context).getStringSet(IDENTITY_INDEX, emptySet())?.toMutableSet() ?: mutableSetOf()
        index.remove(email)
        prefs(context).edit().putStringSet(IDENTITY_INDEX, index).apply()
    }

    fun getPeerCertificate(context: Context, email: String): X509Certificate? {
        val value = prefs(context).getString(peerKey(email), null) ?: return null
        return runCatching { certificateFromDer(decode(value)) }.getOrNull()
    }

    fun getPeerInfo(context: Context, email: String): SmimeCertificateInfo? =
        getPeerCertificate(context, email)?.let { info(email, it) }

    fun getPeers(context: Context): List<SmimeCertificateInfo> {
        val all = prefs(context).all
        return all.keys.filter { it.startsWith(PEER_PREFIX) }.mapNotNull { key ->
            val email = key.removePrefix(PEER_PREFIX)
            getPeerInfo(context, email)
        }.sortedBy { it.email }
    }

    fun deletePeer(context: Context, email: String) {
        prefs(context).edit().remove(peerKey(email)).apply()
    }

    /** Imports a CA certificate that may be used as an explicit S/MIME trust anchor. */
    fun importCaCertificate(context: Context, data: ByteArray): SmimeCertificateInfo {
        val certificate = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(data)) as? X509Certificate
            ?: throw IllegalArgumentException("No X.509 CA certificate found")
        require(certificate.basicConstraints >= 0) { "Certificate is not a CA certificate" }
        certificate.checkValidity()
        val fingerprint = fingerprint(certificate)
        if (!prefs(context).edit().putString(CA_PREFIX + fingerprint, encode(certificate.encoded)).commit()) {
            throw IllegalStateException("Could not persist S/MIME CA certificate")
        }
        return SmimeCertificateInfo("", certificate, fingerprint,
            certificate.subjectX500Principal.getName(X500Principal.RFC2253), true)
    }

    fun getTrustedCaCertificates(context: Context): List<X509Certificate> {
        val all = prefs(context).all
        return all.keys.filter { it.startsWith(CA_PREFIX) }.mapNotNull { key ->
            runCatching { certificateFromDer(decode(all[key] as String)) }.getOrNull()
        }
    }

    fun deleteCaCertificate(context: Context, fingerprint: String) {
        prefs(context).edit().remove(CA_PREFIX + fingerprint).apply()
    }
}
