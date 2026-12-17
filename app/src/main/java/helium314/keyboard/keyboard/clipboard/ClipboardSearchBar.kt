// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.clipboard

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PorterDuff
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import helium314.keyboard.latin.ClipboardHistoryEntry
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.isReducedMotion

/**
 * Clipboard search above the letters: a horizontally scrolling row of matching clip snippet chips,
 * then the search field with the query. Tapping a chip pastes the complete stored item.
 */
@SuppressLint("ViewConstructor")
class ClipboardSearchBar(
    context: Context,
    private val textColor: Int,
    fieldColor: Int,
    caretColor: Int,
    val rowHeight: Int,
    private val onClose: () -> Unit,
    private val onPick: (ClipboardHistoryEntry) -> Unit,
) : LinearLayout(context) {
    private val density = resources.displayMetrics.density
    private val fieldHeight = (36 * density).toInt()
    private val padding = (6 * density).toInt()
    private val chipHeight = (rowHeight - (4 * density).toInt()).coerceAtLeast((24 * density).toInt())
    val totalHeight = rowHeight + fieldHeight + 2 * padding

    private val chipsRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding((2 * density).toInt(), 0, (2 * density).toInt(), 0)
    }
    private val scroll = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        addView(chipsRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
    }
    private val noResults = TextView(context).apply {
        setText(R.string.clipboard_search_none)
        setTextColor(withAlpha(textColor, 0x99))
        setTextSize(TypedValue.COMPLEX_UNIT_PX, 14 * density)
        gravity = Gravity.CENTER
        visibility = GONE
    }
    private val queryView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_PX, 16 * density)
        isSingleLine = true
        ellipsize = TextUtils.TruncateAt.START
    }
    private val caret = View(context).apply { setBackgroundColor(caretColor) }
    private val blink = ObjectAnimator.ofFloat(caret, View.ALPHA, 1f, 1f, 0f, 0f).apply {
        duration = 1000
        repeatCount = ValueAnimator.INFINITE
    }

    init {
        orientation = VERTICAL
        setPadding((8 * density).toInt(), padding, (8 * density).toInt(), padding)
        addView(FrameLayout(context).apply {
            addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, rowHeight))
            addView(noResults, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, rowHeight))
        }, LayoutParams(LayoutParams.MATCH_PARENT, rowHeight))

        val field = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = fieldHeight / 2f
                setColor(fieldColor)
            }
            setPadding((10 * density).toInt(), 0, (4 * density).toInt(), 0)
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_ios_search)
                setColorFilter(withAlpha(textColor, 0x8C), PorterDuff.Mode.SRC_IN)
            }, LayoutParams((18 * density).toInt(), (18 * density).toInt()).apply {
                marginEnd = (6 * density).toInt()
            })
            addView(queryView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, 0f))
            addView(caret, LayoutParams((2 * density).toInt().coerceAtLeast(2), (20 * density).toInt()))
            addView(View(context), LayoutParams(0, 1, 1f))
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_close)
                setColorFilter(withAlpha(textColor, 0x8C), PorterDuff.Mode.SRC_IN)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                val p = (7 * density).toInt()
                setPadding(p, p, p, p)
                contentDescription = context.getString(R.string.clipboard_search_close)
                setOnClickListener { onClose() }
            }, LayoutParams(fieldHeight, fieldHeight))
        }
        addView(field, LayoutParams(LayoutParams.MATCH_PARENT, fieldHeight))
    }

    /** Shows [query] in the field and matching [results] as chips. */
    fun show(query: String, results: List<ClipboardHistoryEntry>) {
        if (query.isEmpty()) {
            queryView.setText(R.string.clipboard_search_hint)
            queryView.setTextColor(withAlpha(textColor, 0x8C))
            (caret.parent as LinearLayout).apply { removeView(caret); addView(caret, 2) }
        } else {
            queryView.text = query
            queryView.setTextColor(textColor)
            (caret.parent as LinearLayout).apply { removeView(caret); addView(caret, 2) }
        }
        chipsRow.removeAllViews()
        val hasResults = results.isNotEmpty()
        // With an empty query and no history there is nothing to search yet, so stay quiet.
        noResults.visibility = if (!hasResults && query.isNotEmpty()) VISIBLE else GONE
        scroll.visibility = if (hasResults) VISIBLE else INVISIBLE
        if (hasResults) {
            results.forEach { addChip(it) }
            scroll.scrollTo(0, 0)
        }
    }

    private fun addChip(entry: ClipboardHistoryEntry) {
        val chip = TextView(context).apply {
            text = chipLabel(entry)
            setTextColor(withAlpha(textColor, 0xF2))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, 14.5f * density)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = (250 * density).toInt()
            gravity = Gravity.CENTER
            setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
            background = GradientDrawable().apply {
                cornerRadius = chipHeight / 2f
                setColor(withAlpha(textColor, 0x1F))
                setStroke((1 * density).toInt().coerceAtLeast(1), withAlpha(textColor, 0x2E))
            }
            setOnClickListener { onPick(entry) }
        }
        chipsRow.addView(chip, LayoutParams(LayoutParams.WRAP_CONTENT, chipHeight).apply {
            marginEnd = (6 * density).toInt()
        })
    }

    /** Short single-line label for the chip; the full item is stored and pasted unchanged. */
    private fun chipLabel(entry: ClipboardHistoryEntry): String {
        val raw = entry.text?.takeIf { it.isNotBlank() }
            ?: entry.filename?.let { name ->
                if (entry.mimeTypes?.any { it.startsWith("image/") } == true)
                    context.getString(R.string.clipboard_entry_image)
                else name
            }
            ?: entry.mimeTypes?.firstOrNull()
            ?: "…"
        val source = if (raw.length > MAX_CHIP_SOURCE_CHARS) raw.substring(0, MAX_CHIP_SOURCE_CHARS) else raw
        val singleLine = source.replace(WHITESPACE, " ").trim()
        val clipped = if (singleLine.length > MAX_CHIP_CHARS) singleLine.take(MAX_CHIP_CHARS).trimEnd() + "…" else singleLine
        return clipped.ifEmpty { "…" }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (isShown && !isReducedMotion(context)) {
            blink.start()
        } else {
            blink.cancel()
            caret.alpha = 1f
        }
    }

    override fun onDetachedFromWindow() {
        blink.cancel()
        super.onDetachedFromWindow()
    }

    private fun withAlpha(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha shl 24)

    private companion object {
        const val MAX_CHIP_SOURCE_CHARS = 240
        const val MAX_CHIP_CHARS = 120
        val WHITESPACE = Regex("\\s+")
    }
}
