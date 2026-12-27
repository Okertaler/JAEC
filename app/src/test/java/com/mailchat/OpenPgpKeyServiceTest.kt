package com.mailchat

import com.mailchat.crypto.OpenPgpKeyService
import org.junit.Assume
import org.junit.Test
import java.io.File

/**
 * Exercises the production OpenPgpKeyService crypto path (Context-free):
 *  - identity generation (RSA sign primary + RSA encrypt subkey)
 *  - encrypt to a public key
 *  - decrypt with the secret key
 *  - fetch a real key by email from keys.openpgp.org
 */
class OpenPgpKeyServiceTest {

    @Test
    fun `generate encrypt decrypt round trip via service`() {
        val passphrase = "service-passphrase-42"
        val identity = OpenPgpKeyService.generate("Mailchat <mail@mailchat.local>", passphrase)

        check(identity.fingerprint.length == 40) { "Bad fingerprint: ${identity.fingerprint}" }
        check(identity.publicKeyArmored.contains("BEGIN PGP PUBLIC KEY BLOCK")) { "Public key not armored" }
        check(identity.privateKeyArmored.contains("BEGIN PGP PRIVATE KEY BLOCK")) { "Secret key not armored" }

        val plaintext = "Produktionstest: OpenPGP via OpenPgpKeyService äöü"
        val encrypted = OpenPgpKeyService.encrypt(plaintext, identity.publicKeyArmored)
        check(encrypted.contains("BEGIN PGP MESSAGE")) { "Encryption did not produce a PGP MESSAGE" }
        check(!encrypted.contains(plaintext)) { "Plaintext leaked into ciphertext" }

        val decrypted = OpenPgpKeyService.decrypt(encrypted, identity.privateKeyArmored, passphrase.toCharArray())
        check(decrypted == plaintext) { "Round-trip mismatch: $decrypted" }

        // Importing a secret key must retain its public encryption subkey. The old primary-key-only
        // import made findEncryptionKey() fail with "Sequence contains no element...".
        val importedPublic = OpenPgpKeyService.publicKeyArmoredFromSecretKey(identity.privateKeyArmored)
        val importedRing = OpenPgpKeyService.parsePublicKeyRing(importedPublic)
        check(OpenPgpKeyService.findEncryptionKey(importedRing).isEncryptionKey) {
            "Imported public certificate lost its encryption subkey"
        }
        val importedEncrypted = OpenPgpKeyService.encrypt(plaintext, importedPublic)
        val importedDecrypted = OpenPgpKeyService.decrypt(
            importedEncrypted, identity.privateKeyArmored, passphrase.toCharArray()
        )
        check(importedDecrypted == plaintext) { "Imported public certificate round-trip failed" }
    }

    @Test
    fun `wrong passphrase fails to decrypt`() {
        val identity = OpenPgpKeyService.generate("Mailchat <mail@mailchat.local>", "right-pass")
        val encrypted = OpenPgpKeyService.encrypt("secret", identity.publicKeyArmored)
        var threw = false
        try {
            OpenPgpKeyService.decrypt(encrypted, identity.privateKeyArmored, "wrong-pass".toCharArray())
        } catch (e: Exception) {
            threw = true
        }
        check(threw) { "Decryption with wrong passphrase should fail" }
    }

    @Test
    fun `fetch key by email from openpgp org`() {
        val fetched = OpenPgpKeyService.fetchKeyByEmail("joey@kitenet.net")
        // keys.openpgp.org rate-limits (HTTP 429) or is unreachable: skip instead of failing.
        Assume.assumeTrue("keys.openpgp.org unreachable or rate-limited – skipping network test", fetched != null)
        val armored = fetched!!
        val ring = OpenPgpKeyService.parsePublicKeyRing(armored)
        val fp = ring.publicKey.getFingerprint().joinToString("") { "%02X".format(it) }
        check(fp == "E85A5F63B31D24C1EBF0D81CC910D9222512E3C7") { "Fingerprint mismatch: $fp" }
    }

