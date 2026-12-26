package com.example.twisterroulette.game

import android.app.Application
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.twisterroulette.audio.Announcer
import com.example.twisterroulette.audio.SoundPlayer
import com.example.twisterroulette.audio.VoiceAnnouncer
import com.example.twisterroulette.audio.VoiceState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.floor
import kotlin.random.Random

data class GameUiState(
    val isSpinning: Boolean = false,
    /**
     * Исход последней завершённой прокрутки. Живёт до начала следующей прокрутки:
     * показывается на полноэкранной заставке, а после её закрытия — под колесом.
     */
    val result: TwisterMove? = null,
    /** Показывать полноэкранный результат. */
    val showResult: Boolean = false,
    /** Момент (elapsedRealtime), когда результат закроется сам. */
    val resultDeadlineElapsedMs: Long = 0L,
    /**
     * Момент (elapsedRealtime), когда стартует следующая автоматическая прокрутка.
     * null — авто прокрутка выключена или приложение в фоне.
     */
    val nextAutoSpinAtElapsedMs: Long? = null,
) {
    companion object {
        const val RESULT_SHOW_MS = 15_000L
    }
}

/**
 * Вся логика вращения живёт в ViewModel: анимация продолжается при повороте экрана,
 * а результат, таймер 15 секунд и расписание авто прокрутки не сбрасываются.
 */
