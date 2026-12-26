package com.example.twisterroulette.game

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GameSettingsTest {

    private val context: Context
        get() = RuntimeEnvironment.getApplication()

    @Before
    fun clearPrefs() {
        context.getSharedPreferences("twister_settings", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun defaults_autoSpinOffAnd20Seconds() {
        val settings = GameSettings(context)
        assertFalse(settings.autoSpinEnabled.value)
        assertEquals(20, settings.autoSpinIntervalSec.value)
    }

    @Test
    fun autoSpinSettings_persistAcrossInstances() {
        val settings = GameSettings(context)
        settings.setAutoSpinEnabled(true)
        settings.setAutoSpinIntervalSec(45)

        val reloaded = GameSettings(context)
        assertTrue(reloaded.autoSpinEnabled.value)
        assertEquals(45, reloaded.autoSpinIntervalSec.value)

        settings.setAutoSpinEnabled(false)
        assertFalse(GameSettings(context).autoSpinEnabled.value)
    }

    @Test
    fun autoSpinInterval_isClampedAndRoundedToStep() {
        assertEquals(20, GameSettings.sanitizeAutoSpinInterval(0))
        assertEquals(20, GameSettings.sanitizeAutoSpinInterval(19))
        assertEquals(20, GameSettings.sanitizeAutoSpinInterval(20))
        assertEquals(20, GameSettings.sanitizeAutoSpinInterval(22))
        assertEquals(25, GameSettings.sanitizeAutoSpinInterval(23))
        assertEquals(45, GameSettings.sanitizeAutoSpinInterval(47))
        assertEquals(120, GameSettings.sanitizeAutoSpinInterval(120))
        assertEquals(120, GameSettings.sanitizeAutoSpinInterval(121))
        assertEquals(120, GameSettings.sanitizeAutoSpinInterval(500))

        val settings = GameSettings(context)
        settings.setAutoSpinIntervalSec(5)
        assertEquals(20, settings.autoSpinIntervalSec.value)
        settings.setAutoSpinIntervalSec(999)
        assertEquals(120, settings.autoSpinIntervalSec.value)
        assertEquals(120, GameSettings(context).autoSpinIntervalSec.value)
    }
}
