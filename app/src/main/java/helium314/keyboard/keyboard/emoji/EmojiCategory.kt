/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */
package helium314.keyboard.keyboard.emoji

import android.content.Context
import android.content.res.TypedArray
import android.graphics.Paint
import androidx.core.graphics.PaintCompat
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.latin.R
import helium314.keyboard.latin.ios.IosEmojiLayout
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.ResourceUtils
import helium314.keyboard.latin.utils.prefs
import java.util.concurrent.ConcurrentHashMap
import androidx.core.content.edit

internal class EmojiCategory(private val context: Context, private val layoutSet: KeyboardLayoutSet, emojiPaletteViewAttr: TypedArray) {
    inner class CategoryProperties(val category: Category) {
        var mPageCount = -1

        val pageCount: Int
            get() {
                if (mPageCount < 0) mPageCount = computeCategoryPageCount(category)
                return mPageCount
            }
    }

    private val prefs = context.prefs()
    private val maxRecentsKeyCount = context.resources.getInteger(R.integer.config_emoji_keyboard_max_recents_key_count)

    private val categoryTabIconId = IntArray(Category.entries.size) { i ->
        emojiPaletteViewAttr.getResourceId(Category.entries[i].iconAttr, 0)
    }

    val shownCategories = listOfNotNull(
        CategoryProperties(Category.RECENTS),
        CategoryProperties(Category.SMILEYS),
        CategoryProperties(Category.PEOPLE),
        CategoryProperties(Category.NATURE),
        CategoryProperties(Category.FOOD),
        CategoryProperties(Category.TRAVEL_PLACES),
        CategoryProperties(Category.ACTIVITIES),
        CategoryProperties(Category.OBJECTS),
        CategoryProperties(Category.SYMBOLS),
        if (canShowFlagEmoji()) CategoryProperties(Category.FLAGS) else null,
        CategoryProperties(Category.EMOTICONS)
    )

    private val categoryKeyboardMap = ConcurrentHashMap<Long, DynamicGridKeyboard>()

    /** iOS: column and row step of the section keyboards; null for HeliBoard's paged grid */
    var iosCell: Pair<Int, Int>? = null
    var iosRows = IosEmojiLayout.rows(false)
    val iosSections by lazy { IosEmojiLayout.sections(canShowFlagEmoji()) }

    /** iOS: an empty keyboard of [rows]-key columns, e.g. for search results */
    fun newIosKeyboard(columnStep: Int, rowStep: Int, rows: Int, maxKeyCount: Int): DynamicGridKeyboard =
        DynamicGridKeyboard.ofIosColumns(prefs, layoutSet.getKeyboard(KeyboardElement.EMOJI_RECENTS),
            false, columnStep, rowStep, rows, maxKeyCount)

    /** iOS: one keyboard per section, keys of merged categories one after another */
    fun getIosSectionKeyboard(section: IosEmojiLayout.Section): DynamicGridKeyboard {
        when (section.kind) {
            IosEmojiLayout.Kind.RECENTS -> return getKeyboard(Category.RECENTS, 0)
            IosEmojiLayout.Kind.FREQUENT -> return getFrequentKeyboard()
            IosEmojiLayout.Kind.CATEGORIES -> Unit
        }
        val first = section.categories.first()
        synchronized(categoryKeyboardMap) {
            val mapKey = getCategoryKeyboardMapKey(first, 0)
            categoryKeyboardMap[mapKey]?.let { return it }
            val (columnStep, rowStep) = iosCell!!
            val kbd = DynamicGridKeyboard.ofIosColumns(prefs, layoutSet.getKeyboard(KeyboardElement.EMOJI_RECENTS),
                false, columnStep, rowStep, iosRows, Int.MAX_VALUE)
            for (category in section.categories) {
                layoutSet.getKeyboard(category.element).sortedKeys
                    .sortedWith(compareBy({ it.hitBox.top }, { it.hitBox.left }, { it.code }))
                    .forEach { kbd.addKeyLast(it) }
            }
            categoryKeyboardMap[mapKey] = kbd
            return kbd
        }
    }

    /** All emoji keys of the category layouts, used to resolve recents/frequent keys before pages load. */
    private val allEmojiKeys by lazy {
        Category.entries.asSequence()
            .filter { it != Category.RECENTS && it != Category.EMOTICONS }
            .filter { it != Category.FLAGS || canShowFlagEmoji() }
            .flatMap { layoutSet.getKeyboard(it.element).sortedKeys.asSequence() }
            .toList()
    }

    /** iOS: keyboard of the Frequently Used section, ordered by local pick counts. */
    fun getFrequentKeyboard(): DynamicGridKeyboard {
        val mapKey = getCategoryKeyboardMapKey(Category.RECENTS, IOS_FREQUENT_CACHE_ID)
        synchronized(categoryKeyboardMap) {
            categoryKeyboardMap[mapKey]?.let { return it }
            val (columnStep, rowStep) = iosCell!!
            val kbd = DynamicGridKeyboard.ofIosColumns(prefs, layoutSet.getKeyboard(KeyboardElement.EMOJI_RECENTS),
                true, columnStep, rowStep, iosRows, IOS_FREQUENT_KEY_COUNT)
            categoryKeyboardMap[mapKey] = kbd
            kbd.loadFrequentKeys(categoryKeyboardMap.values, allEmojiKeys)
            return kbd
        }
    }

