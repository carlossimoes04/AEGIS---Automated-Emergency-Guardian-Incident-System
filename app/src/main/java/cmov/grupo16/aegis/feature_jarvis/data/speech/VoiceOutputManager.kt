package cmov.grupo16.aegis.feature_jarvis.data.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/**
 * Wrapper around Android's native TextToSpeech engine for A.E.G.I.S. voice responses.
 */
class VoiceOutputManager(
    context: Context
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isReady = false
    private var isMuted = false
    private var pendingText: String? = null
    private var onSpeechFinishedCallback: (() -> Unit)? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return

        val engine = tts ?: return
        val preferredLocale = Locale.US // ou Locale.getDefault() se preferires PT
        val langResult = engine.setLanguage(preferredLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
            langResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            engine.setLanguage(Locale.getDefault())
        }

        // Ligeiro ajuste tático de ritmo e tom
        engine.setSpeechRate(1.05f)
        engine.setPitch(0.95f)

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                onSpeechFinishedCallback?.invoke()
                onSpeechFinishedCallback = null
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
                onSpeechFinishedCallback?.invoke()
                onSpeechFinishedCallback = null
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _isSpeaking.value = false
                onSpeechFinishedCallback?.invoke()
                onSpeechFinishedCallback = null
            }
        })

        isReady = true

        // Se alguém pediu para falar antes da inicialização terminar, fala agora
        pendingText?.let { text ->
            pendingText = null
            speak(text)
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        if (muted) stop()
    }

    fun speak(text: String, onDone: (() -> Unit)? = null) {
        if (text.isBlank()) {
            onDone?.invoke()
            return
        }
        if (isMuted) {
            onDone?.invoke()
            return
        }
        if (!isReady) {
            pendingText = text
            onSpeechFinishedCallback = onDone
            return
        }

        onSpeechFinishedCallback = onDone
        val utteranceId = UUID.randomUUID().toString()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stop() {
        pendingText = null
        onSpeechFinishedCallback = null
        tts?.stop()
        _isSpeaking.value = false
    }

    fun shutdown() {
        stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }
}