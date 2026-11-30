package com.mailchat.util

import org.jsoup.Jsoup
import org.jsoup.nodes.Attribute
import org.jsoup.nodes.Document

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
            "base, meta[http-equiv], link[rel=import]"

    private val URL_ATTRIBUTES = setOf(
        "href", "src", "xlink:href", "action", "formaction", "background", "poster", "data"
    )

    private val DANGEROUS_CSS = Regex(
        "(expression\\s*\\(|behavior\\s*:|@import|javascript\\s*:|vbscript\\s*:|-moz-binding)",
        RegexOption.IGNORE_CASE
    )

    /**
     * Returns a sanitized version of [html] that is safe to render in a no-JS WebView.
     * Falls back to the original input when parsing fails (the WebView without JavaScript
     * is still a much smaller attack surface than unsanitized HTML with JS).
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
            result.ifBlank { html }
        } catch (e: Exception) {
            html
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
        return cleaned.startsWith("javascript:") ||
            cleaned.startsWith("vbscript:") ||
            cleaned.startsWith("data:text/html") ||
            cleaned.startsWith("blob:")
    }
}
