package com.mailchat.util

import org.bouncycastle.crypto.engines.AESEngine
import org.bouncycastle.crypto.modes.GCMBlockCipher
import org.bouncycastle.crypto.params.KeyParameter
import org.bouncycastle.crypto.params.ParametersWithIV
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.EOFException
import java.io.File
import java.nio.file.Files

class BackupCryptoTest {

    @Test
    fun currentFormatRoundTripAndWrongPassword() {
        val dir = Files.createTempDirectory("mailchat-backup-crypto").toFile()
        try {
            val input = File(dir, "input.txt").apply { writeText("Vertrauliche Nachricht\n") }
            val encrypted = File(dir, "backup.enc")
            val password = "a strong backup password"
            BackupCrypto.encryptFile(input, encrypted, password)

            val header = BackupCrypto.readHeader(encrypted, password)
            assertFalse(header.legacy)
            assertTrue(header.payloadOffset > BackupCrypto.LEGACY_HEADER_BYTES)
            val output = File(dir, "output.txt")
            val count = BackupCrypto.decryptFile(encrypted, output, header, 1024 * 1024)
            assertEquals(input.readText(), output.readText())
            assertEquals(input.length(), count)

            val wrongHeader = BackupCrypto.readHeader(encrypted, "wrong password")
            try {
                BackupCrypto.decryptFile(encrypted, File(dir, "wrong.txt"), wrongHeader, 1024 * 1024)
                fail("Wrong password must fail GCM authentication")
            } catch (_: Exception) {
                // Expected: the authentication tag does not match.
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun legacyFormatRemainsReadable() {
        val dir = Files.createTempDirectory("mailchat-backup-legacy").toFile()
        try {
            val password = "legacy password"
            val salt = ByteArray(BackupCrypto.SALT_LENGTH) { (it + 1).toByte() }
            val iv = ByteArray(BackupCrypto.IV_LENGTH) { (it + 20).toByte() }
            val key = BackupCrypto.deriveKey(password, salt, BackupCrypto.LEGACY_PBKDF2_ITERATIONS)
            val plaintext = "Altes Backup\n".toByteArray(Charsets.UTF_8)
            val legacy = File(dir, "legacy.enc")
            val gcm = GCMBlockCipher(AESEngine())
            gcm.init(true, ParametersWithIV(KeyParameter(key.encoded), iv))
            val outBuf = ByteArray(plaintext.size + 16)
            legacy.outputStream().use { out ->
                out.write(salt)
                out.write(iv)
                val n = gcm.processBytes(plaintext, 0, plaintext.size, outBuf, 0)
                out.write(outBuf, 0, n)
                val finalLen = gcm.doFinal(outBuf, 0)
                out.write(outBuf, 0, finalLen)
            }

            val header = BackupCrypto.readHeader(legacy, password)
            assertTrue(header.legacy)
            assertEquals(BackupCrypto.LEGACY_HEADER_BYTES.toLong(), header.payloadOffset)
            val output = File(dir, "legacy-output.txt")
            BackupCrypto.decryptFile(legacy, output, header, 1024 * 1024)
            assertEquals("Altes Backup\n", output.readText())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun truncatedHeaderIsRejected() {
        val dir = Files.createTempDirectory("mailchat-backup-truncated").toFile()
        try {
            val file = File(dir, "short.enc").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            try {
                BackupCrypto.readHeader(file, "password")
                fail("Truncated header must be rejected")
            } catch (_: EOFException) {
                // Expected.
            }
        } finally {
            dir.deleteRecursively()
        }
    }
}
