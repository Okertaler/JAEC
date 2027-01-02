package com.mailchat.util

import java.io.File

/** Shared ZIP entry validation. No Android dependencies, so the rules are unit-testable. */
object ZipSecurity {

    const val MAX_ENTRIES: Int = 2_000
    const val MAX_ENTRY_BYTES: Long = 512L * 1024L * 1024L
    const val MAX_TOTAL_BYTES: Long = 2L * 1024L * 1024L * 1024L

    /** ZIP entries must be relative, normalized paths without traversal or platform separators. */
    fun isSafeEntryName(name: String): Boolean {
        if (name.isBlank() || name.length > 1_024 || name.contains('\u0000') ||
            name.contains('\\') || name.startsWith('/') || name.contains(':')
        ) {
            return false
        }
        return name.split('/').all { segment ->
            segment.isNotEmpty() && segment != "." && segment != ".."
        }
    }

    /** Resolves an entry below [root], rejecting prefix siblings and symlink escapes. */
    fun resolveEntry(root: File, entryName: String): File? {
        if (!isSafeEntryName(entryName)) return null
        val rootCanonical = root.canonicalFile
        val target = File(rootCanonical, entryName).canonicalFile
        return if (isWithin(rootCanonical, target)) target else null
    }

    /** True when [file] is strictly below [root] after canonicalization. */
    fun isWithin(root: File, file: File): Boolean {
        val rootPath = root.canonicalFile.path
        val filePath = file.canonicalFile.path
        val prefix = if (rootPath.endsWith(File.separator)) rootPath else rootPath + File.separator
        return filePath.startsWith(prefix)
    }

    /** Only entries that a MailChat config backup is allowed to contain. */
    fun isAllowedBackupEntry(name: String): Boolean {
        if (!isSafeEntryName(name)) return false
        return name == "config.json" || name == "mailchat_database" ||
            name.startsWith("attachments/") || name.startsWith("poll_images/") ||
            name.startsWith("compose_attachments/")
    }

    /** Produces a single safe filename for one extracted archive entry. */
    fun safeFileName(name: String): String {
        val base = name.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = base.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .replace("..", "_")
            .trim('.')
            .take(120)
        return cleaned.ifBlank { "attachment_${Integer.toHexString(name.hashCode())}.bin" }
    }
}
