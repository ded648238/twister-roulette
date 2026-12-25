package com.example.twisterroulette.game

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Настройки игры в SharedPreferences (озвучка, звуки, вибрация). */
class GameSettings(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _voiceEnabled = MutableStateFlow(prefs.getBoolean(KEY_VOICE, true))
    val voiceEnabled: StateFlow<Boolean> = _voiceEnabled.asStateFlow()

    private val _soundsEnabled = MutableStateFlow(prefs.getBoolean(KEY_SOUNDS, true))
    val soundsEnabled: StateFlow<Boolean> = _soundsEnabled.asStateFlow()

    private val _vibrationEnabled = MutableStateFlow(prefs.getBoolean(KEY_VIBRATION, true))
    val vibrationEnabled: StateFlow<Boolean> = _vibrationEnabled.asStateFlow()

    fun setVoiceEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_VOICE, enabled) }
        _voiceEnabled.value = enabled
    }

    fun setSoundsEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_SOUNDS, enabled) }
        _soundsEnabled.value = enabled
    }

    fun setVibrationEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_VIBRATION, enabled) }
        _vibrationEnabled.value = enabled
    }

    private companion object {
        const val PREFS_NAME = "twister_settings"
        const val KEY_VOICE = "voice_enabled"
        const val KEY_SOUNDS = "sounds_enabled"
        const val KEY_VIBRATION = "vibration_enabled"
    }
}
