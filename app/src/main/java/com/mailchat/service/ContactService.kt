package com.mailchat.service

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactService @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    /** True when the app may write to the system address book (needed to create contacts from a
     *  scanned business card). */
    fun hasWritePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    // ---------------------------------------------------------------------------
    // Internal contact-name store (SharedPreferences). Used by the business-card scan to
    // remember a name for an email address that is NOT (yet) in the system address book, so the
    // app can show it in the chat list / recipient picker. A manual rename override wins first;
    // device-contact names come next, and this store is only a fallback (see getNamesByEmails /
    // getAllContacts).
    // ---------------------------------------------------------------------------

    private fun namePrefs() =
        context.getSharedPreferences("contact_names", Context.MODE_PRIVATE)

    /** Manual chat/contact renames have priority over both address-book and AI-derived names. */
    private fun overrideNamePrefs() =
        context.getSharedPreferences("contact_name_overrides", Context.MODE_PRIVATE)

    fun saveContactNameOverride(email: String, name: String) {
        val key = email.trim().lowercase()
        val value = name.trim()
        if (key.isBlank() || value.isBlank() || key.contains(';')) return
        overrideNamePrefs().edit().putString("name_$key", value).apply()
        invalidateContactCache()
    }

    fun getContactNameOverride(email: String): String? {
        val key = email.trim().lowercase()
        if (key.isBlank()) return null
        return overrideNamePrefs().getString("name_$key", null)?.trim()?.takeIf { it.isNotEmpty() }
    }

    /** Remembers [name] for [email] in the internal store (no-op when either is blank). */
    fun saveContactName(email: String, name: String) {
        val key = email.trim().lowercase()
        val value = name.trim()
        if (key.isBlank() || value.isBlank()) return
        namePrefs().edit().putString("name_$key", value).apply()
    }

    /** The internally remembered name for [email], or null when none was stored. */
    fun getInternalName(email: String): String? {
        val key = email.trim().lowercase()
        if (key.isBlank()) return null
        return namePrefs().getString("name_$key", null)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private val contactLock = Any()

    @Volatile
    private var contactCacheTime = 0L

    @Volatile
    private var contactCacheMap: Map<String, Pair<String, String?>> = emptyMap()

    private val contactCacheTtlMs = 10 * 60 * 1000L

    /** Bumped whenever a custom contact photo is written. Observers (e.g. the chat list) can
     *  collect this to reload avatars immediately — replacing a photo does not change the chat
     *  rows, so a Room flow alone would not refresh the list. */
    private val _photoVersion = MutableStateFlow(0L)
    val photoVersion: StateFlow<Long> = _photoVersion.asStateFlow()

    fun invalidateContactCache() {
        synchronized(contactLock) {
            contactCacheTime = 0L
            contactCacheMap = emptyMap()
        }
    }

    private fun loadContactMap(): Map<String, Pair<String, String?>> {
        if (!hasPermission()) return emptyMap()
        val map = mutableMapOf<String, Pair<String, String?>>()
        try {
            val cursor = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Email.ADDRESS,
                    ContactsContract.Contacts.DISPLAY_NAME,
                    ContactsContract.Contacts.PHOTO_URI
                ),
                null,
                null,
                null
            )
            cursor?.use {
                val addrIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
                val nameIdx = it.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                val photoIdx = it.getColumnIndex(ContactsContract.Contacts.PHOTO_URI)
                while (it.moveToNext()) {
                    if (addrIdx < 0) continue
                    val address = it.getString(addrIdx) ?: continue
                    val key = address.lowercase()
                    if (map.containsKey(key)) continue
                    val name = if (nameIdx >= 0) it.getString(nameIdx) else null
                    val photoUri = if (photoIdx >= 0) it.getString(photoIdx) else null
                    map[key] = Pair(name ?: address.substringBefore("@"), photoUri)
                }
            }
        } catch (_: Exception) {
        }
        return map
    }

    private fun contactMap(): Map<String, Pair<String, String?>> {
        synchronized(contactLock) {
            val now = System.currentTimeMillis()
            if (now - contactCacheTime >= contactCacheTtlMs || contactCacheMap.isEmpty()) {
                contactCacheMap = loadContactMap()
                contactCacheTime = now
            }
            return contactCacheMap
        }
    }

    private fun customPhotoDir(): File = File(context.filesDir, "contact_photos")

    private val contactLocalExtraChars = setOf(
        '.', '!', '#', '$', '%', '&', '\'', '*', '+', '/', '=', '?', '^', '_', '`', '{', '|', '}', '~', '-'
    )

    /** Strict ASCII email validation for values that become filesystem-related keys. */
    private fun normalizeContactEmail(email: String): String? {
        val value = email.trim().lowercase(Locale.ROOT)
        if (value.isBlank() || value.length > 254 || value.count { it == '@' } != 1 ||
            value.any { it.isWhitespace() || it.isISOControl() }
        ) {
            return null
        }
        val local = value.substringBefore('@')
        val domain = value.substringAfter('@')
        if (local.isBlank() || local.length > 64 || local.startsWith('.') ||
            local.endsWith('.') || local.contains("..") || domain.isBlank()
        ) {
            return null
        }
        val validLocalChar = { c: Char ->
            c in 'a'..'z' || c in '0'..'9' || c in contactLocalExtraChars
        }
        if (!local.all(validLocalChar) ||
            !com.mailchat.ai.NetworkSecurity.isValidHostname(domain)
        ) {
            return null
        }
        return value
    }

    private fun photoHash(email: String): String =
        MessageDigest.getInstance("SHA-256").digest(email.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    /**
     * Returns the hashed photo file only after validating the email and canonical path.
     * Legacy email-named files are migrated only when both paths are safe and inside the
     * private photo directory; invalid addresses never reach a File constructor.
     */
    private fun photoFile(email: String): File? {
        val normalized = normalizeContactEmail(email) ?: return null
        val filesRoot = context.filesDir.canonicalFile
        val dir = customPhotoDir().canonicalFile
        if (dir.parentFile != filesRoot) return null
        if (!dir.exists() && !dir.mkdirs()) return null
        if (!dir.isDirectory) return null
        val target = File(dir, "${photoHash(normalized)}.jpg").canonicalFile
        if (target.parentFile != dir) return null
        if (!target.exists()) {
            val legacy = File(dir, "$normalized.jpg").canonicalFile
            if (legacy.parentFile == dir && legacy.isFile && legacy.length() > 0L) {
                try {
                    legacy.renameTo(target)
                } catch (_: Exception) {
                    // A failed migration must not expose the legacy path.
                }
            }
        }
        return target
    }

    fun getCustomPhotoUri(email: String): String? {
        val file = photoFile(email) ?: return null
        return if (file.isFile && file.length() > 0L) Uri.fromFile(file).toString() else null
    }

    suspend fun setCustomPhoto(email: String, sourceUri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val file = photoFile(email) ?: return@withContext false
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext false
            if (file.length() <= 0L) return@withContext false
            _photoVersion.value = System.currentTimeMillis()
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Stores [photo] (e.g. the cropped logo/photo of a scanned business card) as the custom
     *  contact photo for [email], in the same internal store as [setCustomPhoto]. */
    suspend fun setCustomPhotoBitmap(email: String, photo: android.graphics.Bitmap): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val file = photoFile(email) ?: return@withContext false
                val written = file.outputStream().use { out ->
                    photo.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
                }
                if (!written || file.length() <= 0L) return@withContext false
                _photoVersion.value = System.currentTimeMillis()
                true
            } catch (_: Exception) {
                false
            }
        }

    suspend fun getPhotoUriByEmail(email: String): String? = withContext(Dispatchers.IO) {
        if (email.isBlank()) null
        else getCustomPhotoUri(email) ?: contactMap()[email.lowercase()]?.second
    }

    suspend fun getPhotoUrisByEmails(emails: List<String>): Map<String, String?> =
        withContext(Dispatchers.IO) {
            if (emails.isEmpty()) return@withContext emptyMap()
            val map = contactMap()
            emails.mapNotNull { email ->
                val custom = getCustomPhotoUri(email)
                val system = map[email.lowercase()]?.second
                val photo = custom ?: system
                if (photo != null) email to photo else null
            }.toMap()
        }

    suspend fun getNamesByEmails(emails: List<String>): Map<String, String> =
        withContext(Dispatchers.IO) {
            if (emails.isEmpty()) return@withContext emptyMap()
            val map = contactMap()
            emails.mapNotNull { email ->
                val key = email.lowercase()
                // A manual chat/contact rename wins over the address book and over AI-derived
                // Klarnamen. Business-card/internal names remain the next fallback.
                val name = getContactNameOverride(email)
                    ?: map[key]?.first?.takeIf { it.isNotBlank() }
                    ?: getInternalName(email)?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                key to name
            }.toMap()
        }

    suspend fun getAllContacts(): List<Contact> = withContext(Dispatchers.IO) {
        val map = contactMap().toMutableMap()
        // Also surface addresses that only have an internally remembered name (business-card scan)
        // so they appear in the recipient picker even when they are not in the address book.
        namePrefs().all.forEach { (k, v) ->
            if (k.startsWith("name_") && v is String && v.isNotBlank()) {
                val email = k.removePrefix("name_")
                if (email.isNotBlank() && !map.containsKey(email)) {
                    map[email] = Pair(v, null)
                }
            }
        }
        overrideNamePrefs().all.forEach { (k, v) ->
            if (k.startsWith("name_") && v is String && v.isNotBlank()) {
                val email = k.removePrefix("name_")
                if (email.isNotBlank() && !map.containsKey(email)) {
                    map[email] = Pair(v, null)
                }
            }
        }
        map.entries.map { (email, entry) ->
            val name = getContactNameOverride(email) ?: entry.first
            Contact(name = name, email = email, photoUri = getCustomPhotoUri(email) ?: entry.second)
        }.sortedBy { it.name.lowercase() }
    }

    // ---------------------------------------------------------------------------
    // Full contact details for mail-merge (email templates / Vorlagen)
    // ---------------------------------------------------------------------------

    /** Reads a String column safely (empty string when the column is absent or null). */
    private fun android.database.Cursor.col(name: String): String {
        val i = getColumnIndex(name)
        return if (i >= 0) getString(i).orEmpty() else ""
    }

    /** Reads an Int column safely (0 when the column is absent). */
    private fun android.database.Cursor.colInt(name: String): Int {
        val i = getColumnIndex(name)
        return if (i >= 0) getInt(i) else 0
    }

    /**
     * Loads ALL contact details of the contact identified by [email] from the system address book,
     * for the mail-merge of email templates (Vorlagen). Returns null when the READ_CONTACTS
     * permission is missing or no contact with this email address exists.
     */
    suspend fun getContactDetails(email: String): ContactDetails? = withContext(Dispatchers.IO) {
        val trimmed = email.trim()
        if (trimmed.isBlank() || !hasPermission()) return@withContext null
        try {
            // 1. Resolve the contact id from the email address.
            val contactId = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                null,
                "${ContactsContract.CommonDataKinds.Email.ADDRESS} = ?",
                arrayOf(trimmed),
                null
            )?.use { c ->
                val idx = c.getColumnIndex("contact_id")
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            } ?: return@withContext null

            // 2. Read every data row of the contact and parse it by mimetype.
            var details = ContactDetails()
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                null,
                "contact_id = ?",
                arrayOf(contactId),
                null
            )?.use { c ->
                val mimeIdx = c.getColumnIndex(ContactsContract.Data.MIMETYPE)
                while (c.moveToNext()) {
                    if (mimeIdx < 0) continue
                    when (c.getString(mimeIdx)) {
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> {
                            details = details.copy(
                                givenName = c.col(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME),
                                familyName = c.col(ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME),
                                title = c.col(ContactsContract.CommonDataKinds.StructuredName.PREFIX)
                            )
                        }
                        ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> {
                            details = details.copy(
                                company = c.col(ContactsContract.CommonDataKinds.Organization.COMPANY),
                                department = c.col(ContactsContract.CommonDataKinds.Organization.DEPARTMENT),
                                jobTitle = c.col(ContactsContract.CommonDataKinds.Organization.TITLE)
                            )
                        }
                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                            val number = c.col(ContactsContract.CommonDataKinds.Phone.NUMBER)
                            when (c.colInt(ContactsContract.CommonDataKinds.Phone.TYPE)) {
                                ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE ->
                                    if (details.mobile.isBlank()) details = details.copy(mobile = number)
                                ContactsContract.CommonDataKinds.Phone.TYPE_HOME ->
                                    if (details.phonePrivate.isBlank()) details = details.copy(phonePrivate = number)
                                ContactsContract.CommonDataKinds.Phone.TYPE_WORK ->
                                    if (details.phoneWork.isBlank()) details = details.copy(phoneWork = number)
                                ContactsContract.CommonDataKinds.Phone.TYPE_FAX_WORK,
                                ContactsContract.CommonDataKinds.Phone.TYPE_FAX_HOME,
                                ContactsContract.CommonDataKinds.Phone.TYPE_OTHER_FAX ->
                                    if (details.fax.isBlank()) details = details.copy(fax = number)
                            }
                        }
                        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                            val address = c.col(ContactsContract.CommonDataKinds.Email.ADDRESS)
                            when (c.colInt(ContactsContract.CommonDataKinds.Email.TYPE)) {
                                ContactsContract.CommonDataKinds.Email.TYPE_HOME ->
                                    if (details.emailPrivate.isBlank()) details = details.copy(emailPrivate = address)
                                ContactsContract.CommonDataKinds.Email.TYPE_WORK ->
                                    if (details.emailWork.isBlank()) details = details.copy(emailWork = address)
                            }
                        }
                        ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> {
                            val street = c.col(ContactsContract.CommonDataKinds.StructuredPostal.STREET)
                            val city = c.col(ContactsContract.CommonDataKinds.StructuredPostal.CITY)
                            val postcode = c.col(ContactsContract.CommonDataKinds.StructuredPostal.POSTCODE)
                            val country = c.col(ContactsContract.CommonDataKinds.StructuredPostal.COUNTRY)
                            when (c.colInt(ContactsContract.CommonDataKinds.StructuredPostal.TYPE)) {
                                ContactsContract.CommonDataKinds.StructuredPostal.TYPE_HOME ->
                                    if (details.streetPrivate.isBlank()) details = details.copy(
                                        streetPrivate = street, postcodePrivate = postcode,
                                        cityPrivate = city, countryPrivate = country
                                    )
                                ContactsContract.CommonDataKinds.StructuredPostal.TYPE_WORK ->
                                    if (details.streetWork.isBlank()) details = details.copy(
                                        streetWork = street, postcodeWork = postcode,
                                        cityWork = city, countryWork = country
                                    )
                            }
                        }
                        ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE -> {
                            if (c.colInt(ContactsContract.CommonDataKinds.Event.TYPE) ==
                                ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY && details.birthday.isBlank()
                            ) {
                                details = details.copy(
                                    birthday = c.col(ContactsContract.CommonDataKinds.Event.START_DATE)
                                )
                            }
                        }
                        ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE -> {
                            if (details.note.isBlank()) {
                                details = details.copy(note = c.col(ContactsContract.CommonDataKinds.Note.NOTE))
                            }
                        }
                        ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE -> {
                            if (details.website.isBlank()) {
                                details = details.copy(website = c.col(ContactsContract.CommonDataKinds.Website.URL))
                            }
                        }
                    }
                }
            }

            // 3. Display name from the Contacts table (fallback: given + family name).
            val displayName = context.contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                arrayOf(ContactsContract.Contacts.DISPLAY_NAME),
                "${ContactsContract.Contacts._ID} = ?",
                arrayOf(contactId),
                null
            )?.use { c ->
                val idx = c.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx).orEmpty() else ""
            }.orEmpty().ifBlank {
                listOf(details.givenName, details.familyName).joinToString(" ").trim()
            }

            details.copy(email = trimmed, displayName = displayName)
        } catch (_: Exception) {
            null
        }
    }

    // ---------------------------------------------------------------------------
    // Write to the system address book (business-card scan → phone contact)
    // ---------------------------------------------------------------------------

    /**
     * Creates a new contact in the system address book, or completes the existing contact that
     * matches [email] (case-insensitive). Sets name, email, phone, company, title, address,
     * website and — when [photo] is given — the contact photo (e.g. the cropped logo/photo of a
     * scanned business card). Requires [hasWritePermission]. Returns the lookup URI of the
     * created/completed contact (so the caller can open it in the system contacts app), or null
     * on failure.
     */
    suspend fun createOrUpdatePhoneContact(
        name: String,
        email: String,
        phone: String,
        company: String,
        title: String,
        address: String,
        website: String,
        photo: android.graphics.Bitmap?
    ): String? = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext null
        val trimmedEmail = email.trim()
        val trimmedName = name.trim()
        val trimmedPhone = phone.trim()
        val trimmedCompany = company.trim()
        val trimmedTitle = title.trim()
        val trimmedAddress = address.trim()
        val trimmedWebsite = website.trim()
        if (trimmedEmail.isBlank() && trimmedName.isBlank() && trimmedPhone.isBlank()) {
            return@withContext null // nothing to save
        }
        try {
            // 1. Look up an existing contact by email address (case-insensitive).
            var existingRawContactId: String? = null
            if (trimmedEmail.isNotBlank()) {
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                    arrayOf(ContactsContract.Data.RAW_CONTACT_ID),
                    "${ContactsContract.CommonDataKinds.Email.ADDRESS} = ? COLLATE NOCASE",
                    arrayOf(trimmedEmail),
                    null
                )?.use { c ->
                    val idx = c.getColumnIndex(ContactsContract.Data.RAW_CONTACT_ID)
                    if (idx >= 0 && c.moveToFirst()) existingRawContactId = c.getString(idx)
                }
            }

            // 2. Which data rows already exist on the (existing) raw contact? Used to avoid
            //    duplicates when completing a contact.
            val existingMimes = mutableSetOf<String>()
            val existingPhones = mutableSetOf<String>()
            if (existingRawContactId != null) {
                context.contentResolver.query(
                    ContactsContract.Data.CONTENT_URI,
                    arrayOf(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.NUMBER),
                    "${ContactsContract.Data.RAW_CONTACT_ID} = ?",
                    arrayOf(existingRawContactId),
                    null
                )?.use { c ->
                    val mimeIdx = c.getColumnIndex(ContactsContract.Data.MIMETYPE)
                    val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (c.moveToNext()) {
                        if (mimeIdx >= 0) c.getString(mimeIdx)?.let { existingMimes.add(it) }
                        if (numIdx >= 0) {
                            c.getString(numIdx)?.let { existingPhones.add(it.replace(Regex("\\s"), "")) }
                        }
                    }
                }
            }

            // 3. Create the raw contact (with name) when there is none yet.
            val rawContactId: String = if (existingRawContactId != null) {
                existingRawContactId!!
            } else {
                // Determine which account the new contact should belong to. When the device's
                // default account is a cloud account (e.g. Google), the Contacts provider rejects
                // local (null-account) contacts with "Cannot add contacts to local or SIM accounts
                // when default account is set to cloud". So we reuse the account of an existing
                // contact — a valid, allowed account on this device. Only when the device has no
                // such contact do we fall back to "no account".
                var accountType: String? = null
                var accountName: String? = null
                context.contentResolver.query(
                    ContactsContract.RawContacts.CONTENT_URI,
                    arrayOf(ContactsContract.RawContacts.ACCOUNT_TYPE, ContactsContract.RawContacts.ACCOUNT_NAME),
                    "${ContactsContract.RawContacts.ACCOUNT_TYPE} IS NOT NULL",
                    null, null
                )?.use { c ->
                    val tIdx = c.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_TYPE)
                    val nIdx = c.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_NAME)
                    if (tIdx >= 0 && nIdx >= 0 && c.moveToFirst()) {
                        accountType = c.getString(tIdx)
                        accountName = c.getString(nIdx)
                    }
                }
                val acctType = accountType
                val acctName = accountName
                // Build the raw-contact (+ name) insert operations. When useAccount is true and an
                // account was found, the contact is created under that account; otherwise no account
                // is set and the provider falls back to the device's default account.
                fun buildRawContactOps(useAccount: Boolean): ArrayList<android.content.ContentProviderOperation> {
                    val ops = arrayListOf<android.content.ContentProviderOperation>()
                    val rawContactOp = android.content.ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                    if (useAccount && !acctType.isNullOrBlank() && !acctName.isNullOrBlank()) {
                        rawContactOp.withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, acctType)
                        rawContactOp.withValue(ContactsContract.RawContacts.ACCOUNT_NAME, acctName)
                    }
                    ops.add(rawContactOp.build())
                    if (trimmedName.isNotBlank()) {
                        ops.add(
                            android.content.ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                                .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                                .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                                .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, trimmedName)
                                .build()
                        )
                    }
                    return ops
                }
                // Try with the explicit account first; if the provider rejects it (e.g. a SIM
                // account), retry without an account so the default account is used. applyBatch is
                // atomic, so a failed attempt leaves nothing behind and the retry is safe.
                val results = try {
                    context.contentResolver.applyBatch(ContactsContract.AUTHORITY, buildRawContactOps(true))
                } catch (e: Exception) {
                    com.mailchat.ai.AppLogger.log(context, "createOrUpdatePhoneContact: account insert failed (${e.message}), retrying with default account")
                    context.contentResolver.applyBatch(ContactsContract.AUTHORITY, buildRawContactOps(false))
                }
                val rawContactUri = results.firstOrNull()?.uri ?: return@withContext null
                android.content.ContentUris.parseId(rawContactUri).toString()
            }

            // 4. Add the missing data rows (email, phone, organization, address, website).
            val dataOps = arrayListOf<android.content.ContentProviderOperation>()
            fun addData(mime: String, fill: android.content.ContentProviderOperation.Builder.() -> Unit) {
                val b = android.content.ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
                    .withValue(ContactsContract.Data.MIMETYPE, mime)
                b.fill()
                dataOps.add(b.build())
            }
            if (trimmedEmail.isNotBlank() &&
                !existingMimes.contains(ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE)
            ) {
                addData(ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE) {
                    withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, trimmedEmail)
                    withValue(ContactsContract.CommonDataKinds.Email.TYPE, ContactsContract.CommonDataKinds.Email.TYPE_WORK)
                }
            }
            if (trimmedPhone.isNotBlank() &&
                !existingPhones.contains(trimmedPhone.replace(Regex("\\s"), ""))
            ) {
                addData(ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE) {
                    withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, trimmedPhone)
                    withValue(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
                }
            }
            if ((trimmedCompany.isNotBlank() || trimmedTitle.isNotBlank()) &&
                !existingMimes.contains(ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE)
            ) {
                addData(ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE) {
                    withValue(ContactsContract.CommonDataKinds.Organization.COMPANY, trimmedCompany)
                    withValue(ContactsContract.CommonDataKinds.Organization.TITLE, trimmedTitle)
                }
            }
            if (trimmedAddress.isNotBlank() &&
                !existingMimes.contains(ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE)
            ) {
                addData(ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE) {
                    withValue(ContactsContract.CommonDataKinds.StructuredPostal.FORMATTED_ADDRESS, trimmedAddress)
                    withValue(ContactsContract.CommonDataKinds.StructuredPostal.TYPE, ContactsContract.CommonDataKinds.StructuredPostal.TYPE_WORK)
                }
            }
            if (trimmedWebsite.isNotBlank() &&
                !existingMimes.contains(ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE)
            ) {
                addData(ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE) {
                    withValue(ContactsContract.CommonDataKinds.Website.URL, trimmedWebsite)
                }
            }
            if (dataOps.isNotEmpty()) {
                context.contentResolver.applyBatch(ContactsContract.AUTHORITY, dataOps)
            }

            // 5. Set the contact photo (replaces any existing photo on this raw contact).
            if (photo != null) {
                val baos = java.io.ByteArrayOutputStream()
                photo.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, baos)
                val bytes = baos.toByteArray()
                if (bytes.isNotEmpty()) {
                    val photoOps = arrayListOf<android.content.ContentProviderOperation>()
                    // Remove an existing photo row first so we don't end up with two photos.
                    if (existingMimes.contains(ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE)) {
                        photoOps.add(
                            android.content.ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                                .withSelection(
                                    "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                                    arrayOf(rawContactId, ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE)
                                )
                                .build()
                        )
                    }
                    photoOps.add(
                        android.content.ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
                            .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE)
                            .withValue(ContactsContract.CommonDataKinds.Photo.PHOTO, bytes)
                            .build()
                    )
                    context.contentResolver.applyBatch(ContactsContract.AUTHORITY, photoOps)
                }
            }

            // 6. Build a lookup URI for the contact so the caller can open it in the system
            //    contacts app (for review/editing). Falls back to the plain contact-id URI when
            //    no lookup key is available yet.
            var contactLookupUri: String? = null
            // The contact id / lookup key live on the aggregated contact, which every data row of
            // the raw contact points to (there is always at least one data row: name, email or
            // phone was required above).
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data.CONTACT_ID, ContactsContract.Data.LOOKUP_KEY),
                "${ContactsContract.Data.RAW_CONTACT_ID} = ?",
                arrayOf(rawContactId), null
            )?.use { c ->
                val idIdx = c.getColumnIndex(ContactsContract.Data.CONTACT_ID)
                val keyIdx = c.getColumnIndex(ContactsContract.Data.LOOKUP_KEY)
                if (idIdx >= 0 && keyIdx >= 0 && c.moveToFirst()) {
                    val contactId = c.getString(idIdx)?.toLongOrNull()
                    val lookupKey = c.getString(keyIdx)
                    if (contactId != null && !lookupKey.isNullOrBlank()) {
                        contactLookupUri = ContactsContract.Contacts.getLookupUri(contactId, lookupKey).toString()
                    } else if (contactId != null) {
                        contactLookupUri = android.content.ContentUris
                            .withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId).toString()
                    }
                }
            }

            invalidateContactCache()
            contactLookupUri
        } catch (e: Exception) {
            com.mailchat.ai.AppLogger.log(context, "createOrUpdatePhoneContact failed: ${e.message}")
            null
        }
    }
}

data class Contact(
    val name: String,
    val email: String,
    val photoUri: String?
)

/**
 * All contact details of one person, read from the system address book for the mail-merge of
 * email templates (Vorlagen). Every field defaults to the empty string when the contact has no
 * value for it.
 */
data class ContactDetails(
    val displayName: String = "",
    val givenName: String = "",
    val familyName: String = "",
    val title: String = "",
    val company: String = "",
    val department: String = "",
    val jobTitle: String = "",
    val email: String = "",
    val emailPrivate: String = "",
    val emailWork: String = "",
    val mobile: String = "",
    val phonePrivate: String = "",
    val phoneWork: String = "",
    val fax: String = "",
    val streetPrivate: String = "",
    val postcodePrivate: String = "",
    val cityPrivate: String = "",
    val countryPrivate: String = "",
    val streetWork: String = "",
    val postcodeWork: String = "",
    val cityWork: String = "",
    val countryWork: String = "",
    val birthday: String = "",
    val note: String = "",
    val website: String = ""
)
