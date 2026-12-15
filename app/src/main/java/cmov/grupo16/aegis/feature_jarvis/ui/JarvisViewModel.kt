package cmov.grupo16.aegis.feature_jarvis.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cmov.grupo16.aegis.core.network.NetworkResult
import cmov.grupo16.aegis.di.AppContainer
import cmov.grupo16.aegis.feature_jarvis.data.speech.VoiceInputManager
import cmov.grupo16.aegis.feature_jarvis.data.speech.VoiceOutputManager
import cmov.grupo16.aegis.feature_jarvis.domain.model.JarvisCommand
import cmov.grupo16.aegis.feature_jarvis.domain.repository.JarvisRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class JarvisPhase {
    IDLE,
    LISTENING,
    PROCESSING,
    SPEAKING,
    ERROR
}

data class JarvisUiState(
    val phase: JarvisPhase = JarvisPhase.IDLE,
    val spokenText: String = "",
    val aegisReply: String = "",
    val errorMessage: String? = null,
    val voiceLevel: Float = 0f,
    val isVoiceEnabled: Boolean = true
)

class JarvisViewModel(
    private val jarvisRepository: JarvisRepository,
    private val voiceInput: VoiceInputManager,
    private val voiceOutput: VoiceOutputManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(JarvisUiState())
    val uiState: StateFlow<JarvisUiState> = _uiState.asStateFlow()

    // Eventos únicos de ação (evita repetir navegação/reportes ao rodar o ecrã)
    private val _commands = MutableSharedFlow<JarvisCommand>(extraBufferCapacity = 1)
    val commands: SharedFlow<JarvisCommand> = _commands.asSharedFlow()

    private var autoDismissJob: Job? = null

    fun startListening(appContextSummary: String) {
        autoDismissJob?.cancel()
        // Nunca ouvir enquanto a A.E.G.I.S. ainda está a falar
        voiceOutput.stop()

        _uiState.update {
            it.copy(
                phase = JarvisPhase.LISTENING,
                spokenText = "",
                aegisReply = "",
                errorMessage = null,
                voiceLevel = 0f
            )
        }

        voiceInput.startListening(
            onListeningStarted = {
                _uiState.update { it.copy(phase = JarvisPhase.LISTENING) }
            },
            onRmsChanged = { rmsDb ->
                val normalized = ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)
                _uiState.update { it.copy(voiceLevel = normalized) }
            },
            onPartialResult = { partial ->
                _uiState.update { it.copy(spokenText = partial) }
            },
            onFinalResult = { finalText ->
                processTranscribedText(finalText, appContextSummary)
            },
            onError = { errorMsg ->
                _uiState.update {
                    it.copy(
                        phase = JarvisPhase.ERROR,
                        errorMessage = errorMsg,
                        voiceLevel = 0f
                    )
                }
                scheduleAutoDismiss(3_500L)
            }
        )
    }

    fun stopListening() {
        voiceInput.stopListening()
    }

    fun dismissHud() {
        autoDismissJob?.cancel()
        voiceInput.cancel()
        voiceOutput.stop()
        _uiState.update {
            it.copy(
                phase = JarvisPhase.IDLE,
                spokenText = "",
                aegisReply = "",
                errorMessage = null,
                voiceLevel = 0f
            )
        }
    }

    fun setVoiceEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isVoiceEnabled = enabled) }
        voiceOutput.setMuted(!enabled)
    }

    /**
     * Voz proativa pelo ecossistema (Scanner, Acelerómetro, Proximidade).
     * Só fala se o utilizador não estiver no meio de um comando de voz e se o TTS estiver ativo.
     */
    fun announceProactively(message: String) {
        if (!_uiState.value.isVoiceEnabled) return
        if (_uiState.value.phase != JarvisPhase.IDLE) return
        voiceOutput.speak(message)
    }

    private fun processTranscribedText(userText: String, appContextSummary: String) {
        _uiState.update {
            it.copy(
                phase = JarvisPhase.PROCESSING,
                spokenText = userText,
                voiceLevel = 0f
            )
        }

        viewModelScope.launch {
            when (val result = jarvisRepository.processVoiceCommand(userText, appContextSummary)) {
                is NetworkResult.Success -> {
                    val command = result.data
                    _uiState.update {
                        it.copy(
                            phase = JarvisPhase.SPEAKING,
                            aegisReply = command.reply,
                            errorMessage = null
                        )
                    }

                    // Dispara a ação no ecossistema (AegisNavGraph)
                    _commands.tryEmit(command)

                    // Fala a resposta em áudio (se não estiver em mudo) e fecha o HUD depois
                    if (_uiState.value.isVoiceEnabled) {
                        voiceOutput.speak(command.reply) {
                            scheduleAutoDismiss(1_800L)
                        }
                    } else {
                        // Em modo silencioso, deixa a legenda visível 4.5s para o utilizador ler
                        scheduleAutoDismiss(4_500L)
                    }
                }

                is NetworkResult.Error -> {
                    _uiState.update {
                        it.copy(
                            phase = JarvisPhase.ERROR,
                            errorMessage = result.message
                        )
                    }
                    scheduleAutoDismiss(4_000L)
                }

                is NetworkResult.Loading -> Unit
            }
        }
    }

    private fun scheduleAutoDismiss(delayMs: Long) {
        autoDismissJob?.cancel()
        autoDismissJob = viewModelScope.launch {
            delay(delayMs)
            _uiState.update {
                it.copy(
                    phase = JarvisPhase.IDLE,
                    spokenText = "",
                    aegisReply = "",
                    errorMessage = null,
                    voiceLevel = 0f
                )
            }
        }
    }

    override fun onCleared() {
        voiceInput.destroy()
        voiceOutput.shutdown()
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                JarvisViewModel(
                    jarvisRepository = AppContainer.jarvisRepository,
                    voiceInput = VoiceInputManager(app.applicationContext),
                    voiceOutput = VoiceOutputManager(app.applicationContext)
                )
            }
        }
    }
}