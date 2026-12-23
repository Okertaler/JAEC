package com.mailchat.util

import org.jsoup.Jsoup
import org.jsoup.nodes.Attribute
import org.jsoup.nodes.Document
import org.jsoup.nodes.Entities

/**
 * Sanitizes untrusted HTML (incoming email bodies) for safe rendering in a WebView with
 * JavaScript disabled — the "safe message view":
 *
 *  - removes active/embedded elements: script, iframe, frame, object, embed, applet,
 *    form controls, base, meta[http-equiv] (redirects/refresh), link[import]
 *  - removes all event-handler attributes (onclick, onerror, ...)
 *  - removes dangerous URLs (javascript:, vbscript:, data:text/html) from href/src/...
 *  - neutralizes dangerous CSS (expression(), behavior:, @import, javascript: in url())
 *
 * Legitimate content is kept: inline styling, tables, images (cid:/data: URIs included),
 * links (they are intercepted by the WebView client and confirmed by the user before opening).
 */
object HtmlSanitizer {

    // SVG is removed entirely: it can carry scripts, animations and external references
    // (xlink:href) that are hard to sanitize completely, and it is rarely needed in emails.
    private val DANGEROUS_ELEMENTS =
        "script, iframe, frame, frameset, object, embed, applet, svg, " +
            "form, input, button, select, textarea, " +
            "base, meta, link, template, noscript, math, annotation-xml"

    private val URL_ATTRIBUTES = setOf(
        "href", "src", "xlink:href", "action", "formaction", "background", "poster", "data", "srcdoc"
    )

    private val DANGEROUS_CSS = Regex(
        "(expression\\s*\\(|behavior\\s*:|@import|javascript\\s*:|vbscript\\s*:|-moz-binding)",
        RegexOption.IGNORE_CASE
    )

    /**
     * Returns a sanitized version of [html] that is safe to render in a no-JS WebView.
     * Parsing failures and empty results fail closed: the input is returned only as escaped
     * text, never as active HTML.
     */
    fun sanitize(html: String): String {
        if (html.isBlank()) return html
        return try {
            val doc: Document = Jsoup.parse(html)
            doc.select(DANGEROUS_ELEMENTS).remove()
            // <style> blocks (head or body) with dangerous CSS are removed entirely; the safe
            // ones are kept. Head styles are prepended to the body output below, because the
            // caller renders the result as a body fragment.
            for (style in doc.select("style")) {
                if (DANGEROUS_CSS.containsMatchIn(style.html())) style.remove()
            }
            for (element in doc.getAllElements()) {
                cleanAttributes(element)
            }
            doc.outputSettings().prettyPrint(false)
            val headStyles = doc.head()?.select("style")?.map { it.outerHtml() } ?: emptyList()
            val bodyHtml = doc.body()?.html() ?: ""
            val result = headStyles.joinToString("") + bodyHtml
            result.ifBlank { escapeHtml(html) }
        } catch (e: Exception) {
            escapeHtml(html)
        }
    }

    /** Escapes text for safe insertion into HTML text or an HTML attribute. */
    fun escapeHtml(value: String): String = Entities.escape(value)
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    private val EDITOR_TAGS = setOf(
        "b", "strong", "i", "em", "u", "s", "strike", "div", "span", "p", "br",
        "ul", "ol", "li", "font", "table", "thead", "tbody", "tfoot", "tr", "td", "th"
    )
    private val EDITOR_ATTRIBUTES = setOf(
        "style", "color", "face", "size", "align", "colspan", "rowspan"
    )
    private val EDITOR_CSS_PROPERTIES = setOf(
        "color", "background-color", "font-size", "font-family", "font-weight",
        "font-style", "text-decoration", "text-align"
    )
    private val CSS_URL = Regex("url\\s*\\(", RegexOption.IGNORE_CASE)

    /**
     * Strict sanitizer for contenteditable HTML. It keeps basic formatting only and removes
     * active content, links, images and unsafe attributes before the value reaches a WebView.
     */
    fun sanitizeEditorHtml(html: String): String {
        if (html.isBlank()) return html
        return try {
            val doc = Jsoup.parse(html)
            doc.select(DANGEROUS_ELEMENTS).remove()
            doc.select("style, template, noscript, math, annotation-xml").remove()
            val body = doc.body() ?: return escapeHtml(html)
            for (element in body.getAllElements().toList()) {
                if (element == body) continue
                if (element.tagName().lowercase() !in EDITOR_TAGS) element.unwrap()
            }
            for (element in body.getAllElements()) {
                if (element == body) continue
                for (attr in element.attributes().asList()) {
                    val key = attr.key.lowercase()
                    val keep = key in EDITOR_ATTRIBUTES &&
                        (key != "style" || isSafeEditorStyle(attr.value))
                    if (!keep) element.removeAttr(attr.key)
                }
            }
            doc.outputSettings().prettyPrint(false)
            body.html().ifBlank { escapeHtml(html) }
        } catch (e: Exception) {
            escapeHtml(html)
        }
    }

    private fun isSafeEditorStyle(value: String): Boolean {
        if (value.isBlank() || DANGEROUS_CSS.containsMatchIn(value) || CSS_URL.containsMatchIn(value)) {
            return false
        }
        return value.split(';').all { declaration ->
            if (declaration.isBlank()) return@all true
            val parts = declaration.split(':', limit = 2)
            parts.size == 2 &&
                parts[0].trim().lowercase() in EDITOR_CSS_PROPERTIES &&
                parts[1].isNotBlank()
        }
    }

    private fun cleanAttributes(element: org.jsoup.nodes.Element) {
        val toRemove = mutableListOf<Attribute>()
        for (attr in element.attributes().asList()) {
            val key = attr.key
            val keyLower = key.lowercase()
            when {
                // Event handlers: onclick, onerror, onmouseover, ...
                keyLower.startsWith("on") -> toRemove.add(attr)
                // Dangerous URLs in URL-bearing attributes.
                keyLower in URL_ATTRIBUTES && isDangerousUrl(attr.value) -> toRemove.add(attr)
                // Inline styles with dangerous CSS.
                keyLower == "style" && DANGEROUS_CSS.containsMatchIn(attr.value) -> toRemove.add(attr)
            }
        }
        for (attr in toRemove) {
            element.removeAttr(attr.key)
        }
    }

    private fun isDangerousUrl(value: String): Boolean {
        // Strip whitespace, control chars and leading null bytes that browsers may ignore.
        val cleaned = value.replace(Regex("[\\x00-\\x20]"), "").lowercase()
        val safeDataImage = listOf(
            "data:image/png", "data:image/jpeg", "data:image/jpg",
            "data:image/gif", "data:image/webp", "data:image/bmp"
        ).any { cleaned.startsWith(it) }
        return cleaned.startsWith("javascript:") ||
            cleaned.startsWith("vbscript:") ||
            (cleaned.startsWith("data:") && !safeDataImage) ||
            cleaned.startsWith("blob:")
    }
}
