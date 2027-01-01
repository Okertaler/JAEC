package com.mailchat.ui.component

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mailchat.R
import com.mailchat.network.SmtpService
import com.mailchat.util.HtmlSanitizer
import com.mailchat.util.SpellCheckEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lets an external toolbar (e.g. one placed above the keyboard) execute formatting commands on a
 * [RichTextEditor]. The editor wires up [execCommand] once its WebView is created.
 */
class RichTextEditorController {
    internal var execCommand: ((String, String?) -> Unit)? = null

    fun exec(command: String, value: String? = null) {
        execCommand?.invoke(command, value)
    }
}

/**
 * A simple rich-text editor (WebView-based, contenteditable).
 *
 * The content is reported as HTML via [onHtmlChange]. Plain-text input is reported as plain
 * text (no tags), so callers can decide whether the result is HTML or not.
 *
 * Content is only pushed INTO the WebView for external changes (AI suggestion, draft restore,
 * forward prep) — never while the user is typing — so the caret is never reset and the display
 * does not flicker. The "user is typing" flag and the last reported content are stored on the
 * [HtmlBridge] as plain (non-observable) fields, so reading/writing them inside the AndroidView
 * `update` lambda (which runs during composition) never triggers a recomposition.
 *
 * The formatting toolbar can either be shown on top of the editor ([showToolbar] = true, the
 * default) or rendered separately via [RichTextToolbar] using the shared [controller] — the
 * latter is used to place the toolbar above the keyboard.
 *
 * Used for the detail-email reply / reply-all / forward compose fields.
 */
