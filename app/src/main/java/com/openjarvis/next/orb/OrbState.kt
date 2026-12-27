package com.openjarvis.next.orb

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OrbState(val label: String) {
    IDLE("Ready"),
    LISTENING("Listening"),
    THINKING("Thinking"),
    SPEAKING("Speaking"),
    EXECUTING("Executing"),
    ERROR("Error"),
    PAUSED("Mic Paused")
}

data class PendingConfirmation(
    val id: String,
    val title: String,
    val appName: String,
    val recipient: String = "",
    val destination: String = "",
    val messageBody: String = "",
    val exactActionDescription: String,
    val riskLevel: String = "HIGH",
    val choices: List<ChoiceOption> = emptyList(),
    val onConfirm: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onChoiceSelected: (ChoiceOption) -> Unit = {}
)

data class ChoiceOption(
    val id: String,
    val label: String,
    val detail: String
)

/**
 * Shared live runtime state across FloatingOrbService, VoiceEngine, JarvisAgent, and Compose UI.
 */
object JarvisRuntimeState {
    private val _orbState = MutableStateFlow(OrbState.IDLE)
    val orbState: StateFlow<OrbState> = _orbState.asStateFlow()

    private val _orbRunning = MutableStateFlow(false)
    val orbRunning: StateFlow<Boolean> = _orbRunning.asStateFlow()

    private val _micActive = MutableStateFlow(false)
    val micActive: StateFlow<Boolean> = _micActive.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _statusMessage = MutableStateFlow("Standing by")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _lastTranscript = MutableStateFlow("")
    val lastTranscript: StateFlow<String> = _lastTranscript.asStateFlow()

    private val _lastReply = MutableStateFlow("")
    val lastReply: StateFlow<String> = _lastReply.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _voiceMatchStatus = MutableStateFlow("Not enrolled")
    val voiceMatchStatus: StateFlow<String> = _voiceMatchStatus.asStateFlow()

    fun setOrbState(state: OrbState, status: String = state.label) {
        _orbState.value = state
        _statusMessage.value = status
    }

    fun setOrbRunning(running: Boolean) {
        _orbRunning.value = running
    }

    fun setMicActive(active: Boolean) {
        _micActive.value = active
        if (!active) _audioLevel.value = 0f
    }

    fun setAudioLevel(level: Float) {
        _audioLevel.value = level.coerceIn(0f, 1f)
    }

    fun setLastTranscript(text: String) {
        _lastTranscript.value = text
    }

    fun setLastReply(text: String) {
        _lastReply.value = text
    }

    fun setPendingConfirmation(confirmation: PendingConfirmation?) {
        _pendingConfirmation.value = confirmation
    }

    fun setVoiceMatchStatus(status: String) {
        _voiceMatchStatus.value = status
    }
}
