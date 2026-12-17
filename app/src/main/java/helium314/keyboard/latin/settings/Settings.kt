// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.settings

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings.Global
import androidx.core.content.edit
import helium314.keyboard.latin.utils.prefs
import kotlinx.serialization.json.Json

fun customIconNames(prefs: SharedPreferences) = runCatching {
    Json.decodeFromString<Map<String, String>>(prefs.getString(Settings.PREF_CUSTOM_ICON_NAMES, Defaults.PREF_CUSTOM_ICON_NAMES)!!)
}.getOrElse { emptyMap() }

@SuppressLint("DiscouragedApi")
fun customIconIds(context: Context, prefs: SharedPreferences) = customIconNames(prefs)
    .mapNotNull { entry ->
        val id = runCatching { context.resources.getIdentifier(entry.value, "drawable", context.packageName) }.getOrNull()
        id?.let { entry.key to it }
    }

/** Derive an index from a number of boolean [settingValues], used to access the matching default value in a defaults arraY */
fun findIndexOfDefaultSetting(vararg settingValues: Boolean): Int {
    var i = -1
    return settingValues.sumOf { i++; if (it) 1.shl(i) else 0 }
}

/** Create pref key that is derived from a [number] of boolean conditions. The [index] is as created by [findIndexOfDefaultSetting]. */
fun createPrefKeyForBooleanSettings(prefix: String, index: Int, number: Int): String =
    "${prefix}_${Array(number) { index.shr(it) % 2 == 1 }.joinToString("_")}"

fun getTransitionAnimationScale(context: Context) =
    Global.getFloat(context.contentResolver, Global.TRANSITION_ANIMATION_SCALE, 1f)

@SuppressLint("DiscouragedApi")
fun getAnimatorDurationScale(context: Context) =
    Global.getFloat(context.contentResolver, Global.ANIMATOR_DURATION_SCALE, 1f)

/** True when the user asked for less motion, either via the NovaType pref or the system animator scale. */
fun isReducedMotion(context: Context): Boolean {
    val pref = context.prefs().getBoolean(Settings.PREF_NOVA_REDUCED_MOTION, Defaults.PREF_NOVA_REDUCED_MOTION)
    return pref || getAnimatorDurationScale(context) == 0f
}

/** Scales a base duration by the NovaType animation speed; 0 means "skip the animation". */
fun novaAnimationDuration(context: Context, baseMs: Long): Long {
    if (isReducedMotion(context)) return 0L
    val speed = context.prefs().getFloat(Settings.PREF_NOVA_ANIMATION_SPEED, Defaults.PREF_NOVA_ANIMATION_SPEED)
        .coerceIn(0.25f, 2.5f)
    return (baseMs / speed).toLong().coerceAtLeast(1L)
}

fun isFloatingKeyboardEnabled(context: Context) =
    context.prefs().getBoolean(Settings.PREF_FLOATING_ENABLED_PREFIX + context.resources.displayMetrics.widthPixels, false)

fun setFloatingKeyboardEnabled(context: Context, enabled: Boolean) =
    context.prefs().edit { putBoolean(Settings.PREF_FLOATING_ENABLED_PREFIX + context.resources.displayMetrics.widthPixels, enabled) }

fun readFloatingHeight(context: Context): Int {
    val screenWidth = context.resources.displayMetrics.widthPixels
    val key = Settings.PREF_FLOATING_HEIGHT_PREFIX + screenWidth
    return context.prefs().getInt(key, context.resources.displayMetrics.heightPixels / 3)
}

fun readFloatingWidth(context: Context): Int {
    val screenWidth = context.resources.displayMetrics.widthPixels
    val key = Settings.PREF_FLOATING_WIDTH_PREFIX + screenWidth
    return context.prefs().getInt(key, screenWidth / 2)
}

fun setFloatingSize(context: Context, width: Int, height: Int) {
    val screenWidth = context.resources.displayMetrics.widthPixels
    context.prefs().edit {
        putInt(Settings.PREF_FLOATING_WIDTH_PREFIX + screenWidth, width)
        putInt(Settings.PREF_FLOATING_HEIGHT_PREFIX + screenWidth, height)
    }
}
