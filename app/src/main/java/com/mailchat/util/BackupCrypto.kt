package com.mailchat.util

import org.bouncycastle.crypto.engines.AESEngine
import org.bouncycastle.crypto.modes.GCMBlockCipher
import org.bouncycastle.crypto.params.KeyParameter
import org.bouncycastle.crypto.params.ParametersWithIV
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Versioned, streaming AES-GCM backup encryption with backward-compatible KDF detection. */
internal object BackupCrypto {
    const val SALT_LENGTH = 16
    const val IV_LENGTH = 12
    const val KEY_LENGTH = 256
    const val LEGACY_PBKDF2_ITERATIONS = 100_000
    const val PBKDF2_ITERATIONS = 600_000
    const val LEGACY_HEADER_BYTES = SALT_LENGTH + IV_LENGTH

    private val FORMAT_MAGIC = "MCHKDF1\u0000".toByteArray(Charsets.US_ASCII)
    private val NEW_HEADER_BYTES = FORMAT_MAGIC.size + LEGACY_HEADER_BYTES

    internal data class BackupHeader(
        val key: SecretKeySpec,
        val iv: ByteArray,
        val payloadOffset: Long,
        val legacy: Boolean
    )

    /** Writes the current format: magic + salt + IV + AES-GCM ciphertext/tag. */
    fun encryptFile(inputFile: File, outputFile: File, password: String) {
        val salt = ByteArray(SALT_LENGTH).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_LENGTH).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(password, salt, PBKDF2_ITERATIONS)
        val gcm = GCMBlockCipher(AESEngine())
        gcm.init(true, ParametersWithIV(KeyParameter(key.encoded), iv))
        val buffer = ByteArray(8192)
        val outBuf = ByteArray(buffer.size + 16)
        outputFile.outputStream().buffered().use { out ->
            out.write(FORMAT_MAGIC)
            out.write(salt)
            out.write(iv)
            inputFile.inputStream().use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    if (read > 0) {
                        val n = gcm.processBytes(buffer, 0, read, outBuf, 0)
                        out.write(outBuf, 0, n)
                    }
                }
            }
            val finalLen = gcm.doFinal(outBuf, 0)
            if (finalLen > 0) out.write(outBuf, 0, finalLen)
            out.flush()
        }
    }

    /** Reads either the current header or the original salt+IV header and derives its key. */
    fun readHeader(file: File, password: String): BackupHeader {
        val prefix = ByteArray(NEW_HEADER_BYTES)
        val count = file.inputStream().use { input ->
            var offset = 0
            while (offset < prefix.size) {
                val read = input.read(prefix, offset, prefix.size - offset)
                if (read < 0) break
                offset += read
            }
            offset
        }
        if (count < LEGACY_HEADER_BYTES) throw EOFException("Backup header is truncated")

        val current = count >= FORMAT_MAGIC.size &&
            prefix.copyOf(FORMAT_MAGIC.size).contentEquals(FORMAT_MAGIC)
        val saltOffset = if (current) FORMAT_MAGIC.size else 0
        val required = saltOffset + LEGACY_HEADER_BYTES
        if (count < required) throw EOFException("Backup header is truncated")

        val salt = prefix.copyOfRange(saltOffset, saltOffset + SALT_LENGTH)
        val iv = prefix.copyOfRange(saltOffset + SALT_LENGTH, required)
        val iterations = if (current) PBKDF2_ITERATIONS else LEGACY_PBKDF2_ITERATIONS
        return BackupHeader(
            key = deriveKey(password, salt, iterations),
            iv = iv,
            payloadOffset = required.toLong(),
            legacy = !current
        )
    }

    /** Streams and authenticates a backup, returning the decrypted byte count. */
    fun decryptFile(file: File, outputFile: File, header: BackupHeader, maxBytes: Long): Long {
        val gcm = GCMBlockCipher(AESEngine())
        gcm.init(false, ParametersWithIV(KeyParameter(header.key.encoded), header.iv))
        val buffer = ByteArray(8192)
        val outBuf = ByteArray(buffer.size + 16)
        var decryptedBytes = 0L
        file.inputStream().use { input ->
            skipFully(input, header.payloadOffset)
            outputFile.outputStream().buffered().use { output ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    if (read > 0) {
                        val n = gcm.processBytes(buffer, 0, read, outBuf, 0)
                        decryptedBytes += n
                        if (decryptedBytes > maxBytes) {
                            throw SecurityException("Decrypted backup exceeds the size limit")
                        }
                        output.write(outBuf, 0, n)
                    }
                }
                // doFinal verifies the GCM tag and therefore rejects a wrong password/tampering.
                val finalLen = gcm.doFinal(outBuf, 0)
                decryptedBytes += finalLen
                if (decryptedBytes > maxBytes) {
                    throw SecurityException("Decrypted backup exceeds the size limit")
                }
                if (finalLen > 0) output.write(outBuf, 0, finalLen)
                output.flush()
            }
        }
        return decryptedBytes
    }

    private fun skipFully(input: InputStream, bytes: Long) {
        var remaining = bytes
        val buffer = ByteArray(8192)
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (read < 0) throw EOFException("Backup payload is truncated")
            remaining -= read
        }
    }

    internal fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH)
        try {
            return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
