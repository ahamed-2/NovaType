// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.ios

import android.content.Context
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsContainer
import helium314.keyboard.settings.ios.screens.IosMainScreen
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

// tall screen so the whole lazy list is composed
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "ru-w402dp-h2000dp")
class IosMainScreenTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before @After fun reset() {
        context.prefs().edit().remove(Settings.PREF_SOUND_ON).remove(Settings.PREF_IOS_BLUR).remove(Settings.PREF_KEYBOARD_FONT).commit()
        SettingsActivity.settingsContainer = SettingsContainer(context)
    }

    private fun show(needsEnabling: Boolean = false, onEnable: () -> Unit = {}, navigate: (String) -> Unit = {}) =
        compose.setContent { IosSettingsTheme(dark = true) { IosMainScreen(needsEnabling, onEnable, navigate) } }

    @Test fun mainScreenShowsOnlyKeptItems() {
        show()
        listOf(
            "Языки", "Оформление", "Обои", "Ввод", "Настройки", "Конфиденциальность", "О NovaType",
        ).forEach { compose.onNodeWithText(it).assertExists() }
        listOf(
            "Замена текста", "ВСЕ КЛАВИАТУРЫ", "Автопрописные", "Автокоррекция", "Предиктивный набор",
            "Просмотр символов", "Быстрая клавиша «.»", "ОТКЛИК", "Звук", "Вибрация",
            "Двойное нажатие пробела вставляет точку и пробел.", "Toolbar", "Панель инструментов",
            "Advanced", "Дополнительно", "Дополнительные",
        ).forEach { compose.onNodeWithText(it, substring = true).assertDoesNotExist() }
    }

    @Test fun rowsNavigate() {
        val routes = mutableListOf<String>()
        show(navigate = { routes += it })
        compose.onNodeWithText("Языки").performClick()
        compose.onNodeWithText("Оформление").performClick()
        compose.onNodeWithText("Обои").performClick()
        compose.onNodeWithText("Ввод").performClick()
        compose.onNodeWithText("Настройки").performClick()
        compose.onNodeWithText("Конфиденциальность").performClick()
        compose.onNodeWithText("О NovaType").performClick()
        assertEquals(
            listOf(
                IosRoute.Keyboards, IosRoute.Appearance, IosRoute.Wallpapers, IosRoute.Typing,
                IosRoute.Preferences, IosRoute.Privacy, IosRoute.About,
            ),
            routes,
        )
    }

    @Test fun enableCardOnlyWhenNeeded() {
        var enables = 0
        show(needsEnabling = true, onEnable = { enables++ })
        compose.onNodeWithText("Включить NovaType").performClick()
        assertEquals(1, enables)
    }

    @Test fun noEnableCardWhenEnabled() {
        show(needsEnabling = false)
        compose.onNodeWithText("Включить NovaType").assertDoesNotExist()
    }

    @Test fun searchShowsKeptSettingOnly() {
        show()
        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("тул")
        compose.onNodeWithText("Нет результатов").assertExists()
        compose.onNodeWithText("Клавиатуры").assertDoesNotExist()
        field.performTextClearance()
        field.performTextInput("звук")
        compose.onNodeWithText("Звук").assertExists()
        compose.onNodeWithText("Вибрация").assertDoesNotExist()
        compose.onNodeWithText("Нет результатов").assertDoesNotExist()
        compose.onNodeWithText("Звук").performClick() // result is a working switch
        compose.waitForIdle()
        assertFalse(context.prefs().getBoolean(Settings.PREF_SOUND_ON, true))
    }

    @Test fun searchMatchesIosTitlesAndLinksToOwningScreen() {
        val routes = mutableListOf<String>()
        show(navigate = { routes += it })
        compose.onNode(hasSetTextAction()).performTextInput("автопроп")
        compose.onNodeWithText("Автопрописные").assertExists()
        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.onNode(hasSetTextAction()).performTextInput("шрифт")
        compose.onNodeWithText("Шрифт").performClick()
        assertEquals(listOf(IosRoute.Appearance), routes)
    }

    @Test fun searchLinksToNewSections() {
        val routes = mutableListOf<String>()
        show(navigate = { routes += it })
        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("обои")
        compose.onNodeWithText("Обои").performClick()
        field.performTextClearance()
        field.performTextInput("ввод")
        compose.onNodeWithText("Ввод").performClick()
        field.performTextClearance()
        field.performTextInput("настройки")
        compose.onNodeWithText("Настройки").performClick()
        field.performTextClearance()
        field.performTextInput("конфиденциальность")
        compose.onNodeWithText("Конфиденциальность").performClick()
        assertEquals(listOf(IosRoute.Wallpapers, IosRoute.Typing, IosRoute.Preferences, IosRoute.Privacy), routes)
    }

    @Test fun searchFindsBlurSwitch() {
        show()
        compose.onNode(hasSetTextAction()).performTextInput("размыт")
        compose.onNodeWithText("Размытие фона").performClick()
        compose.waitForIdle()
        assertFalse(context.prefs().getBoolean(Settings.PREF_IOS_BLUR, true))
    }

    @Test fun appearanceValueFollowsFontPref() {
        show()
        compose.onNodeWithText("Inter").assertExists()
        context.prefs().edit().putString(Settings.PREF_KEYBOARD_FONT, "onest").commit()
        compose.waitForIdle()
        compose.onNodeWithText("Onest").assertExists()
        compose.onNodeWithText("Inter").assertDoesNotExist()
    }
}