    @Test
    fun `encrypt and decrypt file round trip preserves content and name`() {
        val identity = OpenPgpKeyService.generate("Mailchat <mail@mailchat.local>", "file-pass")
        val content = byteArrayOf(0, 1, 2, 3, 'A'.code.toByte(), 'B'.code.toByte(), 255.toByte(), 0)

        val inputFile = File.createTempFile("mailchat_test", ".bin")
        val encFile = File.createTempFile("mailchat_test", ".gpg")
        try {
            inputFile.writeBytes(content)
            OpenPgpKeyService.encryptFile(inputFile, encFile, identity.publicKeyArmored)
            check(encFile.length() > 0) { "Encrypted file is empty" }
            check(!encFile.readBytes().contentEquals(content)) { "Ciphertext equals plaintext" }

            val (decrypted, originalName) = OpenPgpKeyService.decryptData(
                encFile.readBytes(), identity.privateKeyArmored, "file-pass".toCharArray()
            )
            check(decrypted.contentEquals(content)) { "File round-trip content mismatch" }
            check(originalName == inputFile.name) { "Original name mismatch: $originalName" }
        } finally {
            inputFile.delete()
            encFile.delete()
        }
    }

    @Test
    fun `attachments are encrypted by default with unique names`() {
        val identity = OpenPgpKeyService.generate("Mailchat <mail@mailchat.local>", "attachments-pass")
        val cacheDir = File.createTempFile("mailchat-cache", "").apply {
            delete()
            mkdirs()
        }
        val first = File(cacheDir, "same.txt").apply { writeText("first secret") }
        val secondDir = File(cacheDir, "second").apply { mkdirs() }
        val second = File(secondDir, "same.txt").apply { writeText("second secret") }
        try {
            val encrypted = OpenPgpKeyService.encryptAttachmentsForRecipients(
                cacheDir, listOf(first, second), listOf(identity.publicKeyArmored)
            )
            check(encrypted.size == 2)
            check(encrypted[0].name == "same.txt.gpg")
            check(encrypted[1].name == "same.txt.gpg")
            check(encrypted[0].absolutePath != encrypted[1].absolutePath)
            encrypted.zip(listOf(first, second)).forEach { (enc, original) ->
                check(!enc.readBytes().contentEquals(original.readBytes()))
                val (plain, name) = OpenPgpKeyService.decryptData(
                    enc.readBytes(), identity.privateKeyArmored, "attachments-pass".toCharArray()
                )
                check(plain.contentEquals(original.readBytes()))
                check(name == original.name)
            }
        } finally {
            cacheDir.deleteRecursively()
        }
    }

    @Test
    fun `new identity signs and verifies round trip`() {
        val passphrase = "signature-passphrase"
        val identity = OpenPgpKeyService.generate("Signer <signer@mailchat.local>", passphrase)
        val encrypted = OpenPgpKeyService.signAndEncrypt(
            "signierte Nachricht",
            identity.publicKeyArmored,
            identity.privateKeyArmored,
            passphrase.toCharArray()
        )
        val result = OpenPgpKeyService.decryptAndVerify(
            encrypted,
            identity.privateKeyArmored,
            passphrase.toCharArray(),
            identity.publicKeyArmored
        )
        check(result.plaintext == "signierte Nachricht")
        check(result.signatureStatus == OpenPgpKeyService.SignatureStatus.VERIFIED)
    }

    @Test
    fun `multi recipient data decrypts with a later recipient packet`() {
        val first = OpenPgpKeyService.generate("First <first@mailchat.local>", "first-pass")
        val second = OpenPgpKeyService.generate("Second <second@mailchat.local>", "second-pass")
        val plaintext = "verschlüsselte Umfrageantwort"
        val encrypted = OpenPgpKeyService.encryptForRecipients(
            plaintext,
            listOf(first.publicKeyArmored, second.publicKeyArmored)
        )

        // The second identity is intentionally not the first recipient packet. A correct
        // multi-recipient implementation must skip the first packet and find its own key.
        val (decrypted, _) = OpenPgpKeyService.decryptData(
            encrypted.toByteArray(Charsets.UTF_8),
            second.privateKeyArmored,
            "second-pass".toCharArray()
        )
        check(String(decrypted, Charsets.UTF_8) == plaintext)
    }
}
