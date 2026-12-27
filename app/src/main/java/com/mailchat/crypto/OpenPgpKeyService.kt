package com.mailchat.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.bouncycastle.bcpg.ArmoredOutputStream
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.bcpg.CompressionAlgorithmTags
import org.bouncycastle.bcpg.HashAlgorithmTags
import org.bouncycastle.bcpg.PublicKeyAlgorithmTags
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags
import org.bouncycastle.bcpg.sig.KeyFlags
import org.bouncycastle.bcpg.sig.SignatureCreationTime
import org.bouncycastle.openpgp.PGPCompressedData
import org.bouncycastle.openpgp.PGPCompressedDataGenerator
import org.bouncycastle.openpgp.PGPEncryptedDataGenerator
import org.bouncycastle.openpgp.PGPEncryptedDataList
import org.bouncycastle.openpgp.PGPLiteralData
import org.bouncycastle.openpgp.PGPLiteralDataGenerator
import org.bouncycastle.openpgp.PGPOnePassSignature
import org.bouncycastle.openpgp.PGPOnePassSignatureList
import org.bouncycastle.openpgp.PGPKeyFlags
import org.bouncycastle.openpgp.PGPKeyRingGenerator
import org.bouncycastle.openpgp.PGPObjectFactory
import org.bouncycastle.openpgp.PGPPublicKey
import org.bouncycastle.openpgp.PGPPublicKeyEncryptedData
import org.bouncycastle.openpgp.PGPPublicKeyRing
import org.bouncycastle.openpgp.PGPPublicKeyRingCollection
import org.bouncycastle.openpgp.PGPSecretKeyRing
import org.bouncycastle.openpgp.PGPSecretKeyRingCollection
import org.bouncycastle.openpgp.PGPSignature
import org.bouncycastle.openpgp.PGPSignatureGenerator
import org.bouncycastle.openpgp.PGPSignatureList
import org.bouncycastle.openpgp.PGPSignatureSubpacketVector
import org.bouncycastle.openpgp.PGPUtil
import org.bouncycastle.openpgp.operator.PGPDigestCalculator
import org.bouncycastle.openpgp.operator.jcajce.JcaKeyFingerprintCalculator
import org.bouncycastle.openpgp.operator.jcajce.JcaPGPContentSignerBuilder
import org.bouncycastle.openpgp.operator.jcajce.JcaPGPContentVerifierBuilderProvider
import org.bouncycastle.openpgp.operator.jcajce.JcaPGPDigestCalculatorProviderBuilder
import org.bouncycastle.openpgp.operator.jcajce.JcaPGPKeyPair
import org.bouncycastle.openpgp.operator.jcajce.JcePBESecretKeyDecryptorBuilder
import org.bouncycastle.openpgp.operator.jcajce.JcePBESecretKeyEncryptorBuilder
import org.bouncycastle.openpgp.operator.jcajce.JcePGPDataEncryptorBuilder
import org.bouncycastle.openpgp.operator.jcajce.JcePublicKeyDataDecryptorFactoryBuilder
import org.bouncycastle.openpgp.operator.jcajce.JcePublicKeyKeyEncryptionMethodGenerator
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Provider
import java.security.Security
import java.util.Date
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Real OpenPGP (RFC 4880) crypto backed by BouncyCastle bcpg.
 *
 * Replaces the legacy RSA/PEM "MAILCHAT_ENC" scheme with standard OpenPGP so keys are
 * interoperable with keys.openpgp.org and other OpenPGP tools.
 *
 * All crypto methods are blocking (CPU-bound) and must be invoked off the main thread
 * (e.g. Dispatchers.IO).
 */
object OpenPgpKeyService {

    private const val PREFS_NAME = "mailchat_openpgp"
    private const val KEY_SECRET = "openpgp_secret_key"
    private const val KEY_PUBLIC = "openpgp_public_key"
    private const val KEY_FINGERPRINT = "openpgp_fingerprint"
    private const val KEY_PASSPHRASE = "openpgp_passphrase"
    /**
     * Per-account identities: a JSON object mapping a lowercased email address to that account's
     * key ring (`{"public":..., "secret":..., "fingerprint":..., "pass":...}`). Lets every email
     * account have its own key pair so encrypted mail addressed to each account can be decrypted.
     * The legacy single identity (KEY_SECRET/...) remains as a fallback.
     */
    private const val KEY_IDENTITIES = "openpgp_identities"
    private const val PUBLIC_KEY_VERSION = 2
    private const val KEY_PEERS = "openpgp_peers"
    /** Email -> fingerprint of the key explicitly confirmed by the user. */
    private const val KEY_VERIFIED_PEERS = "openpgp_verified_peers"
    /** Observable version incremented whenever verified-peer state changes. */
    private val verifiedPeersVersionState = androidx.compose.runtime.mutableIntStateOf(0)
    val verifiedPeersVersion: Int get() = verifiedPeersVersionState.intValue
    private const val KEY_AUTO_LOOKUP = "openpgp_auto_lookup"
    private const val KEY_AUTO_WRITEBACK = "openpgp_auto_writeback"
    private const val KEY_AUTO_WRITEBACK_INBOX = "openpgp_auto_writeback_inbox"
    private const val KEY_ENCRYPT_SUBJECT = "openpgp_encrypt_subject"

    /** Prefix of an encrypted Subject header value (see [encryptSubject]). */
    const val SUBJECT_ENC_PREFIX = "ENC:"

    private const val KEY_SIZE = 3072
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEYSTORE_ALIAS = "mailchat_openpgp_passphrase_key"

    /**
     * Register the BouncyCastle JCE provider if not already present.
     *
     * The JCE-backed OpenPGP operators (e.g. [JcePublicKeyKeyEncryptionMethodGenerator]) perform
     * ECDH key agreement through the JCE. Android's built-in JCE handles RSA and NIST-curve ECDH,
     * but NOT X25519 (Curve25519) — that algorithm (`X25519withSHA256CKDF`) is only provided by
     * BouncyCastle. Without this registration, encrypting to a contact whose key uses an X25519
     * subkey fails with "Algorithm X25519withSHA256CKDF not available".
     */
    private fun ensureProvider() {
        ensureProviderRegistered()
    }

