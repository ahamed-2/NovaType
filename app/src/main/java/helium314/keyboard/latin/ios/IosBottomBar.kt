// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.ios

import android.content.Context
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.widget.ImageButton
import android.widget.LinearLayout
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors

/** Strip under the keys in iOS style. The navigation-bar inset is applied once by InputView on the keyboard panel. */
class IosBottomBar(context: Context, attrs: AttributeSet?) : LinearLayout(context, attrs) {
    private val globe: ImageButton get() = findViewById(R.id.ios_globe)

    fun bind(switchToNext: () -> Unit, showPicker: () -> Unit) {
        val controller = GlobeController(switchToNext, showPicker) {
            AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, globe, HapticEvent.KEY_PRESS)
        }
        globe.setOnClickListener { controller.onTap() }
        globe.setOnLongClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            controller.onLongPress()
            true
        }
    }

    fun updateColors(colors: Colors) {
        colors.setColor(globe, ColorType.KEY_ICON)
        colors.setColor(findViewById<ImageButton>(R.id.ios_mic), ColorType.KEY_ICON)
    }
}
