package com.mailchat.util

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PdfPrintCallbackBridge
import android.webkit.WebView
import android.webkit.WebViewClient
import com.lowagie.text.pdf.PdfReader
import com.lowagie.text.pdf.PdfStamper
import com.lowagie.text.pdf.PdfWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume

/**
 * Export a single email as a PDF file.
 *
 * Rendering is done by an off-screen [WebView] via its [android.print.PrintDocumentAdapter]
 * (so the PDF looks exactly like the email, including inline/CID images). The resulting
 * (unencrypted) PDF is then optionally encrypted with OpenPDF according to the selected mode.
 */
object PdfExportHelper {

    /** 1 = no encryption. */
    const val MODE_NONE = 1

    /** 2 = fully encrypted: a user password is required to open the file. */
    const val MODE_USER_PASSWORD = 2

    /** 3 = opening is free, but editing is blocked with the user's own (owner) password. */
    const val MODE_OWNER_PASSWORD = 3

    /** 4 = opening is free, editing is blocked with a random (discarded) owner password → archive. */
    const val MODE_OWNER_RANDOM = 4

    /**
     * Renders [html] into the PDF file [outFile] using an off-screen WebView.
     *
     * Network images are only fetched when [loadImages] is true; inline data-URI images
     * (e.g. CID images resolved earlier) are always rendered. Must be called on the main
     * thread context (it switches to [Dispatchers.Main] itself).
     *
     * @return true when a non-empty PDF was written to [outFile].
     */
    suspend fun renderHtmlToPdf(
        context: Context,
        html: String,
        loadImages: Boolean,
        outFile: File
    ): Boolean = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val webView = WebView(context)
            var finished = false
            fun finish(success: Boolean) {
                if (finished) return
                finished = true
                try {
                    webView.destroy()
                } catch (_: Exception) {
                }
                if (cont.isActive) cont.resume(success)
            }

            // Safety net: if the page never finishes (or printing hangs), fail after 30 s.
            Handler(Looper.getMainLooper()).postDelayed({ finish(false) }, 30_000)