    /**
     * Register the BouncyCastle provider if needed and report whether it is now available.
     * Public so callers can log the provider state for diagnostics.
     */
    fun ensureProviderRegistered(): Boolean {
        val existing = Security.getProvider(BouncyCastleProvider.PROVIDER_NAME)
        if (existing != null) {
            // Some ROMs (e.g. HarmonyOS) pre-register a stripped-down BouncyCastle provider
            // under the name "BC" that lacks X25519WITHSHA256CKDF. Check whether the existing
            // provider actually supports the X25519 key agreement we need; if not, remove it
            // so the full BouncyCastle can be registered in its place.
            if (hasX25519CKDF(existing)) {
                return true
            }
            Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME)
        }
        Security.addProvider(BouncyCastleProvider())
        return Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) != null
    }

    private fun hasX25519CKDF(provider: Provider): Boolean {
        return provider.services.any {
            it.type == "KeyAgreement" && it.algorithm.equals("X25519WITHSHA256CKDF", ignoreCase = true)
        }
    }

    private var jceDiagnosticsDone = false

    /**
     * One-shot JCE diagnostics (per process) to pinpoint why
     * `KeyAgreement.getInstance("X25519withSHA256CKDF")` is reported as "not available"
     * on Android even though BouncyCastle is registered.
     *
     * The JCE framework silently skips a provider whose service class fails to load or
     * instantiate (e.g. NoClassDefFoundError) and then reports "not available", so the
     * real error is only visible when the SPI class is instantiated directly.
     *
     * Returns the diagnostic string on the first call, null afterwards.
     */
    fun jceDiagnosticsOnce(): String? {
        if (jceDiagnosticsDone) return null
        jceDiagnosticsDone = true
        val sb = StringBuilder()
        try {
            sb.append("providers: ")
            for (p in Security.getProviders()) {
                sb.append(p.name).append(" v").append(p.version).append("; ")
            }
            val bc = Security.getProvider(BouncyCastleProvider.PROVIDER_NAME)
            if (bc != null) {
                val kaAlgos = bc.services.filter { it.type == "KeyAgreement" }.map { it.algorithm }.sorted()
                sb.append(" | BC provider class: ").append(bc.javaClass.name)
                sb.append(" | BC version: ").append(bc.version)
                sb.append(" | BC KeyAgreement services: ").append(kaAlgos.size)
                    .append(" (X25519WITHSHA256CKDF present: ")
                    .append(kaAlgos.any { it.equals("X25519WITHSHA256CKDF", ignoreCase = true) })
                    .append(")")
                // Check whether the app's own BC SPI classes are loadable (distinguishes shadowing
                // by a system BC on the boot classpath from a full app-bundled BC).
                try {
                    Class.forName("org.bouncycastle.jcajce.provider.asymmetric.edec.KeyAgreementSpi\$X25519withSHA256CKDF")
                    sb.append(" | app BC SPI classes: loadable")
                } catch (e: ClassNotFoundException) {
                    sb.append(" | app BC SPI classes: NOT loadable (shadowed?)")
                }
            } else {
                sb.append(" | BC provider NOT registered")
            }
            try {
                val ka = javax.crypto.KeyAgreement.getInstance("X25519withSHA256CKDF")
                sb.append(" | KeyAgreement(X25519withSHA256CKDF) OK via ").append(ka.provider.name)
            } catch (t: Throwable) {
                sb.append(" | KeyAgreement(X25519withSHA256CKDF) FAILED: ").append(t)
            }
            try {
                javax.crypto.KeyAgreement.getInstance("X25519withSHA256CKDF", "BC")
                sb.append(" | KeyAgreement(..., \"BC\") OK")
            } catch (t: Throwable) {
                sb.append(" | KeyAgreement(..., \"BC\") FAILED: ").append(t)
            }
            try {
                val kpg = KeyPairGenerator.getInstance("X25519")
                sb.append(" | KeyPairGenerator(X25519) OK via ").append(kpg.provider.name)
            } catch (t: Throwable) {
                sb.append(" | KeyPairGenerator(X25519) FAILED: ").append(t)
            }
            // Direct SPI instantiation — surfaces the real error the JCE framework swallows.
            try {
                val cls = Class.forName("org.bouncycastle.jcajce.provider.asymmetric.edec.KeyAgreementSpi\$X25519withSHA256CKDF")
                val ctor = cls.getDeclaredConstructor()
                ctor.isAccessible = true
                ctor.newInstance()
                sb.append(" | direct SPI instantiation OK")
            } catch (t: Throwable) {
                sb.append(" | direct SPI instantiation FAILED: ").append(t)
            }
        } catch (t: Throwable) {
            sb.append(" | diagnostics error: ").append(t)
        }
        return sb.toString()
    }

    data class OpenPgpIdentity(
        val publicKeyArmored: String,
        val privateKeyArmored: String,
        val fingerprint: String
    )

    data class OpenPgpPeer(
        val email: String,
        val publicKeyArmored: String,
        val fingerprint: String
    )

    // ------------------------------------------------------------------
    // Identity (own key)
    // ------------------------------------------------------------------

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * True when the app can decrypt: either the legacy global identity exists or at least one
     * account has its own key pair (see [generateIdentityForAccount]).
     */
    fun hasIdentity(context: Context): Boolean =
        prefs(context).getString(KEY_SECRET, null) != null || listIdentityEmails(context).isNotEmpty()

    fun getFingerprint(context: Context): String =
        prefs(context).getString(KEY_FINGERPRINT, "") ?: ""

    fun getPublicKeyArmored(context: Context): String =
        prefs(context).getString(KEY_PUBLIC, "") ?: ""

    fun getSecretKeyArmored(context: Context): String =
        prefs(context).getString(KEY_SECRET, "") ?: ""

    /**
     * The passphrase protecting the secret key, decrypted from the Android Keystore.
     * Returns an empty string if no identity exists or the Keystore key is unavailable
     * (e.g. after restoring a backup on a different device).
     */
    fun getPassphrase(context: Context): String {
        migratePlaintextPassphrases(context)
        return decryptPassphrase(prefs(context).getString(KEY_PASSPHRASE, "") ?: "")
    }

    /**
     * The passphrase in its Keystore-encrypted form (for backup/restore). Legacy plaintext
     * entries are never exported.
     */
    fun getEncryptedPassphrase(context: Context): String {
        migratePlaintextPassphrases(context)
        val value = prefs(context).getString(KEY_PASSPHRASE, "") ?: ""
        return if (value.startsWith("plain:")) "" else value
    }

    /**
     * The email address to associate with the identity: the selected sender account if set,
     * otherwise the first account.
     */
    fun getKeyEmail(context: Context): String {
        val senderId = com.mailchat.util.SettingsUtils.getSenderAccountId(context)
        if (senderId > 0) {
            try {
                val db = com.mailchat.data.database.MailchatDatabase.getInstance(context)
                val account = kotlinx.coroutines.runBlocking { db.accountDao().getAccountById(senderId) }
                if (account != null) return account.emailAddress
            } catch (_: Exception) {
            }
        }
        return try {
            val db = com.mailchat.data.database.MailchatDatabase.getInstance(context)
            val account = kotlinx.coroutines.runBlocking { db.accountDao().getFirstAccount() }
            account?.emailAddress ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * The email address stored in the generated key's User ID ("" if no key exists or no
     * email can be parsed). This is the address the key was created for — it may differ
     * from [getKeyEmail] if the sender account changed after key generation.
     */
    fun getKeyEmailFromKey(context: Context): String {
        val pub = getPublicKeyArmored(context)
        if (pub.isBlank()) return ""
        return try {
            val ring = parsePublicKeyRing(pub)
            val userId = ring.publicKey.userIDs.asSequence().firstOrNull() ?: ""
            // User ID is "Name <email>" (RFC 2822) or a bare email.
            Regex("<([^>]+)>").find(userId)?.groupValues?.get(1)?.trim() ?: userId.trim()
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * Generate a fresh OpenPGP identity: an RSA primary key (sign) plus an RSA encryption
     * subkey, protected by [passphrase]. Pure — no persistence.
     */
    fun generate(userId: String, passphrase: String): OpenPgpIdentity {
        val (secretKeyRing, publicKeyRing) = generateKeyPair(normalizeUserId(userId), passphrase.toCharArray())
        val pubArmored = armorEncode(publicKeyRing.getEncoded())
        val secArmored = armorEncode(secretKeyRing.getEncoded())
        val fingerprint = fingerprintHex(publicKeyRing.publicKey.getFingerprint())
        return OpenPgpIdentity(pubArmored, secArmored, fingerprint)
    }

    // ------------------------------------------------------------------
    // Per-account identities (one key pair per email account)
    // ------------------------------------------------------------------

    /** The stored per-account identity map (email -> key ring), or an empty object. */
    private fun identitiesJson(context: Context): JSONObject {
        val raw = prefs(context).getString(KEY_IDENTITIES, null) ?: return JSONObject()
        return try {
            JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
    }

    private fun saveIdentitiesJson(context: Context, json: JSONObject) {
        prefs(context).edit().putString(KEY_IDENTITIES, json.toString()).apply()
    }

    /** One stored per-account identity (armored rings + Keystore-encrypted passphrase). */
    private data class IdentityEntry(
        val publicKeyArmored: String,
        val privateKeyArmored: String,
        val fingerprint: String,
        val passphraseEncrypted: String,
        val publicKeyVersion: Int
    )

    private fun getIdentityEntry(context: Context, email: String): IdentityEntry? {
        val key = email.trim().lowercase()
        if (key.isBlank()) return null
        val obj = identitiesJson(context).optJSONObject(key) ?: return null
        val secret = obj.optString("secret", "")
        if (secret.isBlank()) return null
        return IdentityEntry(
            publicKeyArmored = obj.optString("public", ""),
            privateKeyArmored = secret,
            fingerprint = obj.optString("fingerprint", ""),
            passphraseEncrypted = obj.optString("pass", ""),
            publicKeyVersion = obj.optInt("publicVersion", 0)
        )
    }

    /** All email addresses that have their own key pair (sorted). */
    fun listIdentityEmails(context: Context): List<String> {
        val json = identitiesJson(context)
        val keys = mutableListOf<String>()
        val it = json.keys()
        while (it.hasNext()) keys.add(it.next())
        return keys.sorted()
    }

    /** Whether [email] has its own key pair. */
    fun hasIdentityForAccount(context: Context, email: String): Boolean =
        getIdentityEntry(context, email) != null

    fun getSecretKeyArmoredForAccount(context: Context, email: String): String =
        getIdentityEntry(context, email)?.privateKeyArmored ?: ""

    fun getPublicKeyArmoredForAccount(context: Context, email: String): String {
        val entry = getIdentityEntry(context, email) ?: return ""
        if (entry.publicKeyVersion >= PUBLIC_KEY_VERSION) return entry.publicKeyArmored

        // Older imports stored only the primary public key. Rebuild the complete certificate
        // from the secret ring so existing installations also regain their encryption subkeys.
        // The version marker prevents repeated parsing and writes on subsequent reads.
        val repaired = runCatching { publicKeyArmoredFromSecretKey(entry.privateKeyArmored) }
            .getOrNull() ?: return entry.publicKeyArmored
        val key = email.trim().lowercase()
        val json = identitiesJson(context)
        json.optJSONObject(key)?.apply {
            put("public", repaired)
            put("publicVersion", PUBLIC_KEY_VERSION)
        }
        saveIdentitiesJson(context, json)
        return repaired
    }

    fun getFingerprintForAccount(context: Context, email: String): String =
        getIdentityEntry(context, email)?.fingerprint ?: ""

    /** The passphrase protecting [email]'s key pair ("" if the account has no key). */
    fun getPassphraseForAccount(context: Context, email: String): String {
        migratePlaintextPassphrases(context)
        return getIdentityEntry(context, email)?.let { decryptPassphrase(it.passphraseEncrypted) } ?: ""
    }

    /**
     * Generate a fresh OpenPGP key pair for the account [userId] and store it under that address
     * (in addition to the legacy global identity, which stays untouched). Returns the new identity.
     */
    fun generateIdentityForAccount(context: Context, userId: String, passphrase: String): OpenPgpIdentity {
        val identity = generate(userId, passphrase)
        val key = userId.trim().lowercase()
        val json = identitiesJson(context)
        json.put(
            key,
            JSONObject().apply {
                put("public", identity.publicKeyArmored)
                put("secret", identity.privateKeyArmored)
                put("fingerprint", identity.fingerprint)
                put("pass", encryptPassphrase(passphrase))
                put("publicVersion", PUBLIC_KEY_VERSION)
            }
        )
        saveIdentitiesJson(context, json)
        return identity
    }

    /** Remove the key pair stored for [email] (no-op if it has none). */
    fun deleteIdentityForAccount(context: Context, email: String) {
        val key = email.trim().lowercase()
        val json = identitiesJson(context)
        if (json.remove(key) != null) saveIdentitiesJson(context, json)
    }

    /**
     * JSON of per-account identities for config backup. Private keys and passphrases are excluded
     * by default; callers must explicitly opt in to exporting passphrase-protected private keys.
     */
    fun exportIdentitiesJson(context: Context, includeSecrets: Boolean = false): String {
        migratePlaintextPassphrases(context)
        val exported = JSONObject(identitiesJson(context).toString())
        val keys = mutableListOf<String>()
        val iterator = exported.keys()
        while (iterator.hasNext()) keys.add(iterator.next())
        for (key in keys) {
            val entry = exported.optJSONObject(key) ?: continue
            if (!includeSecrets) {
                entry.remove("secret")
                entry.remove("pass")
            } else if (entry.optString("pass", "").startsWith("plain:")) {
                entry.remove("pass")
            }
        }
        return if (exported.length() == 0) "" else exported.toString()
    }

    /**
     * Restores public per-account identity metadata. Private keys and passphrases are excluded
     * unless [includeSecrets] is explicitly requested; legacy plaintext passphrases are re-encrypted.
     */
    fun importIdentitiesJson(context: Context, json: String, includeSecrets: Boolean = false) {
        if (json.isBlank()) return
        try {
            val imported = JSONObject(json)
            val keys = mutableListOf<String>()
            val iterator = imported.keys()
            while (iterator.hasNext()) keys.add(iterator.next())
            for (key in keys) {
                val entry = imported.optJSONObject(key) ?: continue
                if (!includeSecrets) {
                    entry.remove("secret")
                    entry.remove("pass")
                    continue
                }
                val pass = entry.optString("pass", "")
                if (pass.startsWith("plain:")) {
                    val plaintext = decodePlaintextPassphrase(pass)
                    val encrypted = runCatching { encryptPassphrase(plaintext) }.getOrNull()
                    // Keep the imported legacy value if Keystore encryption fails.
                    if (!encrypted.isNullOrBlank()) entry.put("pass", encrypted)
                }
            }
            saveIdentitiesJson(context, imported)
        } catch (_: Exception) {
            // Ignore malformed backup data.
        }
    }

    /**
     * Every (secret key, passphrase) pair available for decryption: all per-account identities
     * followed by the legacy global identity. Decryption tries them in order and uses the first
     * one the message was encrypted for, so mail addressed to any of the user's accounts decrypts
     * without the caller having to know which account received it.
     */
    private fun allDecryptionKeys(context: Context): List<Pair<String, CharArray>> {
        migratePlaintextPassphrases(context)
        val pairs = mutableListOf<Pair<String, CharArray>>()
        val json = identitiesJson(context)
        val it = json.keys()
        while (it.hasNext()) {
            val obj = json.optJSONObject(it.next()) ?: continue
            val secret = obj.optString("secret", "")
            if (secret.isNotBlank()) {
                pairs.add(secret to decryptPassphrase(obj.optString("pass", "")).toCharArray())
            }
        }
        val globalSecret = prefs(context).getString(KEY_SECRET, null)
        if (!globalSecret.isNullOrBlank()) {
            pairs.add(globalSecret to getPassphrase(context).toCharArray())
        }
        return pairs
    }

    /**
     * Resolves the (secret key, passphrase) used for signing outgoing mail: the key pair of
     * [accountEmail] when given and present, otherwise the legacy global identity, otherwise the
     * first per-account key (so signing keeps working when only per-account keys exist).
     */
    private fun resolveSigningKey(context: Context, accountEmail: String?): Pair<String, CharArray> {
        migratePlaintextPassphrases(context)
        if (!accountEmail.isNullOrBlank()) {
            val entry = getIdentityEntry(context, accountEmail)
            if (entry != null) {
                return entry.privateKeyArmored to decryptPassphrase(entry.passphraseEncrypted).toCharArray()
            }
        }
        val globalSecret = prefs(context).getString(KEY_SECRET, null)
        if (!globalSecret.isNullOrBlank()) {
            return globalSecret to getPassphrase(context).toCharArray()
        }
        return allDecryptionKeys(context).firstOrNull()
            ?: throw IllegalStateException("No OpenPGP identity")
    }

    /**
     * Returns the complete public certificate for an armored secret key ring, including every
     * public subkey. Encoding only [PGPSecretKeyRing.getPublicKey] would discard encryption
     * subkeys and make later OpenPGP encryption fail.
     */
    fun publicKeyArmoredFromSecretKey(armored: String): String =
        armorEncode(parseSecretKeyRing(armored).toCertificate().encoded)

    /**
     * Imports a passphrase-protected OpenPGP secret key (armored, e.g. from a .asc file) and
     * stores it as the key pair of the account [email], replacing any key that account already
     * has. The [passphrase] is verified by extracting the private key; if it is wrong the import
     * fails and nothing is changed. Returns true on success.
     */
    fun importSecretKeyForAccount(context: Context, email: String, armored: String, passphrase: String): Boolean {
        return try {
            val secretKeyRing = parseSecretKeyRing(armored)
            // Verify the passphrase by extracting the primary key's private key. If the
            // passphrase is wrong this throws and nothing is changed.
            secretKeyRing.secretKey.extractPrivateKey(
                JcePBESecretKeyDecryptorBuilder().build(passphrase.toCharArray())
            )
            // Derive the complete public certificate, including all encryption subkeys.
            val pubArmored = publicKeyArmoredFromSecretKey(armored)
            val fingerprint = fingerprintHex(parsePublicKeyRing(pubArmored).publicKey.getFingerprint())
            val key = email.trim().lowercase()
            val json = identitiesJson(context)
            json.put(
                key,
                JSONObject().apply {
                    put("public", pubArmored)
                    put("secret", armored)
                    put("fingerprint", fingerprint)
                    put("pass", encryptPassphrase(passphrase))
                    put("publicVersion", PUBLIC_KEY_VERSION)
                }
            )
            saveIdentitiesJson(context, json)
            true
        } catch (e: Exception) {
            com.mailchat.ai.AppLogger.log(context, "OpenPGP key import for account failed: ${e.message}")
            false
        }
    }

    /**
     * Re-protects a secret key ring with a new passphrase and returns the re-armed armored
     * key ring. Used for export: the user chooses the passphrase of the exported file
     * (or removes protection entirely with a blank [newPassphrase]).
     *
     * [oldPassphrase] must be the passphrase currently protecting [armored] (for
     * app-generated keys: the one stored encrypted in the Android Keystore).
     * The fingerprint and all signatures stay unchanged.
     */
    fun reArmorSecretKey(armored: String, oldPassphrase: String, newPassphrase: String): String {
        ensureProvider()
        val ring = parseSecretKeyRing(armored)
        val decryptor = JcePBESecretKeyDecryptorBuilder().build(oldPassphrase.toCharArray())
        val encryptor: org.bouncycastle.openpgp.operator.PBESecretKeyEncryptor? =
            if (newPassphrase.isEmpty()) {
                // null → S2K usage 0 → unprotected secret key packet
                null
            } else {
                val digestProvider = JcaPGPDigestCalculatorProviderBuilder().build()
                val sha1 = digestProvider.get(HashAlgorithmTags.SHA1)
                JcePBESecretKeyEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256, sha1)
                    .build(newPassphrase.toCharArray())
            }
        val newRing = PGPSecretKeyRing.copyWithNewPassword(ring, decryptor, encryptor)
        return armorEncode(newRing.encoded)
    }

    /**
     * Whether MailChat may automatically look up a recipient's public key on keys.openpgp.org
     * when sending. Enabled by default.
     */
    fun isAutoLookupEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_LOOKUP, true)

    fun setAutoLookupEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_LOOKUP, enabled).apply()
    }

    /**
     * Whether encrypted sent emails are automatically replaced in the Sent folder with a
     * decrypted version (so all email clients can read them). Enabled by default.
     */
    fun isAutoWriteBackEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_WRITEBACK, true)

    fun setAutoWriteBackEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_WRITEBACK, enabled).apply()
    }

    /**
     * Whether encrypted incoming emails are additionally replaced in the INBOX with a
     * decrypted version (same Message-ID, date and headers, so threading keeps working).
     * Off by default: the original encrypted message is removed from the inbox, so this
     * is opt-in.
     */
    fun isAutoWriteBackInboxEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_WRITEBACK_INBOX, false)

    fun setAutoWriteBackInboxEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_WRITEBACK_INBOX, enabled).apply()
    }

    /**
     * Whether the email SUBJECT is encrypted as well (in addition to the body). Off by default.
     * The encrypted subject is stored in the Subject header as "ENC:" + base64(armored PGP
     * message) and is only readable by MailChat users whose private key matches; other email
     * clients see the encrypted blob.
     */
    fun isEncryptSubjectEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENCRYPT_SUBJECT, false)

    fun setEncryptSubjectEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENCRYPT_SUBJECT, enabled).apply()
    }

    /**
     * Result of publishing the own key to keys.openpgp.org.
     */
    enum class PublishResult {
        /** Key uploaded and a verification email was requested. The key only becomes
         *  findable by email address after the user clicks the link in that email. */
        VERIFICATION_SENT,
        /** Key uploaded, but the verification email could not be requested. */
        UPLOADED,
        /** The upload itself failed. */
        FAILED
    }

    /**
     * Publish the public key of the account [email] to keys.openpgp.org so others can find it
     * by email address.
     *
     * Uses the VKS API (see https://keys.openpgp.org/about/api):
     *  1. POST /vks/v1/upload         -> uploads the key, returns an opaque `token`
     *  2. POST /vks/v1/request-verify -> sends a verification email for the key's address
     *
     * The key is only findable by email address after the user clicks the link in the
     * verification email. Returns a [PublishResult]. Must be called off the main thread.
     */
    fun publishKeyForAccount(context: Context, email: String): PublishResult =
        publishPublicKey(context, getPublicKeyArmoredForAccount(context, email), email)

    /**
     * Publish [publicKey] to keys.openpgp.org. [accountEmail] is only used for a diagnostic log
     * line when it differs from the addresses contained in the key.
     */
    private fun publishPublicKey(context: Context, publicKey: String, accountEmail: String): PublishResult {
        if (publicKey.isBlank()) return PublishResult.FAILED

        // 1. Upload the key (JSON body, per the VKS API).
        val upload = postJson("https://keys.openpgp.org/vks/v1/upload", JSONObject().put("keytext", publicKey))
            ?: return PublishResult.FAILED
        val token = try { upload.optString("token") } catch (_: Exception) { "" }
        if (token.isBlank()) return PublishResult.UPLOADED

        // 2. Determine the email address(es) actually contained in the key. The upload
        //    response's "status" object is keyed by the key's email addresses. We MUST
        //    request verification for those: the server silently ignores (HTTP 200, no
        //    email sent) any address that is not part of the key. Using the account's
        //    current email here would fail whenever it differs from the key's User ID.
        val keyEmails = jsonKeyList(upload.optJSONObject("status"))
        if (keyEmails.isEmpty()) {
            com.mailchat.ai.AppLogger.log(context, "Publish: key has no email in its User ID – cannot request verification")
            return PublishResult.UPLOADED
        }
        if (accountEmail.isNotBlank() && keyEmails.none { it.equals(accountEmail, ignoreCase = true) }) {
            com.mailchat.ai.AppLogger.log(
                context,
                "Publish: account email $accountEmail not in key (key has $keyEmails) – verifying the key's own address"
            )
        }

        // 3. Request a verification email for the key's address(es).
        val addresses = JSONArray()
        keyEmails.forEach { addresses.put(it) }
        val verifyBody = JSONObject()
            .put("token", token)
            .put("addresses", addresses)
            .put("locale", JSONArray().put("de_DE").put("en"))
        val verify = postJson("https://keys.openpgp.org/vks/v1/request-verify", verifyBody)
            ?: return PublishResult.UPLOADED

        // 4. Confirm the server actually queued a verification email ("pending") or the
        //    address is already findable ("published").
        val status = jsonStatusValues(verify.optJSONObject("status"))
        val ok = status.contains("pending") || status.contains("published")
        com.mailchat.ai.AppLogger.log(context, "Publish: verification for $keyEmails -> $status")
        return if (ok) PublishResult.VERIFICATION_SENT else PublishResult.UPLOADED
    }

    /**
     * Delete the public key of the account [email] from keys.openpgp.org.
     *
     * Uses the VKS API (see https://keys.openpgp.org/about/api):
     *  POST /vks/v1/delete with the armored public key as `keytext`.
     *
     * Returns true if the server accepted the deletion (HTTP 2xx), false otherwise.
     * Must be called off the main thread.
     */
    fun deleteKeyFromDirectoryForAccount(context: Context, email: String): Boolean =
        deletePublicKeyFromDirectory(context, getPublicKeyArmoredForAccount(context, email))

    private fun deletePublicKeyFromDirectory(context: Context, publicKey: String): Boolean {
        if (publicKey.isBlank()) return false
        val response = postJson(
            "https://keys.openpgp.org/vks/v1/delete",
            JSONObject().put("keytext", publicKey)
        )
        com.mailchat.ai.AppLogger.log(context, "Delete key from keys.openpgp.org -> ${if (response != null) "ok" else "failed"}")
        return response != null
    }

    /** Returns the keys of a JSON object (used for the "status" map: email -> state). */
    private fun jsonKeyList(obj: JSONObject?): List<String> {
        if (obj == null) return emptyList()
        return try {
            val result = mutableListOf<String>()
            val it = obj.keys()
            while (it.hasNext()) result.add(it.next())
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Returns the values of a JSON object (used for the "status" map: email -> state). */
    private fun jsonStatusValues(obj: JSONObject?): List<String> {
        if (obj == null) return emptyList()
        return try {
            val result = mutableListOf<String>()
            val it = obj.keys()
            while (it.hasNext()) result.add(obj.optString(it.next()))
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * POST [body] as `application/json` to [url]. Returns the parsed JSON response, or null
     * on any error (non-2xx status, network failure, or unparseable body).
     */
    private fun postJson(url: String, body: JSONObject): JSONObject? {
        return try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("User-Agent", "JAEC/1.0")
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code in 200..299) {
                JSONObject(conn.inputStream.bufferedReader().readText())
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    // ------------------------------------------------------------------
    // Key generation
    // ------------------------------------------------------------------

    /**
     * Ensure the User ID is in RFC 2822 format ("Name <email>") so keys.openpgp.org (Hagrid)
     * can extract the email address. A bare email without angle brackets is NOT recognized as
     * an email by Hagrid (the upload "status" map comes back empty and no verification email
     * can be sent). If [userId] already contains angle brackets it is returned unchanged.
     */
    private fun normalizeUserId(userId: String): String {
        val trimmed = userId.trim()
        if (trimmed.contains("<") && trimmed.contains(">")) return trimmed
        val name = trimmed.substringBefore('@').ifBlank { "JAEC" }
        return "$name <$trimmed>"
    }

    private fun generateKeyPair(
        userId: String,
        passphrase: CharArray
    ): Pair<PGPSecretKeyRing, PGPPublicKeyRing> {
        ensureProvider()
        val signKeyPair = JcaPGPKeyPair(
            PublicKeyAlgorithmTags.RSA_GENERAL,
            KeyPairGenerator.getInstance("RSA").apply { initialize(KEY_SIZE) }.generateKeyPair(),
            Date()
        )
        val encKeyPair = JcaPGPKeyPair(
            PublicKeyAlgorithmTags.RSA_GENERAL,
            KeyPairGenerator.getInstance("RSA").apply { initialize(KEY_SIZE) }.generateKeyPair(),
            Date()
        )

        val digestProvider = JcaPGPDigestCalculatorProviderBuilder().build()
        // OpenPGP mandates SHA-1 for the secret-key checksum.
        val sha1: PGPDigestCalculator = digestProvider.get(HashAlgorithmTags.SHA1)
        val contentSigner = JcaPGPContentSignerBuilder(PublicKeyAlgorithmTags.RSA_GENERAL, HashAlgorithmTags.SHA256)
        val pbeEncryptor = JcePBESecretKeyEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256, sha1).build(passphrase)

        // Hashed subpackets for the primary key's self-signature: key flags and
        // creation time. Without the key-flags subpacket keys.openpgp.org (Hagrid)
        // rejects the key and extracts no email address from the User ID.
        val primarySubpackets = PGPSignatureSubpacketVector.fromSubpackets(
            arrayOf(
                KeyFlags(false, PGPKeyFlags.CAN_SIGN),
                SignatureCreationTime(true, Date())
            )
        )

        // NOTE: the first PGPKeyRingGenerator parameter is the certification level
        // (signature class of the User ID binding signature), NOT the key flags.
        val generator = PGPKeyRingGenerator(
            PGPSignature.POSITIVE_CERTIFICATION,
            signKeyPair,
            userId,
            sha1,
            primarySubpackets,
            null,
            contentSigner,
            pbeEncryptor
        )

        // Hashed subpackets for the encryption subkey's binding signature.
        val subkeySubpackets = PGPSignatureSubpacketVector.fromSubpackets(
            arrayOf(
                KeyFlags(false, PGPKeyFlags.CAN_ENCRYPT_COMMS),
                SignatureCreationTime(true, Date())
            )
        )
        generator.addSubKey(encKeyPair, subkeySubpackets, null)

        return Pair(generator.generateSecretKeyRing(), generator.generatePublicKeyRing())
    }

    // ------------------------------------------------------------------
    // Encryption
    // ------------------------------------------------------------------

    /**
     * Encrypt [plaintext] for the recipient identified by [recipientPublicKeyArmored]
     * (a standard armored OpenPGP public key). Returns an armored PGP MESSAGE.
     */
    fun encrypt(plaintext: String, recipientPublicKeyArmored: String): String {
        val encrypted = encryptData(plaintext.toByteArray(Charsets.UTF_8), "mailchat.txt", recipientPublicKeyArmored)
        return armorEncode(encrypted)
    }

    /**
     * Encrypt [plaintext] for ALL the given recipients (multi-recipient OpenPGP, encrypted but
     * NOT signed) and return an armored PGP MESSAGE.
     */
    fun encryptForRecipients(plaintext: String, recipientPublicKeys: List<String>): String {
        val keys = recipientPublicKeys.filter { it.isNotBlank() }
        if (keys.isEmpty()) throw IllegalArgumentException("No recipient public keys")
        val encrypted = encryptDataMulti(plaintext.toByteArray(Charsets.UTF_8), "mailchat.txt", keys)
        return armorEncode(encrypted)
    }

    /**
     * Encrypts [subject] for the given recipients and returns a single-line Subject header
     * value: "ENC:" + base64(armored PGP message). The subject is encrypted but NOT signed
     * (keeps the header short; the body carries the signature). Returns null when [subject]
     * is blank.
     */
    fun encryptSubject(context: Context, subject: String, recipientPublicKeys: List<String>): String? {
        if (subject.isBlank()) return null
        val armored = if (recipientPublicKeys.size > 1) {
            encryptForRecipients(subject, recipientPublicKeys)
        } else {
            encrypt(subject, recipientPublicKeys.first())
        }
        return SUBJECT_ENC_PREFIX +
            android.util.Base64.encodeToString(armored.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
    }

    /**
     * Decrypts an encrypted subject (see [encryptSubject]) with the stored identity. Returns
     * the plaintext subject, or null when [subject] is not an encrypted subject or decryption
     * fails (the caller then keeps the original value).
     */
    fun decryptSubject(context: Context, subject: String, senderPublicKeyArmored: String?): String? {
        if (!subject.startsWith(SUBJECT_ENC_PREFIX)) return null
        return try {
            val armored = String(
                android.util.Base64.decode(subject.removePrefix(SUBJECT_ENC_PREFIX), android.util.Base64.NO_WRAP),
                Charsets.UTF_8
            )
            decryptAndVerify(context, armored, senderPublicKeyArmored).plaintext
        } catch (e: Exception) {
            com.mailchat.ai.AppLogger.log(context, "Subject decrypt failed: ${e.message}")
            null
        }
    }

    /**
     * Encrypt [inputFile] for the recipient and write a binary OpenPGP message to [outputFile].
     * The original file name is stored in the literal data packet for restoration on decrypt.
     */
    fun encryptFile(inputFile: java.io.File, outputFile: java.io.File, recipientPublicKeyArmored: String): java.io.File {
        val data = inputFile.readBytes()
        val encrypted = encryptData(data, inputFile.name, recipientPublicKeyArmored)
        outputFile.writeBytes(encrypted)
        return outputFile
    }

    private fun encryptData(data: ByteArray, fileName: String, recipientPublicKeyArmored: String): ByteArray {
        ensureProvider()
        val ring = parsePublicKeyRing(recipientPublicKeyArmored)
        val encKey = findEncryptionKey(ring)

        val inner = ByteArrayOutputStream()
        val compOut: OutputStream = PGPCompressedDataGenerator(CompressionAlgorithmTags.ZLIB).open(inner)
        val litOut: OutputStream = PGPLiteralDataGenerator()
            .open(compOut, 'b', fileName, data.size.toLong(), Date())
        litOut.write(data)
        litOut.close()
        compOut.close()
        val innerData = inner.toByteArray()

        val message = ByteArrayOutputStream()
        val encGen = PGPEncryptedDataGenerator(JcePGPDataEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256))
        val keyGen = JcePublicKeyKeyEncryptionMethodGenerator(encKey)
        // X25519/X448 key agreement is only provided by BouncyCastle. Some ROMs (e.g. HarmonyOS)
        // pre-register a stripped-down "BC" provider that lacks it, so pin the generator to our
        // own provider that exposes BC's X25519/X448 SPIs (see MailChatX25519Provider).
        if (encKey.algorithm == PublicKeyAlgorithmTags.X25519 || encKey.algorithm == PublicKeyAlgorithmTags.X448) {
            keyGen.setProvider(MailChatX25519Provider())
        }
        encGen.addMethod(keyGen)
        val encOut: OutputStream = encGen.open(message, innerData.size.toLong())
        encOut.write(innerData)
        encOut.close()

        return message.toByteArray()
    }

    // ------------------------------------------------------------------
    // Decryption
    // ------------------------------------------------------------------

    /**
     * Decrypt an armored PGP MESSAGE using the stored identity. Tries every available key pair
     * (all per-account identities plus the legacy global one) and returns the plaintext of the
     * first identity the message was encrypted for.
     */
    fun decrypt(context: Context, armoredMessage: String): String {
        val keys = allDecryptionKeys(context)
        if (keys.isEmpty()) throw IllegalStateException("No OpenPGP identity")
        var lastError: Exception? = null
        for ((secret, pass) in keys) {
            try {
                return decrypt(armoredMessage, secret, pass)
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Decryption failed")
    }

    fun decrypt(context: Context, armoredMessage: String, passphrase: CharArray): String {
        val secretKeyArmored = prefs(context).getString(KEY_SECRET, "")
            ?: throw IllegalStateException("No OpenPGP identity")
        return decrypt(armoredMessage, secretKeyArmored, passphrase)
    }

    /**
     * Decrypt an armored PGP MESSAGE with the given secret key. Pure — no persistence.
     */
    fun decrypt(armoredMessage: String, secretKeyArmored: String, passphrase: CharArray): String =
        decryptData(armoredMessage.toByteArray(), secretKeyArmored, passphrase).first
            .let { String(it, Charsets.UTF_8) }

    /**
     * Decrypt an OpenPGP-encrypted [inputFile] using the stored identity and write the
     * plaintext to [outputFile]. Returns the file name recorded in the literal data packet
     * (the original name), or an empty string if unavailable.
     */
    fun decryptFile(inputFile: java.io.File, outputFile: java.io.File, context: Context): String {
        val keys = allDecryptionKeys(context)
        if (keys.isEmpty()) throw IllegalStateException("No OpenPGP identity")
        val data = inputFile.readBytes()
        var lastError: Exception? = null
        for ((secret, pass) in keys) {
            try {
                val (content, originalName) = decryptData(data, secret, pass)
                outputFile.writeBytes(content)
                return originalName
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Decryption failed")
    }

    /**
     * Decrypt OpenPGP [data] (armored or binary) with the given secret key.
     * Returns the plaintext bytes and the file name recorded in the literal data packet.
     */
    fun decryptData(
        data: ByteArray,
        secretKeyArmored: String,
        passphrase: CharArray
    ): Pair<ByteArray, String> {
        ensureProvider()
        val secretKeyRing = parseSecretKeyRing(secretKeyArmored)

        val decoderStream = PGPUtil.getDecoderStream(ByteArrayInputStream(data))
        val objectFactory = PGPObjectFactory(decoderStream, JcaKeyFingerprintCalculator())
        val first = objectFactory.nextObject()
        val encDataList = first as? PGPEncryptedDataList
            ?: objectFactory.nextObject() as? PGPEncryptedDataList
            ?: throw IllegalArgumentException("Not an OpenPGP encrypted message")

        var dataStream: InputStream? = null
        for (i in 0 until encDataList.size()) {
            val ed = encDataList.get(i)
            if (ed is PGPPublicKeyEncryptedData) {
                val secretKey = secretKeyRing.getSecretKey(ed.keyID)
                // A multi-recipient message contains one packet per recipient. This identity may
                // only match a later packet, so a missing key ID is not a reason to abort the loop.
                if (secretKey == null) continue
                val privateKey = secretKey.extractPrivateKey(JcePBESecretKeyDecryptorBuilder().build(passphrase))
                val factory = if (secretKey.publicKey.algorithm == PublicKeyAlgorithmTags.X25519 ||
                    secretKey.publicKey.algorithm == PublicKeyAlgorithmTags.X448
                ) {
                    JcePublicKeyDataDecryptorFactoryBuilder()
                        .setProvider(MailChatX25519Provider()).build(privateKey)
                } else {
                    JcePublicKeyDataDecryptorFactoryBuilder().build(privateKey)
                }
                dataStream = ed.getDataStream(factory)
                break
            }
        }
        check(dataStream != null) { "No matching private key for this message" }

        val decryptedBytes = dataStream.readBytes()
        val messageObj = PGPObjectFactory(ByteArrayInputStream(decryptedBytes), JcaKeyFingerprintCalculator()).nextObject()
        val literalData = if (messageObj is PGPCompressedData) {
            PGPObjectFactory(messageObj.dataStream, JcaKeyFingerprintCalculator()).nextObject() as PGPLiteralData
        } else {
            messageObj as PGPLiteralData
        }
        return Pair(literalData.inputStream.readBytes(), literalData.fileName)
    }

    /** Tries every stored identity, including per-account keys, for binary OpenPGP data. */
    fun decryptData(context: Context, data: ByteArray): Pair<ByteArray, String> {
        val keys = allDecryptionKeys(context)
        if (keys.isEmpty()) throw IllegalStateException("No OpenPGP identity")
        var lastError: Exception? = null
        for ((secret, pass) in keys) {
            try {
                return decryptData(data, secret, pass)
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Decryption failed")
    }

    // ------------------------------------------------------------------
    // Signing (sign + encrypt, and decrypt + verify)
    // ------------------------------------------------------------------

    /**
     * The result of verifying a message's OpenPGP signature.
     */
    enum class SignatureStatus {
        /** No signature check was performed (e.g. the message was not encrypted). */
        NOT_CHECKED,
        /** The signature is mathematically valid, but the sender key is not trusted. */
        VERIFIED,
        /** The signature is valid and the signer fingerprint was explicitly confirmed. */
        TRUSTED,
        /** The signature is valid, but no confirmed sender fingerprint is available. */
        UNVERIFIED,
        /** A signature is present but does not verify (tampered or wrong key). */
        INVALID,
        /** The message is encrypted but carries no signature. */
        NOT_SIGNED,
        /** The message is signed but the sender's public key is not available. */
        NO_KEY
    }

    /**
     * The result of [decryptAndVerify]: the decrypted plaintext plus the signature status and
     * (when verified) the signer's key fingerprint.
     */
    data class DecryptResult(
        val plaintext: String,
        val signatureStatus: SignatureStatus,
        val signerFingerprint: String
    )

    /**
     * Sign [plaintext] with the given secret key and encrypt it for the recipient identified by
     * [recipientPublicKeyArmored]. Returns an armored PGP MESSAGE.
     *
     * The message structure is:
     *   [PGPEncryptedDataList] -> [PGPCompressedData] -> [PGPOnePassSignature, PGPLiteralData, PGPSignature]
     *
     * The signature is a BINARY_DOCUMENT signature over the literal data, made with the secret
     * key's signing key (SHA-256). Pure — no persistence.
     */
    fun signAndEncrypt(
        plaintext: String,
        recipientPublicKeyArmored: String,
        secretKeyArmored: String,
        passphrase: CharArray
    ): String {
        ensureProvider()
        val data = plaintext.toByteArray(Charsets.UTF_8)
        val secretKeyRing = parseSecretKeyRing(secretKeyArmored)
        val recipientRing = parsePublicKeyRing(recipientPublicKeyArmored)
        val encKey = findEncryptionKey(recipientRing)

        // Use the secret key's signing key (fall back to the primary key).
        val signingKey = secretKeyRing.secretKeys.asSequence().firstOrNull { it.isSigningKey }
            ?: secretKeyRing.secretKey
        val privateKey = signingKey.extractPrivateKey(JcePBESecretKeyDecryptorBuilder().build(passphrase))

        val sigGen = PGPSignatureGenerator(
            JcaPGPContentSignerBuilder(PublicKeyAlgorithmTags.RSA_SIGN, HashAlgorithmTags.SHA256)
        )
        sigGen.init(PGPSignature.BINARY_DOCUMENT, privateKey)

        val inner = ByteArrayOutputStream()
        val compOut: OutputStream = PGPCompressedDataGenerator(CompressionAlgorithmTags.ZLIB).open(inner)
        sigGen.generateOnePassVersion(false).encode(compOut) // one-pass signature
        val litOut: OutputStream = PGPLiteralDataGenerator()
            .open(compOut, 'b', "mailchat.txt", data.size.toLong(), Date())
        litOut.write(data)
        sigGen.update(data)
        litOut.close()
        sigGen.generate().encode(compOut) // final signature
        compOut.close()
        val innerData = inner.toByteArray()

        val message = ByteArrayOutputStream()
        val encGen = PGPEncryptedDataGenerator(JcePGPDataEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256))
        val keyGen = JcePublicKeyKeyEncryptionMethodGenerator(encKey)
        // X25519/X448 key agreement is only provided by BouncyCastle (see encryptData).
        if (encKey.algorithm == PublicKeyAlgorithmTags.X25519 || encKey.algorithm == PublicKeyAlgorithmTags.X448) {
            keyGen.setProvider(MailChatX25519Provider())
        }
        encGen.addMethod(keyGen)
        val encOut: OutputStream = encGen.open(message, innerData.size.toLong())
        encOut.write(innerData)
        encOut.close()

        return armorEncode(message.toByteArray())
    }

    /**
     * Sign [plaintext] with the stored identity and encrypt it for the recipient identified by
     * [recipientPublicKeyArmored]. Convenience wrapper around [signAndEncrypt] that reads the
     * secret key and passphrase from the stored identity. When [accountEmail] is given and has
     * its own key pair, that key signs (see [resolveSigningKey]).
     */
    fun signAndEncryptForRecipient(
        context: Context,
        plaintext: String,
        recipientPublicKeyArmored: String,
        accountEmail: String? = null
    ): String {
        val (secretKeyArmored, pass) = resolveSigningKey(context, accountEmail)
        return signAndEncrypt(plaintext, recipientPublicKeyArmored, secretKeyArmored, pass)
    }

    /**
     * Sign [plaintext] with the stored identity and encrypt it for ALL the given recipients
     * (multi-recipient OpenPGP). Every recipient whose public key is in [recipientPublicKeys]
     * can decrypt the message. Used for group chats so each member with a key receives an
     * encrypted email. When [accountEmail] is given and has its own key pair, that key signs.
     */
    fun signAndEncryptForRecipients(
        context: Context,
        plaintext: String,
        recipientPublicKeys: List<String>,
        accountEmail: String? = null
    ): String {
        val (secretKeyArmored, pass) = resolveSigningKey(context, accountEmail)
        val keys = recipientPublicKeys.filter { it.isNotBlank() }
        if (keys.isEmpty()) throw IllegalArgumentException("No recipient public keys")
        return signAndEncryptMulti(plaintext, keys, secretKeyArmored, pass)
    }

    private fun signAndEncryptMulti(
        plaintext: String,
        recipientPublicKeys: List<String>,
        secretKeyArmored: String,
        passphrase: CharArray
    ): String {
        ensureProvider()
        val data = plaintext.toByteArray(Charsets.UTF_8)
        val secretKeyRing = parseSecretKeyRing(secretKeyArmored)
        val encKeys = recipientPublicKeys.map { findEncryptionKey(parsePublicKeyRing(it)) }

        val signingKey = secretKeyRing.secretKeys.asSequence().firstOrNull { it.isSigningKey }
            ?: secretKeyRing.secretKey
        val privateKey = signingKey.extractPrivateKey(JcePBESecretKeyDecryptorBuilder().build(passphrase))

        val sigGen = PGPSignatureGenerator(
            JcaPGPContentSignerBuilder(PublicKeyAlgorithmTags.RSA_SIGN, HashAlgorithmTags.SHA256)
        )
        sigGen.init(PGPSignature.BINARY_DOCUMENT, privateKey)

        val inner = ByteArrayOutputStream()
        val compOut: OutputStream = PGPCompressedDataGenerator(CompressionAlgorithmTags.ZLIB).open(inner)
        sigGen.generateOnePassVersion(false).encode(compOut)
        val litOut: OutputStream = PGPLiteralDataGenerator()
            .open(compOut, 'b', "mailchat.txt", data.size.toLong(), Date())
        litOut.write(data)
        sigGen.update(data)
        litOut.close()
        sigGen.generate().encode(compOut)
        compOut.close()
        val innerData = inner.toByteArray()

        val message = ByteArrayOutputStream()
        val encGen = PGPEncryptedDataGenerator(JcePGPDataEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256))
        for (encKey in encKeys) {
            val keyGen = JcePublicKeyKeyEncryptionMethodGenerator(encKey)
            if (encKey.algorithm == PublicKeyAlgorithmTags.X25519 || encKey.algorithm == PublicKeyAlgorithmTags.X448) {
                keyGen.setProvider(MailChatX25519Provider())
            }
            encGen.addMethod(keyGen)
        }
        val encOut: OutputStream = encGen.open(message, innerData.size.toLong())
        encOut.write(innerData)
        encOut.close()

        return armorEncode(message.toByteArray())
    }

    /**
     * Encrypt [inputFile] for ALL the given recipients (multi-recipient OpenPGP) and write a
     * binary OpenPGP message to [outputFile].
     */
    fun encryptFilesForRecipients(inputFile: java.io.File, outputFile: java.io.File, recipientPublicKeys: List<String>): java.io.File {
        val data = inputFile.readBytes()
        val keys = recipientPublicKeys.filter { it.isNotBlank() }
        if (keys.isEmpty()) throw IllegalArgumentException("No recipient public keys")
        val encrypted = encryptDataMulti(data, inputFile.name, keys)
        outputFile.writeBytes(encrypted)
        return outputFile
    }

    /**
     * Encrypts every attachment for all recipients. A separate directory per send prevents
     * same-named files from overwriting each other. The original file name is retained inside
     * the OpenPGP literal data packet and the transmitted name remains "name.gpg".
     */
    fun encryptAttachmentsForRecipients(
        context: Context,
        inputFiles: List<java.io.File>,
        recipientPublicKeys: List<String>
    ): List<java.io.File> = encryptAttachmentsForRecipients(
        context.cacheDir, inputFiles, recipientPublicKeys
    )

    /** Context-free variant used by local crypto tests and other send pipelines. */
    fun encryptAttachmentsForRecipients(
        cacheDir: java.io.File,
        inputFiles: List<java.io.File>,
        recipientPublicKeys: List<String>
    ): List<java.io.File> {
        if (inputFiles.isEmpty()) return emptyList()
        val keys = recipientPublicKeys.filter { it.isNotBlank() }
        require(keys.isNotEmpty()) { "No recipient public keys" }
        val sendDir = java.io.File(cacheDir, "enc_attachments/send_${System.nanoTime()}").apply { mkdirs() }
        return inputFiles.mapIndexed { index, input ->
            // Same-named attachments must not overwrite one another in a multi-attachment send.
            val fileDir = java.io.File(sendDir, index.toString()).apply { mkdirs() }
            val output = java.io.File(fileDir, "${input.name}.gpg")
            if (keys.size == 1) encryptFile(input, output, keys.first())
            else encryptFilesForRecipients(input, output, keys)
        }
    }

    private fun encryptDataMulti(data: ByteArray, fileName: String, recipientPublicKeys: List<String>): ByteArray {
        ensureProvider()
        val encKeys = recipientPublicKeys.map { findEncryptionKey(parsePublicKeyRing(it)) }

        val inner = ByteArrayOutputStream()
        val compOut: OutputStream = PGPCompressedDataGenerator(CompressionAlgorithmTags.ZLIB).open(inner)
        val litOut: OutputStream = PGPLiteralDataGenerator()
            .open(compOut, 'b', fileName, data.size.toLong(), Date())
        litOut.write(data)
        litOut.close()
        compOut.close()
        val innerData = inner.toByteArray()

        val message = ByteArrayOutputStream()
        val encGen = PGPEncryptedDataGenerator(JcePGPDataEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256))
        for (encKey in encKeys) {
            val keyGen = JcePublicKeyKeyEncryptionMethodGenerator(encKey)
            if (encKey.algorithm == PublicKeyAlgorithmTags.X25519 || encKey.algorithm == PublicKeyAlgorithmTags.X448) {
                keyGen.setProvider(MailChatX25519Provider())
            }
            encGen.addMethod(keyGen)
        }
        val encOut: OutputStream = encGen.open(message, innerData.size.toLong())
        encOut.write(innerData)
        encOut.close()

        return message.toByteArray()
    }

    /**
     * Decrypt an armored PGP MESSAGE with the stored identity and verify its signature against
     * [senderPublicKeyArmored] (the sender's public key). Returns a [DecryptResult] with the
     * plaintext, the signature status, and (when verified) the signer's fingerprint.
     *
     * If [senderPublicKeyArmored] is null/blank the signature (if any) cannot be checked and the
     * status is [SignatureStatus.NO_KEY].
     */
    fun decryptAndVerify(
        context: Context,
        armoredMessage: String,
        senderPublicKeyArmored: String?,
        senderEmail: String? = null
    ): DecryptResult {
        val keys = allDecryptionKeys(context)
        if (keys.isEmpty()) throw IllegalStateException("No OpenPGP identity")
        var lastError: Exception? = null
        for ((secret, pass) in keys) {
            try {
                val result = decryptAndVerify(armoredMessage, secret, pass, senderPublicKeyArmored)
                return applySignerTrust(context, senderEmail, result)
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Decryption failed")
    }

    private fun applySignerTrust(
        context: Context,
        senderEmail: String?,
        result: DecryptResult
    ): DecryptResult {
        if (result.signatureStatus != SignatureStatus.VERIFIED) return result
        val trusted = !senderEmail.isNullOrBlank() &&
            isTrustedSigner(context, senderEmail, result.signerFingerprint)
        return result.copy(
            signatureStatus = if (trusted) SignatureStatus.TRUSTED else SignatureStatus.UNVERIFIED
        )
    }

    /**
     * Decrypt an armored PGP MESSAGE with the given secret key and verify its signature against
     * [senderPublicKeyArmored]. Pure — no persistence.
     */
    fun decryptAndVerify(
        armoredMessage: String,
        secretKeyArmored: String,
        passphrase: CharArray,
        senderPublicKeyArmored: String?
    ): DecryptResult {
        ensureProvider()
        val secretKeyRing = parseSecretKeyRing(secretKeyArmored)

        val decoderStream = PGPUtil.getDecoderStream(ByteArrayInputStream(armoredMessage.toByteArray()))
        val objectFactory = PGPObjectFactory(decoderStream, JcaKeyFingerprintCalculator())
        val first = objectFactory.nextObject()
        val encDataList = first as? PGPEncryptedDataList
            ?: objectFactory.nextObject() as? PGPEncryptedDataList
            ?: throw IllegalArgumentException("Not an OpenPGP encrypted message")

        var dataStream: InputStream? = null
        for (i in 0 until encDataList.size()) {
            val ed = encDataList.get(i)
            if (ed is PGPPublicKeyEncryptedData) {
                val secretKey = secretKeyRing.getSecretKey(ed.keyID)
                if (secretKey == null) continue
                val privateKey = secretKey.extractPrivateKey(JcePBESecretKeyDecryptorBuilder().build(passphrase))
                val factory = if (secretKey.publicKey.algorithm == PublicKeyAlgorithmTags.X25519 ||
                    secretKey.publicKey.algorithm == PublicKeyAlgorithmTags.X448
                ) {
                    JcePublicKeyDataDecryptorFactoryBuilder()
                        .setProvider(MailChatX25519Provider()).build(privateKey)
                } else {
                    JcePublicKeyDataDecryptorFactoryBuilder().build(privateKey)
                }
                dataStream = ed.getDataStream(factory)
                break
            }
        }
        check(dataStream != null) { "No matching private key for this message" }

        val decryptedBytes = dataStream.readBytes()
        return parseSignedContent(decryptedBytes, senderPublicKeyArmored)
    }

    /**
     * Parse the decrypted OpenPGP content and verify its signature (if present) against
     * [senderPublicKeyArmored]. Returns a [DecryptResult].
     */
    private fun parseSignedContent(decryptedBytes: ByteArray, senderPublicKeyArmored: String?): DecryptResult {
        val objectFactory = PGPObjectFactory(ByteArrayInputStream(decryptedBytes), JcaKeyFingerprintCalculator())
        val obj = objectFactory.nextObject()
        if (obj is PGPCompressedData) {
            val innerFactory = PGPObjectFactory(obj.dataStream, JcaKeyFingerprintCalculator())
            val firstObj = innerFactory.nextObject()
            val onePass = when (firstObj) {
                is PGPOnePassSignatureList -> if (firstObj.size() > 0) firstObj.get(0) else null
                is PGPOnePassSignature -> firstObj
                else -> null
            }
            if (onePass == null) {
                // Encrypted but not signed.
                val literal = firstObj as PGPLiteralData
                return DecryptResult(String(literal.inputStream.readBytes(), Charsets.UTF_8), SignatureStatus.NOT_SIGNED, "")
            }
            val literal = innerFactory.nextObject() as PGPLiteralData
            val content = literal.inputStream.readBytes()
            val sigObj = innerFactory.nextObject()
            val finalSig = when (sigObj) {
                is PGPSignatureList -> if (sigObj.size() > 0) sigObj.get(0) else null
                is PGPSignature -> sigObj
                else -> null
            }
            if (finalSig == null) {
                return DecryptResult(String(content, Charsets.UTF_8), SignatureStatus.INVALID, "")
            }
            if (senderPublicKeyArmored.isNullOrBlank()) {
                return DecryptResult(String(content, Charsets.UTF_8), SignatureStatus.NO_KEY, "")
            }
            return try {
                val ring = parsePublicKeyRing(senderPublicKeyArmored)
                val signerKey = ring.publicKeys.asSequence().firstOrNull { it.keyID == finalSig.keyID }
                    ?: return DecryptResult(
                        String(content, Charsets.UTF_8),
                        SignatureStatus.INVALID,
                        ""
                    )
                finalSig.init(JcaPGPContentVerifierBuilderProvider(), signerKey)
                finalSig.update(content)
                val ok = finalSig.verify()
                DecryptResult(
                    String(content, Charsets.UTF_8),
                    if (ok) SignatureStatus.VERIFIED else SignatureStatus.INVALID,
                    fingerprintHex(signerKey.getFingerprint())
                )
            } catch (e: Exception) {
                DecryptResult(String(content, Charsets.UTF_8), SignatureStatus.INVALID, "")
            }
        } else if (obj is PGPLiteralData) {
            return DecryptResult(String(obj.inputStream.readBytes(), Charsets.UTF_8), SignatureStatus.NOT_SIGNED, "")
        }
        throw IllegalArgumentException("Unexpected PGP structure")
    }

    // ------------------------------------------------------------------
    // Cleartext signatures ("sign only, do not encrypt")
    // ------------------------------------------------------------------

    /** Marker of an OpenPGP cleartext signature block (inline "PGP SIGNED MESSAGE", RFC 4880 §7). */
    private const val CLEARTXT_BEGIN = "-----BEGIN PGP SIGNED MESSAGE-----"
    private const val CLEARTXT_SIG_BEGIN = "-----BEGIN PGP SIGNATURE-----"
    private const val CLEARTXT_SIG_END = "-----END PGP SIGNATURE-----"

    /** True when [content] carries an inline OpenPGP cleartext signature (signed, not encrypted). */
    fun isSignedContent(content: String): Boolean = content.contains(CLEARTXT_BEGIN)

    /**
     * Canonical text form per RFC 4880 §5.2.1: CRLF line endings and no trailing whitespace on any
     * line. This is the byte sequence a CANONICAL_TEXT_DOCUMENT signature is computed over. A
     * trailing newline terminates the last line and does not add an extra empty line.
     */
    private fun canonicalizeCleartext(text: String): ByteArray {
        val normalized = text.replace("\r\n", "\n").replace("\r", "\n")
        val lines = normalized.split("\n")
        val lineCount =
            if (normalized.isNotEmpty() && normalized.endsWith("\n")) lines.size - 1 else lines.size
        val sb = StringBuilder()
        for (idx in 0 until lineCount) {
            sb.append(lines[idx].trimEnd(' ', '\t')).append("\r\n")
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    /**
     * Sign [plaintext] with the stored identity and return an OpenPGP *cleartext signature*
     * (inline "PGP SIGNED MESSAGE"). The message stays fully readable — only a signature is added
     * — so it can be sent without encryption while still proving the sender's identity. When
     * [accountEmail] is given and has its own key pair, that key signs (see [resolveSigningKey]).
     */
    fun signCleartext(
        context: Context,
        plaintext: String,
        accountEmail: String? = null
    ): String {
        ensureProvider()
        val (secretKeyArmored, pass) = resolveSigningKey(context, accountEmail)
        val secretKeyRing = parseSecretKeyRing(secretKeyArmored)
        val signingKey = secretKeyRing.secretKeys.asSequence().firstOrNull { it.isSigningKey }
            ?: secretKeyRing.secretKey
        val privateKey = signingKey.extractPrivateKey(JcePBESecretKeyDecryptorBuilder().build(pass))

        val sigGen = PGPSignatureGenerator(
            JcaPGPContentSignerBuilder(PublicKeyAlgorithmTags.RSA_SIGN, HashAlgorithmTags.SHA256)
        )
        sigGen.init(PGPSignature.CANONICAL_TEXT_DOCUMENT, privateKey)
        // The signature covers the canonical text form of the message. The embedded text always
        // ends with a newline so the signature block starts on its own line.
        val embedded = if (plaintext.endsWith("\n")) plaintext else "$plaintext\n"
        sigGen.update(canonicalizeCleartext(embedded))
        val sig = sigGen.generate()

        // Armor the signature packet; ArmoredOutputStream detects the packet type and emits a
        // "-----BEGIN PGP SIGNATURE-----" block (with CRC) automatically.
        val sigOut = ByteArrayOutputStream()
        val armorOut = ArmoredOutputStream(sigOut)
        sig.encode(armorOut)
        armorOut.close()

        val sb = StringBuilder()
        sb.append(CLEARTXT_BEGIN).append('\n')
        sb.append("Hash: SHA256").append('\n')
        sb.append('\n')
        sb.append(embedded)
        sb.append(sigOut.toString("UTF-8"))
        return sb.toString()
    }

    /**
     * Verify the OpenPGP cleartext signature in [content] (an inline "PGP SIGNED MESSAGE") against
     * [senderPublicKeyArmored]. Returns a [DecryptResult] whose plaintext is the signed message
     * text (signature block stripped) and whose signatureStatus reflects the verification. When
     * [senderPublicKeyArmored] is null/blank the status is [SignatureStatus.NO_KEY].
     */
    fun verifyCleartextSignature(
        content: String,
        senderPublicKeyArmored: String?
    ): DecryptResult {
        ensureProvider()
        val beginIdx = content.indexOf(CLEARTXT_BEGIN)
        val sigBeginIdx = content.indexOf(CLEARTXT_SIG_BEGIN)
        val sigEndIdx = content.indexOf(CLEARTXT_SIG_END)
        if (beginIdx < 0 || sigBeginIdx < beginIdx || sigEndIdx < sigBeginIdx) {
            return DecryptResult(content, SignatureStatus.NOT_CHECKED, "")
        }
        // The signed text lies between the blank line after the headers and the signature block.
        var pos = beginIdx + CLEARTXT_BEGIN.length
        val nlAfterBegin = content.indexOf('\n', pos)
        if (nlAfterBegin < 0) return DecryptResult(content, SignatureStatus.INVALID, "")
        pos = nlAfterBegin + 1
        while (pos < content.length) {
            val nl = content.indexOf('\n', pos)
            val lineEnd = if (nl < 0) content.length else nl
            if (content.substring(pos, lineEnd).isBlank()) {
                pos = lineEnd + 1
                break
            }
            if (nl < 0) {
                pos = content.length
                break
            }
            pos = nl + 1
        }
        val text = if (pos < sigBeginIdx) content.substring(pos, sigBeginIdx) else ""
        if (senderPublicKeyArmored.isNullOrBlank()) {
            return DecryptResult(text, SignatureStatus.NO_KEY, "")
        }
        return try {
            val sigArmor = content.substring(sigBeginIdx, sigEndIdx + CLEARTXT_SIG_END.length)
            val decoderStream =
                PGPUtil.getDecoderStream(ByteArrayInputStream(sigArmor.toByteArray(Charsets.UTF_8)))
            val obj = PGPObjectFactory(decoderStream, JcaKeyFingerprintCalculator()).nextObject()
            val sig = when (obj) {
                is PGPSignature -> obj
                is PGPSignatureList -> if (obj.size() > 0) obj.get(0) else null
                else -> null
            } ?: return DecryptResult(text, SignatureStatus.INVALID, "")
            val ring = parsePublicKeyRing(senderPublicKeyArmored)
            val signerKey = ring.publicKeys.asSequence().firstOrNull { it.keyID == sig.keyID }
                ?: return DecryptResult(text, SignatureStatus.INVALID, "")
            sig.init(JcaPGPContentVerifierBuilderProvider(), signerKey)
            sig.update(canonicalizeCleartext(text))
            val ok = sig.verify()
            DecryptResult(
                text,
                if (ok) SignatureStatus.VERIFIED else SignatureStatus.INVALID,
                fingerprintHex(signerKey.getFingerprint())
            )
        } catch (e: Exception) {
            DecryptResult(text, SignatureStatus.INVALID, "")
        }
    }

    /** Context-aware variant: a valid signature is trusted only for a confirmed peer fingerprint. */
    fun verifyCleartextSignature(
        context: Context,
        content: String,
        senderPublicKeyArmored: String?,
        senderEmail: String
    ): DecryptResult {
        val result = verifyCleartextSignature(content, senderPublicKeyArmored)
        return applySignerTrust(context, senderEmail, result)
    }

    // ------------------------------------------------------------------
    // Key lookup (keys.openpgp.org)
    // ------------------------------------------------------------------

    /**
     * Fetch the public key for [email] from keys.openpgp.org. Returns the armored key or null
     * if the address has no published key (404) or the request fails.
     */
    fun fetchKeyByEmail(email: String, connectTimeoutMs: Int = 15000, readTimeoutMs: Int = 30000): String? {
        return try {
            val url = URL("https://keys.openpgp.org/vks/v1/by-email/" + URLEncoder.encode(email, "UTF-8"))
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.instanceFollowRedirects = false
            conn.connectTimeout = connectTimeoutMs
            conn.readTimeout = readTimeoutMs
            conn.setRequestProperty("User-Agent", "JAEC/1.0")
            val code = conn.responseCode
            if (code == 200) {
                val body = conn.inputStream.bufferedReader().readText()
                if (body.contains("BEGIN PGP PUBLIC KEY BLOCK")) body else null
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * The public key to use when encrypting for [email]. Only a key already stored for this
     * address is used. A keyserver response never replaces or creates a peer key: a new or
     * changed key must be explicitly imported. Fingerprint confirmation is required for trusted
     * signature badges, not silently granted by a keyserver response.
     */
    fun currentPeerKey(context: Context, email: String): String? {
        jceDiagnosticsOnce()?.let { com.mailchat.ai.AppLogger.log(context, "JCE diagnostics: $it") }
        val storedPeer = getPeer(context, email)
        val stored = storedPeer?.publicKeyArmored
        if (stored.isNullOrBlank() || !isAutoLookupEnabled(context)) return stored

        // Keep the lookup as a diagnostic freshness check, but never let its result change the
        // key used for encryption or signature verification.
        val fresh = fetchKeyByEmail(email, 5000, 8000)
        if (fresh.isNullOrBlank()) return stored
        return try {
            val freshFingerprint = fingerprintOfPublicKey(fresh)
            val storedFingerprint = fingerprintOfPublicKey(stored)
            if (freshFingerprint == null || storedFingerprint == null ||
                freshFingerprint != storedFingerprint
            ) {
                com.mailchat.ai.AppLogger.log(
                    context,
                    "Key check: published key for $email differs; stored key retained (confirmation required)"
                )
            }
            stored
        } catch (e: Exception) {
            com.mailchat.ai.AppLogger.log(
                context,
                "Key check: failed to parse fresh key for $email: ${e.message} -> using stored key"
            )
            stored
        }
    }

    // ------------------------------------------------------------------
    // Peer storage
    // ------------------------------------------------------------------

    fun getPeers(context: Context): List<OpenPgpPeer> {
        val json = prefs(context).getString(KEY_PEERS, "[]") ?: "[]"
        return parsePeers(json)
    }

    fun getPeer(context: Context, email: String): OpenPgpPeer? =
        getPeers(context).firstOrNull { it.email.equals(email, ignoreCase = true) }

    enum class PeerImportResult {
        IMPORTED,
        FINGERPRINT_MISMATCH,
        REPLACEMENT_REQUIRES_CONFIRMATION,
        INVALID_KEY
    }

    /**
     * Imports a public key only if its claimed fingerprint matches the fingerprint calculated
     * from the key itself. A different key for an existing address is never replaced unless
     * [allowReplace] was explicitly granted by the user.
     */
    fun importPeer(
        context: Context,
        peer: OpenPgpPeer,
        allowReplace: Boolean = false
    ): PeerImportResult {
        val email = peer.email.trim()
        if (email.isBlank()) return PeerImportResult.INVALID_KEY
        val actualFingerprint = fingerprintOfPublicKey(peer.publicKeyArmored)
            ?: return PeerImportResult.INVALID_KEY
        if (normalizeFingerprint(peer.fingerprint) != actualFingerprint) {
            return PeerImportResult.FINGERPRINT_MISMATCH
        }

        val existing = getPeer(context, email)
        if (existing != null && !isSamePeerKey(existing, actualFingerprint) && !allowReplace) {
            return PeerImportResult.REPLACEMENT_REQUIRES_CONFIRMATION
        }

        val sameKey = existing != null && isSamePeerKey(existing, actualFingerprint)
        if (!sameKey) clearVerifiedPeer(context, email)
        val peers = getPeers(context).toMutableList()
        peers.removeAll { it.email.equals(email, ignoreCase = true) }
        peers.add(peer.copy(email = email, fingerprint = actualFingerprint))
        prefs(context).edit().putString(KEY_PEERS, serializePeers(peers)).apply()
        return PeerImportResult.IMPORTED
    }

    /** Compatibility wrapper for callers that only need to add a new, unverified key. */
    fun addPeer(context: Context, peer: OpenPgpPeer) {
        importPeer(context, peer)
    }

    private fun isSamePeerKey(peer: OpenPgpPeer, actualFingerprint: String): Boolean =
        fingerprintOfPublicKey(peer.publicKeyArmored) == actualFingerprint &&
            normalizeFingerprint(peer.fingerprint) == actualFingerprint

    private fun verifiedPeersJson(context: Context): JSONObject {
        val raw = prefs(context).getString(KEY_VERIFIED_PEERS, "{}") ?: "{}"
        return try {
            JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
    }

    private fun saveVerifiedPeersJson(context: Context, json: JSONObject) {
        prefs(context).edit().putString(KEY_VERIFIED_PEERS, json.toString()).apply()
        verifiedPeersVersionState.intValue++
    }

    private fun clearVerifiedPeer(context: Context, email: String) {
        val json = verifiedPeersJson(context)
        if (json.remove(email.trim().lowercase()) != null) saveVerifiedPeersJson(context, json)
    }

    /** True only when the user confirmed this exact key fingerprint through a trusted channel. */
    fun isPeerVerified(context: Context, email: String): Boolean {
        val peer = getPeer(context, email) ?: return false
        val actual = fingerprintOfPublicKey(peer.publicKeyArmored) ?: return false
        if (normalizeFingerprint(peer.fingerprint) != actual) return false
        val confirmed = verifiedPeersJson(context).optString(email.trim().lowercase(), "")
        return normalizeFingerprint(confirmed) == actual
    }

    /**
     * Creation time of the currently verified peer key, or null when the contact is not verified.
     * The timestamp lets the chat upgrade an already valid signature to TRUSTED without
     * mistakenly trusting messages created with an older, replaced key.
     */
    fun verifiedPeerKeyCreationTime(context: Context, email: String): Long? {
        if (!isPeerVerified(context, email)) return null
        val peer = getPeer(context, email) ?: return null
        return try {
            parsePublicKeyRing(peer.publicKeyArmored).publicKey.creationTime.time
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Marks [email]'s current key as trusted only when [enteredFingerprint] matches both the
     * stored key and the fingerprint calculated from its public key.
     */
    fun markPeerVerified(context: Context, email: String, enteredFingerprint: String): Boolean {
        val peer = getPeer(context, email) ?: return false
        val actual = fingerprintOfPublicKey(peer.publicKeyArmored) ?: return false
        val entered = normalizeFingerprint(enteredFingerprint)
        if (entered.isBlank() || entered != actual || normalizeFingerprint(peer.fingerprint) != actual) {
            return false
        }
        val json = verifiedPeersJson(context)
        json.put(email.trim().lowercase(), actual)
        saveVerifiedPeersJson(context, json)
        return true
    }

    /** Checks the signer against the confirmed peer, not merely against a keyserver key. */
    fun isTrustedSigner(context: Context, email: String, signerFingerprint: String): Boolean {
        if (!isPeerVerified(context, email)) return false
        val peer = getPeer(context, email) ?: return false
        val actual = fingerprintOfPublicKey(peer.publicKeyArmored) ?: return false
        return normalizeFingerprint(signerFingerprint) == actual
    }

    fun removePeer(context: Context, email: String) {
        val peers = getPeers(context).filterNot { it.email.equals(email, ignoreCase = true) }
        prefs(context).edit().putString(KEY_PEERS, serializePeers(peers)).apply()
        clearVerifiedPeer(context, email)
    }

    private fun serializePeers(peers: List<OpenPgpPeer>): String {
        val sb = StringBuilder("[")
        peers.forEachIndexed { i, p ->
            if (i > 0) sb.append(",")
            val pub = p.publicKeyArmored.replace("\\", "\\\\").replace("\"", "\\\"")
            sb.append("""{"email":"${p.email}","pub":"$pub","fp":"${p.fingerprint}"}""")
        }
        sb.append("]")
        return sb.toString()
    }

    private fun parsePeers(json: String): List<OpenPgpPeer> {
        if (json.isBlank() || json == "[]") return emptyList()
        val result = mutableListOf<OpenPgpPeer>()
        val regex = Regex("""\{"email":"([^"]+)","pub":"((?:[^"\\]|\\.)*)","fp":"([^"]*)"\}""")
        for (match in regex.findAll(json)) {
            result.add(
                OpenPgpPeer(
                    email = match.groupValues[1],
                    publicKeyArmored = match.groupValues[2].replace("\\\"", "\"").replace("\\\\", "\\"),
                    fingerprint = match.groupValues[3]
                )
            )
        }
        return result
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    fun isEncryptedContent(content: String): Boolean =
        content.contains("BEGIN PGP MESSAGE")

    fun parsePublicKeyRing(armored: String): PGPPublicKeyRing {
        val decoderStream = PGPUtil.getDecoderStream(ByteArrayInputStream(armored.toByteArray()))
        val collection = PGPPublicKeyRingCollection(decoderStream, JcaKeyFingerprintCalculator())
        val rings = collection.getKeyRings()
        check(rings.hasNext()) { "No public key ring found" }
        return rings.next()
    }

    private fun parseSecretKeyRing(armored: String): PGPSecretKeyRing {
        val decoderStream = PGPUtil.getDecoderStream(ByteArrayInputStream(armored.toByteArray()))
        val collection = PGPSecretKeyRingCollection(decoderStream, JcaKeyFingerprintCalculator())
        val rings = collection.getKeyRings()
        check(rings.hasNext()) { "No secret key ring found" }
        return rings.next()
    }

    fun findEncryptionKey(ring: PGPPublicKeyRing): PGPPublicKey =
        ring.publicKeys.asSequence().firstOrNull { it.isEncryptionKey }
            ?: throw IllegalArgumentException(
                "OpenPGP key ring contains no encryption key (fingerprint=" +
                    fingerprintHex(ring.publicKey.getFingerprint()) + ")"
            )

    // ------------------------------------------------------------------
    // QR / NFC payload (carries the full armored OpenPGP public key)
    // ------------------------------------------------------------------

    fun getPublicKeyForQr(context: Context, email: String): String {
        // Prefer the account's own key pair (per-account keys) so the shared QR/NFC key matches
        // the account the recipient will send encrypted mail to; fall back to the legacy global
        // identity when the account has no key of its own.
        val pubKey = if (hasIdentityForAccount(context, email)) getPublicKeyArmoredForAccount(context, email)
        else getPublicKeyArmored(context)
        val storedFp = if (hasIdentityForAccount(context, email)) getFingerprintForAccount(context, email)
        else getFingerprint(context)
        val fp = fingerprintOfPublicKey(pubKey) ?: storedFp
        return "MAILCHAT_OG:$email:$fp:$pubKey"
    }

    /**
     * Parse a `MAILCHAT_OG:<email>:<fingerprint>:<armoredKey>` payload.
     * Returns (email, fingerprint, armoredPublicKey) or null if not in this format.
     */
    fun parseQrData(data: String): Triple<String, String, String>? {
        if (!data.startsWith("MAILCHAT_OG:")) return null
        val parts = data.split(":", limit = 4)
        if (parts.size >= 4 && parts[3].contains("BEGIN PGP PUBLIC KEY BLOCK")) {
            return Triple(parts[1], parts[2], parts[3].trim())
        }
        return null
    }

    // ------------------------------------------------------------------
    // Passphrase protection (Android Keystore)
    // ------------------------------------------------------------------

    private fun getOrCreateAesKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        // AndroidKeyStore requires a KeyGenParameterSpec. Besides selecting the alias, this
        // stores the generated key in the Keystore so later calls can retrieve it again.
        // The legacy kg.init(256) overload throws UnsupportedOperationException on Android.
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
        return KeyGenerator.getInstance("AES", ANDROID_KEYSTORE)
            .apply { init(spec) }
            .generateKey()
    }

    /** Keystore encryption deliberately has no plaintext fallback. */
    private fun encryptPassphrase(passphrase: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
        val combined = cipher.iv + cipher.doFinal(passphrase.toByteArray(Charsets.UTF_8))
        return "ks:" + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decodePlaintextPassphrase(encoded: String): String {
        require(encoded.startsWith("plain:")) { "Not a legacy plaintext passphrase" }
        return String(
            Base64.decode(encoded.removePrefix("plain:"), Base64.NO_WRAP),
            Charsets.UTF_8
        )
    }

    /** One-time, fail-closed migration of old `plain:` values to Keystore encryption. */
    private fun migratePlaintextPassphrases(context: Context) {
        val preferences = prefs(context)
        val global = preferences.getString(KEY_PASSPHRASE, "") ?: ""
        if (global.startsWith("plain:")) {
            val migrated = runCatching {
                encryptPassphrase(decodePlaintextPassphrase(global))
            }.getOrNull()
            // Never overwrite a legacy passphrase with an empty value if migration fails.
            if (!migrated.isNullOrBlank()) {
                preferences.edit().putString(KEY_PASSPHRASE, migrated).apply()
            }
        }

        val json = identitiesJson(context)
        val keys = mutableListOf<String>()
        val iterator = json.keys()
        while (iterator.hasNext()) keys.add(iterator.next())
        var changed = false
        for (key in keys) {
            val entry = json.optJSONObject(key) ?: continue
            val pass = entry.optString("pass", "")
            if (!pass.startsWith("plain:")) continue
            val migrated = runCatching {
                encryptPassphrase(decodePlaintextPassphrase(pass))
            }.getOrNull()
            // Keep the original value if Keystore encryption is unavailable. Removing it here
            // would make the stored OpenPGP secret key undecryptable.
            if (!migrated.isNullOrBlank()) {
                entry.put("pass", migrated)
                changed = true
            }
        }
        if (changed) saveIdentitiesJson(context, json)
    }

    private fun decryptPassphrase(encrypted: String): String {
        if (encrypted.isBlank()) return ""
        // Existing identities may still contain the legacy obfuscated plaintext value from
        // versions before Keystore migration. Keep reading it so a failed migration cannot
        // lock out the OpenPGP secret key. New passphrases are always Keystore-encrypted.
        if (encrypted.startsWith("plain:")) {
            return runCatching { decodePlaintextPassphrase(encrypted) }.getOrNull().orEmpty()
        }
        return try {
            val raw = if (encrypted.startsWith("ks:")) encrypted.removePrefix("ks:") else encrypted
            val combined = Base64.decode(raw, Base64.NO_WRAP)
            if (combined.size <= 12) return ""
            val iv = combined.copyOfRange(0, 12)
            val ct = combined.copyOfRange(12, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (e: Exception) {
            ""
        }
    }

    private fun armorEncode(data: ByteArray): String {
        val out = ByteArrayOutputStream()
        val armorOut = ArmoredOutputStream.builder().build(out)
        armorOut.write(data)
        armorOut.close()
        return out.toString("UTF-8")
    }

    /** Calculates the fingerprint from the key, rather than trusting a value supplied with it. */
    fun fingerprintOfPublicKey(armored: String): String? {
        if (armored.isBlank()) return null
        return try {
            fingerprintHex(parsePublicKeyRing(armored).publicKey.getFingerprint())
        } catch (_: Exception) {
            null
        }
    }

    /** Normalizes human-formatted fingerprints for comparison (spaces, colons and case). */
    fun normalizeFingerprint(fingerprint: String): String =
        fingerprint.replace(Regex("[\\s:-]"), "").uppercase()

    private fun fingerprintHex(fp: ByteArray): String = fp.joinToString("") { "%02X".format(it) }
}
