// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.RichInputMethodManager
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.SubtypeLocaleUtils
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.locale
import helium314.keyboard.latin.utils.mainLayoutNameOrQwerty
import helium314.keyboard.latin.utils.prefs
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodService::class, ShadowLooper::class])
class IosGlobeSwitchTest {
    private val latinIME = run {
        // shipped defaults: en-US, bn-BD (Unijoy), bn-BD (Avro), with English selected
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.prefs().edit { remove(Settings.PREF_ENABLED_SUBTYPES); remove(Settings.PREF_SELECTED_SUBTYPE) }
        SubtypeSettings.reloadEnabledSubtypes(context)
        Robolectric.setupService(LatinIME::class.java)
    }
    private val keyboardSwitcher = KeyboardSwitcher.getInstance()

    init {
        keyboardSwitcher.onCreateInputView(latinIME, true)
        keyboardSwitcher.reloadMainKeyboard()
    }

    private fun press(code: Int) {
        val listener = latinIME.mKeyboardActionListener
        listener.onPressKey(code, 0, 1, HapticEvent.KEY_PRESS)
        listener.onCodeInput(code, -1, -1, false)
        listener.onReleaseKey(code, false)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
    }

    // Language tags alone are ambiguous because Unijoy and Avro are both bn-BD.
    private fun currentLanguage(): String {
        val subtype = RichInputMethodManager.getInstance().currentSubtype
        val layout = subtype.rawSubtype.mainLayoutNameOrQwerty()
        val rules = SubtypeLocaleUtils.getCombiningRulesExtraValue(subtype.rawSubtype)
        return subtype.locale.toLanguageTag() + "/" + layout + if (rules == null) "" else "/$rules"
    }

    private fun globe() {
        ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS) // a pause, so a single tap
        latinIME.switchSubtypeFromGlobe()
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
    }

    @Test fun singleGlobeTapsToggleBetweenLastTwoLanguagesEvenAfterTyping() {
        val seen = mutableListOf(currentLanguage())
        repeat(3) {
            press('a'.code)
            globe()
            seen.add(currentLanguage())
        }
        assertEquals(
            listOf(
                "en-US/qwerty",
                "bn-BD/bengali_unijoy",
                "en-US/qwerty",
                "bn-BD/bengali_unijoy",
            ),
            seen,
        )
    }

    // quick taps cycling is covered by GlobeCycleTest: Robolectric's clock jumps ~1 s per keyboard switch here

    @Test fun globeFromShiftedSymbolsGoesToNextLanguageAlphabet() {
        assertEquals("en-US/qwerty", currentLanguage())
        press(KeyCode.SYMBOL_ALPHA)
        press(KeyCode.SHIFT)
        assertEquals(KeyboardElement.SYMBOLS_SHIFTED, keyboardSwitcher.keyboard?.mId?.element)
        press(KeyCode.LANGUAGE_SWITCH)
        assertEquals("bn-BD/bengali_unijoy", currentLanguage())
        assertEquals(KeyboardElement.ALPHABET, keyboardSwitcher.keyboard?.mId?.element)
    }

    // languages not used yet follow the user's order
    @Test fun globeFollowsUserOrderForUnusedLanguages() {
        SubtypeSettings.moveEnabledSubtype(latinIME, 2, 0) // Avro, en-US, Unijoy
        assertEquals("en-US/qwerty", currentLanguage())
        globe()
        assertEquals("bn-BD/qwerty/bn_avro", currentLanguage())
    }

    @Test fun disablingTheCurrentLanguageOnUntouchedDefaultsSwitchesAway() {
        assertEquals("en-US/qwerty", currentLanguage())
        val english = SubtypeSettings.getEnabledSubtypes()[0]
        assertTrue(SubtypeSettings.removeEnabledSubtype(latinIME, english))
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        assertEquals(
            listOf("bn-BD/bengali_unijoy", "bn-BD/qwerty/bn_avro"),
            SubtypeSettings.getEnabledSubtypes().map {
                it.locale().toLanguageTag() + "/" + it.mainLayoutNameOrQwerty() +
                    SubtypeLocaleUtils.getCombiningRulesExtraValue(it).let { rules -> if (rules == null) "" else "/$rules" }
            },
        )
        assertEquals("bn-BD/bengali_unijoy", currentLanguage())
        // switched for real, not just the fallback to the first enabled language
        assertTrue(
            latinIME.prefs().getString(Settings.PREF_SELECTED_SUBTYPE, "")!!.contains("bengali_unijoy"),
            latinIME.prefs().getString(Settings.PREF_SELECTED_SUBTYPE, ""),
        )
    }

    @After fun restoreDefaults() {
        latinIME.prefs().edit { remove(Settings.PREF_ENABLED_SUBTYPES); remove(Settings.PREF_SELECTED_SUBTYPE) }
        SubtypeSettings.reloadEnabledSubtypes(latinIME)
    }
}
