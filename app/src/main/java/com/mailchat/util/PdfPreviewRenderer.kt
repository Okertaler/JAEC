package com.mailchat.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileOutputStream

/** Renders the first page of a local PDF into a bounded PNG for chat-bubble previews. */
object PdfPreviewRenderer {
    private const val MAX_WIDTH_PX = 1_200
    private const val MAX_SOURCE_BYTES = 25L * 1024L * 1024L

    /**
     * Returns a cached PNG of page one, or null for encrypted, invalid, missing or oversized PDFs.
     * Rendering is deliberately bounded to avoid large bitmaps in a chat list.
     */
    fun renderFirstPage(context: Context, source: File, attachmentId: Long): File? {
        if (!source.isFile || source.length() <= 0L || source.length() > MAX_SOURCE_BYTES) return null
        val directory = File(context.cacheDir, "pdf_previews").apply { mkdirs() }
        val output = File(
            directory,
            "${attachmentId}_${source.length()}_${source.lastModified()}.png"
        )
        if (output.isFile && output.length() > 0L) return output

        var descriptor: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var bitmap: Bitmap? = null
        return try {
            val fileDescriptor = ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY)
            descriptor = fileDescriptor
            val pdfRenderer = PdfRenderer(fileDescriptor)
            renderer = pdfRenderer
            if (pdfRenderer.pageCount <= 0) return null
            pdfRenderer.openPage(0).use { page ->
                val scale = minOf(1f, MAX_WIDTH_PX.toFloat() / page.width.toFloat())
                val width = (page.width * scale).toInt().coerceAtLeast(1)
                val height = (page.height * scale).toInt().coerceAtLeast(1)
                val renderedBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                bitmap = renderedBitmap
                page.render(renderedBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                FileOutputStream(output).use { stream ->
                    renderedBitmap.compress(Bitmap.CompressFormat.PNG, 90, stream)
                }
                output
            }
        } catch (_: Exception) {
            output.delete()
            null
        } finally {
            bitmap?.recycle()
            runCatching { renderer?.close() }
            runCatching { descriptor?.close() }
        }
    }
}
