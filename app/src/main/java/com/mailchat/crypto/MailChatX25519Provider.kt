package com.mailchat.crypto

import java.security.Provider
import org.bouncycastle.jce.provider.BouncyCastleProvider

/**
 * A provider with BouncyCastle's complete JCE service set under our own name.
 *
 * Some ROMs pre-register a stripped-down BouncyCastle provider under the name "BC". Registering
 * another provider with that name is ignored, so the OpenPGP operators use this provider directly.
 * Copying the complete service set is important: X25519 key agreement alone is not enough, because
 * the OpenPGP generator also needs services such as Cipher.AESWrap for the session key.
 */
class MailChatX25519Provider : Provider(
    "MailChatX25519",
    1.0,
    "MailChat X25519/X448 and complete BouncyCastle JCE services"
) {
    init {
        BouncyCastleProvider().entries.forEach { entry ->
            // Copy every registration, including aliases and algorithm attributes. This avoids
            // hidden Android Provider.Service APIs while retaining the complete BC service set.
            put(entry.key, entry.value)
        }
    }
}
