// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.ios

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PorterDuff
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.isReducedMotion
import helium314.keyboard.latin.settings.novaAnimationDuration
import helium314.keyboard.latin.utils.ResourceUtils

/** iOS emoji screen bottom row: ABC, one icon per section (the current one on a round highlight), delete. */
@SuppressLint("ViewConstructor")
internal class IosEmojiBottomRow(
    context: Context,
    alphabetLabel: String,
    sections: List<IosEmojiLayout.Section>,
    private val textColor: Int,
    private val onAlphabet: () -> Unit,
    private val onSection: (Int) -> Unit,
    private val onDeleteDown: () -> Unit,
    private val onDeleteRepeat: (Int) -> Unit,
    private val onDeleteUp: () -> Unit,
) : LinearLayout(context) {
    private val dp = resources.displayMetrics.density * ResourceUtils.iosWidthScale(resources.displayMetrics)
    private val baseIconSize = (27 * dp).toInt()
    private val icons = ArrayList<ImageView>()
    private val iconRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) updateIconSizes()
        }
    }
    private var sections: List<IosEmojiLayout.Section> = emptyList()
    private var currentIndex = 0
    private var deleteRepeats = 0
    private val repeatDelete = object : Runnable {
        override fun run() {
            deleteRepeats++
            onDeleteRepeat(deleteRepeats)
            postDelayed(this, IosEmojiLayout.deleteRepeatDelay(deleteRepeats))
        }
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding((8 * dp).toInt(), 0, (8 * dp).toInt(), 0)

        addView(TextView(context).apply {
            text = alphabetLabel
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, 15 * dp)
            gravity = Gravity.CENTER
            setOnClickListener { onAlphabet() }
        }, LayoutParams((44 * dp).toInt(), LayoutParams.MATCH_PARENT))

        addView(iconRow, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))

        addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_ios_delete)
            setColorFilter(textColor)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = context.getString(R.string.spoken_description_delete)
            setOnTouchListener { v, event -> onDeleteTouch(v, event) }
        }, LayoutParams((44 * dp).toInt(), LayoutParams.MATCH_PARENT))

        updateSections(sections)
    }

    /** Rebuilds the section icons, e.g. when Recently Used or Frequently Used appears or disappears. */
    fun updateSections(sections: List<IosEmojiLayout.Section>) {
        this.sections = sections
        iconRow.removeAllViews()
        icons.forEach { it.animate().cancel() }
        icons.clear()
        val iconSize = currentIconSize()
        val pad = (iconSize * 0.15f).toInt()
        sections.forEachIndexed { i, section ->
            val icon = ImageView(context).apply {
                setImageResource(section.icon)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(pad, pad, pad, pad)
                // Decorative: the full-height weighted wrapper below is the accessible touch target.
                importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            icons.add(icon)
            iconRow.addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                contentDescription = context.getString(section.title)
                setOnClickListener { onSection(i) }
                addView(icon, LayoutParams(iconSize, iconSize))
            }, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        }
        applyCurrentSection(currentIndex.coerceIn(0, maxOf(0, icons.lastIndex)))
    }

    private fun currentIconSize(): Int {
        val count = sections.size
        val rowWidth = iconRow.width
        if (count == 0 || rowWidth <= 0) return baseIconSize
        return minOf(baseIconSize, (rowWidth.toFloat() / count * 0.78f).toInt()).coerceAtLeast((10 * dp).toInt())
    }

    private fun updateIconSizes() {
        if (icons.isEmpty()) return
        val size = currentIconSize()
        val pad = (size * 0.15f).toInt()
        icons.forEach { icon ->
            val lp = icon.layoutParams
            if (lp.width != size || lp.height != size) {
                lp.width = size
                lp.height = size
                icon.layoutParams = lp
                icon.setPadding(pad, pad, pad, pad)
            }
        }
    }

    fun setCurrentSection(index: Int) {
        currentIndex = index
        applyCurrentSection(index)
    }

    private fun applyCurrentSection(index: Int) {
        val pulse = !isReducedMotion(context)
        val pulseIn = novaAnimationDuration(context, 120)
        val pulseOut = novaAnimationDuration(context, 160)
        icons.forEachIndexed { i, icon ->
            val current = i == index
            icon.isSelected = current
            (icon.parent as? android.view.View)?.isSelected = current
            icon.setColorFilter(withAlpha(textColor, if (current) 0xE6 else 0x80), PorterDuff.Mode.SRC_IN)
            icon.background = if (!current) null else GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(withAlpha(textColor, 0x26))
            }
            icon.animate().cancel()
            icon.scaleX = 1f
            icon.scaleY = 1f
            if (current && pulse && pulseIn > 0 && pulseOut > 0) {
                icon.animate()
                    .scaleX(1.10f).scaleY(1.10f)
                    .setDuration(pulseIn)
                    .setInterpolator(DecelerateInterpolator())
                    .withEndAction {
                        icon.animate()
                            .scaleX(1f).scaleY(1f)
                            .setDuration(pulseOut)
                            .setInterpolator(DecelerateInterpolator())
                            .start()
                    }
                    .start()
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun onDeleteTouch(view: android.view.View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                view.alpha = 0.5f
                deleteRepeats = 0
                onDeleteDown()
                postDelayed(repeatDelete, IosEmojiLayout.deleteRepeatDelay(0))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                view.alpha = 1f
                removeCallbacks(repeatDelete)
                onDeleteUp()
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(repeatDelete)
        icons.forEach { it.animate().cancel() }
        super.onDetachedFromWindow()
    }

    private fun withAlpha(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha shl 24)
}