@Composable
fun RichTextEditor(
    initialHtml: String,
    onHtmlChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    controller: RichTextEditorController = remember { RichTextEditorController() },
    showToolbar: Boolean = true,
    // In-app spell check (red wavy underlines + suggestion popup), independent of the IME.
    // The WebView's JS side extracts word tokens; the Kotlin SpellCheckEngine checks them
    // against the bundled dictionaries and sends the misspelled indices back for marking.
    spellCheck: Boolean = false,
    /** Optional actions rendered at the start of the built-in formatting toolbar. */
    toolbarLeadingContent: @Composable () -> Unit = {}
) {
    val darkTheme = androidx.compose.foundation.isSystemInDarkTheme()

    val bridge = remember { HtmlBridge() }
    // The editor reported a change (user typing). While this is set, we must NOT push content
    // back into the WebView — doing so resets the caret and makes the display flicker.
    bridge.onChange = { html ->
        bridge.isUserEdit = true
        bridge.lastReported = html
        onHtmlChange(html)
    }

    // --- In-app spell check wiring (WebView <-> SpellCheckEngine) ---
    val spellScope = rememberCoroutineScope()
    val spellContext = LocalContext.current
    if (spellCheck) {
        // JS sends the word tokens (JSON array) + a generation counter; stale results
        // (user typed in the meantime) are ignored on the JS side.
        bridge.onSpellTokens = { wordsJson, gen ->
            spellScope.launch {
                val words = try {
                    val arr = JSONArray(wordsJson)
                    (0 until arr.length()).map { arr.optString(it) }
                } catch (_: Exception) {
                    emptyList()
                }
                val misspelledJson = if (words.isEmpty()) {
                    "[]"
                } else {
                    val lang = SpellCheckEngine.detectLanguage(words.joinToString(" "))
                    bridge.lastLang = lang
                    withContext(Dispatchers.Default) {
                        SpellCheckEngine.loadDictionary(context = spellContext, lang = lang)
                        val out = JSONArray()
                        words.forEachIndexed { i, w ->
                            if (SpellCheckEngine.checkToken(w, lang)) out.put(i)
                        }
                        out.toString()
                    }
                }
                bridge.webView?.evaluateJavascript("markSpellTokens(${JSONObject.quote(misspelledJson)}, $gen)", null)
            }
        }
        // A marked word was tapped: compute suggestions and show them in an in-WebView popup
        // (HTML overlay — it never steals focus, so the soft keyboard stays open). The popup
        // is shown even without suggestions: it then contains only the "add to dictionary" entry.
        bridge.onWordTapped = { word ->
            spellScope.launch {
                val suggestions = withContext(Dispatchers.Default) {
                    SpellCheckEngine.suggest(word, bridge.lastLang)
                }
                val arr = JSONArray()
                suggestions.forEach { arr.put(it) }
                bridge.webView?.evaluateJavascript("showSuggestions(${JSONObject.quote(arr.toString())})", null)
            }
        }
        // "Zum Wörterbuch hinzufügen": Wort persistieren und die Prüfung sofort neu laufen
        // lassen, damit die Unterstreichung verschwindet. Läuft bereits im Main-Thread
        // (Bridge postet dorthin), evaluateJavascript ist damit zulässig.
        bridge.onAddToDictionary = { word ->
            SpellCheckEngine.addCustomWord(spellContext, word)
            bridge.webView?.evaluateJavascript("scheduleSpellCheck()", null)
        }
    }
    // The WebView stretches to the content height (min 220dp) so the whole message can be
    // scrolled with the surrounding layout (finger swipe) instead of inside a fixed box.
    var editorHeightDp by remember { mutableIntStateOf(220) }
    bridge.onHeightChange = { h -> editorHeightDp = h }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
    ) {
        if (showToolbar) {
            RichTextToolbar(
                controller = controller,
                leadingContent = toolbarLeadingContent
            )
            HorizontalDivider()
        }
        // The editable area (WebView). Stretches to the content height (min 220dp); the
        // surrounding scrollable layout provides the scrolling.
        AndroidView(
            factory = { ctx ->
                createEditorWebView(ctx, bridge, initialHtml, placeholder, darkTheme, spellCheck).also { wv ->
                    bridge.webView = wv
                    controller.execCommand = { cmd, value ->
                        // Highlight color without a selection: set the background of the
                        // message field itself (visual only, not part of the email content)
                        // instead of coloring the entire text.
                        val js = when {
                            cmd == "hiliteColor" && value != null -> {
                                "var _sel = window.getSelection();" +
                                    "if (_sel && !_sel.isCollapsed) {" +
                                    "document.getElementById('editor').focus();" +
                                    "document.execCommand('hiliteColor', false, ${JSONObject.quote(value)});" +
                                    "} else {" +
                                    "document.getElementById('editor').style.backgroundColor = ${JSONObject.quote(value)};" +
                                    "}" +
                                    "notify();"
                            }
                            // Undo/Redo: use the WebView's native editing history. No select-all
                            // (that would corrupt the undo stack) — just focus and execute.
                            cmd == "undo" || cmd == "redo" -> {
                                "document.getElementById('editor').focus();" +
                                    "document.execCommand('$cmd');" +
                                    "notify();"
                            }
                            else -> {
                                // All other commands (bold, italic, underline, strikethrough,
                                // text color, font size/family, alignment, lists): execFormat
                                // restores the last caret/selection and applies the format to
                                // that selection — or, when nothing is selected, sets the
                                // browser's pending-format state so it applies to future text
                                // input instead of reformatting the whole message.
                                if (value != null) {
                                    "execFormat('$cmd', ${JSONObject.quote(value)});"
                                } else {
                                    "execFormat('$cmd', null);"
                                }
                            }
                        }
                        wv.evaluateJavascript(js, null)
                    }
                }
            },
            update = { wv ->
                if (bridge.isUserEdit) {
                    // The last change came from the user typing — swallow it so we never push
                    // content back into the WebView (which would reset the caret / flicker).
                    bridge.isUserEdit = false
                } else {
                    val safeHtml = HtmlSanitizer.sanitizeEditorHtml(initialHtml)
                    if (safeHtml != bridge.lastReported) {
                        // External change (AI suggestion applied, draft restored, forward prep) —
                        // push only sanitized HTML, preserving the caret.
                        bridge.lastReported = safeHtml
                        val isHtml = SmtpService.looksLikeHtml(safeHtml)
                        wv.evaluateJavascript(
                            "setContent(${JSONObject.quote(safeHtml)}, $isHtml);",
                            null
                        )
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(editorHeightDp.dp.coerceAtLeast(220.dp))
        )
    }
}

/**
 * The formatting toolbar for a [RichTextEditor]: bold, italic, underline, text color, highlight
 * (background) color, alignment, font size, font family and bullet/numbered lists. Horizontally
 * scrollable when the screen is narrow. Commands are executed through the shared [controller].
 */
@Composable
fun RichTextToolbar(
    controller: RichTextEditorController,
    modifier: Modifier = Modifier,
    // Optional content rendered at the very start of the toolbar (e.g. the compress / mic /
    // AI-answer action icons in the compose overlay).
    leadingContent: @Composable () -> Unit = {}
) {
    var fontSizeLevel by remember { mutableIntStateOf(3) } // browser font sizes 2..5
    var showFontMenu by remember { mutableStateOf(false) }
    var showTextColorMenu by remember { mutableStateOf(false) }
    var showBgColorMenu by remember { mutableStateOf(false) }
    val toolbarScrollState = rememberScrollState()
    LaunchedEffect(Unit) {
        // Show horizontal scrolling once when the editor opens: right, then back left.
        // Each direction takes one second; a narrow toolbar that cannot scroll is left alone.
        val max = withTimeoutOrNull(2_000) {
            snapshotFlow { toolbarScrollState.maxValue }.first { it > 0 }
        } ?: return@LaunchedEffect
        toolbarScrollState.animateScrollTo(max, animationSpec = tween(1000))
        toolbarScrollState.animateScrollTo(0, animationSpec = tween(1000))
    }

    fun exec(command: String, value: String? = null) {
        controller.exec(command, value)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(toolbarScrollState)
            .padding(horizontal = 2.dp, vertical = 2.dp)
    ) {
        leadingContent()
        ToolButton(LucideIcons.Bold, stringResource(R.string.format_bold)) { exec("bold") }
        ToolButton(LucideIcons.Italic, stringResource(R.string.format_italic)) { exec("italic") }
        ToolButton(LucideIcons.Underline, stringResource(R.string.format_underline)) { exec("underline") }
        // Text color.
        Box {
            IconButton(onClick = { showTextColorMenu = true }, modifier = Modifier.padding(horizontal = 1.dp)) {
                Icon(LucideIcons.Type, contentDescription = stringResource(R.string.format_text_color), modifier = Modifier.size(20.dp))
            }
            DropdownMenu(expanded = showTextColorMenu, onDismissRequest = { showTextColorMenu = false }) {
                Box(modifier = Modifier.padding(8.dp)) {
                    ColorPalette(TEXT_COLORS) { c ->
                        showTextColorMenu = false
                        exec("foreColor", c)
                    }
                }
            }
        }
        // Highlight (background) color.
        Box {
            IconButton(onClick = { showBgColorMenu = true }, modifier = Modifier.padding(horizontal = 1.dp)) {
                Icon(LucideIcons.PaintBucket, contentDescription = stringResource(R.string.format_bg_color), modifier = Modifier.size(20.dp))
            }
            DropdownMenu(expanded = showBgColorMenu, onDismissRequest = { showBgColorMenu = false }) {
                Box(modifier = Modifier.padding(8.dp)) {
                    ColorPalette(BG_COLORS) { c ->
                        showBgColorMenu = false
                        exec("hiliteColor", c)
                    }
                }
            }
        }
        ToolDivider()
        ToolButton(LucideIcons.AlignLeft, stringResource(R.string.format_align_left)) { exec("justifyLeft") }
        ToolButton(LucideIcons.AlignCenter, stringResource(R.string.format_align_center)) { exec("justifyCenter") }
        ToolButton(LucideIcons.AlignRight, stringResource(R.string.format_align_right)) { exec("justifyRight") }
        ToolDivider()
        // Font size: step the selection's font size down/up (2=small … 5=extra large).
        TextButton(onClick = {
            fontSizeLevel = (fontSizeLevel - 1).coerceAtLeast(2)
            exec("fontSize", fontSizeLevel.toString())
        }) {
            Text("A\u2212", style = MaterialTheme.typography.labelMedium)
        }
        TextButton(onClick = {
            fontSizeLevel = (fontSizeLevel + 1).coerceAtMost(5)
            exec("fontSize", fontSizeLevel.toString())
        }) {
            Text("A+", style = MaterialTheme.typography.labelMedium)
        }
        Box {
            TextButton(onClick = { showFontMenu = true }) {
                Text(stringResource(R.string.format_font), style = MaterialTheme.typography.labelMedium)
            }
            DropdownMenu(expanded = showFontMenu, onDismissRequest = { showFontMenu = false }) {
                FONT_FAMILIES.forEach { fam ->
                    DropdownMenuItem(
                        text = { Text(fam) },
                        onClick = {
                            showFontMenu = false
                            exec("fontName", fam)
                        }
                    )
                }
            }
        }
        ToolDivider()
        ToolButton(LucideIcons.List, stringResource(R.string.format_bullet_list)) { exec("insertUnorderedList") }
        ToolButton(LucideIcons.ListOrdered, stringResource(R.string.format_number_list)) { exec("insertOrderedList") }
    }
}

@Composable
private fun ToolButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.padding(horizontal = 1.dp)) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ToolDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .width(1.dp)
            .height(20.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

/** A small grid of preset color swatches for the text / highlight color pickers. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPalette(
    colors: List<String>,
    onColorSelected: (String) -> Unit
) {
    FlowRow(
        modifier = Modifier.width(180.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        colors.forEach { color ->
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(android.graphics.Color.parseColor(color)))
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .clickable { onColorSelected(color) }
            )
        }
    }
}

private val FONT_FAMILIES = listOf(
    "Arial",
    "Verdana",
    "Georgia",
    "Times New Roman",
    "Courier New",
    "Tahoma"
)

// Preset palettes for the text color and highlight (background) color pickers.
private val TEXT_COLORS = listOf(
    "#000000", "#7f7f7f", "#ffffff", "#880015",
    "#ed1c24", "#ff7f27", "#fff200", "#22b14c",
    "#00a2e8", "#3f48cc", "#a349a4", "#b97a57"
)
private val BG_COLORS = listOf(
    "#ffffff", "#fff2cc", "#f2f2f2", "#ffcc99",
    "#ff9999", "#ffccff", "#ccffcc", "#99ff99",
    "#99ccff", "#cce6ff", "#ffff99", "#ffcc66"
)

/** JS bridge: forwards editor content changes to Compose on the main thread. */
private class HtmlBridge {
    var onChange: ((String) -> Unit)? = null
    // Content height in CSS px (= dp in the WebView viewport). Used to stretch the WebView
    // to the content height so the whole message can be scrolled with the outer layout.
    var onHeightChange: ((Int) -> Unit)? = null
    // --- In-app spell check (WebView rich-text editor) ---
    // JS sends the extracted word tokens (JSON array) + a generation counter; Kotlin checks
    // them against the dictionary and sends the misspelled indices back via markSpellTokens.
    var onSpellTokens: ((String, Int) -> Unit)? = null
    // A marked (misspelled) word was tapped — Kotlin computes suggestions and shows them.
    var onWordTapped: ((String) -> Unit)? = null
    // "Zum Wörterbuch hinzufügen" wurde im Popup geklickt — Kotlin nimmt das Wort ins
    // Benutzerwörterbuch auf (SpellCheckEngine.addCustomWord).
    var onAddToDictionary: ((String) -> Unit)? = null
    // Set once the WebView exists, so Kotlin can call back into JS (markSpellTokens /
    // showSuggestions). evaluateJavascript must run on the main thread.
    var webView: WebView? = null
    // Language detected during the last spell-check run (used for suggestions).
    var lastLang: String = SpellCheckEngine.LANG_DE
    // Non-observable fields (plain vars) so that reading/writing them in the AndroidView
    // `update` lambda (which runs during composition) never triggers a recomposition.
    var lastReported: String = ""
    var isUserEdit: Boolean = false

    @JavascriptInterface
    fun onHtmlChanged(html: String) {
        val safeHtml = HtmlSanitizer.sanitizeEditorHtml(html)
        Handler(Looper.getMainLooper()).post { onChange?.invoke(safeHtml) }
    }

    @JavascriptInterface
    fun onHeightChanged(heightPx: Int) {
        Handler(Looper.getMainLooper()).post { onHeightChange?.invoke(heightPx) }
    }

    @JavascriptInterface
    fun onSpellTokens(wordsJson: String, gen: Int) {
        Handler(Looper.getMainLooper()).post { onSpellTokens?.invoke(wordsJson, gen) }
    }

    @JavascriptInterface
    fun onWordTapped(word: String) {
        Handler(Looper.getMainLooper()).post { onWordTapped?.invoke(word) }
    }

    @JavascriptInterface
    fun onAddToDictionary(word: String) {
        Handler(Looper.getMainLooper()).post { onAddToDictionary?.invoke(word) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createEditorWebView(
    context: android.content.Context,
    bridge: HtmlBridge,
    initialContent: String,
    placeholder: String,
    darkTheme: Boolean,
    spellCheck: Boolean
): WebView = WebView(context).apply {
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    settings.allowFileAccessFromFileURLs = false
    settings.allowUniversalAccessFromFileURLs = false
    setWebViewClient(object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean = true
    })
    setBackgroundColor(android.graphics.Color.TRANSPARENT)
    isHorizontalScrollBarEnabled = false
    isVerticalScrollBarEnabled = false
    addJavascriptInterface(bridge, "AndroidBridge")
    loadDataWithBaseURL(
        null,
        buildEditorHtml(
            initialContent, placeholder, darkTheme, spellCheck,
            context.getString(com.mailchat.R.string.spell_add_to_dictionary)
        ),
        "text/html", "utf-8", null
    )
}

private fun buildEditorHtml(initialContent: String, placeholder: String, darkTheme: Boolean, spellCheck: Boolean, addWordLabel: String): String {
    val safeContent = HtmlSanitizer.sanitizeEditorHtml(initialContent)
    val safePlaceholder = HtmlSanitizer.escapeHtml(placeholder)
    val textColor = if (darkTheme) "#e0e0e0" else "#222222"
    val placeholderColor = if (darkTheme) "#888888" else "#999999"
    val contentJs = if (SmtpService.looksLikeHtml(safeContent)) {
        "document.getElementById('editor').innerHTML = ${JSONObject.quote(safeContent)};"
    } else {
        "document.getElementById('editor').textContent = ${JSONObject.quote(safeContent)};"
    }
    return """
        <!DOCTYPE html>
        <html>
        <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <style>
            html, body { margin: 0; padding: 0; background: transparent; }
            body { font-family: Arial, Helvetica, sans-serif; font-size: 16px; line-height: 1.5; color: $textColor; }
            #editor { min-height: 200px; padding: 12px; outline: none; white-space: pre-wrap; word-wrap: break-word; }
            #editor:empty::before { content: attr(data-placeholder); color: $placeholderColor; }
            .sc-misspell { text-decoration: underline wavy #e53935; text-underline-offset: 3px; }
        </style>
        </head>
        <body>
        <div id="editor" contenteditable="true" data-placeholder="$safePlaceholder"></div>
        <script>
            var lastNotified = '';
            // Lokalisiertes Label für den "Zum Wörterbuch hinzufügen"-Eintrag im Vorschlags-Popup
            // (enthält %s als Platzhalter für das getippte Wort).
            var ADD_WORD_LABEL_FMT = ${JSONObject.quote(addWordLabel)};
            // Report the editor's content height (CSS px = dp) so the WebView can stretch
            // to it and the surrounding layout can scroll the whole message.
            function reportHeight() {
                AndroidBridge.onHeightChanged(document.getElementById('editor').scrollHeight);
            }
            // Serialize the editor content WITHOUT the spell-check marker spans (they are a
            // purely visual overlay and must never end up in the reported / sent HTML).
            function cleanHtml() {
                var clone = ed.cloneNode(true);
                var spans = clone.querySelectorAll('span.sc-misspell');
                for (var i = 0; i < spans.length; i++) {
                    var s = spans[i];
                    var p = s.parentNode;
                    while (s.firstChild) p.insertBefore(s.firstChild, s);
                    p.removeChild(s);
                }
                clone.normalize();
                return clone.innerHTML;
            }
            function notify() {
                var h = cleanHtml();
                var t = h.replace(/<br\s*\/?>/g, '').replace(/<div>\s*<\/div>/g, '').replace(/<p>\s*<\/p>/g, '').trim();
                if (t === '') h = '';
                if (h !== lastNotified) {
                    lastNotified = h;
                    AndroidBridge.onHtmlChanged(h);
                }
                reportHeight();
            }
            // Replace the editor content while preserving the caret position, so an external
            // push (AI suggestion, draft restore) does not jump the caret to the start.
            function setContent(html, isHtml) {
                var ed = document.getElementById('editor');
                var caretOffset = 0;
                var sel = window.getSelection();
                if (sel && sel.rangeCount > 0) {
                    var range = sel.getRangeAt(0);
                    var pre = range.cloneRange();
                    pre.selectNodeContents(ed);
                    pre.setEnd(range.endContainer, range.endOffset);
                    caretOffset = pre.toString().length;
                }
                if (isHtml) { ed.innerHTML = html; } else { ed.textContent = html; }
                lastNotified = ed.innerHTML;
                var newSel = window.getSelection();
                var r = document.createRange();
                var offset = caretOffset;
                var done = false;
                var walker = document.createTreeWalker(ed, NodeFilter.SHOW_TEXT, null);
                var tn;
                while ((tn = walker.nextNode()) && !done) {
                    if (offset <= tn.length) { r.setStart(tn, offset); r.collapse(true); done = true; }
                    else { offset -= tn.length; }
                }
                if (!done) { r.selectNodeContents(ed); r.collapse(false); }
                newSel.removeAllRanges();
                newSel.addRange(r);
                ed.focus();
                reportHeight();
                scheduleSpellCheck();
            }
            var ed = document.getElementById('editor');
            // Remember the last caret/selection inside the editor. Tapping a toolbar button
            // takes focus away from the WebView, and the browser may then restore a wrong (or
            // spurious whole-content) selection — which would reformat the whole message. The
            // saved range is the source of truth for where the user actually was.
            var _savedRange = null;
            function saveSelection() {
                var sel = window.getSelection();
                if (sel && sel.rangeCount > 0) {
                    var range = sel.getRangeAt(0);
                    if (ed.contains(range.startContainer) && ed.contains(range.endContainer)) {
                        _savedRange = range.cloneRange();
                    }
                }
            }
            // Execute a formatting command from the toolbar. The saved caret/selection is
            // restored first. With a selection the format applies to it; without one the command
            // sets the browser's pending-format state, so it applies to future text input instead
            // of reformatting the whole message.
            function execFormat(cmd, value) {
                ed.focus();
                var sel = window.getSelection();
                if (_savedRange) {
                    sel.removeAllRanges();
                    sel.addRange(_savedRange);
                } else if (sel && sel.rangeCount > 0 && !sel.isCollapsed) {
                    // No saved selection but a selection exists — it may be spurious (created
                    // when the WebView re-focused). Collapse it so we never reformat everything.
                    sel.collapseToEnd();
                }
                if (value !== null && value !== undefined) {
                    document.execCommand(cmd, false, value);
                } else {
                    document.execCommand(cmd, false);
                }
                notify();
            }
            // ---- In-app spell check (WebView side) ----
            // The Kotlin SpellCheckEngine owns the dictionaries. The JS side extracts word
            // tokens per text node (no cross-node offset mapping needed), sends them to
            // Kotlin, and marks the returned misspelled indices with .sc-misspell spans
            // (red wavy underline via CSS). Tapping a marked word asks Kotlin for
            // suggestions, shown in an HTML popup that never steals focus (keyboard stays).
            var SPELLCHECK = ${if (spellCheck) "true" else "false"};
            var _spellTokens = [];
            var _spellTimer = null;
            var _spellGen = 0;
            var _tappedSpan = null;

            function collectSpellTokens() {
                _spellTokens = [];
                var walker = document.createTreeWalker(ed, NodeFilter.SHOW_TEXT, null);
                var node;
                var re = /[A-Za-zÄÖÜäöüß]+(?:['’][A-Za-zÄÖÜäöüß]+)*/g;
                while ((node = walker.nextNode())) {
                    var t = node.textContent;
                    var m;
                    while ((m = re.exec(t)) !== null) {
                        var tok = m[0];
                        if (tok.length < 2) continue;
                        var prev = m.index > 0 ? t.charAt(m.index - 1) : '';
                        var next = re.lastIndex < t.length ? t.charAt(re.lastIndex) : '';
                        if (prev === '@' || prev === '.' || next === '@') continue;
                        _spellTokens.push({ node: node, start: m.index, end: re.lastIndex, w: tok });
                    }
                }
            }

            function scheduleSpellCheck() {
                if (!SPELLCHECK) return;
                if (_spellTimer) clearTimeout(_spellTimer);
                _spellTimer = setTimeout(runSpellCheck, 500);
            }

            function runSpellCheck() {
                if (!SPELLCHECK) return;
                _spellGen++;
                collectSpellTokens();
                var words = [];
                for (var i = 0; i < _spellTokens.length; i++) words.push(_spellTokens[i].w);
                AndroidBridge.onSpellTokens(JSON.stringify(words), _spellGen);
            }

            function unwrapMisspellSpans() {
                var spans = ed.querySelectorAll('span.sc-misspell');
                for (var i = 0; i < spans.length; i++) {
                    var s = spans[i];
                    var p = s.parentNode;
                    while (s.firstChild) p.insertBefore(s.firstChild, s);
                    p.removeChild(s);
                }
                ed.normalize();
            }

            function wrapTokenRange(node, start, end) {
                var n = node;
                if (start > 0) n = n.splitText(start);
                var len = end - start;
                var span = document.createElement('span');
                span.className = 'sc-misspell';
                span.textContent = n.textContent.substring(0, len);
                n.parentNode.insertBefore(span, n);
                if (len < n.textContent.length) n.splitText(len);
                n.parentNode.removeChild(n);
            }

            function markSpellTokens(indicesJson, gen) {
                if (!SPELLCHECK || gen !== _spellGen) return;
                var indices;
                try { indices = JSON.parse(indicesJson); } catch (e) { return; }
                var caret = saveCaretOffset();
                unwrapMisspellSpans();
                collectSpellTokens();
                // Descending order: wrapping a token splits its text node, but the original
                // node keeps everything before the split — so smaller offsets stay valid.
                indices.sort(function(a, b) { return b - a; });
                for (var i = 0; i < indices.length; i++) {
                    var tk = _spellTokens[indices[i]];
                    if (tk && tk.node && tk.node.parentNode) {
                        wrapTokenRange(tk.node, tk.start, tk.end);
                    }
                }
                if (caret >= 0 && document.activeElement === ed) restoreCaretOffset(caret);
            }

            function saveCaretOffset() {
                var sel = window.getSelection();
                if (!sel || sel.rangeCount === 0) return -1;
                var r = sel.getRangeAt(0);
                if (!ed.contains(r.startContainer)) return -1;
                var pre = r.cloneRange();
                pre.selectNodeContents(ed);
                pre.setEnd(r.startContainer, r.startOffset);
                return pre.toString().length;
            }

            function restoreCaretOffset(off) {
                var sel = window.getSelection();
                var r = document.createRange();
                var walker = document.createTreeWalker(ed, NodeFilter.SHOW_TEXT, null);
                var tn, done = false;
                while ((tn = walker.nextNode()) && !done) {
                    if (off <= tn.length) { r.setStart(tn, off); r.collapse(true); done = true; }
                    else { off -= tn.length; }
                }
                if (!done) { r.selectNodeContents(ed); r.collapse(false); }
                sel.removeAllRanges();
                sel.addRange(r);
            }

            function hideSuggestions() {
                var pop = document.getElementById('sc-suggestions');
                if (pop && pop.parentNode) pop.parentNode.removeChild(pop);
            }

            function showSuggestions(wordsJson) {
                hideSuggestions();
                var span = _tappedSpan;
                if (!span || !span.parentNode) return;
                var words;
                try { words = JSON.parse(wordsJson); } catch (e) { return; }
                var word = span.textContent || '';
                var rect = span.getBoundingClientRect();
                var pop = document.createElement('div');
                pop.id = 'sc-suggestions';
                pop.style.cssText = 'position:fixed;z-index:9999;background:#ffffff;border:1px solid #bbbbbb;border-radius:10px;box-shadow:0 3px 10px rgba(0,0,0,0.3);padding:6px 0;max-width:88vw;';
                // Prevent the popup from taking focus away from the editor (keeps the soft
                // keyboard open). Click events still fire.
                pop.addEventListener('mousedown', function(e) { e.preventDefault(); });
                for (var i = 0; i < words.length; i++) {
                    (function(w) {
                        var b = document.createElement('div');
                        b.textContent = w;
                        b.style.cssText = 'padding:9px 16px;font-size:16px;color:#222222;';
                        b.addEventListener('click', function(e) {
                            e.stopPropagation();
                            applySuggestion(w);
                        });
                        pop.appendChild(b);
                    })(words[i]);
                }
                // "Zum Wörterbuch hinzufügen": nimmt das Wort ins Benutzerwörterbuch auf,
                // damit es nicht mehr unterkringelt wird. Erscheint auch ohne Vorschläge.
                if (words.length) {
                    var sep = document.createElement('div');
                    sep.style.cssText = 'border-top:1px solid #dddddd;margin:4px 0;';
                    pop.appendChild(sep);
                }
                var addB = document.createElement('div');
                addB.textContent = ADD_WORD_LABEL_FMT.replace('%s', word);
                addB.style.cssText = 'padding:9px 16px;font-size:16px;color:#222222;';
                addB.addEventListener('click', function(e) {
                    e.stopPropagation();
                    hideSuggestions();
                    _tappedSpan = null;
                    if (word) AndroidBridge.onAddToDictionary(word);
                });
                pop.appendChild(addB);
                document.body.appendChild(pop);
                var popRect = pop.getBoundingClientRect();
                var top = rect.top - popRect.height - 6;
                if (top < 4) top = rect.bottom + 6;
                var left = rect.left;
                var maxLeft = window.innerWidth - popRect.width - 4;
                if (left > maxLeft) left = maxLeft;
                if (left < 4) left = 4;
                pop.style.top = top + 'px';
                pop.style.left = left + 'px';
            }

            function applySuggestion(w) {
                var span = _tappedSpan;
                hideSuggestions();
                _tappedSpan = null;
                if (!span || !span.parentNode) return;
                var parent = span.parentNode;
                var textNode = document.createTextNode(w);
                parent.replaceChild(textNode, span);
                parent.normalize();
                var sel = window.getSelection();
                var r = document.createRange();
                r.setStart(textNode, w.length);
                r.collapse(true);
                sel.removeAllRanges();
                sel.addRange(r);
                ed.focus();
                notify();
                scheduleSpellCheck();
            }

            function onEditorInput() {
                // Invalidate any in-flight check result (the DOM changed since it was sent).
                _spellGen++;
                scheduleSpellCheck();
                notify();
            }

            document.addEventListener('selectionchange', saveSelection);
            ed.addEventListener('blur', saveSelection);
            ed.addEventListener('input', onEditorInput);
            ed.addEventListener('keyup', notify);
            ed.addEventListener('mouseup', notify);
            ed.addEventListener('click', function(e) {
                if (!SPELLCHECK) return;
                var t = e.target;
                if (t && t.classList && t.classList.contains('sc-misspell')) {
                    _tappedSpan = t;
                    AndroidBridge.onWordTapped(t.textContent);
                }
            });
            document.addEventListener('click', function(e) {
                var pop = document.getElementById('sc-suggestions');
                if (!pop) return;
                if (e.target === pop || pop.contains(e.target)) return;
                hideSuggestions();
            });
            $contentJs
            reportHeight();
            scheduleSpellCheck();
        </script>
        </body>
        </html>
    """.trimIndent()
}