    /** iOS: rebuilds the Frequently Used keyboard from the current local frequency counts. */
    fun reloadFrequent() {
        val mapKey = getCategoryKeyboardMapKey(Category.RECENTS, IOS_FREQUENT_CACHE_ID)
        synchronized(categoryKeyboardMap) {
            val kbd = categoryKeyboardMap[mapKey] ?: return
            kbd.removeAllKeys()
            kbd.loadFrequentKeys(categoryKeyboardMap.values, allEmojiKeys)
        }
    }

    /** True when the iOS section currently resolves to at least one usable emoji key. */
    fun hasKeys(section: IosEmojiLayout.Section): Boolean = when (section.kind) {
        IosEmojiLayout.Kind.RECENTS -> getKeyboard(Category.RECENTS, 0).sortedKeys.isNotEmpty()
        IosEmojiLayout.Kind.FREQUENT -> getFrequentKeyboard().sortedKeys.isNotEmpty()
        IosEmojiLayout.Kind.CATEGORIES -> section.categories.any {
            layoutSet.getKeyboard(it.element).sortedKeys.isNotEmpty()
        }
    }

    var currentCategory: Category = defaultCategory
        set(value) {
            field = value
            prefs.edit { putInt(Settings.PREF_LAST_SHOWN_EMOJI_CATEGORY_ID, value.ordinal) }
        }

    var currentCategoryPageId = 0
        set(value) {
            field = value
            prefs.edit { putInt(Settings.PREF_LAST_SHOWN_EMOJI_CATEGORY_PAGE_ID, value) }
        }

    fun initialize() {
        val recentsKbd = getKeyboard(Category.RECENTS, 0)
        currentCategory = Category.entries[prefs.getInt(Settings.PREF_LAST_SHOWN_EMOJI_CATEGORY_ID, defaultCategory.ordinal)]
        currentCategoryPageId =
            prefs.getInt(Settings.PREF_LAST_SHOWN_EMOJI_CATEGORY_PAGE_ID, Defaults.PREF_LAST_SHOWN_EMOJI_CATEGORY_PAGE_ID)
        if (shownCategories.none { it.category == currentCategory }) {
            currentCategory = defaultCategory
        } else if (currentCategory == Category.RECENTS && recentsKbd.sortedKeys.isEmpty()) {
            currentCategory = defaultCategory
        }

        if (currentCategoryPageId >= computeCategoryPageCount(currentCategory)) {
            currentCategoryPageId = 0
        }
    }

    fun clearKeyboardCache() {
        categoryKeyboardMap.clear()
        for (props in shownCategories) props.mPageCount = -1 // reset page count in case size (number of keys per row) changed
    }

    fun getCategoryTabIcon(category: Category) = categoryTabIconId[category.ordinal]

    fun getAccessibilityDescription(category: Category) = context.getString(category.element.descriptionResId)

    val currentCategoryPageCount get() = getCategoryPageCount(currentCategory)

    fun getCategoryPageCount(category: Category): Int {
        shownCategories.firstOrNull { it.category == category }?.let { return it.pageCount }
        Log.w(TAG, "Invalid category: $category")
        // Should not reach here.
        return 0
    }

    val isInRecentTab get() = currentCategory == Category.RECENTS

    fun getTabIdFromCategoryId(category: Category): Int {
        val i = shownCategories.indexOfFirst { it.category == category }
        return if (i == -1) 0 else i
    }

    val recentTabId get() = getTabIdFromCategoryId(Category.RECENTS)

    private fun computeCategoryPageCount(category: Category): Int {
        val keyboard = layoutSet.getKeyboard(category.element)
        return (keyboard.sortedKeys.size - 1) / computeMaxKeyCountPerPage() + 1
    }

    // Returns a keyboard from the recycler view's adapter position.
    fun getKeyboardFromAdapterPosition(category: Category, position: Int): DynamicGridKeyboard {
        if (position >= 0 && position < getCategoryPageCount(category)) {
            return getKeyboard(category, position)
        }
        Log.w(TAG, "invalid position for category : $category")
        return getKeyboard(category, 0)
    }

    fun reloadRecents() = categoryKeyboardMap[getCategoryKeyboardMapKey(Category.RECENTS, 0)]?.loadRecentKeys(categoryKeyboardMap.values)

