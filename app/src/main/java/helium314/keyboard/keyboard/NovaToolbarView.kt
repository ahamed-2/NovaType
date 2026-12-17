// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.isReducedMotion
import helium314.keyboard.latin.settings.novaAnimationDuration
import helium314.keyboard.latin.utils.prefs

/**
 * Compact floating NovaType toolbar above the keys.
 *
 * The bar itself is a layered liquid-glass capsule: frosted gradient, top sheen, a diagonal
 * refraction glint, inner/outer hairline rims and a soft bottom shade. It contains ordinary
 * child views, so touch targets, focus and accessibility behave normally. On narrow screens the
 * wordmark, logo and finally the alternate-language pill are dropped progressively.
 */
class NovaToolbarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), SharedPreferences.OnSharedPreferenceChangeListener {

    enum class Panel { ALPHABET, EMOJI, CLIPBOARD }

    private val density = resources.displayMetrics.density
    private val prefs by lazy { context.prefs() }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bottomShadePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.9f * density
        color = 0x55FFFFFF
    }
    private val innerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.6f * density
        color = 0x22FFFFFF
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.1f * density
        color = 0x88FFFFFF.toInt()
        strokeCap = Paint.Cap.ROUND
    }
    private val rect = RectF()
    private val clipPath = Path()

    private lateinit var logo: ImageView
    private lateinit var wordmark: TextView
    private lateinit var currentPill: TextView
    private lateinit var altPill: TextView
    private lateinit var autoCorrectChip: TextView
    private lateinit var clipboardButton: ImageButton
    private lateinit var emojiButton: ImageButton
    private lateinit var alphabetButton: TextView
    private lateinit var settingsButton: ImageButton

    private var viewsReady = false
    private var reducedMotion = false
    private var activePanel = Panel.ALPHABET

    private var currentLabel: CharSequence = ""
    private var nextLabel: CharSequence? = null
    private var nextAction: (() -> Unit)? = null

    private var onClipboard: (() -> Unit)? = null
    private var onEmoji: (() -> Unit)? = null
    private var onAlphabet: (() -> Unit)? = null
    private var onSettings: (() -> Unit)? = null
    private var onPicker: (() -> Unit)? = null
    private var onAutoCorrect: (() -> Unit)? = null

    init {
        setWillNotDraw(false)
        clipToPadding = false
        isHapticFeedbackEnabled = true
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        logo = findViewById(R.id.nova_logo)
        wordmark = findViewById(R.id.nova_wordmark)
        currentPill = findViewById(R.id.nova_lang_current)
        altPill = findViewById(R.id.nova_lang_alt)
        autoCorrectChip = findViewById(R.id.nova_autocorrect)
        clipboardButton = findViewById(R.id.nova_clipboard)
        emojiButton = findViewById(R.id.nova_emoji)
        alphabetButton = findViewById(R.id.nova_alphabet)
        settingsButton = findViewById(R.id.nova_settings)
        viewsReady = true

        clipboardButton.setOnClickListener { press(it); onClipboard?.invoke() }
        emojiButton.setOnClickListener { press(it); onEmoji?.invoke() }
        alphabetButton.setOnClickListener { press(it); onAlphabet?.invoke() }
        settingsButton.setOnClickListener { press(it); onSettings?.invoke() }
        autoCorrectChip.setOnClickListener {
            press(it)
            // toggleAutoCorrect refreshes SettingsValues synchronously; also refresh our chip now.
            onAutoCorrect?.invoke()
            updateAutoCorrectState(animate = true)
        }
        currentPill.setOnClickListener { press(it); onPicker?.invoke() }
        currentPill.setOnLongClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onPicker?.invoke()
            true
        }
        altPill.setOnClickListener {
            press(it)
            nextAction?.invoke()
        }
        listOf(clipboardButton, emojiButton, alphabetButton, settingsButton, autoCorrectChip, currentPill, altPill)
            .forEach { installPressFeedback(it) }
        updateActionStates(animate = false)
        updateAutoCorrectState(animate = false)
    }

    /** Wire the toolbar to the real keyboard actions. */
    fun bind(
        onClipboard: () -> Unit,
        onEmoji: () -> Unit,
        onAlphabet: () -> Unit,
        onSettings: () -> Unit,
        onPicker: () -> Unit,
        onAutoCorrect: () -> Unit,
    ) {
        this.onClipboard = onClipboard
        this.onEmoji = onEmoji
        this.onAlphabet = onAlphabet
        this.onSettings = onSettings
        this.onPicker = onPicker
        this.onAutoCorrect = onAutoCorrect
        updateAutoCorrectState(animate = false)
    }

    /** Highlights the panel that is currently visible (clipboard/emoji/alphabet). */
    fun setActivePanel(panel: Panel) {
        if (activePanel == panel) return
        activePanel = panel
        updateActionStates(animate = true)
    }

    /**
     * Update the language pills.
     * [current] is the active language badge; [next] is the language the globe/pill would go to.
     */
    fun setLanguages(current: CharSequence, next: CharSequence?, onNext: (() -> Unit)?) {
        val changed = currentLabel != current || nextLabel != next
        currentLabel = current
        nextLabel = next
        nextAction = onNext
        if (!viewsReady) return
        currentPill.text = current
        val showAlt = !next.isNullOrBlank() && onNext != null && (width == 0 || width >= MIN_ALT_PILL_WIDTH_DP * density)
        if (showAlt) {
            altPill.text = next
            altPill.visibility = VISIBLE
        } else {
            altPill.visibility = GONE
        }
        if (changed) animateLanguagePills(showAlt)
    }

    private fun animateLanguagePills(showAlt: Boolean) {
        currentPill.animate().cancel()
        altPill.animate().cancel()
        if (reducedMotion) {
            currentPill.alpha = 1f
            currentPill.translationX = 0f
            altPill.alpha = 1f
            altPill.translationX = 0f
            return
        }
        val duration = novaAnimationDuration(context, 145L)
        val shift = 5f * density
        currentPill.alpha = 0.45f
        currentPill.translationX = -shift
        currentPill.animate().alpha(1f).translationX(0f).setDuration(duration)
            .setInterpolator(DecelerateInterpolator()).start()
        if (showAlt) {
            altPill.alpha = 0.35f
            altPill.translationX = shift
            altPill.animate().alpha(1f).translationX(0f).setDuration(duration)
                .setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun updateActionStates(animate: Boolean) {
        if (!viewsReady) return
        val neon = NEON
        val white = 0xFFFFFFFF.toInt()
        fun tint(button: ImageButton, active: Boolean) {
            button.isActivated = active
            button.setColorFilter(if (active) neon else white, PorterDuff.Mode.SRC_IN)
        }
        tint(clipboardButton, activePanel == Panel.CLIPBOARD)
        tint(emojiButton, activePanel == Panel.EMOJI)
        tint(settingsButton, false)
        alphabetButton.isActivated = activePanel == Panel.ALPHABET
        alphabetButton.setTextColor(if (activePanel == Panel.ALPHABET) 0xFF06251A.toInt() else white)
        if (animate && !reducedMotion) {
            val target: View = when (activePanel) {
                Panel.CLIPBOARD -> clipboardButton
                Panel.EMOJI -> emojiButton
                Panel.ALPHABET -> alphabetButton
            }
            target.animate().cancel()
            target.alpha = 0.65f
            target.animate().alpha(1f).setDuration(novaAnimationDuration(context, 160L))
                .setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun updateAutoCorrectState(animate: Boolean) {
        if (!viewsReady) return
        val enabled = prefs.getBoolean(Settings.PREF_AUTO_CORRECTION, Defaults.PREF_AUTO_CORRECTION)
        val wasActivated = autoCorrectChip.isActivated
        autoCorrectChip.isActivated = enabled
        autoCorrectChip.text = context.getString(
            if (enabled) R.string.nova_auto_correct_on else R.string.nova_auto_correct_off
        )
        autoCorrectChip.contentDescription = context.getString(
            if (enabled) R.string.nova_auto_correct_state_on else R.string.nova_auto_correct_state_off
        )
        autoCorrectChip.setTextColor(if (enabled) 0xFF06251A.toInt() else 0xF2FFFFFF.toInt())
        if (animate && wasActivated != enabled && !reducedMotion) {
            autoCorrectChip.animate().cancel()
            autoCorrectChip.alpha = 0.7f
            autoCorrectChip.animate().alpha(1f).setDuration(novaAnimationDuration(context, 170L))
                .setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun press(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun installPressFeedback(view: View) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (!reducedMotion) {
                        v.animate().cancel()
                        v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(70L)
                            .setInterpolator(DecelerateInterpolator()).start()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (reducedMotion) {
                        v.scaleX = 1f
                        v.scaleY = 1f
                    } else {
                        v.animate().cancel()
                        v.animate().scaleX(1f).scaleY(1f).setDuration(120L)
                            .setInterpolator(DecelerateInterpolator()).start()
                    }
                }
            }
            // Never consume the touch: click handling must remain instant and unchanged.
            false
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        reducedMotion = isReducedMotion(context)
        prefs.registerOnSharedPreferenceChangeListener(this)
        updateAutoCorrectState(animate = false)
    }

    override fun onDetachedFromWindow() {
        prefs.unregisterOnSharedPreferenceChangeListener(this)
        super.onDetachedFromWindow()
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) {
        when (key) {
            Settings.PREF_AUTO_CORRECTION -> updateAutoCorrectState(animate = true)
            Settings.PREF_NOVA_REDUCED_MOTION, Settings.PREF_NOVA_ANIMATION_SPEED -> {
                reducedMotion = isReducedMotion(context)
                if (reducedMotion) {
                    currentPill.animate().cancel()
                    altPill.animate().cancel()
                    currentPill.alpha = 1f
                    altPill.alpha = 1f
                    currentPill.translationX = 0f
                    altPill.translationX = 0f
                }
            }
        }
    }

    /**
     * The wordmark is the first thing to give way on narrow screens, then the logo; only on very
     * narrow windows is the alternate language pill dropped. Language picker, Auto-correct and all
     * four actions stay reachable down to 280 dp.
     */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (!viewsReady) return
        val w = measuredWidth
        val showWordmark = w >= MIN_WORDMARK_WIDTH_DP * density
        val showLogo = w >= MIN_LOGO_WIDTH_DP * density
        val altAvailable = !nextLabel.isNullOrBlank() && nextAction != null
        val showAlt = altAvailable && w >= MIN_ALT_PILL_WIDTH_DP * density
        var changed = false
        if ((wordmark.visibility == VISIBLE) != showWordmark) {
            wordmark.visibility = if (showWordmark) VISIBLE else GONE
            changed = true
        }
        if ((logo.visibility == VISIBLE) != showLogo) {
            logo.visibility = if (showLogo) VISIBLE else GONE
            changed = true
        }
        if ((altPill.visibility == VISIBLE) != showAlt) {
            altPill.visibility = if (showAlt) VISIBLE else GONE
            changed = true
        }
        if (changed) super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rect.set(0f, 0f, w.toFloat(), h.toFloat())
        fillPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(0x5CFFFFFF.toInt(), 0x24FFFFFF, 0x38FFFFFF),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )
        sheenPaint.shader = LinearGradient(
            0f, 0f, 0f, h * 0.62f,
            intArrayOf(0x42FFFFFF, 0x10FFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        // subtle diagonal refraction band sweeping across the glass
        val glintStart = w * 0.16f
        val glintWidth = Math.max(w * 0.28f, 36f * density)
        glintPaint.shader = LinearGradient(
            glintStart, 0f, glintStart + glintWidth, h.toFloat(),
            intArrayOf(0x00FFFFFF, 0x18FFFFFF, 0x05FFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 0.4f, 0.65f, 1f),
            Shader.TileMode.CLAMP,
        )
        bottomShadePaint.shader = LinearGradient(
            0f, h * 0.55f, 0f, h.toFloat(),
            intArrayOf(0x00000000, 0x26000000),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        shadowPaint.color = 0x30000000
    }

    override fun onDraw(canvas: Canvas) {
        val radius = height / 2f
        val w = width.toFloat()
        val h = height.toFloat()
        // soft depth shadow under the capsule, kept inside the view bounds
        canvas.drawRoundRect(0f, 1.3f * density, w, h, radius, radius, shadowPaint)

        clipPath.reset()
        clipPath.addRoundRect(rect, radius, radius, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        canvas.drawRect(0f, 0f, w, h * 0.62f, sheenPaint)
        canvas.drawRect(0f, 0f, w, h, glintPaint)
        canvas.drawRect(0f, h * 0.55f, w, h, bottomShadePaint)
        canvas.restore()

        // outer rim and a finer inner rim give the capsule a thick glass edge
        canvas.drawRoundRect(rect, radius, radius, rimPaint)
        val inset = 1.3f * density
        canvas.drawRoundRect(inset, inset, w - inset, h - inset,
            (radius - inset).coerceAtLeast(0f), (radius - inset).coerceAtLeast(0f), innerRimPaint)
        // a short liquid highlight along the upper edge, like light caught on the lip of glass
        val edgeInset = 12f * density
        canvas.drawLine(edgeInset + radius * 0.35f, 1.5f * density,
            w - edgeInset - radius * 0.35f, 1.5f * density, highlightPaint)
        super.onDraw(canvas)
    }

    companion object {
        private const val NEON = 0xFF3CFF6B.toInt()
        private const val MIN_WORDMARK_WIDTH_DP = 370f
        private const val MIN_LOGO_WIDTH_DP = 340f
        private const val MIN_ALT_PILL_WIDTH_DP = 295f
    }
}
