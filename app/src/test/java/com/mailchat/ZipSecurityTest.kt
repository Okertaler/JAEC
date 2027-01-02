package com.mailchat

import com.mailchat.util.ZipSecurity
import java.nio.file.Files
import org.junit.Test

class ZipSecurityTest {

    @Test
    fun `zip slip and prefix siblings are rejected`() {
        val root = Files.createTempDirectory("mailchat-zip").toFile()
        try {
            check(ZipSecurity.resolveEntry(root, "nested/file.txt") != null)
            check(ZipSecurity.resolveEntry(root, "../outside.txt") == null)
            check(ZipSecurity.resolveEntry(root, "/absolute.txt") == null)
            check(ZipSecurity.resolveEntry(root, "../${root.name}_evil/file.txt") == null)
            check(!ZipSecurity.isSafeEntryName("attachments/../config.json"))
            check(!ZipSecurity.isSafeEntryName("attachments\\..\\config.json"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `backup entries are allowlisted`() {
        check(ZipSecurity.isAllowedBackupEntry("config.json"))
        check(ZipSecurity.isAllowedBackupEntry("mailchat_database"))
        check(ZipSecurity.isAllowedBackupEntry("attachments/photo.jpg"))
        check(ZipSecurity.isAllowedBackupEntry("poll_images/image.jpg"))
        check(!ZipSecurity.isAllowedBackupEntry("unknown.txt"))
        check(!ZipSecurity.isAllowedBackupEntry("attachments/../../secret"))
    }

    @Test
    fun `archive filenames cannot contain paths`() {
        val name = ZipSecurity.safeFileName("../../etc/passwd")
        check(!name.contains('/'))
        check(!name.contains('\\'))
        check(!name.contains(".."))
        check(name.isNotBlank())
    }
}
