@file:Suppress("DEPRECATION")

package com.mailchat.util

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Read-only legacy bridge used only while existing installations migrate to [Secrets]'s
 * Android-Keystore format. It is deliberately isolated so no new code uses the deprecated
 * AndroidX Security Crypto APIs.
 */
@Suppress("DEPRECATION")
internal object LegacySecretsMigration {

    private const val LEGACY_FILE = "mailchat_secrets"

    private fun prefs(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context.applicationContext,
            LEGACY_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun get(context: Context, key: String): String? = runCatching {
        prefs(context).getString(key, null)
    }.getOrNull()

    fun remove(context: Context, key: String) {
        runCatching { prefs(context).edit().remove(key).apply() }
    }
}