class GameViewModel internal constructor(
    app: Application,
    private val voice: Announcer,
) : AndroidViewModel(app) {

    /** Основной конструктор для Android ViewModelProvider. */
    constructor(app: Application) : this(app, VoiceAnnouncer(app))

    private val settings = GameSettings(app)
    private var soundPlayer: SoundPlayer? = null
    private fun soundPlayer(): SoundPlayer =
        soundPlayer ?: SoundPlayer(getApplication()).also { soundPlayer = it }

    val voiceEnabled: StateFlow<Boolean> = settings.voiceEnabled
    val soundsEnabled: StateFlow<Boolean> = settings.soundsEnabled
    val vibrationEnabled: StateFlow<Boolean> = settings.vibrationEnabled
    val autoSpinEnabled: StateFlow<Boolean> = settings.autoSpinEnabled
    val autoSpinIntervalSec: StateFlow<Int> = settings.autoSpinIntervalSec
    val voiceState: StateFlow<VoiceState> = voice.state

    private val _ui = MutableStateFlow(GameUiState())
    val ui: StateFlow<GameUiState> = _ui.asStateFlow()

    /**
     * Текущий угол стрелки в градусах (0° — 12 часов, рост по часовой стрелке).
     * Читать внутри draw-лямбды Canvas. На старте стрелка смотрит в центр первого
     * сектора, чтобы подсвеченный сектор был ровно под ней.
     */
    private val animRotation = Animatable(WheelMath.sectorCenterDegrees(0))
    val rotation: Float get() = animRotation.value

    private var spinJob: Job? = null
    private var autoDismissJob: Job? = null
    private var announceJob: Job? = null
    private var autoSpinJob: Job? = null

    /** Момент старта последней прокрутки, от которого отсчитывается интервал авто. */
    private var autoCycleStartElapsedMs: Long = 0L

    init {
        if (settings.autoSpinEnabled.value) {
            // Авторежим был включён до перезапуска приложения — первая прокрутка сразу.
            spin()
        }
    }

    fun spin() {
        if (_ui.value.isSpinning) return

        autoDismissJob?.cancel()
        autoDismissJob = null
        announceJob?.cancel()
        announceJob = null
        voice.stop()

        val spinStartElapsedMs = SystemClock.elapsedRealtime()
        _ui.update { it.copy(isSpinning = true, showResult = false, result = null) }

        if (settings.autoSpinEnabled.value) {
            scheduleAutoSpin(spinStartElapsedMs)
        } else if (_ui.value.nextAutoSpinAtElapsedMs != null) {
            _ui.update { it.copy(nextAutoSpinAtElapsedMs = null) }
        }

        spinJob = viewModelScope.launch {
            val targetIndex = Random.nextInt(WheelMath.SECTOR_COUNT)
            val turns = Random.nextInt(MIN_TURNS, MAX_TURNS + 1)
            val jitter = Random.nextDouble(-MAX_JITTER, MAX_JITTER).toFloat()
            val durationMs = Random.nextLong(MIN_SPIN_MS, MAX_SPIN_MS + 1)

            val startRotation = animRotation.value
            val targetRotation = WheelMath.targetNeedleAngle(startRotation, targetIndex, turns, jitter)

            val ticker = launch { collectTicks(startRotation) }
            try {
                // Вне композиции у viewModelScope нет кадрового клока, поэтому
                // анимацию запускаем на диспетчере Compose с MonotonicFrameClock.
                withContext(AndroidUiDispatcher.Main) {
                    animRotation.animateTo(
                        targetValue = targetRotation,
                        animationSpec = tween(
                            durationMillis = durationMs.toInt(),
                            easing = SpinEasing,
                        ),
                    )
                }
            } finally {
                ticker.cancel()
            }

            // Нормализуем угол, чтобы он не рос бесконечно от спинов к спину.
            val finalRotation = WheelMath.normalizeDegrees(animRotation.value)
            animRotation.snapTo(finalRotation)

            val move = WheelMath.moveAtNeedle(finalRotation)
            val deadline = SystemClock.elapsedRealtime() + GameUiState.RESULT_SHOW_MS
            _ui.update {
                it.copy(
                    isSpinning = false,
                    result = move,
                    showResult = true,
                    resultDeadlineElapsedMs = deadline,
                )
            }

            if (settings.soundsEnabled.value) soundPlayer().playWin()

            if (settings.voiceEnabled.value) {
                val phrase = Phrases.spoken(move)
                // Небольшая пауза, чтобы финальный «дзынь» не перекрывал первую фразу.
                // За 15 секунд заставки фраза произносится дважды: в начале и примерно
                // через 6,5 секунды, чтобы все успели услышать цвет и часть тела.
                announceJob = viewModelScope.launch {
                    delay(VOICE_DELAY_MS)
                    if (canAnnounce(move)) voice.speak(phrase)
                    delay(VOICE_REPEAT_GAP_MS)
                    if (canAnnounce(move)) voice.speak(phrase)
                }
            }

            autoDismissJob = viewModelScope.launch {
                delay(GameUiState.RESULT_SHOW_MS)
                dismissResult()
            }
        }
    }

    private fun canAnnounce(move: TwisterMove): Boolean {
        val state = _ui.value
        return state.showResult && state.result == move && settings.voiceEnabled.value
    }

    /**
     * Планирует следующую автопрокрутку через выбранный интервал от [cycleStartElapsedMs].
     * Если дедлайн наступил, пока открыта заставка, прокрутка стартует сразу после её закрытия.
     */
    private fun scheduleAutoSpin(cycleStartElapsedMs: Long) {
        autoSpinJob?.cancel()
        autoSpinJob = null
        if (!settings.autoSpinEnabled.value) {
            cancelAutoSpinSchedule()
            return
        }
        autoCycleStartElapsedMs = cycleStartElapsedMs
        val intervalMs = settings.autoSpinIntervalSec.value * 1000L
        val deadline = cycleStartElapsedMs + intervalMs
        _ui.update { it.copy(nextAutoSpinAtElapsedMs = deadline) }

        autoSpinJob = viewModelScope.launch {
            val waitMs = deadline - SystemClock.elapsedRealtime()
            if (waitMs > 0L) delay(waitMs)
            autoSpinJob = null
            maybeAutoSpinNow()
        }
    }

    private fun cancelAutoSpinSchedule() {
        autoSpinJob?.cancel()
        autoSpinJob = null
        autoCycleStartElapsedMs = 0L
        if (_ui.value.nextAutoSpinAtElapsedMs != null) {
            _ui.update { it.copy(nextAutoSpinAtElapsedMs = null) }
        }
    }

    private fun maybeAutoSpinNow() {
        if (!settings.autoSpinEnabled.value) return
        val state = _ui.value
        if (state.isSpinning || state.showResult) return
        val deadline = state.nextAutoSpinAtElapsedMs ?: return
        if (SystemClock.elapsedRealtime() < deadline) return
        spin()
    }

    /** Тики при пересечении границ секторов; частота ограничена в SoundPlayer. */
    private suspend fun collectTicks(startRotation: Float) {
        var lastBoundary = floor(startRotation / WheelMath.SWEEP_DEG).toInt()
        snapshotFlow { animRotation.value }.collect { value ->
            val boundary = floor(value / WheelMath.SWEEP_DEG).toInt()
            if (boundary != lastBoundary) {
                lastBoundary = boundary
                if (settings.soundsEnabled.value) soundPlayer().playTick()
            }
        }
    }

    /** Закрыть полноэкранный результат (тап, крестик или истечение 15 секунд). */
    fun dismissResult() {
        autoDismissJob?.cancel()
        autoDismissJob = null
        announceJob?.cancel()
        announceJob = null
        voice.stop()
        if (_ui.value.showResult) {
            _ui.update { it.copy(showResult = false) }
            maybeAutoSpinNow()
        }
    }

    /** Кнопка «Крутить ещё» на экране результата. */
    fun spinAgain() {
        if (_ui.value.isSpinning) return
        dismissResult() // остановит текущую озвучку и таймер
        spin()
    }

    fun repeatVoice() {
        val state = _ui.value
        if (!state.showResult || state.isSpinning) return
        val move = state.result ?: return
        if (settings.voiceEnabled.value && voice.state.value != VoiceState.UNAVAILABLE) {
            voice.speak(Phrases.spoken(move))
        }
    }

    fun setVoiceEnabled(enabled: Boolean) {
        settings.setVoiceEnabled(enabled)
        if (!enabled) voice.stop()
    }

    fun setSoundsEnabled(enabled: Boolean) = settings.setSoundsEnabled(enabled)

    fun setVibrationEnabled(enabled: Boolean) = settings.setVibrationEnabled(enabled)

    /** Включение сразу запускает первую прокрутку; выключение отменяет будущие автозапуски. */
    fun setAutoSpinEnabled(enabled: Boolean) {
        if (settings.autoSpinEnabled.value == enabled) return
        settings.setAutoSpinEnabled(enabled)
        if (enabled) {
            if (_ui.value.isSpinning) {
                // Ручная прокрутка уже идёт — не мешаем ей, планируем следующую.
                scheduleAutoSpin(SystemClock.elapsedRealtime())
            } else {
                spin()
            }
        } else {
            cancelAutoSpinSchedule()
        }
    }

    fun setAutoSpinIntervalSec(seconds: Int) {
        val sanitized = GameSettings.sanitizeAutoSpinInterval(seconds)
        if (settings.autoSpinIntervalSec.value == sanitized) return
        settings.setAutoSpinIntervalSec(sanitized)
        if (!settings.autoSpinEnabled.value) return

        val state = _ui.value
        val now = SystemClock.elapsedRealtime()
        if (state.isSpinning || state.showResult) {
            // Идёт спин или заставка — пересчитываем дедлайн от старта этого цикла.
            val cycleStart = autoCycleStartElapsedMs.takeIf { it > 0L } ?: now
            scheduleAutoSpin(cycleStart)
        } else {
            // Идёт ожидание — отсчёт начинается заново от нового значения.
            scheduleAutoSpin(now)
        }
    }

    /** Приложение ушло в фон: будущие автозапуски отменяем, настройка остаётся включённой. */
    fun onAppBackgrounded() {
        if (!settings.autoSpinEnabled.value) return
        cancelAutoSpinSchedule()
    }

    /** Приложение вернулось на экран: продолжаем авторежим. */
    fun onAppForegrounded() {
        if (!settings.autoSpinEnabled.value) return
        if (autoSpinJob?.isActive == true) return
        val state = _ui.value
        val now = SystemClock.elapsedRealtime()
        when {
            state.isSpinning || state.showResult -> scheduleAutoSpin(now)
            else -> spin()
        }
    }

    override fun onCleared() {
        spinJob?.cancel()
        autoDismissJob?.cancel()
        announceJob?.cancel()
        autoSpinJob?.cancel()
        voice.release()
        soundPlayer?.release()
        soundPlayer = null
        super.onCleared()
    }

    private companion object {
        const val MIN_TURNS = 6
        const val MAX_TURNS = 8
        const val MAX_JITTER = 0.30
        const val MIN_SPIN_MS = 4_800L
        const val MAX_SPIN_MS = 5_700L
        const val VOICE_DELAY_MS = 320L

        /** Вторая озвучка примерно через 6,5 с после появления результата. */
        const val VOICE_REPEAT_GAP_MS = 6_180L

        /** Быстрый разгон, долгое плавное торможение. */
        val SpinEasing = CubicBezierEasing(0.12f, 0.72f, 0.12f, 1f)
    }
}
