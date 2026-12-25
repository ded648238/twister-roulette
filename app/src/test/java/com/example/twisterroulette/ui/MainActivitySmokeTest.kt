package com.example.twisterroulette.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.twisterroulette.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class MainActivitySmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainScreen_showsWheelAndSpinButton() {
        composeRule.onNodeWithText("Твистер-рулетка").assertIsDisplayed()
        composeRule.onNodeWithText("КРУТИТЬ").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Колесо рулетки. Нажми, чтобы крутить")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Нажми на колесо или кнопку").assertIsDisplayed()
        // До первой прокрутки результата под колесом ещё нет.
        composeRule.onNodeWithText("РЕЗУЛЬТАТ").assertDoesNotExist()
    }

    @Test
    fun settingsDialog_opensAndCloses() {
        composeRule.onNodeWithContentDescription("Настройки").performClick()

        composeRule.onNodeWithText("Настройки").assertIsDisplayed()
        composeRule.onNodeWithText("Озвучка результата").assertIsDisplayed()
        composeRule.onNodeWithText("Звуки колеса").assertIsDisplayed()
        composeRule.onNodeWithText("Вибрация").assertIsDisplayed()

        composeRule.onNodeWithText("Готово").performClick()
        composeRule.onNodeWithText("Готово").assertDoesNotExist()
    }

    @Test
    fun spinButton_showsResultOverlayAndSpinAgainWorks() {
        composeRule.onNodeWithText("КРУТИТЬ").performClick()
        waitForOverlay()

        composeRule.onNodeWithText("ВЫПАЛО").assertIsDisplayed()
        composeRule.onNodeWithText("КРУТИТЬ ЕЩЁ").assertIsDisplayed()
        assertCurrentLimbAndColorShown()

        // «Крутить ещё» закрывает результат и запускает новое вращение.
        composeRule.onNodeWithText("КРУТИТЬ ЕЩЁ").performClick()
        waitForOverlay()
        composeRule.onNodeWithText("ВЫПАЛО").assertIsDisplayed()
        assertCurrentLimbAndColorShown()
    }

    @Test
    fun afterOverlay_resultStaysUnderWheelUntilNextSpin() {
        composeRule.onNodeWithText("КРУТИТЬ").performClick()
        waitForOverlay()
        val limb = currentLimb()
        val color = currentColor()

        // Закрываем заставку крестиком — результат остаётся под колесом.
        composeRule.onNodeWithContentDescription("Закрыть").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ВЫПАЛО").assertDoesNotExist()
        composeRule.onNodeWithText("РЕЗУЛЬТАТ").assertIsDisplayed()
        composeRule.onNodeWithText("$limb · $color").assertIsDisplayed()

        // Он не исчезает сам по себе — держится до следующей прокрутки.
        ShadowLooper.idleMainLooper(30, TimeUnit.SECONDS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("РЕЗУЛЬТАТ").assertIsDisplayed()
        composeRule.onNodeWithText("$limb · $color").assertIsDisplayed()

        // Новая прокрутка убирает прошлый результат и показывает новый.
        composeRule.onNodeWithText("КРУТИТЬ").performClick()
        composeRule.onNodeWithText("РЕЗУЛЬТАТ").assertDoesNotExist()
        waitForOverlay()
        composeRule.onNodeWithContentDescription("Закрыть").assertIsDisplayed()
        assertCurrentLimbAndColorShown()
    }

    @Test
    fun resultOverlay_autoDismissesAfter15Seconds() {
        composeRule.onNodeWithText("КРУТИТЬ").performClick()
        waitForOverlay()
        composeRule.onNodeWithText("ВЫПАЛО").assertIsDisplayed()
        val limb = currentLimb()
        val color = currentColor()

        // Через 14 секунд результат ещё на экране.
        ShadowLooper.idleMainLooper(14, TimeUnit.SECONDS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ВЫПАЛО").assertIsDisplayed()

        // Ещё пара секунд — заставка закрылась сама, результат остался под колесом.
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ВЫПАЛО").assertDoesNotExist()
        composeRule.onNodeWithText("РЕЗУЛЬТАТ").assertIsDisplayed()
        composeRule.onNodeWithText("$limb · $color").assertIsDisplayed()
    }

    private fun waitForOverlay() {
        // Анимация в Robolectric прогоняется тестовыми часами; ждём полноэкранный результат.
        composeRule.waitUntil(timeoutMillis = 20_000) {
            composeRule.onAllNodesWithText("ВЫПАЛО").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun currentLimb(): String =
        LIMBS.first { composeRule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }

    private fun currentColor(): String =
        COLORS.first { composeRule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }

    private fun assertCurrentLimbAndColorShown() {
        val limbs = LIMBS.filter { composeRule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
        val colors = COLORS.filter { composeRule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, limbs.size)
        assertEquals(1, colors.size)
        assertTrue(limbs.single() in LIMBS)
        assertTrue(colors.single() in COLORS)
    }

    private companion object {
        val LIMBS = listOf("ЛЕВАЯ РУКА", "ПРАВАЯ РУКА", "ЛЕВАЯ НОГА", "ПРАВАЯ НОГА")
        val COLORS = listOf("КРАСНЫЙ", "СИНИЙ", "ЖЁЛТЫЙ", "ЗЕЛЁНЫЙ")
    }
}
