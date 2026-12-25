package com.example.twisterroulette.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import com.example.twisterroulette.R

/**
 * Короткие звуки без внешних библиотек: тик при прохождении сектора и финальный
 * «дзынь». WAV-файлы лежат в res/raw, SoundPool проигрывает их с малой задержкой.
 */
class SoundPlayer(context: Context) {

    private val soundPool: SoundPool
    private val tickId: Int
    private val winId: Int
    private var lastTickAtMs = 0L

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()
        tickId = soundPool.load(context.applicationContext, R.raw.tick, 1)
        winId = soundPool.load(context.applicationContext, R.raw.win, 1)
    }

    /** Тик с ограничением частоты, чтобы на быстром участке не было треска. */
    fun playTick() {
        val now = SystemClock.uptimeMillis()
        if (now - lastTickAtMs < MIN_TICK_INTERVAL_MS) return
        lastTickAtMs = now
        try {
            soundPool.play(tickId, 0.55f, 0.55f, 1, 0, 1f)
        } catch (_: Exception) {
            // звук — не критичная часть игры
        }
    }

    fun playWin() {
        try {
            soundPool.play(winId, 0.85f, 0.85f, 2, 0, 1f)
        } catch (_: Exception) {
            // звук — не критичная часть игры
        }
    }

    fun release() {
        try {
            soundPool.release()
        } catch (_: Exception) {
        }
    }

    private companion object {
        const val MIN_TICK_INTERVAL_MS = 40L
    }
}
