package com.example.twisterroulette.game

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Настройки игры в SharedPreferences (озвучка, звуки, вибрация, авто прокрутка). */
class GameSettings(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _voiceEnabled = MutableStateFlow(prefs.getBoolean(KEY_VOICE, true))
    val voiceEnabled: StateFlow<Boolean> = _voiceEnabled.asStateFlow()

    private val _soundsEnabled = MutableStateFlow(prefs.getBoolean(KEY_SOUNDS, true))
    val soundsEnabled: StateFlow<Boolean> = _soundsEnabled.asStateFlow()

    private val _vibrationEnabled = MutableStateFlow(prefs.getBoolean(KEY_VIBRATION, true))
    val vibrationEnabled: StateFlow<Boolean> = _vibrationEnabled.asStateFlow()

    private val _autoSpinEnabled = MutableStateFlow(prefs.getBoolean(KEY_AUTO_SPIN, false))
    val autoSpinEnabled: StateFlow<Boolean> = _autoSpinEnabled.asStateFlow()

    private val _autoSpinIntervalSec = MutableStateFlow(
        sanitizeAutoSpinInterval(prefs.getInt(KEY_AUTO_SPIN_INTERVAL, AUTO_SPIN_DEFAULT_SEC)),
    )
    val autoSpinIntervalSec: StateFlow<Int> = _autoSpinIntervalSec.asStateFlow()

    fun setVoiceEnabled(enabled: Boolean) {
        prefs.edit(commit = true) { putBoolean(KEY_VOICE, enabled) }
        _voiceEnabled.value = enabled
    }

    fun setSoundsEnabled(enabled: Boolean) {
        prefs.edit(commit = true) { putBoolean(KEY_SOUNDS, enabled) }
        _soundsEnabled.value = enabled
    }

    fun setVibrationEnabled(enabled: Boolean) {
        prefs.edit(commit = true) { putBoolean(KEY_VIBRATION, enabled) }
        _vibrationEnabled.value = enabled
    }

    fun setAutoSpinEnabled(enabled: Boolean) {
        prefs.edit(commit = true) { putBoolean(KEY_AUTO_SPIN, enabled) }
        _autoSpinEnabled.value = enabled
    }

    fun setAutoSpinIntervalSec(seconds: Int) {
        val sanitized = sanitizeAutoSpinInterval(seconds)
        prefs.edit(commit = true) { putInt(KEY_AUTO_SPIN_INTERVAL, sanitized) }
        _autoSpinIntervalSec.value = sanitized
    }

    companion object {
        const val AUTO_SPIN_MIN_SEC = 20
        const val AUTO_SPIN_MAX_SEC = 120
        const val AUTO_SPIN_STEP_SEC = 5
        const val AUTO_SPIN_DEFAULT_SEC = 20

        /** Приводит интервал к диапазону 20–120 с и шагу 5 с. */
        fun sanitizeAutoSpinInterval(seconds: Int): Int {
            val clamped = seconds.coerceIn(AUTO_SPIN_MIN_SEC, AUTO_SPIN_MAX_SEC)
            return ((clamped + AUTO_SPIN_STEP_SEC / 2) / AUTO_SPIN_STEP_SEC) * AUTO_SPIN_STEP_SEC
        }

        private const val PREFS_NAME = "twister_settings"
        private const val KEY_VOICE = "voice_enabled"
        private const val KEY_SOUNDS = "sounds_enabled"
        private const val KEY_VIBRATION = "vibration_enabled"
        private const val KEY_AUTO_SPIN = "auto_spin_enabled"
        private const val KEY_AUTO_SPIN_INTERVAL = "auto_spin_interval_sec"
    }
}