    fun getKeyboard(category: Category, id: Int): DynamicGridKeyboard {
        synchronized(categoryKeyboardMap) {
            val categoryKeyboardMapKey = getCategoryKeyboardMapKey(category, id)
            categoryKeyboardMap[categoryKeyboardMapKey]?.let { return it }

            val currentWidth = ResourceUtils.getKeyboardWidth(context, Settings.getValues())
            if (category == Category.RECENTS) {
                val template = layoutSet.getKeyboard(KeyboardElement.EMOJI_RECENTS)
                val kbd = iosCell?.let { (columnStep, rowStep) ->
                    DynamicGridKeyboard.ofIosColumns(prefs, template, true, columnStep, rowStep, iosRows, IOS_RECENTS_KEY_COUNT)
                } ?: DynamicGridKeyboard.ofKeyCount(prefs, template, maxRecentsKeyCount, true, currentWidth)
                categoryKeyboardMap[categoryKeyboardMapKey] = kbd
                kbd.loadRecentKeys(categoryKeyboardMap.values)
                return kbd
            }

            val keyboard = layoutSet.getKeyboard(category.element)
            val keyCountPerPage = computeMaxKeyCountPerPage()
            val sortedKeysPages = sortKeysGrouped(keyboard.sortedKeys, keyCountPerPage)
            for (pageId in sortedKeysPages.indices) {
                val tempKeyboard = DynamicGridKeyboard.ofKeyCount(prefs,
                    layoutSet.getKeyboard(KeyboardElement.EMOJI_RECENTS),
                    keyCountPerPage, category == Category.RECENTS, currentWidth)
                for (emojiKey in sortedKeysPages[pageId]) {
                    if (emojiKey == null) {
                        break
                    }
                    tempKeyboard.addKeyLast(emojiKey)
                }
                categoryKeyboardMap[getCategoryKeyboardMapKey(category, pageId)] = tempKeyboard
            }
            return categoryKeyboardMap[categoryKeyboardMapKey]!!
        }
    }

    private fun computeMaxKeyCountPerPage(): Int {
        val tempKeyboard = DynamicGridKeyboard.ofKeyCount(prefs,
            layoutSet.getKeyboard(KeyboardElement.EMOJI_RECENTS),
            0, true, ResourceUtils.getKeyboardWidth(context, Settings.getValues())
        )
        return MAX_LINE_COUNT_PER_PAGE * tempKeyboard.occupiedColumnCount
    }

    enum class Category(val element: KeyboardElement, val iconAttr: Int) {
        RECENTS(KeyboardElement.EMOJI_RECENTS, R.styleable.EmojiPalettesView_iconEmojiRecentsTab),
        SMILEYS(KeyboardElement.EMOJI_SMILEYS, R.styleable.EmojiPalettesView_iconEmojiSmileysTab),
        PEOPLE(KeyboardElement.EMOJI_PEOPLE, R.styleable.EmojiPalettesView_iconEmojiPeopleTab),
        NATURE(KeyboardElement.EMOJI_NATURE, R.styleable.EmojiPalettesView_iconEmojiNatureTab),
        FOOD(KeyboardElement.EMOJI_FOOD, R.styleable.EmojiPalettesView_iconEmojiFoodTab),
        TRAVEL_PLACES(KeyboardElement.EMOJI_TRAVEL_PLACES, R.styleable.EmojiPalettesView_iconEmojiTravelPlacesTab),
        ACTIVITIES(KeyboardElement.EMOJI_ACTIVITIES, R.styleable.EmojiPalettesView_iconEmojiActivitiesTab),
        OBJECTS(KeyboardElement.EMOJI_OBJECTS, R.styleable.EmojiPalettesView_iconEmojiObjectsTab),
        SYMBOLS(KeyboardElement.EMOJI_SYMBOLS, R.styleable.EmojiPalettesView_iconEmojiSymbolsTab),
        FLAGS(KeyboardElement.EMOJI_FLAGS, R.styleable.EmojiPalettesView_iconEmojiFlagsTab),
        EMOTICONS(KeyboardElement.EMOJI_EMOTICONS, R.styleable.EmojiPalettesView_iconEmojiEmoticonsTab)
    }

    companion object {
        private val TAG = EmojiCategory::class.java.simpleName
        private val defaultCategory = Category.SMILEYS

        private const val MAX_LINE_COUNT_PER_PAGE = 3
        private const val IOS_RECENTS_KEY_COUNT = 30
        private const val IOS_FREQUENT_KEY_COUNT = 60
        private const val IOS_FREQUENT_CACHE_ID = 1

        private fun getCategoryKeyboardMapKey(category: Category, id: Int) =
            ((category.ordinal.toLong()) shl Integer.SIZE) or id.toLong()

        private fun sortKeysGrouped(inKeys: MutableList<Key>, maxPageCount: Int): Array<Array<Key?>> {
            val keys = inKeys.sortedWith(compareBy({ it.hitBox.top }, { it.hitBox.left }, { it.code }))
            val pageCount = (keys.size - 1) / maxPageCount + 1
            val grouped = Array<Array<Key?>>(pageCount) { arrayOfNulls(maxPageCount) }
            for (i in keys.indices) {
                grouped[i / maxPageCount][i % maxPageCount] = keys[i]
            }
            return grouped
        }

        private fun canShowFlagEmoji(): Boolean {
            val paint = Paint()
            val switzerland = "\uD83C\uDDE8\uD83C\uDDED" //  U+1F1E8 U+1F1ED Flag for Switzerland
            return PaintCompat.hasGlyph(paint, switzerland)
        }
    }
}
