// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.ios.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.settings.ios.IosRow
import helium314.keyboard.settings.ios.IosRowIcon
import helium314.keyboard.settings.ios.IosScreen
import helium314.keyboard.settings.ios.IosSwitchRow
import helium314.keyboard.settings.ios.iosGroup

/** Preferences that are not typing behaviour or appearance: feedback and motion. */
@Composable
fun IosPreferencesScreen(onBack: () -> Unit, navigate: (String) -> Unit) {
    IosScreen(stringResource(R.string.nova_preferences), onBack) {
        iosGroup(rows = listOf(
            { IosSwitchRow(stringResource(R.string.ios_sound), Settings.PREF_SOUND_ON, Defaults.PREF_SOUND_ON) },
            { IosSwitchRow(stringResource(R.string.ios_vibration), Settings.PREF_VIBRATE_ON, Defaults.PREF_VIBRATE_ON) },
            { IosSwitchRow(stringResource(R.string.nova_glass_toolbar), Settings.PREF_NOVA_TOOLBAR, Defaults.PREF_NOVA_TOOLBAR) { iosReloadKeyboard() } },
            { IosSwitchRow(stringResource(R.string.nova_reduced_motion), Settings.PREF_NOVA_REDUCED_MOTION, Defaults.PREF_NOVA_REDUCED_MOTION) { iosReloadKeyboard() } },
        ))
        iosGroup(rows = listOf {
            IosRow(
                stringResource(R.string.ios_blur),
                icon = IosRowIcon(Color(0xFF5E5CE6), text = "◐"),
                onClick = { navigate(helium314.keyboard.settings.ios.IosRoute.Appearance) },
            )
        })
    }
}
