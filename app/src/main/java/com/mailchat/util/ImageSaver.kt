package com.mailchat.util

import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream

/**
 * Saves an image as a PNG file in the shared Pictures folder ("Pictures/MailChat") so the user
 * can find it in the gallery / file manager.
 *
 * - Android 10+ (API 29+): via MediaStore (scoped storage, no permission needed).
 * - Android 8.0-9 (API 26-28): into the public Pictures folder when WRITE_EXTERNAL_STORAGE is
 *   granted, otherwise into the app-specific Pictures folder (no permission needed).
 */
object ImageSaver {

    private const val SUB_FOLDER = "MailChat"

    /** The saved file (a real file on the filesystem, usable as an email attachment) and
     * whether it ended up in the shared Pictures folder. */
    data class SavedImage(val file: File, val inPictures: Boolean)

    /**
     * Saves [bitmap] as a PNG named [fileName] in the Pictures folder. Returns the saved file,
     * or null on failure (e.g. storage full).
     */
    fun saveToPictures(context: Context, bitmap: Bitmap, fileName: String): SavedImage? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Write to a temp file first (it doubles as the attachment file), then copy
                // the bytes into MediaStore so the image shows up in the gallery.
                val temp = File(context.cacheDir, fileName)
                FileOutputStream(temp).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/$SUB_FOLDER")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
                )
                var inPictures = false
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        temp.inputStream().use { it.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                    inPictures = true
                }
                SavedImage(temp, inPictures)
            } else {
                val granted = ContextCompat.checkSelfPermission(
                    context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
                val dir = if (granted) {
                    File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                        SUB_FOLDER
                    ).apply { mkdirs() }
                } else {
                    (context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                        ?: File(context.filesDir, "Pictures")).apply { mkdirs() }
                }
                val file = File(dir, fileName)
                FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                SavedImage(file, granted)
            }
        } catch (e: Throwable) {
            null
        }
    }
}
