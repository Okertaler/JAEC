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
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactService @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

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

    private fun customPhotoDir(): File {
        val dir = File(context.filesDir, "contact_photos")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getCustomPhotoUri(email: String): String? {
        val file = File(customPhotoDir(), "${email.lowercase()}.jpg")
        return if (file.exists() && file.length() > 0) "file://${file.absolutePath}" else null
    }

    suspend fun setCustomPhoto(email: String, sourceUri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val file = File(customPhotoDir(), "${email.lowercase()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext false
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
                val name = map[key]?.first?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                key to name
            }.toMap()
        }

    suspend fun getAllContacts(): List<Contact> = withContext(Dispatchers.IO) {
        contactMap().entries.map { (email, entry) ->
            Contact(name = entry.first, email = email, photoUri = getCustomPhotoUri(email) ?: entry.second)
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
