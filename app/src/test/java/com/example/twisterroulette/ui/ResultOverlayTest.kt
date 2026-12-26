package com.example.twisterroulette.ui

import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.twisterroulette.audio.VoiceState
import com.example.twisterroulette.game.GameUiState
import com.example.twisterroulette.game.Limb
import com.example.twisterroulette.game.TwisterColor
import com.example.twisterroulette.game.TwisterMove
import com.example.twisterroulette.game.WheelMath
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ResultOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun moveOf(limb: Limb, color: TwisterColor): TwisterMove =
        WheelMath.moves.first { it.limb == limb && it.color == color }

    private fun setOverlay(
        move: TwisterMove = moveOf(Limb.LEFT_FOOT, TwisterColor.YELLOW),
        voiceState: VoiceState = VoiceState.READY,
        voiceEnabled: Boolean = true,
        autoSpinEnabled: Boolean = false,
        nextAutoSpinAtElapsedMs: Long? = null,
        onDismiss: () -> Unit = {},
        onSpinAgain: () -> Unit = {},
        onRepeatVoice: () -> Unit = {},
        onDisableAutoSpin: () -> Unit = {},
    ) {
        composeRule.setContent {
            TwisterTheme {
                ResultOverlay(
                    move = move,
                    deadlineElapsedMs = SystemClock.elapsedRealtime() + GameUiState.RESULT_SHOW_MS,
                    voiceEnabled = voiceEnabled,
                    voiceState = voiceState,
                    onDismiss = onDismiss,
                    onSpinAgain = onSpinAgain,
                    onRepeatVoice = onRepeatVoice,
                    autoSpinEnabled = autoSpinEnabled,
                    nextAutoSpinAtElapsedMs = nextAutoSpinAtElapsedMs,
                    onDisableAutoSpin = onDisableAutoSpin,
                )
            }
        }
    }

    @Test
    fun resultOverlay_showsLimbColorAndCountdown() {
        setOverlay()

        composeRule.onNodeWithText("ВЫПАЛО").assertIsDisplayed()
        composeRule.onNodeWithText("ЛЕВАЯ НОГА").assertIsDisplayed()
        composeRule.onNodeWithText("ЖЁЛТЫЙ").assertIsDisplayed()
        composeRule.onNodeWithText("КРУТИТЬ ЕЩЁ").assertIsDisplayed()
        composeRule.onNodeWithText("Закроется через", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Озвучить ещё раз").assertIsDisplayed()
    }

    @Test
    fun resultOverlay_buttonsInvokeCallbacks() {
        var again = 0
        var repeat = 0
        var dismiss = 0
        setOverlay(
            onDismiss = { dismiss++ },
            onSpinAgain = { again++ },
            onRepeatVoice = { repeat++ },
        )

        composeRule.onNodeWithText("КРУТИТЬ ЕЩЁ").performClick()
        composeRule.onNodeWithContentDescription("Озвучить ещё раз").performClick()
        composeRule.onNodeWithContentDescription("Закрыть").performClick()

        assertEquals(1, again)
        assertEquals(1, repeat)
        assertEquals(1, dismiss)
    }

    @Test
    fun resultOverlay_hidesVoiceButtonWhenVoiceUnavailable() {
        setOverlay(voiceState = VoiceState.UNAVAILABLE)

        composeRule.onNodeWithText("Озвучка недоступна на этом устройстве").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Озвучить ещё раз").assertDoesNotExist()
        composeRule.onNodeWithText("КРУТИТЬ ЕЩЁ").assertIsDisplayed()
    }

    @Test
    fun resultOverlay_showsLongestLabels() {
        setOverlay(move = moveOf(Limb.RIGHT_FOOT, TwisterColor.GREEN))
        composeRule.onNodeWithText("ПРАВАЯ НОГА").assertIsDisplayed()
        composeRule.onNodeWithText("ЗЕЛЁНЫЙ").assertIsDisplayed()
    }

    @Test
    fun resultOverlay_showsBlueRightHand() {
        setOverlay(move = moveOf(Limb.RIGHT_HAND, TwisterColor.BLUE))
        composeRule.onNodeWithText("ПРАВАЯ РУКА").assertIsDisplayed()
        composeRule.onNodeWithText("СИНИЙ").assertIsDisplayed()
    }

    @Test
    fun resultOverlay_autoChipShowsCountdownAndDisablesWithoutClosing() {
        var disabled = 0
        var dismiss = 0
        setOverlay(
            autoSpinEnabled = true,
            nextAutoSpinAtElapsedMs = SystemClock.elapsedRealtime() + 12_000L,
            onDisableAutoSpin = { disabled++ },
            onDismiss = { dismiss++ },
        )

        composeRule.onNodeWithText("АВТО · через", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Выключить авто прокрутку").performClick()

        assertEquals(1, disabled)
        assertEquals(0, dismiss)
    }

    @Test
    fun resultOverlay_autoChipShowsAfterClosingWhenDeadlinePassed() {
        setOverlay(
            autoSpinEnabled = true,
            nextAutoSpinAtElapsedMs = SystemClock.elapsedRealtime() - 1_000L,
        )

        composeRule.onNodeWithText("АВТО · после закрытия").assertIsDisplayed()
    }

    @Test
    fun resultOverlay_hidesAutoChipWhenAutoOff() {
        setOverlay()

        composeRule.onNodeWithText("АВТО", substring = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Выключить авто прокрутку").assertDoesNotExist()
    }
}
