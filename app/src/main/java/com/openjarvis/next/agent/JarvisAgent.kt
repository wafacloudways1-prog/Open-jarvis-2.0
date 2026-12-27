package com.openjarvis.next.agent

import com.openjarvis.next.actions.ActionExecutor
import com.openjarvis.next.data.JarvisRepository
import com.openjarvis.next.data.SettingsStore
import com.openjarvis.next.llm.CloudLlmClient
import com.openjarvis.next.llm.LocalOfflineNlu
import com.openjarvis.next.memory.MemoryManager
import com.openjarvis.next.orb.JarvisRuntimeState
import com.openjarvis.next.orb.OrbState
import com.openjarvis.next.voice.VoiceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/**
 * Central AI planning & orchestration engine.
 * - Routes commands through custom shortcuts -> fast local offline NLU -> cloud LLM (Groq/Custom).
 * - Never executes arbitrary code; validates every ActionPlan step.
 * - Records every real step to Room ActionLog with exact timestamps.
 * - Supports emergency stop & interrupted-task recovery.
 */
class JarvisAgent(
    private val repository: JarvisRepository,
    private val settingsStore: SettingsStore,
    private val memoryManager: MemoryManager,
    private val cloudLlmClient: CloudLlmClient,
    private val actionExecutor: ActionExecutor
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeJob: Job? = null
    private var voiceEngine: VoiceEngine? = null
    private var lastInterruptedCommand: String? = null

    fun attachVoiceEngine(engine: VoiceEngine) {
        this.voiceEngine = engine
    }

    fun submitCommand(rawCommand: String, source: String = "VOICE") {
        val command = rawCommand.trim()
        if (command.isBlank()) return

        activeJob?.cancel()
        activeJob = scope.launch {
            try {
                JarvisRuntimeState.setLastTranscript(command)
                JarvisRuntimeState.setOrbState(OrbState.THINKING, "Thinking...")
                repository.logEvent(
                    stage = source,
                    message = "Command received: \"$command\"",
                    commandText = command,
                    status = "INFO"
                )
                repository.addConversation("user", command)

                val settings = settingsStore.settingsFlow.first()

                // 1. Check user-defined custom voice command shortcuts first
                val customMatch = repository.getEnabledCustomCommands().firstOrNull { cmd ->
                    command.lowercase().contains(cmd.triggerPhrase.lowercase())
                }
                if (customMatch != null) {
                    repository.incrementCommandUsage(customMatch.id)
                    val customAction = PlannedAction(
                        type = customMatch.actionType,
                        target = customMatch.actionPayload,
                        query = customMatch.actionPayload,
                        message = customMatch.actionPayload,
                        value = customMatch.actionPayload,
                        description = "Custom shortcut: ${customMatch.triggerPhrase}"
                    )
                    repository.logEvent(
                        stage = "AI",
                        message = "Matched custom shortcut '${customMatch.triggerPhrase}'",
                        commandText = command,
                        intentName = customMatch.actionType,
                        status = "OK"
                    )
                    runPlan(ActionPlan(intent = "CUSTOM_SHORTCUT", reply = "Running ${customMatch.triggerPhrase}.", actions = listOf(customAction)), command)
                    return@launch
                }

                // 2. Local offline NLU for fast, private, zero-latency commands
                val localPlan = LocalOfflineNlu.parse(command)
                val plan: ActionPlan = if (localPlan != null) {
                    repository.logEvent(
                        stage = "AI",
                        message = "Intent identified locally: ${localPlan.intent}",
                        commandText = command,
                        intentName = localPlan.intent,
                        status = "OK"
                    )
                    localPlan
                } else {
                    // 3. Cloud LLM (Groq / OpenAI-compatible) if configured
                    val approvedApps = repository.getApprovedApps().map { it.displayName }
                    val memoryCtx = memoryManager.buildMinimalCloudContext(command, settings.sendMinimalMemoryToCloud)
                    val recent = repository.getRecentConversation(6).map { it.role to it.text }
                    val llmResult = cloudLlmClient.planCommand(
                        userCommand = command,
                        settings = settings,
                        approvedAppNames = approvedApps,
                        minimalMemoryContext = memoryCtx,
                        recentTurns = recent
                    )
                    if (llmResult.plan != null) {
                        repository.logEvent(
                            stage = "AI",
                            message = "${llmResult.providerUsed} planned intent: ${llmResult.plan.intent} (${llmResult.plan.actions.size} step(s))",
                            commandText = command,
                            intentName = llmResult.plan.intent,
                            status = "OK"
                        )
                        llmResult.plan
                    } else {
                        val fallbackMsg = if (llmResult.error != null) {
                            "Offline fallback active (${llmResult.error}). Try a direct command like 'open WhatsApp', 'turn on flashlight', 'increase volume', or add your free Groq API key in AI Provider Settings."
                        } else {
                            "I couldn't match that command offline. Add a Groq API key in AI Provider Settings for full natural-language understanding."
                        }
                        repository.logEvent(
                            stage = "AI",
                            message = llmResult.error ?: "No local intent matched",
                            commandText = command,
                            status = "ERROR"
                        )
                        ActionPlan(intent = "FALLBACK", reply = fallbackMsg)
                    }
                }

                runPlan(plan, command)
            } catch (_: CancellationException) {
                lastInterruptedCommand = command
                repository.logEvent(
                    stage = "CANCELLED",
                    message = "Task interrupted / stopped by user",
                    commandText = command,
                    status = "CANCELLED"
                )
            } catch (e: Exception) {
                JarvisRuntimeState.setOrbState(OrbState.ERROR, "Error: ${e.message}")
                repository.logEvent(
                    stage = "ERROR",
                    message = "Execution error: ${e.message}",
                    commandText = command,
                    status = "ERROR"
                )
            }
        }
    }

    private suspend fun runPlan(plan: ActionPlan, command: String) {
        if (plan.needsClarification) {
            val q = plan.clarificationQuestion.ifBlank { plan.reply }
            JarvisRuntimeState.setLastReply(q)
            repository.addConversation("assistant", q, plan.language)
            repository.logEvent("AI", "Clarification requested: $q", command, plan.intent, status = "PENDING")
            JarvisRuntimeState.setOrbState(OrbState.IDLE, "Waiting for clarification")
            voiceEngine?.speak(q)
            return
        }

        val summaries = mutableListOf<String>()
        if (plan.actions.isNotEmpty()) {
            JarvisRuntimeState.setOrbState(OrbState.EXECUTING, "Executing ${plan.intent}...")
        }

        for ((index, step) in plan.actions.withIndex()) {
            if (index > 0 && plan.actions[index - 1].type == "OPEN_APP" && step.type == "SCROLL") {
                delay(900L)
            }
            repository.logEvent(
                stage = "EXECUTION",
                message = "Step: ${step.type}${if (step.description.isNotBlank()) " — ${step.description}" else ""}",
                commandText = command,
                intentName = step.type,
                targetApp = step.targetApp.ifBlank { step.target },
                status = "INFO"
            )
            val result = actionExecutor.execute(step)
            summaries.add(result.summary)
            repository.logEvent(
                stage = "RESULT",
                message = result.summary,
                commandText = command,
                intentName = step.type,
                targetApp = step.targetApp.ifBlank { step.target },
                status = when {
                    result.awaitingConfirmation -> "PENDING"
                    result.success -> "OK"
                    else -> "DENIED"
                }
            )
            if (!result.success || result.awaitingConfirmation) break
        }

        val finalReply = when {
            summaries.isNotEmpty() -> summaries.joinToString(" ")
            plan.reply.isNotBlank() -> plan.reply
            else -> "Done."
        }
        JarvisRuntimeState.setLastReply(finalReply)
        repository.addConversation("assistant", finalReply, plan.language)
        JarvisRuntimeState.setOrbState(OrbState.IDLE, "Ready")
        voiceEngine?.speak(finalReply)
    }

    fun resumeLastInterrupted() {
        val cmd = lastInterruptedCommand ?: return
        lastInterruptedCommand = null
        submitCommand(cmd, source = "RESUME")
    }

    fun emergencyStop(reason: String = "User emergency stop") {
        activeJob?.cancel()
        activeJob = null
        voiceEngine?.stopListening()
        voiceEngine?.stopSpeaking()
        JarvisRuntimeState.setPendingConfirmation(null)
        JarvisRuntimeState.setOrbState(OrbState.IDLE, "Emergency stopped")
        scope.launch {
            repository.logEvent("CANCELLED", reason, status = "CANCELLED")
        }
    }
}
