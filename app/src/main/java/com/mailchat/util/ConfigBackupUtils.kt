package com.mailchat.util

import android.content.Context
import com.mailchat.data.database.MailchatDatabase
import com.mailchat.data.database.SqlCipherDatabase
import com.mailchat.data.model.EmailAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportResult(
    val needsRestart: Boolean = false
)

object ConfigBackupUtils {

    suspend fun exportConfig(context: Context, password: String, includeAttachments: Boolean = false): File = withContext(Dispatchers.IO) {
        val json = buildJson(context)
        val ts = System.currentTimeMillis()
        // Stream the zip and the encryption to disk instead of holding everything in memory.
        // The attachments can be hundreds of MB, which previously caused an OutOfMemoryError.
        val zipFile = File(context.cacheDir, "mailchat_config_$ts.zip")
        createZipFile(context, json, zipFile, includeAttachments)
        val outFile = File(context.filesDir, "mailchat_config_$ts.enc")
        BackupCrypto.encryptFile(zipFile, outFile, password)
        zipFile.delete()
        outFile
    }

    suspend fun importConfig(context: Context, file: File, password: String): Result<ImportResult> = withContext(Dispatchers.IO) {
        try {
            // Validate the file size up front so the user gets a clear message instead of a
            // cryptic decryption error.
            val fileSize = file.length()
            if (fileSize > ZipSecurity.MAX_TOTAL_BYTES + 1024L * 1024L ||
                fileSize > context.cacheDir.usableSpace
            ) {
                throw SecurityException("Backup file exceeds the import size limit")
            }
            if (fileSize < BackupCrypto.LEGACY_HEADER_BYTES) {
                val err = IllegalStateException("Backup file is too small ($fileSize bytes) — not a valid MailChat backup. Please select the exported .enc file again.")
                android.util.Log.e("MailchatImport", "importConfig: file too small (size=$fileSize)")
                com.mailchat.ai.AppLogger.log(context, "Config import failed: file too small ($fileSize bytes)")
                return@withContext Result.failure(err)
            }
            android.util.Log.i("MailchatImport", "importConfig: file size=$fileSize")
            // The header identifies the KDF version. Decryption remains streaming so large
            // backups do not cause an OutOfMemoryError; old salt+IV files remain supported.
            val backupHeader = BackupCrypto.readHeader(file, password)
            val decryptedFile = File(context.cacheDir, "import_decrypted_${System.currentTimeMillis()}")
            try {
                BackupCrypto.decryptFile(file, decryptedFile, backupHeader, ZipSecurity.MAX_TOTAL_BYTES)
                if (isZipFile(decryptedFile)) {
                    restoreFromZipFile(context, decryptedFile)
                    Result.success(ImportResult(needsRestart = true))
                } else {
                    if (decryptedFile.length() > 16L * 1024L * 1024L) {
                        throw SecurityException("JSON backup exceeds the size limit")
                    }
                    val jsonStr = decryptedFile.readText(Charsets.UTF_8)
                    val json = JSONObject(jsonStr)
                    restoreFromJson(context, json)
                    Result.success(ImportResult(needsRestart = false))
                }
            } finally {
                decryptedFile.delete()
            }
        } catch (e: Exception) {
            // Do not persist paths, file contents, or stack traces that may contain mail data.
            android.util.Log.e("MailchatImport", "importConfig failed: ${e.javaClass.simpleName}")
            com.mailchat.ai.AppLogger.log(context, "Config import failed: ${e.javaClass.simpleName}")
            Result.failure(e)
        }
    }

    private fun isZipFile(file: File): Boolean {
        if (file.length() < 4) return false
        file.inputStream().use { input ->
            val header = ByteArray(4)
            readFully(input, header)
            return header[0] == 0x50.toByte() &&
                header[1] == 0x4B.toByte() &&
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()
        }
    }

    /** Reads exactly [dest.size] bytes from [input] into [dest], throwing on premature EOF. */
    private fun readFully(input: java.io.InputStream, dest: ByteArray) {
        var offset = 0
        while (offset < dest.size) {
            val n = input.read(dest, offset, dest.size - offset)
            if (n == -1) throw java.io.EOFException("Unexpected end of stream")
            offset += n
        }
    }

