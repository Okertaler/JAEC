package com.mailchat.ui.component

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import com.mailchat.R
import com.mailchat.util.SpellCheckEngine

/**
 * EditText that draws red wavy underlines under misspelled words and shows an in-app
 * suggestion popup (above the word) when one of them is tapped.
 *
 * The parent sets [errorRanges] after running the spell checker. Tapping a marked word
 * calls [suggestionsProvider]; picking a suggestion replaces the word in place.
 */
class SpellCheckEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : EditText(context, attrs) {

    var errorRanges: List<IntRange> = emptyList()
        set(value) {
            field = value
            invalidate()
        }

    /** Returns suggestions for a tapped (misspelled) word. */
    var suggestionsProvider: ((String) -> List<String>)? = null

    private val density = resources.displayMetrics.density
    private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.RED
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val waveAmp = 1.5f * density
    private val waveHalfWidth = 3f * density
    private val waveGap = 1f * density
    private var currentPopup: PopupWindow? = null

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawWavyUnderlines(canvas)
    }

    private fun drawWavyUnderlines(canvas: Canvas) {
        if (errorRanges.isEmpty()) return
        val l = layout ?: return
        val txt = text ?: return
        val descent = paint.fontMetrics.descent
        for (range in errorRanges) {
            val start = range.first
            val end = range.last + 1
            if (start < 0 || end > txt.length || end <= start) continue
            var line = l.getLineForOffset(start)
            val endLine = l.getLineForOffset(end - 1)
            while (line <= endLine) {
                val segStart = maxOf(start, l.getLineStart(line))
                val segEnd = minOf(end, l.getLineEnd(line))
                if (segEnd > segStart) {
                    val x1 = l.getPrimaryHorizontal(segStart) + paddingLeft
                    val x2 = l.getPrimaryHorizontal(segEnd) + paddingLeft
                    val y = l.getLineBaseline(line) + paddingTop + descent + waveGap
                    drawWavy(canvas, x1, x2, y)
                }
                line++
            }
        }
    }

    private fun drawWavy(canvas: Canvas, x1: Float, x2: Float, y: Float) {
        if (x2 <= x1) return
        val path = Path()
        path.moveTo(x1, y)
        var x = x1
        var up = true
        while (x < x2) {
            val nx = minOf(x + waveHalfWidth, x2)
            val ctrlY = if (up) y - waveAmp * 2 else y + waveAmp * 2
            path.quadTo((x + nx) / 2f, ctrlY, nx, y)
            x = nx
            up = !up
        }
        canvas.drawPath(path, wavePaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val handled = super.onTouchEvent(event)
        if (event.action == MotionEvent.ACTION_UP) {
            post { checkTappedWord() }
        }
        return handled
    }

    private fun checkTappedWord() {
        val txt = text ?: return
        val sel = selectionStart
        if (sel < 0 || sel > txt.length) return
        val range = wordRangeAt(sel) ?: return
        if (errorRanges.none { it.first == range.first && it.last == range.last }) return
        val word = txt.substring(range.first, range.last + 1)
        showSuggestions(word, range)
    }

    private fun wordRangeAt(offset: Int): IntRange? {
        val txt = text ?: return null
        if (offset < 0 || offset > txt.length) return null
        var start = offset
        while (start > 0 && isWordChar(txt[start - 1])) start--
        var end = offset
        while (end < txt.length && isWordChar(txt[end])) end++
        if (end <= start) return null
        return start until end
    }

    private fun isWordChar(c: Char): Boolean = c.isLetter() || c == '\'' || c == '’'

    private fun showSuggestions(word: String, range: IntRange) {
        val suggestions = suggestionsProvider?.invoke(word).orEmpty()
        dismissPopup()
        val pad = (8 * density).toInt()
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(Color.WHITE)
        }
        for (s in suggestions) {
            val tv = TextView(context).apply {
                text = s
                textSize = 16f
                setPadding(pad, pad / 2, pad, pad / 2)
                isClickable = true
                val bg = android.util.TypedValue()
                context.theme.resolveAttribute(android.R.attr.selectableItemBackground, bg, true)
                setBackgroundResource(bg.resourceId)
                setOnClickListener {
                    applyCorrection(range, s)
                    dismissPopup()
                }
            }
            container.addView(tv)
        }
        // "Zum Wörterbuch hinzufügen": nimmt das Wort ins Benutzerwörterbuch auf, damit es
        // nicht mehr unterkringelt wird. Erscheint auch ohne Vorschläge (z.B. Eigennamen).
        if (suggestions.isNotEmpty()) {
            val divider = View(context)
            divider.setBackgroundColor(Color.LTGRAY)
            container.addView(
                divider,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, density.toInt())
            )
        }
        val addTv = TextView(context).apply {
            text = context.getString(R.string.spell_add_to_dictionary, word)
            textSize = 16f
            setPadding(pad, pad / 2, pad, pad / 2)
            isClickable = true
            val bg = android.util.TypedValue()
            context.theme.resolveAttribute(android.R.attr.selectableItemBackground, bg, true)
            setBackgroundResource(bg.resourceId)
            setOnClickListener {
                SpellCheckEngine.addCustomWord(context, word)
                // Unterstreichung sofort entfernen; der Parent rechnet bei der nächsten
                // Textänderung ohnehin neu (das Wort wird dann nicht mehr gemeldet).
                errorRanges = errorRanges.filterNot { it.first == range.first && it.last == range.last }
                dismissPopup()
            }
        }
        container.addView(addTv)
        // NON-focusable: a focusable popup steals focus from the EditText and closes the
        // soft keyboard. The popup only needs taps on suggestions, so focus (and the IME)
        // stays on the EditText while the suggestions are shown.
        val popup = PopupWindow(
            container,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            false
        )
        popup.setBackgroundDrawable(ColorDrawable(Color.WHITE))
        popup.isOutsideTouchable = true
        // Breite gegen die Bildschirmbreite schranken (AT_MOST), damit lange Einträge wie
        // "»wort« zum Wörterbuch hinzufügen" nicht abgeschnitten werden.
        container.measure(
            View.MeasureSpec.makeMeasureSpec(
                context.resources.displayMetrics.widthPixels - (16 * density).toInt(),
                View.MeasureSpec.AT_MOST
            ),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val popupHeight = container.measuredHeight
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        val lineTop = layout?.getLineTop(layout.getLineForOffset(range.first)) ?: 0
        val screenX = loc[0] + paddingLeft
        val screenY = loc[1] + lineTop + paddingTop
        val targetY = (screenY - popupHeight - 4 * density).toInt().coerceAtLeast(0)
        popup.showAtLocation(this, Gravity.NO_GRAVITY, screenX, targetY)
        currentPopup = popup
    }

    private fun applyCorrection(range: IntRange, replacement: String) {
        val editable = text
        val start = range.first.coerceIn(0, editable.length)
        val end = (range.last + 1).coerceIn(start, editable.length)
        editable.replace(start, end, replacement)
        setSelection((start + replacement.length).coerceIn(0, editable.length))
        requestFocus()
    }

    private fun dismissPopup() {
        currentPopup?.dismiss()
        currentPopup = null
    }
}