            webView.settings.javaScriptEnabled = false
            webView.settings.blockNetworkImage = !loadImages
            webView.settings.allowFileAccess = false
            webView.settings.allowContentAccess = false

            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    // Small delay so (network) images have time to load before printing.
                    Handler(Looper.getMainLooper()).postDelayed({
                        if (finished) return@postDelayed
                        try {
                            val attrs = PrintAttributes.Builder()
                                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                                .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                                .build()
                            val adapter = view.createPrintDocumentAdapter("email-export")
                            val layoutCb = PdfPrintCallbackBridge.layoutCallback(
                                onFinished = { _, _ ->
                                    try {
                                        val fd = ParcelFileDescriptor.open(
                                            outFile,
                                            ParcelFileDescriptor.MODE_CREATE or
                                                ParcelFileDescriptor.MODE_READ_WRITE or
                                                ParcelFileDescriptor.MODE_TRUNCATE
                                        )
                                        val writeCb = PdfPrintCallbackBridge.writeCallback(
                                            onFinished = {
                                                try {
                                                    fd.close()
                                                } catch (_: Exception) {
                                                }
                                                finish(true)
                                            },
                                            onFailed = {
                                                try {
                                                    fd.close()
                                                } catch (_: Exception) {
                                                }
                                                finish(false)
                                            },
                                            onCancelled = {
                                                try {
                                                    fd.close()
                                                } catch (_: Exception) {
                                                }
                                                finish(false)
                                            }
                                        )
                                        adapter.onWrite(arrayOf(PageRange.ALL_PAGES), fd, null, writeCb)
                                    } catch (e: Throwable) {
                                        // Throwable (not just Exception): the android.print callback
                                        // bridge may raise IllegalAccessError on some devices; fail
                                        // gracefully instead of crashing.
                                        finish(false)
                                    }
                                },
                                onFailed = { finish(false) },
                                onCancelled = { finish(false) }
                            )
                            adapter.onLayout(null, attrs, null, layoutCb, null)
                        } catch (e: Throwable) {
                            // Throwable (not just Exception): the android.print callback bridge may
                            // raise IllegalAccessError on some devices; fail gracefully.
                            finish(false)
                        }
                    }, 600)
                }
            }
            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            cont.invokeOnCancellation {
                try {
                    webView.destroy()
                } catch (_: Exception) {
                }
            }
        }
    }

    /**
     * Encrypts the PDF [input] according to [mode] and returns the resulting bytes.
     *
     * - [MODE_NONE]: returns [input] unchanged.
     * - [MODE_USER_PASSWORD]: [userPassword] is required to open; owner password is random.
     * - [MODE_OWNER_PASSWORD]: opens without a password; [userPassword] is the owner password
     *   that would be needed to lift the edit restriction (recoverable by the user).
     * - [MODE_OWNER_RANDOM]: opens without a password; the owner password is random and
     *   discarded, so the edit restriction can never be lifted (immutable archive).
     *
     * All encrypted modes allow printing/copying/form-fill/accessibility but block modifying
     * the contents.
     */
    fun encryptPdf(input: ByteArray, mode: Int, userPassword: String?): ByteArray {
        if (mode == MODE_NONE) return input
        val reader = PdfReader(input)
        val bos = ByteArrayOutputStream()
        val stamper = PdfStamper(reader, bos)
        // Everything except ALLOW_MODIFY_CONTENTS → editing is blocked.
        val perms = PdfWriter.ALLOW_PRINTING or
            PdfWriter.ALLOW_COPY or
            PdfWriter.ALLOW_DEGRADED_PRINTING or
            PdfWriter.ALLOW_ASSEMBLY or
            PdfWriter.ALLOW_FILL_IN or
            PdfWriter.ALLOW_SCREENREADERS
        val enc = PdfWriter.ENCRYPTION_AES_128
        val randomOwner = UUID.randomUUID().toString().toByteArray(Charsets.UTF_8)
        when (mode) {
            MODE_USER_PASSWORD -> stamper.setEncryption(
                (userPassword ?: "").toByteArray(Charsets.UTF_8),
                randomOwner,
                perms,
                enc
            )
            MODE_OWNER_PASSWORD -> stamper.setEncryption(
                null,
                (userPassword ?: "").toByteArray(Charsets.UTF_8),
                perms,
                enc
            )
            MODE_OWNER_RANDOM -> stamper.setEncryption(
                null,
                randomOwner,
                perms,
                enc
            )
        }
        stamper.close()
        reader.close()
        return bos.toByteArray()
    }

    /**
     * Builds the complete export document: a header (subject / from / to / cc / date) followed
     * by the body. [bodyHtml] must already be safe to render as-is: for HTML emails it is the
     * CID-resolved, sanitized body; for plain text it is the escaped text inside a <pre> block
     * (as produced by the email view). Header fields are escaped here.
     *
     * If [bodyHtml] is already a full document (contains a <body> tag), the header is injected
     * right after the opening <body> tag; otherwise everything is wrapped in a minimal document.
     */
    fun buildExportHtml(
        subject: String,
        from: String,
        to: String,
        cc: String,
        dateStr: String,
        bodyHtml: String,
        labelFrom: String,
        labelTo: String,
        labelCc: String,
        labelDate: String
    ): String {
        fun esc(s: String): String = s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
        val header = buildString {
            append("<div style=\"border-bottom:1px solid #cccccc;margin:0 0 14px 0;padding-bottom:10px;\">")
            append("<div style=\"font-size:18px;font-weight:bold;margin-bottom:8px;\">")
            append(esc(subject))
            append("</div>")
            append("<table style=\"border-collapse:collapse;font-size:12px;color:#333333;\">")
            fun row(label: String, value: String) {
                append("<tr><td style=\"padding:2px 10px 2px 0;font-weight:bold;vertical-align:top;\">")
                append(esc(label))
                append(":</td><td style=\"padding:2px 0;vertical-align:top;\">")
                append(esc(value))
                append("</td></tr>")
            }
            row(labelFrom, from)
            row(labelTo, to)
            if (cc.isNotBlank()) row(labelCc, cc)
            row(labelDate, dateStr)
            append("</table></div>")
        }
        val baseCss = "<style>body{font-family:sans-serif;margin:0;padding:4mm;}</style>"
        // The body is used as-is (already sanitized / escaped). If it is a full document, inject
        // the header after the opening <body> tag; otherwise wrap it in a minimal document.
        return if (bodyHtml.contains("<body", ignoreCase = true)) {
            bodyHtml.replace(Regex("<body[^>]*>", RegexOption.IGNORE_CASE)) { m ->
                m.value + baseCss + header
            }
        } else {
            "<!DOCTYPE html><html><head><meta charset=\"utf-8\">" +
                baseCss +
                "</head><body>" + header + bodyHtml + "</body></html>"
        }
    }

    /**
     * Full export pipeline: render [html] to a temp PDF, encrypt it per [mode], then write the
     * bytes to [targetUri] (a SAF document URI). Returns true on success.
     */
    suspend fun renderEncryptAndSave(
        context: Context,
        html: String,
        loadImages: Boolean,
        mode: Int,
        userPassword: String?,
        targetUri: Uri
    ): Boolean {
        val tempFile = File(context.cacheDir, "pdf_export_${System.currentTimeMillis()}.pdf")
        // WebView rendering must happen on the main thread.
        val rendered = renderHtmlToPdf(context, html, loadImages, tempFile)
        if (!rendered || !tempFile.exists() || tempFile.length() == 0L) {
            try {
                tempFile.delete()
            } catch (_: Exception) {
            }
            return false
        }
        // File I/O + encryption off the main thread.
        return withContext(Dispatchers.IO) {
            try {
                var bytes = tempFile.readBytes()
                try {
                    tempFile.delete()
                } catch (_: Exception) {
                }
                bytes = encryptPdf(bytes, mode, userPassword)
                context.contentResolver.openOutputStream(targetUri)?.use { it.write(bytes) }
                true
            } catch (e: Throwable) {
                // Throwable (not just Exception): OpenPDF's stamping/encryption path can raise
                // Errors (e.g. NoClassDefFoundError for java.awt.* on Android). Catching Throwable
                // keeps the app alive and lets us log the full stack trace for diagnosis.
                val trace = android.util.Log.getStackTraceString(e)
                com.mailchat.ai.AppLogger.log(
                    context,
                    "PDF export failed: ${e.javaClass.name}: ${e.message}\n$trace"
                )
                android.util.Log.e("PdfExport", "PDF export failed (mode=$mode)", e)
                false
            }
        }
    }
}