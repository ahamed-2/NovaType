// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.ios.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import android.content.res.Configuration
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.KeyboardTypeface
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.utils.FoldableUtils
import helium314.keyboard.latin.utils.KeyboardFont
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.ios.IosCheckRow
import helium314.keyboard.settings.ios.IosRow
import helium314.keyboard.settings.ios.IosScreen
import helium314.keyboard.settings.ios.IosSwitchRow
import helium314.keyboard.settings.ios.IosThemeChoice
import helium314.keyboard.settings.ios.iosGroup
import helium314.keyboard.settings.ios.rememberPrefsVersion

private val themeTitles = mapOf(
    IosThemeChoice.SYSTEM to R.string.ios_theme_system,
    IosThemeChoice.LIGHT to R.string.ios_theme_light,
    IosThemeChoice.DARK to R.string.ios_theme_dark,
)

/** Rebuilds the keyboard with the changed look the next time it is shown. */
fun iosReloadKeyboard() = KeyboardSwitcher.getInstance().setThemeNeedsReload()

/** Тема, Шрифт, Ряд цифр and Размытие фона. */
@Composable
fun IosAppearanceScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    val version = rememberPrefsVersion()
    val theme = remember(version) { IosThemeChoice.read(prefs) }
    val font = remember(version) { KeyboardFont.fromPref(prefs.getString(Settings.PREF_KEYBOARD_FONT, Defaults.PREF_KEYBOARD_FONT)) }
    val themeHeader = stringResource(R.string.ios_theme).uppercase()
    val fontHeader = stringResource(R.string.ios_font).uppercase()
    val blurFooter = stringResource(R.string.ios_blur_footer)
    val glassHeader = stringResource(R.string.nova_glass).uppercase()
    val glassFooter = stringResource(R.string.nova_glass_footer)
    val landscape = ctx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val folded = FoldableUtils.isFolded
    val height = remember(version) { Settings.readHeightScale(prefs, landscape, folded) }
    val gap = remember(version) { Settings.readKeyGapScale(prefs, landscape, folded) }

    fun writeScale(baseKey: String, value: Float) {
        prefs.edit {
            for (i in 0..3) putFloat(createPrefKeyForBooleanSettings(baseKey, i, 2), value)
        }
        iosReloadKeyboard()
    }

    IosScreen(stringResource(R.string.ios_appearance), onBack) {
        iosGroup(header = themeHeader, rows = IosThemeChoice.entries.map { choice ->
            { ->
                IosCheckRow(stringResource(themeTitles.getValue(choice)), theme == choice) {
                    IosThemeChoice.write(prefs, choice)
                    iosReloadKeyboard()
                }
            }
        })
        iosGroup(header = fontHeader, rows = KeyboardFont.entries.map { entry ->
            { ->
                IosCheckRow(stringResource(entry.title), font == entry) {
                    prefs.edit { putString(Settings.PREF_KEYBOARD_FONT, entry.prefValue) }
                    KeyboardTypeface.clearCache()
                    iosReloadKeyboard()
                }
            }
        })
        iosGroup(rows = listOf {
            IosSwitchRow(stringResource(R.string.ios_number_row), Settings.PREF_SHOW_NUMBER_ROW, Defaults.PREF_SHOW_NUMBER_ROW) { iosReloadKeyboard() }
        })
        iosGroup(footer = blurFooter, rows = listOf {
            IosSwitchRow(stringResource(R.string.ios_blur), Settings.PREF_IOS_BLUR, Defaults.PREF_IOS_BLUR) { iosReloadKeyboard() }
        })
        iosGroup(header = glassHeader, footer = glassFooter, rows = listOf(
            {
                NovaSliderRow(
                    revision = version,
                    title = stringResource(R.string.nova_glass_opacity),
                    prefKey = Settings.PREF_NOVA_GLASS_OPACITY,
                    defaultValue = Defaults.PREF_NOVA_GLASS_OPACITY,
                    valueRange = 0.2f..1f,
                    percent = true,
                )
            },
            {
                NovaSliderRow(
                    revision = version,
                    title = stringResource(R.string.nova_glass_key_transparency),
                    prefKey = Settings.PREF_NOVA_KEY_TRANSPARENCY,
                    defaultValue = Defaults.PREF_NOVA_KEY_TRANSPARENCY,
                    valueRange = 0f..1f,
                    percent = true,
                )
            },
            {
                NovaSliderRow(
                    revision = version,
                    title = stringResource(R.string.nova_glass_roundness),
                    prefKey = Settings.PREF_NOVA_KEY_ROUNDNESS,
                    defaultValue = Defaults.PREF_NOVA_KEY_ROUNDNESS,
                    valueRange = 0f..1f,
                    percent = true,
                )
            },
            {
                NovaSliderRow(
                    revision = version,
                    title = stringResource(R.string.nova_glass_glow),
                    prefKey = Settings.PREF_NOVA_NEON_GLOW,
                    defaultValue = Defaults.PREF_NOVA_NEON_GLOW,
                    valueRange = 0f..1f,
                    percent = true,
                )
            },
            {
                NovaSliderRow(
                    revision = version,
                    title = stringResource(R.string.nova_glass_animation),
                    prefKey = Settings.PREF_NOVA_ANIMATION_SPEED,
                    defaultValue = Defaults.PREF_NOVA_ANIMATION_SPEED,
                    valueRange = 0.5f..2f,
                    percent = false,
                )
            },
            {
                NovaSliderRow(
                    revision = version,
                    title = stringResource(R.string.nova_glass_height),
                    prefKey = Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX,
                    defaultValue = 1.0f,
                    valueRange = 0.3f..1.5f,
                    percent = true,
                    initialValue = height,
                    onCommit = { writeScale(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, it) },
                )
            },
            {
                NovaSliderRow(
                    revision = version,
                    title = stringResource(R.string.nova_glass_spacing),
                    prefKey = Settings.PREF_KEY_GAP_SCALE_PREFIX,
                    defaultValue = 1.0f,
                    valueRange = 0.5f..2.5f,
                    percent = true,
                    initialValue = gap,
                    onCommit = { writeScale(Settings.PREF_KEY_GAP_SCALE_PREFIX, it) },
                )
            },
        ))
        iosGroup(rows = listOf(
            {
                IosSwitchRow(
                    stringResource(R.string.nova_glass_toolbar),
                    Settings.PREF_NOVA_TOOLBAR,
                    Defaults.PREF_NOVA_TOOLBAR,
                ) { iosReloadKeyboard() }
            },
            {
                IosSwitchRow(
                    stringResource(R.string.nova_glass_press_animation),
                    Settings.PREF_NOVA_PRESS_ANIMATION,
                    Defaults.PREF_NOVA_PRESS_ANIMATION,
                ) { iosReloadKeyboard() }
            },
            {
                IosSwitchRow(
                    stringResource(R.string.nova_glass_ripple),
                    Settings.PREF_NOVA_GLASS_RIPPLE,
                    Defaults.PREF_NOVA_GLASS_RIPPLE,
                ) { iosReloadKeyboard() }
            },
            {
                IosSwitchRow(
                    stringResource(R.string.nova_glass_reflections),
                    Settings.PREF_NOVA_REFLECTIONS,
                    Defaults.PREF_NOVA_REFLECTIONS,
                ) { iosReloadKeyboard() }
            },
            {
                IosSwitchRow(
                    stringResource(R.string.nova_reduced_motion),
                    Settings.PREF_NOVA_REDUCED_MOTION,
                    Defaults.PREF_NOVA_REDUCED_MOTION,
                ) { iosReloadKeyboard() }
            },
        ))
        iosGroup(rows = listOf {
            IosRow(stringResource(R.string.nova_reset_glass), onClick = {
                prefs.edit {
                    putFloat(Settings.PREF_NOVA_GLASS_OPACITY, Defaults.PREF_NOVA_GLASS_OPACITY)
                    putFloat(Settings.PREF_NOVA_KEY_TRANSPARENCY, Defaults.PREF_NOVA_KEY_TRANSPARENCY)
                    putFloat(Settings.PREF_NOVA_KEY_ROUNDNESS, Defaults.PREF_NOVA_KEY_ROUNDNESS)
                    putFloat(Settings.PREF_NOVA_NEON_GLOW, Defaults.PREF_NOVA_NEON_GLOW)
                    putFloat(Settings.PREF_NOVA_ANIMATION_SPEED, Defaults.PREF_NOVA_ANIMATION_SPEED)
                    putBoolean(Settings.PREF_NOVA_PRESS_ANIMATION, Defaults.PREF_NOVA_PRESS_ANIMATION)
                    putBoolean(Settings.PREF_NOVA_GLASS_RIPPLE, Defaults.PREF_NOVA_GLASS_RIPPLE)
                    putBoolean(Settings.PREF_NOVA_REFLECTIONS, Defaults.PREF_NOVA_REFLECTIONS)
                    putBoolean(Settings.PREF_NOVA_REDUCED_MOTION, Defaults.PREF_NOVA_REDUCED_MOTION)
                    putBoolean(Settings.PREF_NOVA_TOOLBAR, Defaults.PREF_NOVA_TOOLBAR)
                    for (i in 0..3) {
                        putFloat(createPrefKeyForBooleanSettings(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, i, 2), Defaults.PREF_KEYBOARD_HEIGHT_SCALE[i])
                        putFloat(createPrefKeyForBooleanSettings(Settings.PREF_KEY_GAP_SCALE_PREFIX, i, 2), Defaults.PREF_KEY_GAP_SCALE[i])
                    }
                }
                iosReloadKeyboard()
            })
        })
    }
}
