package com.openjarvis.next.llm

import com.openjarvis.next.agent.ActionPlan
import com.openjarvis.next.data.JarvisSettings
import com.openjarvis.next.data.SecureStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class LlmResult(
    val plan: ActionPlan? = null,
    val providerUsed: String = "OFFLINE",
    val error: String? = null
)

/**
 * Cloud AI planner supporting Groq API (free tier friendly) and any OpenAI-compatible
 * endpoint (e.g., OpenRouter, local Ollama proxy).
 *
 * Security rule: API keys are fetched exclusively from Android Keystore (SecureStorage).
 * Responses are parsed strictly into validated structured ActionPlan JSON — never code.
 */
class CloudLlmClient(private val secureStorage: SecureStorage) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    suspend fun planCommand(
        userCommand: String,
        settings: JarvisSettings,
        approvedAppNames: List<String>,
        minimalMemoryContext: String,
        recentTurns: List<Pair<String, String>>
    ): LlmResult = withContext(Dispatchers.IO) {
        val provider = settings.aiProvider.uppercase()
        if (provider == "OFFLINE") {
            return@withContext LlmResult(providerUsed = "OFFLINE", error = "Offline mode selected")
        }

        val (endpoint, apiKey, model) = if (provider == "CUSTOM") {
            Triple(
                settings.customBaseUrl.trimEnd('/') + "/chat/completions",
                secureStorage.getSecret(SecureStorage.KEY_CUSTOM_LLM_API),
                settings.customModel
            )
        } else {
            Triple(
                "https://api.groq.com/openai/v1/chat/completions",
                secureStorage.getSecret(SecureStorage.KEY_GROQ_API),
                settings.groqModel
            )
        }

        if (apiKey.isBlank()) {
            return@withContext LlmResult(
                providerUsed = provider,
                error = "No API key stored for $provider. Add it in AI Provider Settings."
            )
        }

        val systemPrompt = buildSystemPrompt(approvedAppNames, minimalMemoryContext, settings.preferredLanguageLabel)
        val messages = buildJsonArray {
            add(buildJsonObject {
                put("role", JsonPrimitive("system"))
                put("content", JsonPrimitive(systemPrompt))
            })
            recentTurns.takeLast(6).forEach { (role, content) ->
                add(buildJsonObject {
                    put("role", JsonPrimitive(if (role == "assistant") "assistant" else "user"))
                    put("content", JsonPrimitive(content))
                })
            }
            add(buildJsonObject {
                put("role", JsonPrimitive("user"))
                put("content", JsonPrimitive(userCommand))
            })
        }

        val payload = buildJsonObject {
            put("model", JsonPrimitive(model))
            put("temperature", JsonPrimitive(0.2))
            put("tool_choice", JsonPrimitive("none"))
            put("messages", messages)
            put("response_format", buildJsonObject {
                put("type", JsonPrimitive("json_object"))
            })
        }.toString()

        val request = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext LlmResult(
                        providerUsed = provider,
                        error = "HTTP ${response.code}: ${body.take(180)}"
                    )
                }
                val root = json.parseToJsonElement(body).jsonObject
                val message = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.get("message")?.jsonObject
                    ?: return@withContext LlmResult(providerUsed = provider, error = "Empty AI response")
                if (message["tool_calls"] != null) {
                    return@withContext LlmResult(providerUsed = provider, error = "Model attempted an unsupported tool call; retry with the configured JSON-only model.")
                }
                val content = message["content"]?.jsonPrimitive?.content
                    ?: return@withContext LlmResult(providerUsed = provider, error = "Empty AI response")

                val cleaned = content
                    .removePrefix("```json")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
                val plan = json.decodeFromString(ActionPlan.serializer(), cleaned)
                LlmResult(plan = plan, providerUsed = provider)
            }
        }.getOrElse { e ->
            LlmResult(providerUsed = provider, error = e.message ?: "Network error")
        }
    }

    suspend fun summarizeText(
        text: String,
        settings: JarvisSettings,
        instruction: String = "Summarize concisely in bullet points."
    ): String = withContext(Dispatchers.IO) {
        val provider = settings.aiProvider.uppercase()
        val apiKey = if (provider == "CUSTOM") {
            secureStorage.getSecret(SecureStorage.KEY_CUSTOM_LLM_API)
        } else {
            secureStorage.getSecret(SecureStorage.KEY_GROQ_API)
        }
        if (provider == "OFFLINE" || apiKey.isBlank()) {
            return@withContext extractiveOfflineSummary(text)
        }

        val endpoint = if (provider == "CUSTOM") {
            settings.customBaseUrl.trimEnd('/') + "/chat/completions"
        } else {
            "https://api.groq.com/openai/v1/chat/completions"
        }
        val model = if (provider == "CUSTOM") settings.customModel else settings.groqModel

        val bodyJson = buildJsonObject {
            put("model", JsonPrimitive(model))
            put("temperature", JsonPrimitive(0.2))
            put("messages", JsonArray(listOf(
                JsonObject(mapOf(
                    "role" to JsonPrimitive("system"),
                    "content" to JsonPrimitive("You are OPEN JARVIS 2.0, a concise, professional Android assistant. $instruction")
                )),
                JsonObject(mapOf(
                    "role" to JsonPrimitive("user"),
                    "content" to JsonPrimitive(text.take(6000))
                ))
            )))
        }.toString()

        val req = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toRequestBody("application/json".toMediaType()))
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext extractiveOfflineSummary(text)
                val raw = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(raw).jsonObject
                root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.content
                    ?: extractiveOfflineSummary(text)
            }
        }.getOrElse { extractiveOfflineSummary(text) }
    }

    private fun extractiveOfflineSummary(text: String): String {
        val sentences = text
            .split(Regex("[\\n.!?]+"))
            .map { it.trim() }
            .filter { it.length > 18 }
            .distinct()
            .take(5)
        return if (sentences.isEmpty()) {
            "Not enough exposed text found to summarize."
        } else {
            "Offline summary:\n" + sentences.joinToString("\n") { "• $it" }
        }
    }

    private fun buildSystemPrompt(
        approvedApps: List<String>,
        memoryContext: String,
        preferredLanguage: String
    ): String = """
        You are OPEN JARVIS 2.0, a professional, calm, natural-sounding Android personal assistant.
        Respond strictly in valid JSON matching this schema:
        {
          "intent": "STRING",
          "reply": "Short professional spoken reply in $preferredLanguage unless user asked another language",
          "language": "en|hi|hinglish",
          "needsClarification": false,
          "clarificationQuestion": "",
          "actions": [
            {
              "type": "SPEAK|OPEN_APP|SEARCH_YOUTUBE|SEARCH_WEB|OPEN_URL|FLASHLIGHT|VOLUME|BRIGHTNESS|OPEN_SETTING|BATTERY_INFO|SET_ALARM|SET_TIMER|ADD_CALENDAR_EVENT|SCROLL|NAVIGATE_GLOBAL|TAP_ELEMENT|TAKE_SCREENSHOT|SUMMARIZE_SCREEN|READ_NOTIFICATIONS|REPLY_NOTIFICATION|CALL_CONTACT|SEND_SMS|SEND_WHATSAPP|MEMORY_SAVE|CLIPBOARD_READ|CLIPBOARD_WRITE|MEDIA_CONTROL|WEB_RESEARCH|CLARIFY|NONE",
              "targetApp": "package name if applicable",
              "target": "app name, contact name, setting name, or memory key",
              "query": "search query if applicable",
              "message": "message body, alarm label, or fact",
              "value": "on|off|toggle|up|down|mute|unmute|home|back|recents|play|pause|next|previous",
              "hour": -1,
              "minute": -1,
              "seconds": 0,
              "description": "Human-readable action summary"
            }
          ]
        }

        Rules:
        - Never output executable code or shell commands.
        - Only interact with user-approved apps: ${approvedApps.joinToString(", ").ifBlank { "(none approved yet)" }}.
        - Sensitive actions (CALL_CONTACT, SEND_SMS, SEND_WHATSAPP, REPLY_NOTIFICATION) are always confirmed by the Android app UI before executing.
        - Understand English, Hindi, and Hinglish naturally.
        - If ambiguous, set needsClarification=true and ask a concise clarificationQuestion.
        - Be honest about Android restrictions (no silent Wi-Fi/BT toggle, no unrestricted WhatsApp auto-send API).

        Approved user memory context (minimal):
        ${memoryContext.ifBlank { "(none)" }}
    """.trimIndent()
}
