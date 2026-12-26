package com.example.twisterroulette.ui

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlin.math.ceil

/**
 * Секунды до момента [deadlineElapsedMs] (elapsedRealtime) с обновлением раз в ~200 мс.
 * Для null или уже прошедшего момента возвращает 0.
 */
@Composable
internal fun rememberCountdownSeconds(deadlineElapsedMs: Long?): Int {
    var seconds by remember(deadlineElapsedMs) {
        mutableIntStateOf(secondsLeft(deadlineElapsedMs))
    }
    LaunchedEffect(deadlineElapsedMs) {
        if (deadlineElapsedMs == null) {
            seconds = 0
            return@LaunchedEffect
        }
        while (true) {
            val left = deadlineElapsedMs - SystemClock.elapsedRealtime()
            seconds = if (left <= 0L) 0 else ceil(left / 1000f).toInt()
            if (left <= 0L) break
            delay(200L)
        }
    }
    return seconds
}

private fun secondsLeft(deadlineElapsedMs: Long?): Int {
    if (deadlineElapsedMs == null) return 0
    val left = deadlineElapsedMs - SystemClock.elapsedRealtime()
    return if (left <= 0L) 0 else ceil(left / 1000f).toInt()
}