    private suspend fun buildJson(context: Context): JSONObject {
        val root = JSONObject()
        root.put("version", 2)

        val passwords = JSONObject()
        try {
            val db = MailchatDatabase.getInstance(context)
            val accounts = db.accountDao().getAllAccounts().first()
            for (account in accounts) {
                val pw = Secrets.getSecret(context, Secrets.accountPasswordKey(account.id))
                    ?: account.passwordEncrypted
                if (pw.isNotBlank()) {
                    passwords.put(account.id.toString(), pw)
                }
            }
        } catch (_: Exception) {}
        root.put("accountPasswords", passwords)

        val settings = JSONObject()
        settings.put("darkMode", SettingsUtils.getDarkMode(context))
        settings.put("maxEmailSizeMb", SettingsUtils.getMaxEmailSizeMb(context))
        settings.put("syncPeriodDays", SettingsUtils.getSyncPeriodDays(context))
        settings.put("syncIntervalMinutes", SettingsUtils.getSyncIntervalMinutes(context))
        settings.put("signature", SettingsUtils.getSignature(context))
        settings.put("smtpProvider", SettingsUtils.getSmtpProvider(context))
        settings.put("imapPushEnabled", SettingsUtils.isImapPushEnabled(context))
        settings.put("aiEnabled", SettingsUtils.getAiEnabled(context))
        settings.put("aiAutoProcess", SettingsUtils.getAiAutoProcess(context))
        settings.put("aiProvider", SettingsUtils.getAiProvider(context))
        settings.put("aiModel", SettingsUtils.getAiModel(context))
        settings.put("openAiEndpoint", SettingsUtils.getOpenAiEndpoint(context))
        settings.put("openAiModel", SettingsUtils.getOpenAiModel(context))
        val openAiKey = SettingsUtils.getOpenAiApiKey(context)
        if (openAiKey.isNotBlank()) settings.put("openAiApiKey", openAiKey)
        settings.put("senderAccountId", SettingsUtils.getSenderAccountId(context))
        settings.put("language", LanguageUtils.getLanguage(context))
        // Additional settings (previously not backed up).
        settings.put("encryptedKeySignature", SettingsUtils.getEncryptedKeySignature(context))
        settings.put("openAiContextSize", SettingsUtils.getOpenAiContextSize(context))
        settings.put("openpgpAutoLookup", com.mailchat.crypto.OpenPgpKeyService.isAutoLookupEnabled(context))
        settings.put("openpgpWriteBackSent", com.mailchat.crypto.OpenPgpKeyService.isAutoWriteBackEnabled(context))
        settings.put("openpgpWriteBackInbox", com.mailchat.crypto.OpenPgpKeyService.isAutoWriteBackInboxEnabled(context))
        settings.put("openpgpEncryptSubject", com.mailchat.crypto.OpenPgpKeyService.isEncryptSubjectEnabled(context))
        // Further settings (previously not backed up).
        settings.put("aiAutoRealNames", SettingsUtils.getAiAutoRealNames(context))
        settings.put("widgetOpenMode", SettingsUtils.getWidgetOpenMode(context))
        settings.put("widgetContentMode", SettingsUtils.getWidgetContentMode(context))
        settings.put("widgetTransparency", SettingsUtils.getWidgetTransparency(context))
        settings.put("widgetFontSize", SettingsUtils.getWidgetFontSize(context))
        val phishingBlacklist = JSONArray()
        SettingsUtils.getPhishingBlacklist(context).forEach { phishingBlacklist.put(it) }
        settings.put("phishingBlacklist", phishingBlacklist)
        val autoRepliedIds = JSONArray()
        SettingsUtils.getAutoRepliedMessageIds(context).forEach { autoRepliedIds.put(it) }
        settings.put("autoRepliedMsgIds", autoRepliedIds)

        // Custom tags.
        val tagsArr = JSONArray()
        SettingsUtils.getCustomTags(context).forEach { tag ->
            val t = JSONObject()
            t.put("name", tag.name)
            t.put("desc", tag.description)
            tagsArr.put(t)
        }
        settings.put("customTags", tagsArr)

        // Per-contact auto-reply settings. Location + weather + away are stored as central contact
        // lists (StringSets); the map toggle is a per-contact boolean (auto_map_<email>). The old
        // per-contact boolean keys (auto_location_reply_<email>, auto_weather_<email>) were migrated
        // into the StringSets and removed, so the lists below are the source of truth.
        val mainPrefs = context.getSharedPreferences("mailchat_prefs", android.content.Context.MODE_PRIVATE)
        val autoLocationArr = JSONArray()
        SettingsUtils.getAutoLocationReplyContacts(context).forEach { autoLocationArr.put(it) }
        settings.put("autoLocationContacts", autoLocationArr)
        val autoWeatherArr = JSONArray()
        SettingsUtils.getAutoWeatherReplyContacts(context).forEach { autoWeatherArr.put(it) }
        settings.put("autoWeatherContacts", autoWeatherArr)
        val autoMap = JSONObject()
        for ((key, value) in mainPrefs.all) {
            if (key.startsWith("auto_map_") && value == true) {
                autoMap.put(key.removePrefix("auto_map_"), true)
            }
        }
        if (autoMap.length() > 0) settings.put("autoMapContacts", autoMap)
        // Away auto-reply: global switch + message + per-contact list + already-replied ids
        // (the id list prevents re-replying to old messages after a restore).
        settings.put("awayAutoReplyEnabled", SettingsUtils.getAwayAutoReplyEnabled(context))
        settings.put("awayAutoReplyMessage", SettingsUtils.getAwayAutoReplyMessage(context))
        val awayArr = JSONArray()
        SettingsUtils.getAwayAutoReplyContacts(context).forEach { awayArr.put(it) }
        settings.put("awayAutoReplyContacts", awayArr)
        val awayRepliedIds = JSONArray()
        SettingsUtils.getAwayAutoRepliedMessageIds(context).forEach { awayRepliedIds.put(it) }
        settings.put("awayAutoRepliedMsgIds", awayRepliedIds)

        // Device security + misc user settings (previously not backed up).
        settings.put("delayedSendMode", SettingsUtils.getDelayedSendMode(context))
        settings.put("blockScreenshots", SettingsUtils.isBlockScreenshotsEnabled(context))
        settings.put("lockSettings", SettingsUtils.isLockSettingsEnabled(context))
        settings.put("lockApp", SettingsUtils.isLockAppEnabled(context))
        settings.put("quickRepliesEnabled", SettingsUtils.getQuickRepliesEnabled(context))
        settings.put("notificationMasking", SettingsUtils.isNotificationMaskingEnabled(context))

        // Email templates (subject + body) and assistant prompt suggestions (user-editable).
        val templatesArr = JSONArray()
        SettingsUtils.getTemplates(context).forEach { t ->
            val o = JSONObject()
            o.put("subject", t.subject)
            o.put("body", t.body)
            templatesArr.put(o)
        }
        settings.put("emailTemplates", templatesArr)
        val promptsArr = JSONArray()
        SettingsUtils.getAssistantPrompts(context).forEach { p ->
            val o = JSONObject()
            o.put("name", p.name)
            o.put("prompt", p.prompt)
            promptsArr.put(o)
        }
        settings.put("assistantPrompts", promptsArr)

        // Per-chat sender account + selected reply recipient (keyed by chat key; the database is
        // restored alongside, so the account ids in the keys stay valid).
        val chatSenders = JSONObject()
        val chatRecipients = JSONObject()
        for ((key, value) in mainPrefs.all) {
            when {
                key.startsWith("sender_account_id_chat_") && value is Long && value != 0L ->
                    chatSenders.put(key.removePrefix("sender_account_id_chat_"), value)
                key.startsWith("selected_recipient_chat_") && value is String ->
                    chatRecipients.put(key.removePrefix("selected_recipient_chat_"), value)
            }
        }
        if (chatSenders.length() > 0) settings.put("chatSenderAccounts", chatSenders)
        if (chatRecipients.length() > 0) settings.put("chatSelectedRecipients", chatRecipients)

        val composeWords = JSONArray()
        SettingsUtils.getPreviousComposeWords(context).forEach { composeWords.put(it) }
        settings.put("previousComposeWords", composeWords)

        val deletedIds = JSONArray()
        SettingsUtils.getDeletedMessageIds(context).forEach { deletedIds.put(it) }
        settings.put("deletedMsgIds", deletedIds)

        root.put("settings", settings)

        val prefs = context.getSharedPreferences("mailchat_crypto", android.content.Context.MODE_PRIVATE)
        val pgp = JSONObject()
        // Only public metadata is exported. Private keys, PINs and passphrases must never be
        // written into a backup file, even when the backup itself is password-protected.
        val pubKey = prefs.getString("pgp_public_key", "") ?: ""
        val keyEmail = prefs.getString("key_email", "") ?: ""
        val pgpFingerprint = prefs.getString("pgp_fingerprint", "") ?: ""
        if (pubKey.isNotBlank()) pgp.put("publicKey", pubKey)
        if (keyEmail.isNotBlank()) pgp.put("keyEmail", keyEmail)
        if (pgpFingerprint.isNotBlank()) pgp.put("fingerprint", pgpFingerprint)
        val peers = com.mailchat.crypto.CryptoService.getPeers(context)
        if (peers.isNotEmpty()) {
            val peersArr = JSONArray()
            peers.forEach { peer ->
                val p = JSONObject()
                p.put("email", peer.email)
                p.put("publicKey", peer.publicKeyArmored)
                p.put("fingerprint", peer.fingerprint)
                p.put("pinVerified", peer.pinVerified)
                peersArr.put(p)
            }
            pgp.put("peers", peersArr)
        }
        if (pgp.length() > 0) root.put("pgp", pgp)

        val openpgp = JSONObject()
        val ogPublic = com.mailchat.crypto.OpenPgpKeyService.getPublicKeyArmored(context)
        val ogFp = com.mailchat.crypto.OpenPgpKeyService.getFingerprint(context)
        if (ogPublic.isNotBlank()) openpgp.put("publicKey", ogPublic)
        if (ogFp.isNotBlank()) openpgp.put("fingerprint", ogFp)
        val ogPeers = com.mailchat.crypto.OpenPgpKeyService.getPeers(context)
        if (ogPeers.isNotEmpty()) {
            val ogPeersArr = JSONArray()
            ogPeers.forEach { peer ->
                val p = JSONObject()
                p.put("email", peer.email)
                p.put("publicKey", peer.publicKeyArmored)
                p.put("fingerprint", peer.fingerprint)
                ogPeersArr.put(p)
            }
            openpgp.put("peers", ogPeersArr)
        }
        // Per-account key pairs (one key pair per email account).
        val ogIdentities = com.mailchat.crypto.OpenPgpKeyService.exportIdentitiesJson(context)
        if (ogIdentities.isNotBlank()) openpgp.put("identities", ogIdentities)
        if (openpgp.length() > 0) root.put("openpgp", openpgp)

        return root
    }

