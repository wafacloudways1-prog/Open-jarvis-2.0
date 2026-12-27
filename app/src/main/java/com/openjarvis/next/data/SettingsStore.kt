package com.openjarvis.next.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "jarvis_settings")

data class JarvisSettings(
    // Orb
    val orbSizeDp: Float = 66f,
    val orbOpacity: Float = 0.94f,
    val orbGlowIntensity: Float = 1.0f,
    val orbSnapToEdge: Boolean = true,
    val orbPosX: Int = 40,
    val orbPosY: Int = 420,
    val orbAutoStartOnOpen: Boolean = false,
    // Voice
    val wakePhrase: String = "hey jarvis",
    val wakeWordModeEnabled: Boolean = false,
    val speechLocale: String = "en-IN",
    val ttsRate: Float = 1.0f,
    val ttsVolume: Float = 0.95f,
    val preferMaleVoice: Boolean = true,
    val autoSpeakReplies: Boolean = true,
    val micPaused: Boolean = false,
    val voiceMatchEnabled: Boolean = false,
    // AI Provider
    val aiProvider: String = "GROQ", // GROQ, CUSTOM, OFFLINE
    val groqModel: String = "llama-3.1-8b-instant",
    val customBaseUrl: String = "https://openrouter.ai/api/v1",
    val customModel: String = "meta-llama/llama-3.1-8b-instruct:free",
    val offlineFallbackEnabled: Boolean = true,
    // Safety & Privacy
    val autoRunSafeActions: Boolean = true,
    val sendMinimalMemoryToCloud: Boolean = true,
    val allowScreenTextCapture: Boolean = true,
    val preferredLanguageLabel: String = "English"
)

class SettingsStore(private val context: Context) {
    val settingsFlow: Flow<JarvisSettings> = context.dataStore.data.map { p ->
        JarvisSettings(
            orbSizeDp = p[ORB_SIZE_DP] ?: 66f,
            orbOpacity = p[ORB_OPACITY] ?: 0.94f,
            orbGlowIntensity = p[ORB_GLOW] ?: 1.0f,
            orbSnapToEdge = p[ORB_SNAP] ?: true,
            orbPosX = p[ORB_POS_X] ?: 40,
            orbPosY = p[ORB_POS_Y] ?: 420,
            orbAutoStartOnOpen = p[ORB_AUTO_START] ?: false,
            wakePhrase = p[WAKE_PHRASE] ?: "hey jarvis",
            wakeWordModeEnabled = p[WAKE_WORD_ENABLED] ?: false,
            speechLocale = p[SPEECH_LOCALE] ?: "en-IN",
            ttsRate = p[TTS_RATE] ?: 1.0f,
            ttsVolume = p[TTS_VOLUME] ?: 0.95f,
            preferMaleVoice = p[PREFER_MALE] ?: true,
            autoSpeakReplies = p[AUTO_SPEAK] ?: true,
            micPaused = p[MIC_PAUSED] ?: false,
            voiceMatchEnabled = p[VOICE_MATCH_ENABLED] ?: false,
            aiProvider = p[AI_PROVIDER] ?: "GROQ",
            groqModel = p[GROQ_MODEL]?.takeIf { it.isNotBlank() && it != "llama-3.3-70b-versatile" } ?: "llama-3.1-8b-instant",
            customBaseUrl = p[CUSTOM_BASE_URL] ?: "https://openrouter.ai/api/v1",
            customModel = p[CUSTOM_MODEL] ?: "meta-llama/llama-3.1-8b-instruct:free",
            offlineFallbackEnabled = p[OFFLINE_FALLBACK] ?: true,
            autoRunSafeActions = p[AUTO_RUN_SAFE] ?: true,
            sendMinimalMemoryToCloud = p[MINIMAL_MEMORY] ?: true,
            allowScreenTextCapture = p[ALLOW_SCREEN_TEXT] ?: true,
            preferredLanguageLabel = p[PREFERRED_LANG] ?: "English"
        )
    }

