package com.mailchat.data.database

import android.content.Context
import android.system.ErrnoException
import android.system.Os
import android.util.Base64
import com.mailchat.util.Secrets
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File
import java.io.IOException
import java.security.SecureRandom

/**
 * SQLCipher setup for the Room database.
 *
 * The passphrase is random 256-bit key material, Base64 encoded before it is stored in the
 * keystore-backed EncryptedSharedPreferences used by [Secrets]. The same UTF-8 passphrase is used
 * by Room and by the one-time plaintext migration, so both paths derive exactly the same key.
 */
object SqlCipherDatabase {
    const val DATABASE_NAME = "mailchat_database"

    private const val KEY_PREFERENCE = "database_sqlcipher_passphrase"
    private const val KEY_BYTES = 32
    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    @Volatile
    private var nativeLoaded = false

    /** Creates the Room open-helper factory and migrates an existing plaintext database once. */
    fun createOpenHelperFactory(context: Context): SupportOpenHelperFactory {
        loadNativeLibrary()
        val passphrase = getOrCreatePassphrase(context)
        migratePlaintextDatabase(context, passphrase)
        return SupportOpenHelperFactory(passphrase)
    }

    /**
     * Restores a database from a backup without destroying the current database on failure.
     * Plaintext backups from older versions are encrypted with the current device key first.
     * Encrypted backups must use the same key; otherwise the import is rejected.
     */
    fun restoreDatabase(context: Context, importedDatabase: File, targetDatabase: File) {
        loadNativeLibrary()
        if (!importedDatabase.isFile || importedDatabase.length() == 0L) {
            throw IOException("Backup database is empty")
        }
        val passphrase = getOrCreatePassphrase(context, importedDatabase)
        val parent = targetDatabase.parentFile
            ?: throw IOException("Database directory is unavailable")
        if (!parent.isDirectory && !parent.mkdirs()) {
            throw IOException("Could not create database directory")
        }

        val temporary = File.createTempFile("mailchat_database_restore_", ".db", parent)
        try {
            if (isPlaintextSqlite(importedDatabase)) {
                encryptPlaintextDatabase(importedDatabase, temporary, passphrase)
            } else {
                importedDatabase.copyTo(temporary, overwrite = true)
            }
            verifyEncryptedDatabase(temporary, passphrase)

            // Checkpoint the old database before removing its sidecar files. If the replacement
            // fails, the old main database remains usable and no uncheckpointed WAL is discarded.
            checkpointExistingDatabase(targetDatabase, passphrase)
            replaceDatabase(temporary, targetDatabase)
        } finally {
            temporary.delete()
        }
    }

    private fun loadNativeLibrary() {
        if (nativeLoaded) return
        synchronized(this) {
            if (!nativeLoaded) {
                System.loadLibrary("sqlcipher")
                nativeLoaded = true
            }
        }
    }

    private fun getOrCreatePassphrase(context: Context, vararg additionalDatabases: File): ByteArray {
        val appContext = context.applicationContext
        val existing = Secrets.getSecret(appContext, KEY_PREFERENCE)
        if (existing != null) return decodePassphrase(existing)

        val databases = arrayOf(appContext.getDatabasePath(DATABASE_NAME)) + additionalDatabases
        val encryptedDatabaseExists = databases.any { file ->
            file.isFile && file.length() > 0L && !isPlaintextSqlite(file)
        }
        if (encryptedDatabaseExists) {
            // Never generate a new key for an existing encrypted database: that would make its
            // data inaccessible and could lead to an accidental destructive migration.
            throw IllegalStateException("Database encryption key is missing")
        }

        val randomKey = ByteArray(KEY_BYTES)
        SecureRandom().nextBytes(randomKey)
        val encoded = Base64.encodeToString(randomKey, Base64.NO_WRAP)
        Secrets.putSecretSync(appContext, KEY_PREFERENCE, encoded)
        if (Secrets.getSecret(appContext, KEY_PREFERENCE) != encoded) {
            throw IllegalStateException("Could not verify database encryption key storage")
        }
        return encoded.toByteArray(Charsets.UTF_8)
    }

    private fun decodePassphrase(encoded: String): ByteArray {
        try {
            val decoded = Base64.decode(encoded, Base64.NO_WRAP)
            if (decoded.size != KEY_BYTES ||
                Base64.encodeToString(decoded, Base64.NO_WRAP) != encoded
            ) {
                throw IllegalArgumentException("Invalid key length")
            }
            return encoded.toByteArray(Charsets.UTF_8)
        } catch (e: IllegalArgumentException) {
            throw IllegalStateException("Invalid database encryption key", e)
        }
    }

    private fun migratePlaintextDatabase(context: Context, passphrase: ByteArray) {
        val databaseFile = context.getDatabasePath(DATABASE_NAME)
        if (!databaseFile.isFile || databaseFile.length() == 0L ||
            !isPlaintextSqlite(databaseFile)
        ) {
            return
        }

        checkpointPlaintextDatabase(databaseFile)
        val parent = databaseFile.parentFile
            ?: throw IOException("Database directory is unavailable")
        val temporary = File.createTempFile("mailchat_database_encrypt_", ".db", parent)
        try {
            encryptPlaintextDatabase(databaseFile, temporary, passphrase)
            verifyEncryptedDatabase(temporary, passphrase)
            replaceDatabase(temporary, databaseFile)
        } finally {
            temporary.delete()
        }
    }

