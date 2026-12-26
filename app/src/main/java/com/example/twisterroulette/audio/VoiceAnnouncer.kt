package com.example.twisterroulette.audio

import android.content.Context
import android.media.AudioAttributes
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class VoiceState {
    /** TextToSpeech ещё инициализируется. */
    INITIALIZING,

    /** Русский голос найден и установлен. */
    READY,

    /** Русского голоса нет, используется системный язык по умолчанию. */
    READY_FALLBACK,

    /** TTS-движок недоступен — приложение работает без голоса. */
    UNAVAILABLE,
}

/** Интерфейс озвучки, чтобы ViewModel можно было тестировать с подменным голосом. */
interface Announcer {
    val state: StateFlow<VoiceState>
    fun speak(text: String)
    fun stop()
    fun release()
}

/**
 * Локальная озвучка результата через системный Android TextToSpeech (без сети).
 * Если TTS ещё не готов, последняя фраза запоминается и произносится после init.
 */
class VoiceAnnouncer(context: Context) : Announcer {

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(VoiceState.INITIALIZING)
    override val state: StateFlow<VoiceState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var pendingText: String? = null
    private var released = false

    init {
        try {
            tts = TextToSpeech(appContext) { status -> onInit(status) }
        } catch (_: Exception) {
            _state.value = VoiceState.UNAVAILABLE
        }
    }

    private fun onInit(status: Int) {
        if (released) return
        val engine = tts
        if (status != TextToSpeech.SUCCESS || engine == null) {
            _state.value = VoiceState.UNAVAILABLE
            pendingText = null
            return
        }

        val langOk = try {
            val ruRuAvailable = engine.setLanguage(Locale.forLanguageTag("ru-RU")) >=
                TextToSpeech.LANG_AVAILABLE
            val ruAvailable = !ruRuAvailable && engine.setLanguage(Locale.forLanguageTag("ru")) >=
                TextToSpeech.LANG_AVAILABLE
            if (ruRuAvailable || ruAvailable) {
                _state.value = VoiceState.READY
                true
            } else {
                // Без русского голоса читать русский текст английским движком нет смысла,
                // поэтому fallback допускаем только для системной русской локали.
                val fallback = Locale.getDefault()
                if (fallback.language == "ru" &&
                    engine.setLanguage(fallback) >= TextToSpeech.LANG_AVAILABLE
                ) {
                    _state.value = VoiceState.READY_FALLBACK
                    true
                } else {
                    _state.value = VoiceState.UNAVAILABLE
                    false
                }
            }
        } catch (_: Exception) {
            _state.value = VoiceState.UNAVAILABLE
            false
        }

        if (langOk) {
            try {
                engine.setSpeechRate(0.95f)
                engine.setPitch(1.0f)
                engine.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
            } catch (_: Exception) {
            }
            pendingText?.let { text ->
                pendingText = null
                speakNow(text)
            }
        } else {
            pendingText = null
        }
    }

    /** Произнести фразу, перебив текущую. */
    override fun speak(text: String) {
        if (released) return
        when (_state.value) {
            VoiceState.INITIALIZING -> pendingText = text
            VoiceState.UNAVAILABLE -> Unit
            VoiceState.READY, VoiceState.READY_FALLBACK -> speakNow(text)
        }
    }

    private fun speakNow(text: String) {
        val engine = tts ?: return
        try {
            engine.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "twister-${SystemClock.uptimeMillis()}"
            )
        } catch (_: Exception) {
            // озвучка — не критичная часть игры
        }
    }

    /** Остановить текущую речь (например, при досрочном закрытии результата). */
    override fun stop() {
        pendingText = null
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    override fun release() {
        released = true
        pendingText = null
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
