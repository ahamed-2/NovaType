// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

import androidx.core.content.edit
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import kotlinx.serialization.json.Json

/** Local recents + frequency stats for emoji sections. Both lists stay on-device as JSON prefs. */
object RecentEmojis {
    private val prefs = Settings.getCurrentContext().prefs()

    fun set(emojis: List<String>) {
        prefs.edit { putString(Settings.PREF_RECENT_EMOJIS, Json.encodeToString(emojis)) }
    }

    @JvmStatic
    fun add(emoji: String) {
        if (emoji.isEmpty()) return
        val recents = get()
        recents.removeAll { it == emoji }
        recents.add(0, emoji)
        set(recents.take(MAX_COUNT))
        incrementFrequency(emoji)
    }

    @JvmStatic
    fun addCodepoint(emoji: Int) {
        if (emoji > 0) add(StringUtils.newSingleCodePointString(emoji))
    }

    @JvmStatic
    fun remove(emoji: String) {
        if (emoji.isEmpty()) return
        val recents = get()
        if (recents.removeAll { it == emoji }) set(recents)
        val frequencies = getFrequencies().toMutableMap()
        if (frequencies.remove(emoji) != null) setFrequencies(frequencies)
    }

    @JvmStatic
    fun removeCodepoint(emoji: Int) {
        if (emoji > 0) remove(StringUtils.newSingleCodePointString(emoji))
    }

    @JvmStatic
    fun clear() {
        set(emptyList())
        setFrequencies(emptyMap())
    }

    @JvmStatic
    fun get(): MutableList<String> {
        val pref = prefs.getString(Settings.PREF_RECENT_EMOJIS, "")
        if (pref.isNullOrEmpty()) return mutableListOf()
        return runCatching { Json.decodeFromString<MutableList<String>>(pref) }
            .getOrNull() ?: mutableListOf()
    }

    @JvmStatic
    fun getFrequencies(): Map<String, Int> {
        val pref = prefs.getString(Settings.PREF_EMOJI_FREQUENCIES, "") ?: return emptyMap()
        if (pref.isEmpty()) return emptyMap()
        return runCatching { Json.decodeFromString<Map<String, Int>>(pref) }
            .getOrNull()
            ?.filterValues { it > 0 }
            ?: emptyMap()
    }

    /** Emojis ordered by pick count, newest first on ties. Empty until at least one emoji was picked. */
    @JvmStatic
    @JvmOverloads
    fun getFrequent(limit: Int = 60): MutableList<String> {
        val frequencies = getFrequencies()
        if (frequencies.isEmpty()) return mutableListOf()
        val recents = get()
        val recentOrder = recents.withIndex().associate { it.value to it.index }
        return frequencies.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenBy { recentOrder[it.key] ?: Int.MAX_VALUE }
            )
            .map { it.key }
            .take(limit)
            .toMutableList()
    }

    private fun incrementFrequency(emoji: String) {
        val frequencies = getFrequencies().toMutableMap()
        val next = (frequencies[emoji] ?: 0) + 1
        frequencies[emoji] = next
        val trimmed = if (frequencies.size > MAX_FREQUENT_COUNT) {
            frequencies.entries
                .sortedByDescending { it.value }
                .take(MAX_FREQUENT_COUNT)
                .associate { it.key to it.value }
        } else frequencies
        setFrequencies(trimmed)
    }

    private fun setFrequencies(frequencies: Map<String, Int>) {
        prefs.edit { putString(Settings.PREF_EMOJI_FREQUENCIES, Json.encodeToString(frequencies)) }
    }

    private const val MAX_COUNT = 80 // config_emoji_keyboard_max_recents_key_count
    private const val MAX_FREQUENT_COUNT = 120
}