    suspend fun update(transform: (JarvisSettings) -> JarvisSettings) {
        context.dataStore.edit { p ->
            val current = JarvisSettings(
                orbSizeDp = p[ORB_SIZE_DP] ?: 66f,
                orbOpacity = p[ORB_OPACITY] ?: 0.94f,
                orbGlowIntensity = p[ORB_GLOW] ?: 1.0f,
                orbSnapToEdge = p[ORB_SNAP] ?: true,
                orbPosX = p[ORB_POS_X] ?: 40,
                orbPosY = p[ORB_POS_Y] ?: 420,
                orbAutoStartOnOpen = p[ORB_AUTO_START] ?: false,
                wakePhrase = p[WAKE_PHRASE] ?: "hey jarvis",
                wakeWordModeEnabled = p[WAKE_WORD_ENABLED] ?: false,
                speechLocale = p[SPEECH_LOCALE] ?: "en-IN",
                ttsRate = p[TTS_RATE] ?: 1.0f,
                ttsVolume = p[TTS_VOLUME] ?: 0.95f,
                preferMaleVoice = p[PREFER_MALE] ?: true,
                autoSpeakReplies = p[AUTO_SPEAK] ?: true,
                micPaused = p[MIC_PAUSED] ?: false,
                voiceMatchEnabled = p[VOICE_MATCH_ENABLED] ?: false,
                aiProvider = p[AI_PROVIDER] ?: "GROQ",
                groqModel = p[GROQ_MODEL]?.takeIf { it.isNotBlank() && it != "llama-3.3-70b-versatile" } ?: "llama-3.1-8b-instant",
                customBaseUrl = p[CUSTOM_BASE_URL] ?: "https://openrouter.ai/api/v1",
                customModel = p[CUSTOM_MODEL] ?: "meta-llama/llama-3.1-8b-instruct:free",
                offlineFallbackEnabled = p[OFFLINE_FALLBACK] ?: true,
                autoRunSafeActions = p[AUTO_RUN_SAFE] ?: true,
                sendMinimalMemoryToCloud = p[MINIMAL_MEMORY] ?: true,
                allowScreenTextCapture = p[ALLOW_SCREEN_TEXT] ?: true,
                preferredLanguageLabel = p[PREFERRED_LANG] ?: "English"
            )
            val next = transform(current)
            p[ORB_SIZE_DP] = next.orbSizeDp
            p[ORB_OPACITY] = next.orbOpacity
            p[ORB_GLOW] = next.orbGlowIntensity
            p[ORB_SNAP] = next.orbSnapToEdge
            p[ORB_POS_X] = next.orbPosX
            p[ORB_POS_Y] = next.orbPosY
            p[ORB_AUTO_START] = next.orbAutoStartOnOpen
            p[WAKE_PHRASE] = next.wakePhrase
            p[WAKE_WORD_ENABLED] = next.wakeWordModeEnabled
            p[SPEECH_LOCALE] = next.speechLocale
            p[TTS_RATE] = next.ttsRate
            p[TTS_VOLUME] = next.ttsVolume
            p[PREFER_MALE] = next.preferMaleVoice
            p[AUTO_SPEAK] = next.autoSpeakReplies
            p[MIC_PAUSED] = next.micPaused
            p[VOICE_MATCH_ENABLED] = next.voiceMatchEnabled
            p[AI_PROVIDER] = next.aiProvider
            p[GROQ_MODEL] = next.groqModel
            p[CUSTOM_BASE_URL] = next.customBaseUrl
            p[CUSTOM_MODEL] = next.customModel
            p[OFFLINE_FALLBACK] = next.offlineFallbackEnabled
            p[AUTO_RUN_SAFE] = next.autoRunSafeActions
            p[MINIMAL_MEMORY] = next.sendMinimalMemoryToCloud
            p[ALLOW_SCREEN_TEXT] = next.allowScreenTextCapture
            p[PREFERRED_LANG] = next.preferredLanguageLabel
        }
    }

    suspend fun saveOrbPosition(x: Int, y: Int) {
        context.dataStore.edit { p ->
            p[ORB_POS_X] = x
            p[ORB_POS_Y] = y
        }
    }

    companion object {
        private val ORB_SIZE_DP = floatPreferencesKey("orb_size_dp")
        private val ORB_OPACITY = floatPreferencesKey("orb_opacity")
        private val ORB_GLOW = floatPreferencesKey("orb_glow")
        private val ORB_SNAP = booleanPreferencesKey("orb_snap")
        private val ORB_POS_X = intPreferencesKey("orb_pos_x")
        private val ORB_POS_Y = intPreferencesKey("orb_pos_y")
        private val ORB_AUTO_START = booleanPreferencesKey("orb_auto_start")
        private val WAKE_PHRASE = stringPreferencesKey("wake_phrase")
        private val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        private val SPEECH_LOCALE = stringPreferencesKey("speech_locale")
        private val TTS_RATE = floatPreferencesKey("tts_rate")
        private val TTS_VOLUME = floatPreferencesKey("tts_volume")
        private val PREFER_MALE = booleanPreferencesKey("prefer_male")
        private val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        private val MIC_PAUSED = booleanPreferencesKey("mic_paused")
        private val VOICE_MATCH_ENABLED = booleanPreferencesKey("voice_match_enabled")
        private val AI_PROVIDER = stringPreferencesKey("ai_provider")
        private val GROQ_MODEL = stringPreferencesKey("groq_model")
        private val CUSTOM_BASE_URL = stringPreferencesKey("custom_base_url")
        private val CUSTOM_MODEL = stringPreferencesKey("custom_model")
        private val OFFLINE_FALLBACK = booleanPreferencesKey("offline_fallback")
        private val AUTO_RUN_SAFE = booleanPreferencesKey("auto_run_safe")
        private val MINIMAL_MEMORY = booleanPreferencesKey("minimal_memory")
        private val ALLOW_SCREEN_TEXT = booleanPreferencesKey("allow_screen_text")
        private val PREFERRED_LANG = stringPreferencesKey("preferred_lang")
    }
}
