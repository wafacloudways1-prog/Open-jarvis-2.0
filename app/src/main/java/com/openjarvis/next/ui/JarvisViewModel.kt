package com.openjarvis.next.ui

import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.openjarvis.next.JarvisApplication
import com.openjarvis.next.data.ApprovedAppEntity
import com.openjarvis.next.data.CustomCommandEntity
import com.openjarvis.next.data.JarvisSettings
import com.openjarvis.next.data.MemoryEntry
import com.openjarvis.next.data.RoutineEntity
import com.openjarvis.next.data.SecureStorage
import com.openjarvis.next.orb.FloatingOrbService
import com.openjarvis.next.orb.JarvisRuntimeState
import com.openjarvis.next.permissions.PermissionStatusItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InstalledAppOption(
    val packageName: String,
    val label: String
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {
    val app: JarvisApplication = application as JarvisApplication

    val settings: StateFlow<JarvisSettings> = app.settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, JarvisSettings())

    val approvedApps = app.repository.approvedApps
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val memories = app.repository.memories
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val actionLogs = app.repository.actionLogs
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val customCommands = app.repository.customCommands
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val routines = app.repository.routines
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val orbState = JarvisRuntimeState.orbState
    val orbRunning = JarvisRuntimeState.orbRunning
    val micActive = JarvisRuntimeState.micActive
    val audioLevel = JarvisRuntimeState.audioLevel
    val statusMessage = JarvisRuntimeState.statusMessage
    val lastTranscript = JarvisRuntimeState.lastTranscript
    val lastReply = JarvisRuntimeState.lastReply
    val pendingConfirmation = JarvisRuntimeState.pendingConfirmation
    val voiceMatchStatus = JarvisRuntimeState.voiceMatchStatus

    private val _permissions = MutableStateFlow<List<PermissionStatusItem>>(emptyList())
    val permissions: StateFlow<List<PermissionStatusItem>> = _permissions.asStateFlow()

    private val _ocrResult = MutableStateFlow("")
    val ocrResult: StateFlow<String> = _ocrResult.asStateFlow()

    private val _deviceInfo = MutableStateFlow("")
    val deviceInfo: StateFlow<String> = _deviceInfo.asStateFlow()

    init {
        refreshPermissions()
    }

    fun refreshPermissions() {
        _permissions.value = app.permissionManager.getAllStatuses()
    }

    fun submitTextCommand(text: String) = app.agent.submitCommand(text, source = "TEXT")

    fun startVoiceInput() = app.voiceEngine.startSingleListen()

    fun interruptSpeaking() = app.voiceEngine.stopSpeaking()

    fun emergencyStop() = app.agent.emergencyStop("Emergency Stop pressed")

    fun resumeInterrupted() = app.agent.resumeLastInterrupted()

    fun toggleFloatingOrb() {
        if (orbRunning.value) {
            FloatingOrbService.stop(app)
        } else if (app.permissionManager.hasOverlay()) {
            FloatingOrbService.start(app)
        } else {
            app.permissionManager.openSpecialSetting("overlay")
        }
    }

    fun updateSettings(transform: (JarvisSettings) -> JarvisSettings) {
        viewModelScope.launch { app.settingsStore.update(transform) }
    }

    fun saveApiKey(providerKey: String, value: String) {
        app.secureStorage.putSecret(providerKey, value.trim())
        viewModelScope.launch {
            app.repository.logEvent("SYSTEM", "Updated encrypted API key slot ($providerKey)", status = "OK")
        }
    }

    fun hasApiKey(providerKey: String): Boolean = app.secureStorage.hasSecret(providerKey)

    fun clearAllSecrets() {
        app.secureStorage.clearAll()
        viewModelScope.launch {
            app.repository.logEvent("SYSTEM", "All Keystore secrets cleared", status = "OK")
        }
    }

    fun upsertApprovedApp(entity: ApprovedAppEntity) {
        viewModelScope.launch {
            app.repository.upsertApp(entity)
            app.repository.logEvent(
                "PERMISSION",
                "${entity.displayName} updated (approved=${entity.approved})",
                targetApp = entity.displayName,
                status = if (entity.approved) "OK" else "INFO"
            )
        }
    }

    fun removeApprovedApp(entity: ApprovedAppEntity) {
        viewModelScope.launch { app.repository.deleteApp(entity) }
    }

    fun getInstalledUserApps(): List<InstalledAppOption> {
        val pm = app.packageManager
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        }
        return pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .map { ri ->
                InstalledAppOption(
                    packageName = ri.activityInfo.packageName,
                    label = ri.loadLabel(pm).toString()
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun addMemory(key: String, content: String, category: String = "PREFERENCE") {
        if (key.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            app.memoryManager.rememberFact(key, content, category)
            app.repository.logEvent("SYSTEM", "Memory saved: $key", status = "OK")
        }
    }

    fun updateMemory(entry: MemoryEntry) {
        viewModelScope.launch { app.repository.updateMemory(entry) }
    }

    fun deleteMemory(entry: MemoryEntry) {
        viewModelScope.launch { app.repository.deleteMemory(entry) }
    }

    fun clearMemories() {
        viewModelScope.launch { app.repository.clearMemories() }
    }

    fun clearHistory() {
        viewModelScope.launch { app.repository.clearConversations() }
    }

    fun clearLogs() {
        viewModelScope.launch { app.repository.clearLogs() }
    }

    fun saveCustomCommand(cmd: CustomCommandEntity) {
        viewModelScope.launch { app.repository.saveCustomCommand(cmd) }
    }

    fun deleteCustomCommand(cmd: CustomCommandEntity) {
        viewModelScope.launch { app.repository.deleteCustomCommand(cmd) }
    }

    fun saveRoutine(routine: RoutineEntity) {
        viewModelScope.launch {
            val id = app.repository.saveRoutine(routine)
            app.routineScheduler.schedule(routine.copy(id = id))
        }
    }

    fun deleteRoutine(routine: RoutineEntity) {
        viewModelScope.launch {
            app.routineScheduler.cancel(routine.id)
            app.repository.deleteRoutine(routine)
        }
    }

    fun runDeviceControl(command: String) {
        viewModelScope.launch {
            val res = when (command) {
                "flash_on" -> app.actionExecutor.controlFlashlight("on")
                "flash_off" -> app.actionExecutor.controlFlashlight("off")
                "vol_up" -> app.actionExecutor.controlVolume("up")
                "vol_down" -> app.actionExecutor.controlVolume("down")
                "vol_mute" -> app.actionExecutor.controlVolume("mute")
                "bright_up" -> app.actionExecutor.controlBrightness("up")
                "bright_down" -> app.actionExecutor.controlBrightness("down")
                "battery" -> app.actionExecutor.readBatteryInfo()
                "wifi" -> app.actionExecutor.openSystemSetting("wifi")
                "bluetooth" -> app.actionExecutor.openSystemSetting("bluetooth")
                "dnd" -> app.actionExecutor.openSystemSetting("dnd")
                "sound" -> app.actionExecutor.openSystemSetting("sound")
                else -> app.actionExecutor.openSystemSetting("settings")
            }
            _deviceInfo.value = res.summary
            app.repository.logEvent("EXECUTION", res.summary, status = if (res.success) "OK" else "ERROR")
        }
    }

    fun runOcrOnImage(uri: Uri) {
        viewModelScope.launch {
            _ocrResult.value = "Extracting text with on-device ML Kit OCR..."
            val text = app.screenAnalyzer.extractTextFromImage(uri)
            if (text.isBlank()) {
                _ocrResult.value = "No readable text detected in the selected image."
                return@launch
            }
            val summary = app.screenAnalyzer.summarizeText(text, settings.value)
            _ocrResult.value = "Extracted:\n${text.take(800)}\n\nSummary:\n$summary"
            app.repository.logEvent("EXECUTION", "OCR & summary completed (${text.length} chars)", status = "OK")
        }
    }

    fun hasGroqKey(): Boolean = hasApiKey(SecureStorage.KEY_GROQ_API)
    fun hasCustomKey(): Boolean = hasApiKey(SecureStorage.KEY_CUSTOM_LLM_API)
}
