package com.openjarvis.next.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.openjarvis.next.data.JarvisRepository
import com.openjarvis.next.data.JarvisSettings
import com.openjarvis.next.data.SecureStorage
import com.openjarvis.next.data.SettingsStore
import com.openjarvis.next.orb.JarvisRuntimeState
import com.openjarvis.next.orb.OrbState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

/**
 * Voice system providing:
 * - Tap-to-talk SpeechRecognizer (English, Hindi, Hinglish, and selectable locales)
 * - Optional foreground wake-phrase mode ("Hey Jarvis") when user explicitly enables it
 * - Natural male-preferred TextToSpeech with adjustable speech rate & volume
 * - Instant interrupt while speaking
 * - Lightweight convenience voice-match energy/duration profile (NOT biometric authentication!)
 */
class VoiceEngine(
    private val context: Context,
    private val settingsStore: SettingsStore,
    private val secureStorage: SecureStorage,
    private val repository: JarvisRepository,
    private val onRecognizedCommand: (String) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var wakeModeLoopActive = false
    private var awaitingCommandAfterWake = false
    private var currentRmsSamples = mutableListOf<Float>()
    private var lastSettings = JarvisSettings()

    init {
        scope.launch {
            settingsStore.settingsFlow.collect { s ->
                lastSettings = s
                applyTtsSettings(s)
                if (s.wakeWordModeEnabled && !s.micPaused && !wakeModeLoopActive) {
                    startWakePhraseLoop()
                } else if ((!s.wakeWordModeEnabled || s.micPaused) && wakeModeLoopActive) {
                    stopWakePhraseLoop()
                }
            }
        }
        initTts()
        refreshVoiceMatchStatus()
    }

    private fun initTts() {
        tts = TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        handler.post {
                            JarvisRuntimeState.setOrbState(OrbState.SPEAKING, "Speaking...")
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        handler.post {
                            if (JarvisRuntimeState.orbState.value == OrbState.SPEAKING) {
                                JarvisRuntimeState.setOrbState(
                                    if (lastSettings.micPaused) OrbState.PAUSED else OrbState.IDLE,
                                    if (lastSettings.micPaused) "Mic Paused" else "Ready"
                                )
                            }
                            if (wakeModeLoopActive && !lastSettings.micPaused) {
                                if (awaitingCommandAfterWake) {
                                    awaitingCommandAfterWake = false
                                    beginListening(isWakeCheck = false)
                                } else {
                                    scheduleWakeRestart(350L)
                                }
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        onDone(utteranceId)
                    }
                })
                applyTtsSettings(lastSettings)
            }
        }
    }

    private fun applyTtsSettings(s: JarvisSettings) {
        val engine = tts ?: return
        if (!ttsReady) return
        val locale = Locale.forLanguageTag(s.speechLocale.ifBlank { "en-IN" })
        engine.language = locale
        engine.setSpeechRate(s.ttsRate.coerceIn(0.6f, 1.8f))
        engine.setPitch(if (s.preferMaleVoice) 0.92f else 1.04f)
        if (s.preferMaleVoice) {
            pickPreferredMaleVoice(engine, locale)?.let { engine.voice = it }
        }
    }

    private fun pickPreferredMaleVoice(engine: TextToSpeech, targetLocale: Locale): Voice? {
        val voices = engine.voices ?: return null
        val localeMatches = voices.filter {
            it.locale.language.equals(targetLocale.language, ignoreCase = true)
        }
        val maleHint = localeMatches.firstOrNull { v ->
            val name = v.name.lowercase(Locale.ROOT)
            name.contains("male") || name.contains("en-in-x-end") ||
                name.contains("en-us-x-iol") || name.contains("iom") ||
                name.contains("sfg") || name.contains("hi-in-x-hie") || name.contains("hid")
        }
        return maleHint ?: localeMatches.firstOrNull()
    }

    fun speak(text: String, interrupt: Boolean = true) {
        if (text.isBlank()) return
        JarvisRuntimeState.setLastReply(text)
        if (!lastSettings.autoSpeakReplies || !ttsReady) {
            if (awaitingCommandAfterWake && wakeModeLoopActive && !lastSettings.micPaused) {
                awaitingCommandAfterWake = false
                handler.postDelayed({ beginListening(isWakeCheck = false) }, 250L)
            }
            return
        }
        if (interrupt) stopListening()
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, lastSettings.ttsVolume.coerceIn(0.1f, 1.0f))
        }
        tts?.speak(
            text,
            if (interrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
            params,
            "jarvis_${System.currentTimeMillis()}"
        )
    }

    fun stopSpeaking() {
        tts?.stop()
        if (JarvisRuntimeState.orbState.value == OrbState.SPEAKING) {
            JarvisRuntimeState.setOrbState(OrbState.IDLE, "Interrupted")
        }
    }

    fun startSingleListen() {
        handler.post {
            stopSpeaking()
            if (lastSettings.micPaused) {
                JarvisRuntimeState.setOrbState(OrbState.PAUSED, "Mic is paused")
                return@post
            }
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                JarvisRuntimeState.setOrbState(OrbState.ERROR, "Speech recognition unavailable")
                scope.launch {
                    repository.logEvent("VOICE", "SpeechRecognizer not available on this device", status = "ERROR")
                }
                return@post
            }
            beginListening(isWakeCheck = false)
        }
    }

    fun startWakePhraseLoop() {
        wakeModeLoopActive = true
        scope.launch {
            repository.logEvent(
                "VOICE",
                "Foreground wake-phrase mode enabled ('${lastSettings.wakePhrase}'). Android restricts silent background mic access.",
                status = "INFO"
            )
        }
        scheduleWakeRestart(400L)
    }

    fun stopWakePhraseLoop() {
        wakeModeLoopActive = false
        handler.removeCallbacksAndMessages(null)
        stopListening()
    }

    private fun scheduleWakeRestart(delayMs: Long) {
        if (!wakeModeLoopActive || lastSettings.micPaused) return
        handler.postDelayed({
            if (!wakeModeLoopActive || lastSettings.micPaused) return@postDelayed
            val state = JarvisRuntimeState.orbState.value
            if (state == OrbState.SPEAKING || state == OrbState.THINKING || state == OrbState.EXECUTING) {
                scheduleWakeRestart(700L)
            } else {
                beginListening(isWakeCheck = true)
            }
        }, delayMs)
    }

    private fun beginListening(isWakeCheck: Boolean) {
        runCatching {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        currentRmsSamples.clear()
                        JarvisRuntimeState.setMicActive(true)
                        JarvisRuntimeState.setOrbState(
                            OrbState.LISTENING,
                            if (isWakeCheck) "Waiting for '${lastSettings.wakePhrase}'..." else "Listening..."
                        )
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        JarvisRuntimeState.setAudioLevel(normalized)
                        if (currentRmsSamples.size < 120) currentRmsSamples.add(normalized)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        JarvisRuntimeState.setMicActive(false)
                    }

                    override fun onError(error: Int) {
                        JarvisRuntimeState.setMicActive(false)
                        if (wakeModeLoopActive && !lastSettings.micPaused &&
                            error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            scheduleWakeRestart(if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 900L else 650L)
                            return
                        }
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that"
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected"
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed"
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error in speech recognizer"
                            else -> "Speech error ($error)"
                        }
                        JarvisRuntimeState.setOrbState(OrbState.IDLE, msg)
                    }

                    override fun onResults(results: Bundle?) {
                        JarvisRuntimeState.setMicActive(false)
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty().trim()
                        if (text.isBlank()) {
                            if (wakeModeLoopActive && !lastSettings.micPaused) scheduleWakeRestart(500L)
                            else JarvisRuntimeState.setOrbState(OrbState.IDLE, "Ready")
                            return
                        }

                        // Convenience voice-match check (never a security gate!)
                        if (lastSettings.voiceMatchEnabled) {
                            val matchResult = compareVoiceProfile(currentRmsSamples)
                            JarvisRuntimeState.setVoiceMatchStatus(matchResult)
                        }

                        if (isWakeCheck) {
                            val lower = text.lowercase(Locale.ROOT)
                            val wakePhrases = listOf(
                                lastSettings.wakePhrase, "hey jarvis", "open jarvis", "ok jarvis", "jarvis"
                            ).map { it.trim().lowercase(Locale.ROOT) }
                                .filter { it.isNotBlank() }
                                .distinct()
                                .sortedByDescending { it.length }
                            val matchedPhrase = wakePhrases.firstOrNull { lower.contains(it) }
                            if (matchedPhrase != null) {
                                val remainder = lower.substringAfter(matchedPhrase).trim()
                                if (remainder.isNotBlank()) {
                                    JarvisRuntimeState.setLastTranscript(text)
                                    onRecognizedCommand(remainder)
                                } else {
                                    awaitingCommandAfterWake = true
                                    speak("Yes, I am listening.")
                                }
                            } else {
                                scheduleWakeRestart(350L)
                            }
                        } else {
                            JarvisRuntimeState.setLastTranscript(text)
                            onRecognizedCommand(text)
                            if (wakeModeLoopActive && !lastSettings.micPaused) scheduleWakeRestart(900L)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty()
                        if (partial.isNotBlank() && !isWakeCheck) {
                            JarvisRuntimeState.setLastTranscript(partial)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lastSettings.speechLocale.ifBlank { "en-IN" })
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
            }
            speechRecognizer?.startListening(intent)
        }.onFailure { e ->
            JarvisRuntimeState.setMicActive(false)
            JarvisRuntimeState.setOrbState(OrbState.ERROR, "Mic failed: ${e.message}")
            if (wakeModeLoopActive && !lastSettings.micPaused) scheduleWakeRestart(1500L)
        }
    }

    fun stopListening() {
        handler.post {
            runCatching { speechRecognizer?.cancel() }
            JarvisRuntimeState.setMicActive(false)
        }
    }

    /**
     * Convenience voice personalization enrollment based on simple local energy variance profile.
     * Explicitly NOT biometric security — sensitive actions always require user confirmation.
     */
    fun enrollCurrentSampleAsOwner(): String {
        if (currentRmsSamples.size < 5) {
            return "Speak a short sentence first so a sample can be captured."
        }
        val avg = currentRmsSamples.average()
        val peak = currentRmsSamples.maxOrNull() ?: 0f
        val profile = "${"%.3f".format(avg)},${"%.3f".format(peak)}"
        secureStorage.putSecret(SecureStorage.KEY_VOICE_FINGERPRINT, profile)
        val status = "Enrolled (convenience profile)"
        JarvisRuntimeState.setVoiceMatchStatus(status)
        return status
    }

    fun clearVoiceProfile() {
        secureStorage.putSecret(SecureStorage.KEY_VOICE_FINGERPRINT, "")
        JarvisRuntimeState.setVoiceMatchStatus("Not enrolled")
    }

    private fun refreshVoiceMatchStatus() {
        val status = if (secureStorage.hasSecret(SecureStorage.KEY_VOICE_FINGERPRINT)) {
            "Enrolled (convenience only)"
        } else {
            "Not enrolled"
        }
        JarvisRuntimeState.setVoiceMatchStatus(status)
    }

    private fun compareVoiceProfile(samples: List<Float>): String {
        val saved = secureStorage.getSecret(SecureStorage.KEY_VOICE_FINGERPRINT)
        if (saved.isBlank() || samples.size < 5) return "No profile match check"
        val parts = saved.split(",")
        if (parts.size != 2) return "Profile invalid"
        val savedAvg = parts[0].toDoubleOrNull() ?: return "Profile invalid"
        val currentAvg = samples.average()
        val diff = abs(savedAvg - currentAvg)
        return if (diff < 0.25) "Familiar cadence (not auth)" else "Unfamiliar cadence"
    }

    fun destroy() {
        wakeModeLoopActive = false
        handler.removeCallbacksAndMessages(null)
        runCatching { speechRecognizer?.destroy() }
        runCatching { tts?.shutdown() }
    }
}
