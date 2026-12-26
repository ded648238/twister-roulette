package com.example.twisterroulette.game

import android.content.Context
import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.twisterroulette.audio.Announcer
import com.example.twisterroulette.audio.VoiceState
import com.example.twisterroulette.ui.RouletteScreen
import com.example.twisterroulette.ui.TwisterTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class GameViewModelTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val announcer = RecordingAnnouncer()
    private lateinit var viewModel: GameViewModel

    @Before
    fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("twister_settings", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        viewModel = GameViewModel(app, announcer)
        composeRule.setContent {
            TwisterTheme {
                RouletteScreen(viewModel = viewModel)
            }
        }
    }

    @Test
    fun result_announcesPhraseTwiceDuringOverlay() {
        composeRule.onNodeWithText("КРУТИТЬ").performClick()
        waitForOverlay()
        val move = viewModel.ui.value.result!!
        val phrase = Phrases.spoken(move)

        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()
        assertEquals(listOf(phrase), announcer.spoken)

        // Вторая озвучка — примерно через 6,5 с после появления результата.
        ShadowLooper.idleMainLooper(7, TimeUnit.SECONDS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ВЫПАЛО").assertIsDisplayed()
        assertEquals(listOf(phrase, phrase), announcer.spoken)
    }

    @Test
    fun dismissResult_cancelsSecondAnnouncement() {
        composeRule.onNodeWithText("КРУТИТЬ").performClick()
        waitForOverlay()
        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()
        assertEquals(1, announcer.spoken.size)

        composeRule.onNodeWithContentDescription("Закрыть").performClick()
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper(8, TimeUnit.SECONDS)
        composeRule.waitForIdle()

        assertEquals(1, announcer.spoken.size)
        assertTrue(announcer.stops > 0)
    }

    @Test
    fun enablingAutoSpin_startsImmediately_andDisablingCancelsSchedule() {
        composeRule.onNodeWithText("Авто прокрутка").performClick()
        val state = viewModel.ui.value

        assertTrue(viewModel.autoSpinEnabled.value)
        // Спин стартует синхронно; к моменту проверки анимация уже может успеть завершиться.
        assertTrue(state.isSpinning || state.showResult || state.result != null)
        assertNotNull(state.nextAutoSpinAtElapsedMs)

        viewModel.setAutoSpinEnabled(false)
        composeRule.waitForIdle()

        assertNull(viewModel.ui.value.nextAutoSpinAtElapsedMs)
    }

    @Test
    fun intervalChangeAndManualSpin_rescheduleDeadline() {
        viewModel.setAutoSpinEnabled(true)
        val firstStart = SystemClock.elapsedRealtime()
        val firstDeadline = viewModel.ui.value.nextAutoSpinAtElapsedMs!!
        assertTrue(firstDeadline in firstStart + 19_900..firstStart + 20_000)
        assertTrue(viewModel.ui.value.isSpinning)

        // Смена интервала во время спина пересчитывает дедлайн от старта цикла.
        viewModel.setAutoSpinIntervalSec(30)
        val changedDeadline = viewModel.ui.value.nextAutoSpinAtElapsedMs!!
        assertTrue(changedDeadline in firstStart + 29_900..firstStart + 30_000)

        waitForOverlay()
        composeRule.onNodeWithContentDescription("Закрыть").performClick()
        composeRule.waitForIdle()
        val deadlineBeforeWait = viewModel.ui.value.nextAutoSpinAtElapsedMs!!
        val beforeWait = SystemClock.elapsedRealtime()

        ShadowLooper.idleMainLooper(10, TimeUnit.SECONDS)
        composeRule.waitForIdle()

        // Ручной спин сбрасывает таймер: следующий автозапуск через 30 с от нового старта.
        composeRule.onNodeWithText("КРУТИТЬ").performClick()
        val afterManualDeadline = viewModel.ui.value.nextAutoSpinAtElapsedMs!!
        assertTrue(
            "Ручной спин должен сдвинуть дедлайн вперёд: " +
                "было $deadlineBeforeWait, стало $afterManualDeadline",
            afterManualDeadline > deadlineBeforeWait + 8_000,
        )
        assertTrue(
            "Новый дедлайн должен отсчитываться от ручного спина: $afterManualDeadline",
            afterManualDeadline >= beforeWait + 10_000 + 29_000,
        )
    }

    private fun waitForOverlay() {
        composeRule.waitUntil(timeoutMillis = 20_000) {
            composeRule.onAllNodesWithText("ВЫПАЛО").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private class RecordingAnnouncer : Announcer {
        override val state = MutableStateFlow(VoiceState.READY)
        val spoken = mutableListOf<String>()
        var stops = 0

        override fun speak(text: String) {
            spoken += text
        }

        override fun stop() {
            stops++
        }

        override fun release() = Unit
    }
}
