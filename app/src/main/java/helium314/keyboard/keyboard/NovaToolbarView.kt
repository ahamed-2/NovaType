// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import helium314.keyboard.latin.R

/**
 * Floating NovaType toolbar above the keys.
 *
 * The bar itself is a rounded glass capsule: translucent white gradient, a bright top edge and a hairline rim.
 * It contains only ordinary child views, so touch targets, focus and accessibility behave normally.
 */
class NovaToolbarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr) {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.9f * resources.displayMetrics.density
        color = 0x4DFFFFFF
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.1f * resources.displayMetrics.density
        color = 0x66FFFFFF
    }
    private val rect = RectF()
    private val density = resources.displayMetrics.density

    /** Below this width the wordmark is dropped so the language pills and actions always fit. */
    private val minWordmarkWidth = 340 * density

    private val currentPill: TextView get() = findViewById(R.id.nova_lang_current)
    private val altPill: TextView get() = findViewById(R.id.nova_lang_alt)

    private var onClipboard: (() -> Unit)? = null
    private var onEmoji: (() -> Unit)? = null
    private var onAlphabet: (() -> Unit)? = null
    private var onSettings: (() -> Unit)? = null
    private var onPicker: (() -> Unit)? = null
    private var onNextLanguage: (() -> Unit)? = null

    init {
        setWillNotDraw(false)
        clipToPadding = false
        isHapticFeedbackEnabled = true
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        findViewById<ImageButton>(R.id.nova_clipboard).setOnClickListener { press(it); onClipboard?.invoke() }
        findViewById<ImageButton>(R.id.nova_emoji).setOnClickListener { press(it); onEmoji?.invoke() }
        findViewById<TextView>(R.id.nova_alphabet).setOnClickListener { press(it); onAlphabet?.invoke() }
        findViewById<ImageButton>(R.id.nova_settings).setOnClickListener { press(it); onSettings?.invoke() }
        currentPill.setOnClickListener { press(it); onPicker?.invoke() }
        currentPill.setOnLongClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onPicker?.invoke()
            true
        }
        altPill.setOnClickListener { press(it); onNextLanguage?.invoke() }
    }

    /** Wire the toolbar to the real keyboard actions. */
    fun bind(
        onClipboard: () -> Unit,
        onEmoji: () -> Unit,
        onAlphabet: () -> Unit,
        onSettings: () -> Unit,
        onPicker: () -> Unit,
    ) {
        this.onClipboard = onClipboard
        this.onEmoji = onEmoji
        this.onAlphabet = onAlphabet
        this.onSettings = onSettings
        this.onPicker = onPicker
    }

    /**
     * Update the language pills.
     * [current] is the active language badge; [next] is the language the globe would go to.
     */
    fun setLanguages(current: CharSequence, next: CharSequence?, onNext: (() -> Unit)?) {
        currentPill.text = current
        if (next.isNullOrBlank() || onNext == null) {
            altPill.visibility = GONE
            onNextLanguage = null
        } else {
            altPill.text = next
            altPill.visibility = VISIBLE
            onNextLanguage = onNext
        }
    }

    private fun press(view: android.view.View) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    /**
     * The wordmark is the first thing to give way on narrow screens: the language pills and the four
     * actions must stay reachable even on a 320 dp device.
     */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val wordmark = findViewById<TextView>(R.id.nova_wordmark) ?: return
        val wanted = measuredWidth >= minWordmarkWidth
        if ((wordmark.visibility == VISIBLE) != wanted) {
            wordmark.visibility = if (wanted) VISIBLE else GONE
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rect.set(0f, 0f, w.toFloat(), h.toFloat())
        fillPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(0x4DFFFFFF, 0x24FFFFFF, 0x33FFFFFF),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        val radius = height / 2f
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        canvas.drawRoundRect(rect, radius, radius, rimPaint)
        // a short liquid highlight along the upper edge, like light caught on the lip of glass
        val inset = 12f * density
        canvas.drawLine(inset + radius * 0.35f, 1.4f * density, width - inset - radius * 0.35f, 1.4f * density, highlightPaint)
        super.onDraw(canvas)
    }
}