    private fun createZipFile(context: Context, json: JSONObject, zipFile: File, includeAttachments: Boolean) {
        // Stream the zip directly to disk (the attachments can be hundreds of MB, so building it
        // in a ByteArrayOutputStream would cause an OutOfMemoryError).
        zipFile.outputStream().buffered().use { fos ->
            ZipOutputStream(fos).use { zos ->
                zos.putNextEntry(ZipEntry("config.json"))
                zos.write(json.toString().toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                val dbFile = context.getDatabasePath("mailchat_database")
                if (dbFile.exists()) {
                    val db = MailchatDatabase.getInstance(context)
                    db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)", emptyArray()).use { cursor ->
                        if (cursor.moveToFirst() && cursor.getInt(0) != 0) {
                            throw java.io.IOException("Could not checkpoint database for backup")
                        }
                    }
                    zos.putNextEntry(ZipEntry("mailchat_database"))
                    dbFile.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }

                // Attachments are also stored on the IMAP server and are re-downloaded on the next
                // sync after a restore, so they are excluded by default to keep the backup small.
                // They can be included explicitly for a full backup (e.g. before deleting the account).
                if (includeAttachments) {
                    addDirectoryToZip(zos, File(context.filesDir, "attachments"), "attachments")
                    addDirectoryToZip(zos, File(context.filesDir, "poll_images"), "poll_images")
                    addDirectoryToZip(zos, File(context.filesDir, "compose_attachments"), "compose_attachments")
                }
            }
        }
    }

    private fun addDirectoryToZip(zos: ZipOutputStream, dir: File, prefix: String) {
        if (!dir.exists() || !dir.isDirectory) return
        dir.walkTopDown().filter { it.isFile }.forEach { file ->
            val entryName = "$prefix/${file.relativeTo(dir).path}"
            zos.putNextEntry(ZipEntry(entryName))
            file.inputStream().use { it.copyTo(zos) }
            zos.closeEntry()
        }
    }

    private fun restoreFromZipFile(context: Context, zipFile: File) {
        val tempDir = File(context.cacheDir, "import_tmp")
        if (tempDir.exists() && !tempDir.deleteRecursively()) {
            throw SecurityException("Cannot clear import directory")
        }
        if (!tempDir.mkdirs() && !tempDir.isDirectory) {
            throw SecurityException("Cannot create import directory")
        }
        try {
            val seenEntries = mutableSetOf<String>()
            var entryCount = 0
            var totalBytes = 0L
            ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    entryCount++
                    if (entryCount > ZipSecurity.MAX_ENTRIES) {
                        throw SecurityException("Too many ZIP entries")
                    }
                    if (entry.isDirectory) continue
                    val name = entry.name
                    if (!ZipSecurity.isAllowedBackupEntry(name) || !seenEntries.add(name)) {
                        throw SecurityException("Unsafe or duplicate ZIP entry")
                    }
                    val declaredSize = entry.size
                    if (declaredSize > ZipSecurity.MAX_ENTRY_BYTES ||
                        (declaredSize >= 0 && declaredSize > ZipSecurity.MAX_TOTAL_BYTES - totalBytes)
                    ) {
                        throw SecurityException("ZIP entry exceeds size limit")
                    }
                    val entryFile = ZipSecurity.resolveEntry(tempDir, name)
                        ?: throw SecurityException("Zip slip detected")
                    entryFile.parentFile?.mkdirs()
                    var entryBytes = 0L
                    entryFile.outputStream().buffered().use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = zis.read(buffer)
                            if (read < 0) break
                            if (read == 0) continue
                            entryBytes += read
                            totalBytes += read
                            if (entryBytes > ZipSecurity.MAX_ENTRY_BYTES ||
                                totalBytes > ZipSecurity.MAX_TOTAL_BYTES
                            ) {
                                throw SecurityException("ZIP bomb detected")
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                    if (declaredSize >= 0 && entryBytes != declaredSize) {
                        throw java.io.IOException("Incomplete ZIP entry")
                    }
                    zis.closeEntry()
                }
            }

            val dbFile = context.getDatabasePath("mailchat_database")
            val importedDb = ZipSecurity.resolveEntry(tempDir, "mailchat_database")
            if (importedDb?.isFile == true) {
                MailchatDatabase.closeInstance()
                SqlCipherDatabase.restoreDatabase(context, importedDb, dbFile)
            }

            copyDirectory(context, File(tempDir, "attachments"), File(context.filesDir, "attachments"))
            copyDirectory(context, File(tempDir, "poll_images"), File(context.filesDir, "poll_images"))
            copyDirectory(context, File(tempDir, "compose_attachments"), File(context.filesDir, "compose_attachments"))

            val configJson = ZipSecurity.resolveEntry(tempDir, "config.json")
            if (configJson?.isFile == true) {
                val json = JSONObject(configJson.readText())
                restoreSettings(context, json)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun copyDirectory(context: Context, from: File, to: File) {
        val fromRoot = from.canonicalFile
        if (!fromRoot.isDirectory) return
        val toRoot = to.canonicalFile
        val filesRoot = context.filesDir.canonicalFile
        if (!ZipSecurity.isWithin(filesRoot, toRoot)) {
            throw SecurityException("Unsafe restore destination")
        }
        if (!toRoot.exists() && !toRoot.mkdirs()) {
            throw SecurityException("Cannot create restore destination")
        }
        from.walkTopDown().filter { it.isFile }.forEach { file ->
            if (!ZipSecurity.isWithin(fromRoot, file)) {
                throw SecurityException("Unsafe extracted file")
            }
            val relative = file.relativeTo(fromRoot).path
            if (!ZipSecurity.isSafeEntryName(relative)) {
                throw SecurityException("Unsafe extracted filename")
            }
            val target = ZipSecurity.resolveEntry(toRoot, relative)
                ?: throw SecurityException("Unsafe restore target")
            target.parentFile?.mkdirs()
            file.copyTo(target, overwrite = true)
        }
    }


    private fun restoreSettings(context: Context, json: JSONObject) {
        val passwords = json.optJSONObject("accountPasswords")
        if (passwords != null) {
            val keys = passwords.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val pw = passwords.getString(key)
                if (pw.isNotBlank()) {
                    Secrets.putSecret(context, "account_pw_$key", pw)
                }
            }
        }

        val settings = json.optJSONObject("settings") ?: return
        SettingsUtils.setDarkMode(context, settings.optString("darkMode"))
        if (settings.has("maxEmailSizeMb")) SettingsUtils.setMaxEmailSizeMb(context, settings.getInt("maxEmailSizeMb"))
        if (settings.has("syncPeriodDays")) SettingsUtils.setSyncPeriodDays(context, settings.getInt("syncPeriodDays"))
        if (settings.has("syncIntervalMinutes")) SettingsUtils.setSyncIntervalMinutes(context, settings.getInt("syncIntervalMinutes"))
        SettingsUtils.setSignature(context, settings.optString("signature"))
        SettingsUtils.setSmtpProvider(context, settings.optString("smtpProvider"))
        if (settings.has("imapPushEnabled")) SettingsUtils.setImapPushEnabled(context, settings.getBoolean("imapPushEnabled"))
        if (settings.has("aiEnabled")) SettingsUtils.setAiEnabled(context, settings.getBoolean("aiEnabled"))
        if (settings.has("aiAutoProcess")) SettingsUtils.setAiAutoProcess(context, settings.getBoolean("aiAutoProcess"))
        SettingsUtils.setAiProvider(context, settings.optString("aiProvider"))
        SettingsUtils.setAiModel(context, settings.optString("aiModel"))
        SettingsUtils.setOpenAiEndpoint(context, settings.optString("openAiEndpoint"))
        SettingsUtils.setOpenAiModel(context, settings.optString("openAiModel"))
        val key = settings.optString("openAiApiKey", "")
        if (key.isNotBlank()) SettingsUtils.setOpenAiApiKey(context, key)
        if (settings.has("senderAccountId")) SettingsUtils.setSenderAccountId(context, settings.getLong("senderAccountId"))
        LanguageUtils.setLanguage(context, settings.optString("language"))
        // Additional settings (previously not backed up).
        if (settings.has("encryptedKeySignature")) {
            SettingsUtils.setEncryptedKeySignature(context, settings.optString("encryptedKeySignature"))
        }
        if (settings.has("openAiContextSize")) {
            SettingsUtils.setOpenAiContextSize(context, settings.getInt("openAiContextSize"))
        }
        if (settings.has("openpgpAutoLookup")) {
            com.mailchat.crypto.OpenPgpKeyService.setAutoLookupEnabled(context, settings.getBoolean("openpgpAutoLookup"))
        }
        if (settings.has("openpgpWriteBackSent")) {
            com.mailchat.crypto.OpenPgpKeyService.setAutoWriteBackEnabled(context, settings.getBoolean("openpgpWriteBackSent"))
        }
        if (settings.has("openpgpWriteBackInbox")) {
            com.mailchat.crypto.OpenPgpKeyService.setAutoWriteBackInboxEnabled(context, settings.getBoolean("openpgpWriteBackInbox"))
        }
        if (settings.has("openpgpEncryptSubject")) {
            com.mailchat.crypto.OpenPgpKeyService.setEncryptSubjectEnabled(context, settings.getBoolean("openpgpEncryptSubject"))
        }
        // Further settings (previously not backed up).
        if (settings.has("aiAutoRealNames")) {
            SettingsUtils.setAiAutoRealNames(context, settings.getBoolean("aiAutoRealNames"))
        }
        if (settings.has("widgetOpenMode")) {
            SettingsUtils.setWidgetOpenMode(context, settings.optString("widgetOpenMode"))
        }
        if (settings.has("widgetContentMode")) {
            SettingsUtils.setWidgetContentMode(context, settings.optString("widgetContentMode"))
        }
        if (settings.has("widgetTransparency")) {
            SettingsUtils.setWidgetTransparency(context, settings.getInt("widgetTransparency"))
        }
        if (settings.has("widgetFontSize")) {
            SettingsUtils.setWidgetFontSize(context, settings.optString("widgetFontSize"))
        }
        val phishingBlacklist = settings.optJSONArray("phishingBlacklist")
        if (phishingBlacklist != null) {
            val emails = (0 until phishingBlacklist.length()).map { phishingBlacklist.getString(it) }
            if (emails.isNotEmpty()) SettingsUtils.addPhishingBlacklist(context, emails)
        }
        val autoRepliedIds = settings.optJSONArray("autoRepliedMsgIds")
        if (autoRepliedIds != null) {
            val ids = (0 until autoRepliedIds.length()).map { autoRepliedIds.getString(it) }
            if (ids.isNotEmpty()) {
                for (id in ids) SettingsUtils.addAutoRepliedMessageId(context, id)
            }
        }

        val tagsArr = settings.optJSONArray("customTags")
        if (tagsArr != null) {
            val tags = (0 until tagsArr.length()).map { i ->
                val t = tagsArr.getJSONObject(i)
                com.mailchat.util.SettingsUtils.CustomTag(t.getString("name"), t.getString("desc"))
            }
            SettingsUtils.saveCustomTags(context, tags)
        }

        val prefs = context.getSharedPreferences("mailchat_prefs", Context.MODE_PRIVATE)
        val editor = prefs.edit()

        // Per-contact auto-reply settings (location + weather + map + away). New format: central
        // contact lists as JSON arrays, per-contact map booleans, and the away global switch/message.
        settings.optJSONArray("autoLocationContacts")?.let { arr ->
            SettingsUtils.setAutoLocationReplyContacts(context, (0 until arr.length()).map { arr.getString(it) }.toSet())
        }
        settings.optJSONArray("autoWeatherContacts")?.let { arr ->
            SettingsUtils.setAutoWeatherReplyContacts(context, (0 until arr.length()).map { arr.getString(it) }.toSet())
        }
        settings.optJSONObject("autoMapContacts")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val email = keys.next()
                SettingsUtils.setAutoMap(context, email, obj.getBoolean(email))
            }
        }
        if (settings.has("awayAutoReplyEnabled")) {
            SettingsUtils.setAwayAutoReplyEnabled(context, settings.getBoolean("awayAutoReplyEnabled"))
        }
        if (settings.has("awayAutoReplyMessage")) {
            SettingsUtils.setAwayAutoReplyMessage(context, settings.optString("awayAutoReplyMessage"))
        }
        settings.optJSONArray("awayAutoReplyContacts")?.let { arr ->
            SettingsUtils.setAwayAutoReplyContacts(context, (0 until arr.length()).map { arr.getString(it) }.toSet())
        }
        settings.optJSONArray("awayAutoRepliedMsgIds")?.let { arr ->
            val ids = (0 until arr.length()).map { arr.getString(it) }
            for (id in ids) SettingsUtils.addAwayAutoRepliedMessageId(context, id)
        }
        // Device security + misc user settings (previously not backed up).
        if (settings.has("delayedSendMode")) SettingsUtils.setDelayedSendMode(context, settings.optString("delayedSendMode"))
        if (settings.has("blockScreenshots")) SettingsUtils.setBlockScreenshotsEnabled(context, settings.getBoolean("blockScreenshots"))
        if (settings.has("lockSettings")) SettingsUtils.setLockSettingsEnabled(context, settings.getBoolean("lockSettings"))
        if (settings.has("lockApp")) SettingsUtils.setLockAppEnabled(context, settings.getBoolean("lockApp"))
        if (settings.has("quickRepliesEnabled")) SettingsUtils.setQuickRepliesEnabled(context, settings.getBoolean("quickRepliesEnabled"))
        if (settings.has("notificationMasking")) SettingsUtils.setNotificationMaskingEnabled(context, settings.getBoolean("notificationMasking"))
        // Email templates + assistant prompts (user-editable).
        settings.optJSONArray("emailTemplates")?.let { arr ->
            val templates = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SettingsUtils.Template(o.getString("subject"), o.getString("body"))
            }
            SettingsUtils.saveTemplates(context, templates)
        }
        settings.optJSONArray("assistantPrompts")?.let { arr ->
            val prompts = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SettingsUtils.AssistantPrompt(o.getString("name"), o.getString("prompt"))
            }
            SettingsUtils.saveAssistantPrompts(context, prompts)
        }
        // Per-chat sender account + selected reply recipient.
        settings.optJSONObject("chatSenderAccounts")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val chatKey = keys.next()
                SettingsUtils.setChatSenderAccountId(context, chatKey, obj.getLong(chatKey))
            }
        }
        settings.optJSONObject("chatSelectedRecipients")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val chatKey = keys.next()
                SettingsUtils.setChatSelectedRecipient(context, chatKey, obj.getString(chatKey))
            }
        }
        // Backward compatibility: very old backups stored location/weather as per-contact boolean
        // objects (autoLocationReply / autoWeather). Merge those contacts into the central lists.
        settings.optJSONObject("autoLocationReply")?.let { obj ->
            val keys = obj.keys()
            val emails = mutableListOf<String>()
            while (keys.hasNext()) {
                val email = keys.next()
                if (obj.optBoolean(email)) emails.add(email)
            }
            if (emails.isNotEmpty()) {
                val current = SettingsUtils.getAutoLocationReplyContacts(context).toMutableSet()
                current.addAll(emails)
                SettingsUtils.setAutoLocationReplyContacts(context, current)
            }
        }
        settings.optJSONObject("autoWeather")?.let { obj ->
            val keys = obj.keys()
            val emails = mutableListOf<String>()
            while (keys.hasNext()) {
                val email = keys.next()
                if (obj.optBoolean(email)) emails.add(email)
            }
            if (emails.isNotEmpty()) {
                val current = SettingsUtils.getAutoWeatherReplyContacts(context).toMutableSet()
                current.addAll(emails)
                SettingsUtils.setAutoWeatherReplyContacts(context, current)
            }
        }

        val composeWords = settings.optJSONArray("previousComposeWords")
        if (composeWords != null) {
            val words = (0 until composeWords.length()).map { composeWords.getString(it) }
            editor.putStringSet("previous_compose_words", words.toSet())
        }

        val deletedIds = settings.optJSONArray("deletedMsgIds")
        if (deletedIds != null) {
            val ids = (0 until deletedIds.length()).map { deletedIds.getString(it) }
            editor.putStringSet("deleted_msg_ids", ids.toSet())
        }

        editor.apply()

        val pgp = json.optJSONObject("pgp")
        if (pgp != null) {
            val cryptoPrefs = context.getSharedPreferences("mailchat_crypto", Context.MODE_PRIVATE)
            val cryptoEditor = cryptoPrefs.edit()
            val pubKey = pgp.optString("publicKey", "")
            val keyEmail = pgp.optString("keyEmail", "")
            val pgpFingerprint = pgp.optString("fingerprint", "")
            // Do not restore private keys or PIN material from a backup file.
            if (pubKey.isNotBlank()) cryptoEditor.putString("pgp_public_key", pubKey)
            if (keyEmail.isNotBlank()) cryptoEditor.putString("key_email", keyEmail)
            if (pgpFingerprint.isNotBlank()) cryptoEditor.putString("pgp_fingerprint", pgpFingerprint)
            cryptoEditor.apply()

            val peersArr = pgp.optJSONArray("peers")
            if (peersArr != null) {
                for (i in 0 until peersArr.length()) {
                    val p = peersArr.getJSONObject(i)
                    com.mailchat.crypto.CryptoService.addPeer(
                        context,
                        com.mailchat.crypto.CryptoService.PeerKey(
                            email = p.optString("email"),
                            publicKeyArmored = p.optString("publicKey"),
                            fingerprint = p.optString("fingerprint"),
                            pinVerified = p.optBoolean("pinVerified", false)
                        )
                    )
                }
            }
        }

        val openpgp = json.optJSONObject("openpgp")
        if (openpgp != null) {
            val ogPrefs = context.getSharedPreferences("mailchat_openpgp", Context.MODE_PRIVATE)
            val ogEditor = ogPrefs.edit()
            val ogPublic = openpgp.optString("publicKey", "")
            val ogFp = openpgp.optString("fingerprint", "")
            // Secret keys and passphrases are intentionally not restored from config backups.
            if (ogPublic.isNotBlank()) ogEditor.putString("openpgp_public_key", ogPublic)
            if (ogFp.isNotBlank()) ogEditor.putString("openpgp_fingerprint", ogFp)
            ogEditor.apply()

            // Per-account key pairs (one key pair per email account).
            val ogIdentities = openpgp.optString("identities", "")
            if (ogIdentities.isNotBlank()) {
                com.mailchat.crypto.OpenPgpKeyService.importIdentitiesJson(context, ogIdentities)
            }

            val ogPeersArr = openpgp.optJSONArray("peers")
            if (ogPeersArr != null) {
                for (i in 0 until ogPeersArr.length()) {
                    val p = ogPeersArr.getJSONObject(i)
                    com.mailchat.crypto.OpenPgpKeyService.addPeer(
                        context,
                        com.mailchat.crypto.OpenPgpKeyService.OpenPgpPeer(
                            email = p.optString("email"),
                            publicKeyArmored = p.optString("publicKey"),
                            fingerprint = p.optString("fingerprint")
                        )
                    )
                }
            }
        }
    }

    private suspend fun restoreFromJson(context: Context, json: JSONObject) {
        val accountsArr = json.optJSONArray("accounts")
        if (accountsArr != null) {
            val db = MailchatDatabase.getInstance(context)
            val dao = db.accountDao()
            for (i in 0 until accountsArr.length()) {
                val accObj = accountsArr.getJSONObject(i)
                val account = EmailAccount(
                    displayName = accObj.optString("displayName", ""),
                    emailAddress = accObj.optString("emailAddress", ""),
                    imapHost = accObj.optString("imapHost", ""),
                    imapPort = accObj.optInt("imapPort", 993),
                    imapSsl = accObj.optBoolean("imapSsl", true),
                    username = accObj.optString("username", ""),
                    passwordEncrypted = "",
                    smtpHost = accObj.optString("smtpHost", ""),
                    smtpPort = accObj.optInt("smtpPort", 587),
                    smtpSsl = accObj.optBoolean("smtpSsl", true),
                    avatarColor = accObj.optInt("avatarColor", 0xFF128C7E.toInt()),
                    syncFolders = accObj.optString("syncFolders", ""),
                    protocol = accObj.optString("protocol", EmailAccount.PROTOCOL_IMAP),
                    easEndpoint = accObj.optString("easEndpoint", ""),
                    easDomain = accObj.optString("easDomain", "")
                )
                val id = dao.insertAccount(account)
                val pw = accObj.optString("password", "")
                if (pw.isNotBlank()) {
                    Secrets.putSecret(context, Secrets.accountPasswordKey(id), pw)
                }
            }
        }
        restoreSettings(context, json)
    }

}
