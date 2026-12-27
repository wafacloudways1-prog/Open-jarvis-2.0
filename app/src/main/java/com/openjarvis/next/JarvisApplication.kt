package com.openjarvis.next

import android.app.Application
import com.openjarvis.next.actions.ActionExecutor
import com.openjarvis.next.agent.JarvisAgent
import com.openjarvis.next.automation.RoutineScheduler
import com.openjarvis.next.data.JarvisDatabase
import com.openjarvis.next.data.JarvisRepository
import com.openjarvis.next.data.SecureStorage
import com.openjarvis.next.data.SettingsStore
import com.openjarvis.next.llm.CloudLlmClient
import com.openjarvis.next.memory.MemoryManager
import com.openjarvis.next.permissions.PermissionManager
import com.openjarvis.next.vision.ScreenAnalyzer
import com.openjarvis.next.voice.VoiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application entry point wiring all independent modules cleanly without heavy reflection DI.
 */
class JarvisApplication : Application() {

    lateinit var database: JarvisDatabase
        private set
    lateinit var repository: JarvisRepository
        private set
    lateinit var secureStorage: SecureStorage
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var permissionManager: PermissionManager
        private set
    lateinit var memoryManager: MemoryManager
        private set
    lateinit var cloudLlmClient: CloudLlmClient
        private set
    lateinit var screenAnalyzer: ScreenAnalyzer
        private set
    lateinit var actionExecutor: ActionExecutor
        private set
    lateinit var agent: JarvisAgent
        private set
    lateinit var voiceEngine: VoiceEngine
        private set
    lateinit var routineScheduler: RoutineScheduler
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = JarvisDatabase.getInstance(this)
        repository = JarvisRepository(database)
        secureStorage = SecureStorage(this)
        settingsStore = SettingsStore(this)
        permissionManager = PermissionManager(this)
        memoryManager = MemoryManager(repository)
        cloudLlmClient = CloudLlmClient(secureStorage)
        screenAnalyzer = ScreenAnalyzer(this, cloudLlmClient)
        actionExecutor = ActionExecutor(
            context = this,
            repository = repository,
            permissionManager = permissionManager,
            settingsStore = settingsStore,
            memoryManager = memoryManager,
            cloudLlmClient = cloudLlmClient,
            screenAnalyzer = screenAnalyzer
        )
        agent = JarvisAgent(
            repository = repository,
            settingsStore = settingsStore,
            memoryManager = memoryManager,
            cloudLlmClient = cloudLlmClient,
            actionExecutor = actionExecutor
        )
        voiceEngine = VoiceEngine(
            context = this,
            settingsStore = settingsStore,
            secureStorage = secureStorage,
            repository = repository,
            onRecognizedCommand = { spoken -> agent.submitCommand(spoken, source = "VOICE") }
        )
        agent.attachVoiceEngine(voiceEngine)
        routineScheduler = RoutineScheduler(this)

        appScope.launch {
            repository.ensureDefaultAppsSeeded()
            repository.logEvent("SYSTEM", "OPEN JARVIS 2.0 initialized", status = "OK")
        }
    }

    override fun onTerminate() {
        super.onTerminate()
        voiceEngine.destroy()
    }
}
