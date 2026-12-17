// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.ios.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.settings.ios.IosRow
import helium314.keyboard.settings.ios.IosRowIcon
import helium314.keyboard.settings.ios.IosScreen
import helium314.keyboard.settings.ios.IosSwitchRow
import helium314.keyboard.settings.ios.iosGroup
import helium314.keyboard.settings.ios.rememberPrefsVersion
import helium314.keyboard.latin.utils.prefs

private data class TypingSwitch(val key: String, val title: Int, val default: Boolean)

private val typingSwitches = listOf(
    TypingSwitch(Settings.PREF_AUTO_CAP, R.string.ios_auto_cap, Defaults.PREF_AUTO_CAP),
    TypingSwitch(Settings.PREF_AUTO_CORRECTION, R.string.ios_auto_correction, Defaults.PREF_AUTO_CORRECTION),
    TypingSwitch(Settings.PREF_SHOW_SUGGESTIONS, R.string.ios_predictive, Defaults.PREF_SHOW_SUGGESTIONS),
    TypingSwitch(Settings.PREF_POPUP_ON, R.string.ios_character_preview, Defaults.PREF_POPUP_ON),
    TypingSwitch(Settings.PREF_KEY_USE_DOUBLE_SPACE_PERIOD, R.string.ios_period_shortcut, Defaults.PREF_KEY_USE_DOUBLE_SPACE_PERIOD),
)

/** Typing behaviour: correction, suggestions, previews and text replacement. */
@Composable
fun IosTypingScreen(onBack: () -> Unit, navigate: (String) -> Unit) {
    val prefs = LocalContext.current.prefs()
    val version = rememberPrefsVersion()
    val autoCorrectOn = remember(version) {
        prefs.getBoolean(Settings.PREF_AUTO_CORRECTION, Defaults.PREF_AUTO_CORRECTION)
    }
    val footer = stringResource(
        if (autoCorrectOn) R.string.ios_typing_group_footer_on else R.string.ios_typing_group_footer_off
    )
    IosScreen(stringResource(R.string.nova_typing), onBack) {
        iosGroup(footer = footer, rows = typingSwitches.map { item ->
            {
                if (item.key == Settings.PREF_AUTO_CORRECTION) {
                    IosSwitchRow(
                        stringResource(item.title),
                        item.key,
                        item.default,
                        subtitle = { checked ->
                            stringResource(
                                if (checked) R.string.ios_auto_correction_on_summary
                                else R.string.ios_auto_correction_off_summary
                            )
                        },
                    )
                } else {
                    IosSwitchRow(stringResource(item.title), item.key, item.default)
                }
            }
        })
        iosGroup(rows = listOf {
            IosRow(
                stringResource(R.string.ios_text_replacement),
                icon = IosRowIcon(Color(0xFFFF9F0A), text = "✎"),
                onClick = { navigate(helium314.keyboard.settings.ios.IosRoute.TextReplacement) },
            )
        })
    }
}