    /** Uses sqlcipher_export as recommended by SQLCipher for plaintext-to-encrypted migration. */
    private fun encryptPlaintextDatabase(sourceFile: File, targetFile: File, passphrase: ByteArray) {
        val source = SQLiteDatabase.openDatabase(
            sourceFile.absolutePath,
            ByteArray(0),
            null,
            SQLiteDatabase.OPEN_READWRITE,
            null
        )
        try {
            val userVersion = source.rawQuery("PRAGMA user_version", null).use { cursor ->
                if (!cursor.moveToFirst()) throw IOException("Could not read database version")
                cursor.getInt(0)
            }
            val alias = "encrypted_db"
            val target = sqlLiteral(targetFile.absolutePath)
            val key = sqlLiteral(String(passphrase, Charsets.UTF_8))
            source.execSQL("ATTACH DATABASE $target AS $alias KEY $key")
            try {
                source.rawExecSQL("SELECT sqlcipher_export('$alias')")
                // sqlcipher_export intentionally does not copy user_version.
                source.execSQL("PRAGMA $alias.user_version = $userVersion")
            } finally {
                source.execSQL("DETACH DATABASE $alias")
            }
        } finally {
            source.close()
        }
    }

    private fun verifyEncryptedDatabase(file: File, passphrase: ByteArray) {
        if (isPlaintextSqlite(file)) {
            throw IOException("Migrated database is still plaintext")
        }
        val database = SQLiteDatabase.openDatabase(
            file.absolutePath,
            passphrase,
            null,
            SQLiteDatabase.OPEN_READWRITE,
            null
        )
        try {
            database.rawQuery("SELECT count(*) FROM sqlite_schema", null).use { cursor ->
                if (!cursor.moveToFirst()) throw IOException("Could not read migrated database")
            }
            val status = database.rawQuery("PRAGMA cipher_status", null).use { cursor ->
                if (!cursor.moveToFirst()) throw IOException("Could not verify database encryption")
                cursor.getInt(0)
            }
            if (status != 1) throw IOException("Database encryption verification failed")
        } finally {
            database.close()
        }
    }

    private fun checkpointExistingDatabase(file: File, passphrase: ByteArray) {
        if (!file.isFile || file.length() == 0L) return
        if (isPlaintextSqlite(file)) {
            checkpointPlaintextDatabase(file)
        } else {
            checkpointEncryptedDatabase(file, passphrase)
        }
    }

    private fun checkpointPlaintextDatabase(file: File) {
        val database = android.database.sqlite.SQLiteDatabase.openDatabase(
            file.absolutePath,
            null,
            android.database.sqlite.SQLiteDatabase.OPEN_READWRITE
        )
        try {
            checkpoint(database)
        } finally {
            database.close()
        }
    }

    private fun checkpointEncryptedDatabase(file: File, passphrase: ByteArray) {
        val database = SQLiteDatabase.openDatabase(
            file.absolutePath,
            passphrase,
            null,
            SQLiteDatabase.OPEN_READWRITE,
            null
        )
        try {
            // Force the key to be checked before any sidecar file is removed.
            database.rawQuery("SELECT count(*) FROM sqlite_schema", null).use { cursor ->
                if (!cursor.moveToFirst()) throw IOException("Could not unlock current database")
            }
            checkpoint(database)
        } finally {
            database.close()
        }
    }

    private fun checkpoint(database: android.database.sqlite.SQLiteDatabase) {
        database.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { cursor ->
            if (cursor.moveToFirst() && cursor.getInt(0) != 0) {
                throw IOException("Could not checkpoint database")
            }
        }
    }

    private fun checkpoint(database: SQLiteDatabase) {
        database.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { cursor ->
            if (cursor.moveToFirst() && cursor.getInt(0) != 0) {
                throw IOException("Could not checkpoint database")
            }
        }
    }

    /** Atomically replaces the main file after its old WAL/journal sidecars are removed. */
    private fun replaceDatabase(source: File, target: File) {
        deleteSidecars(target)
        try {
            // Both files are in the same app-private database directory. Os.rename replaces the
            // destination atomically on Android's Linux filesystem.
            Os.rename(source.absolutePath, target.absolutePath)
        } catch (e: ErrnoException) {
            throw IOException("Could not replace database", e)
        }
    }

    private fun deleteSidecars(databaseFile: File) {
        listOf("-wal", "-shm", "-journal").forEach { suffix ->
            val sidecar = File(databaseFile.parentFile, databaseFile.name + suffix)
            if (sidecar.exists() && !sidecar.delete()) {
                throw IOException("Could not remove database sidecar")
            }
        }
    }

    private fun isPlaintextSqlite(file: File): Boolean {
        if (!file.isFile || file.length() < SQLITE_HEADER.size) return false
        return file.inputStream().buffered().use { input ->
            val header = ByteArray(SQLITE_HEADER.size)
            var offset = 0
            while (offset < header.size) {
                val count = input.read(header, offset, header.size - offset)
                if (count < 0) break
                offset += count
            }
            offset == header.size && header.contentEquals(SQLITE_HEADER)
        }
    }

    private fun sqlLiteral(value: String): String = "'${value.replace("'", "''")}'"
}
