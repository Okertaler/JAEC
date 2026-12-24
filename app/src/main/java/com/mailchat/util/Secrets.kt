package com.mailchat.util

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Small string-secret store backed directly by Android Keystore.
 *
 * Values are stored as `ks1:` + base64(IV || AES-256-GCM ciphertext) in a private
 * SharedPreferences file. The key never leaves Android Keystore and a fresh IV is generated
 * for every value. Existing EncryptedSharedPreferences values are migrated lazily and only
 * after the new value has been committed successfully.
 */
object Secrets {

    private const val PREFS_FILE = "mailchat_secrets_keystore"
    private const val KEY_ALIAS = "mailchat_secrets_aes_gcm"
    private const val PREFIX = "ks1:"
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val sealed = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.getEncoder().encodeToString(sealed)
    }

    private fun decrypt(stored: String): String {
        require(stored.startsWith(PREFIX)) { "Unknown secret format" }
        val data = Base64.getDecoder().decode(stored.removePrefix(PREFIX))
        require(data.size > IV_BYTES) { "Invalid encrypted secret" }
        val iv = data.copyOfRange(0, IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(GCM_TAG_BITS, iv))
        val plain = cipher.doFinal(data, IV_BYTES, data.size - IV_BYTES)
        return String(plain, Charsets.UTF_8)
    }

    fun getSecret(context: Context, key: String): String? {
        val stored = prefs(context).getString(key, null)
        if (stored != null) {
            // A damaged new value must not fall back to an older secret and resurrect it.
            return runCatching { decrypt(stored) }.getOrNull()
        }
        val legacy = LegacySecretsMigration.get(context, key) ?: return null
        putSecretSync(context, key, legacy)
        return legacy
    }

    fun putSecret(context: Context, key: String, value: String) {
        putSecretSync(context, key, value)
    }

    /** Persists a key before the database is switched over; apply() could lose it on a crash. */
    fun putSecretSync(context: Context, key: String, value: String) {
        val encrypted = encrypt(value)
        val stored = prefs(context).edit().putString(key, encrypted).commit()
        if (!stored) throw IllegalStateException("Could not persist secret")
        LegacySecretsMigration.remove(context, key)
    }

    fun removeSecret(context: Context, key: String) {
        prefs(context).edit().remove(key).apply()
        LegacySecretsMigration.remove(context, key)
    }

    fun accountPasswordKey(accountId: Long): String = "account_pw_$accountId"
}
