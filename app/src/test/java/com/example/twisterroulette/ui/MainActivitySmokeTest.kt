package com.example.twisterroulette.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.twisterroulette.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class MainActivitySmokeTest {

    private val composeRule = createAndroidComposeRule<MainActivity>()

    /**
     * Настройки в Robolectric переживают границы тестовых методов, поэтому перед запуском
     * Activity (и после теста) очищаем SharedPreferences: иначе включённая авто прокрутка
     * из предыдущего теста стартует спин сразу при создании Activity.
     */
    @get:Rule
    val rules: RuleChain = RuleChain
        .outerRule(object : TestRule {
            override fun apply(base: Statement, description: Description): Statement =
                object : Statement() {
                    override fun evaluate() {
                        resetViewModelFactory()
                        clearSettings()
                        try {
                            base.evaluate()
                        } finally {
                            clearSettings()
                        }
                    }
                }
        })
        .around(composeRule)

    /**
     * AndroidViewModelFactory хранит статический синглтон с первым Application,
     * а Robolectric создаёт новый Application на каждый тест. Сбрасываем синглтон,
     * чтобы GameViewModel получал актуальный Application и его SharedPreferences.
     */
    private fun resetViewModelFactory() {
        val factoryClass = Class.forName("androidx.lifecycle.ViewModelProvider\$AndroidViewModelFactory")
        val field = factoryClass.getDeclaredField("_instance")
        field.isAccessible = true
        field.set(null, null)
    }

    private fun clearSettings() {
        RuntimeEnvironment.getApplication()
            .getSharedPreferences("twister_settings", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun mainScreen_showsWheelSpinButtonAndAutoPanel() {
        composeRule.onNodeWithText("Твистер-рулетка").assertIsDisplayed()
        composeRule.onNodeWithText("КРУТИТЬ").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Колесо рулетки. Нажми, чтобы крутить")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Нажми на колесо или кнопку").assertIsDisplayed()
        composeRule.onNodeWithText("Авто прокрутка").assertIsDisplayed()
        composeRule.onNodeWithText("20 с").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Уменьшить интервал").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Увеличить интервал").assertIsDisplayed()
        // До первой прокрутки результата под колесом ещё нет.
        composeRule.onNodeWithText("РЕЗУЛЬТАТ").assertDoesNotExist()
    }

    @Test
    fun autoPanel_regulatorChangesIntervalWithinBounds() {
        composeRule.onNodeWithContentDescription("Увеличить интервал").performClick()
        composeRule.onNodeWithText("25 с").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Уменьшить интервал").performClick()
        composeRule.onNodeWithText("20 с").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Уменьшить интервал").assertIsNotEnabled()

        repeat(20) {
            composeRule.onNodeWithContentDescription("Увеличить интервал").performClick()
        }
        composeRule.onNodeWithText("120 с").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Увеличить интервал").assertIsNotEnabled()

        composeRule.onNodeWithContentDescription("Уменьшить интервал").performClick()
        composeRule.onNodeWithText("115 с").assertIsDisplayed()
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

    @Test
    fun autoSpin_startsImmediatelyAndChipOnOverlayTurnsItOff() {
        composeRule.onNodeWithText("Авто прокрутка").performClick()
        waitForOverlay()

        composeRule.onNodeWithText("ВЫПАЛО").assertIsDisplayed()
        composeRule.onNodeWithText("АВТО · через", substring = true).assertIsDisplayed()
        assertTrue(anyViewKeepsScreenOn())

        // Выключаем авто прямо с заставки — она остаётся на экране, чип исчезает.
        composeRule.onNodeWithContentDescription("Выключить авто прокрутку").performClick()
        composeRule.onNodeWithText("ВЫПАЛО").assertIsDisplayed()
        composeRule.onNodeWithText("АВТО", substring = true).assertDoesNotExist()

        // Заставка закрывается сама, результат остаётся под колесом; новых спинов нет.
        val limb = currentLimb()
        val color = currentColor()
        ShadowLooper.idleMainLooper(16, TimeUnit.SECONDS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ВЫПАЛО").assertDoesNotExist()
        composeRule.onNodeWithText("РЕЗУЛЬТАТ").assertIsDisplayed()
        composeRule.onNodeWithText("$limb · $color").assertIsDisplayed()
        composeRule.onNodeWithText("Нажми на колесо или кнопку").assertIsDisplayed()
        assertFalse(anyViewKeepsScreenOn())

        ShadowLooper.idleMainLooper(25, TimeUnit.SECONDS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ВЫПАЛО").assertDoesNotExist()
        composeRule.onNodeWithText("$limb · $color").assertIsDisplayed()
        composeRule.onNodeWithText("КРУТИТЬ").assertIsDisplayed()
    }

    @Test
    fun autoSpin_repeatsEveryIntervalAndTurnsOffFromMainPanel() {
        composeRule.onNodeWithText("Авто прокрутка").performClick()
        waitForOverlay()
        composeRule.onNodeWithText("АВТО · через", substring = true).assertIsDisplayed()

        // Спин ~5 с + заставка 15 с: к 20-й секунде стартует следующая прокрутка.
        ShadowLooper.idleMainLooper(16, TimeUnit.SECONDS)
        composeRule.waitForIdle()
        waitForOverlay()

        // Закрываем заставку крестиком: под колесом результат и обратный отсчёт.
        composeRule.onNodeWithContentDescription("Закрыть").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("РЕЗУЛЬТАТ").assertIsDisplayed()
        composeRule.onNodeWithText("Следующая прокрутка через", substring = true).assertIsDisplayed()
        assertTrue(anyViewKeepsScreenOn())

        // Выключаем авто тумблером на главном экране.
        composeRule.onNodeWithText("Авто прокрутка").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Нажми на колесо или кнопку").assertIsDisplayed()
        assertFalse(anyViewKeepsScreenOn())

        ShadowLooper.idleMainLooper(25, TimeUnit.SECONDS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ВЫПАЛО").assertDoesNotExist()
        composeRule.onNodeWithText("РЕЗУЛЬТАТ").assertIsDisplayed()
    }

    @Test
    fun autoSpin_intervalChangeRestartsCountdownFromNewValue() {
        composeRule.onNodeWithText("Авто прокрутка").performClick()
        waitForOverlay()
        composeRule.onNodeWithContentDescription("Закрыть").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Следующая прокрутка через", substring = true).assertIsDisplayed()

        // Во время ожидания новый интервал запускает отсчёт заново от текущего момента.
        composeRule.onNodeWithContentDescription("Увеличить интервал").performClick()
        composeRule.onNodeWithContentDescription("Увеличить интервал").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("30 с").assertIsDisplayed()
        val afterChange = autoCountdownSeconds()
        assertTrue("Ожидали ~30 с, было $afterChange", afterChange in 29..30)
    }

    private fun waitForOverlay() {
        // Анимация в Robolectric прогоняется тестовыми часами; ждём полноэкранный результат.
        composeRule.waitUntil(timeoutMillis = 20_000) {
            composeRule.onAllNodesWithText("ВЫПАЛО").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun autoCountdownSeconds(): Int {
        val nodes = composeRule.onAllNodesWithText("Следующая прокрутка через", substring = true)
            .fetchSemanticsNodes()
        val text = nodes.single().config[SemanticsProperties.Text].joinToString("") { it.text }
        val match = Regex("(\\d+) с").find(text)
            ?: error("Не нашли секунды в строке «$text»")
        return match.groupValues[1].toInt()
    }

    private fun anyViewKeepsScreenOn(): Boolean {
        fun check(view: View): Boolean =
            view.keepScreenOn || (view is ViewGroup && (0 until view.childCount).any { check(view.getChildAt(it)) })
        return check(composeRule.activity.window.decorView)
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
