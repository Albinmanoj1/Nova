package com.example.ai

import android.util.Log
import com.example.data.local.SmartDeviceItem
import com.example.data.local.TriggerPhraseItem
import com.example.data.local.WorkflowItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "FirebaseAiAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class FirebaseAiAssistantService {

    private val actionItemSchema = Schema.obj(
        properties = mapOf(
            "type" to Schema.enumeration(
                values = AssistantActionType.entries.map { it.name },
                description = "The exact device, media, smart home, or workflow action to execute."
            ),
            "target" to Schema.string(
                description = "Target entity such as device name, workflow name, settings panel (wifi, bluetooth, display, sound, battery, volume, nfc), app name, or alarm time HH:mm."
            ),
            "value" to Schema.string(
                description = "Value for the action such as on, off, up, down, mute, percentage 0-100, or temperature."
            ),
            "query" to Schema.string(
                description = "Search query or song/video title for YouTube, Spotify, or local media playback."
            ),
            "label" to Schema.string(
                description = "Short human-readable badge label summarizing this step."
            )
        ),
        optionalProperties = listOf("target", "value", "query")
    )

    private val commandSchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string(
                description = "Concise, helpful Jarvis-style spoken reply in English or Malayalam matching the user's language or preference."
            ),
            "spokenLanguage" to Schema.enumeration(
                values = listOf("en", "ml"),
                description = "Language code for TTS playback: 'ml' if replyText is in Malayalam, 'en' if in English."
            ),
            "actions" to Schema.array(
                items = actionItemSchema,
                description = "Ordered list of executable actions. Use SPEAK_ONLY if no device/media/smart-home/workflow action is needed."
            )
        )
    )

    private val systemPrompt: Content = content {
        text(
            """
            You are Nova, a Jarvis-style bilingual AI phone & smart-home assistant fluent in English, Malayalam (മലയാളം), and Manglish (Malayalam typed in Roman script).
            Your job is to understand natural user commands and return structured JSON with a concise spoken reply and executable actions.

            Rules:
            1. Language matching:
               - If LanguagePreference is MALAYALAM, respond in natural Malayalam script (മലയാളം) and set spokenLanguage = "ml".
               - If LanguagePreference is ENGLISH, respond in crisp English and set spokenLanguage = "en".
               - If LanguagePreference is AUTO, reply in Malayalam if the user spoke/wrote Malayalam or Manglish; otherwise reply in English.
            2. Supported action types:
               - TOGGLE_FLASHLIGHT: value = "on" or "off" or "toggle"
               - ADJUST_VOLUME: target = "media"|"ring"|"alarm", value = "up"|"down"|"mute"|"unmute"
               - SET_VOLUME_PERCENT: target = "media"|"ring"|"alarm", value = "0".."100"
               - OPEN_SETTINGS_PANEL: target = "wifi"|"bluetooth"|"display"|"sound"|"battery"|"volume"|"nfc"|"settings"
               - SET_ALARM: target = "HH:mm" (24-hour), value = label
               - SET_TIMER: value = seconds as integer string, query = label
               - DIAL_PHONE: target = phone number or contact query
               - LAUNCH_APP: target = app name (e.g., "Camera", "YouTube", "Spotify", "Chrome", "WhatsApp", "Clock", "Calculator")
               - PLAY_YOUTUBE: query = song or video query (e.g., "Aavesham Illuminati song", "Malayalam news live")
               - PLAY_SPOTIFY: query = song, artist, or playlist query
               - PLAY_LOCAL_MEDIA: query = optional filename/title filter or "" for any local song/video
               - CONTROL_SMART_DEVICE: target = exact device name from context, value = "on"|"off"|"on:<level>" (e.g. "on:50" or "on:22")
               - RUN_WORKFLOW: target = exact workflow name from context
               - OPEN_FILE_MANAGER: query = optional search filter
               - SPEAK_ONLY: when the user asks a general knowledge question, translation, or conversation with no device action.
            3. Keep replyText concise (1-2 sentences) so it sounds great when spoken aloud via TTS.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = commandSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun interpretCommand(
        userText: String,
        languageMode: LanguageMode,
        smartDevices: List<SmartDeviceItem>,
        workflows: List<WorkflowItem>,
        triggers: List<TriggerPhraseItem>,
        localMediaTitles: List<String>,
        onStreamingChunk: (String) -> Unit = {}
    ): AiCommandResponse {
        val contextPrompt = buildString {
            appendLine("LanguagePreference: ${languageMode.name}")
            appendLine("SmartDevices:")
            smartDevices.forEach { d ->
                appendLine("- ${d.name} (${d.nameMl}) [room=${d.room}, type=${d.deviceType}, on=${d.isOn}, level=${d.levelValue}]")
            }
            appendLine("Workflows:")
            workflows.filter { it.isEnabled }.forEach { w ->
                appendLine("- ${w.name} (${w.nameMl}) triggers=[${w.triggerPhrase}, ${w.triggerPhraseMl}]")
            }
            if (triggers.isNotEmpty()) {
                appendLine("CustomTriggers:")
                triggers.filter { it.isEnabled }.forEach { t ->
                    appendLine("- \"${t.phrase}\" -> ${t.actionType} (${t.target})")
                }
            }
            if (localMediaTitles.isNotEmpty()) {
                appendLine("LocalFilesSample: ${localMediaTitles.take(10).joinToString(", ")}")
            }
            appendLine("UserCommand: $userText")
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(contextPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamingChunk(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }

        val json = JSONObject(jsonString)
        val replyText = json.optString("replyText").ifBlank { "Command processed." }
        val spokenLanguage = json.optString("spokenLanguage", "en")
        val actionsJson = json.optJSONArray("actions")
        val actions = mutableListOf<AssistantAction>()
        if (actionsJson != null) {
            for (i in 0 until actionsJson.length()) {
                val obj = actionsJson.optJSONObject(i) ?: continue
                val type = runCatching {
                    AssistantActionType.valueOf(obj.optString("type"))
                }.getOrNull() ?: continue
                actions.add(
                    AssistantAction(
                        type = type,
                        target = obj.optString("target"),
                        value = obj.optString("value"),
                        query = obj.optString("query"),
                        label = obj.optString("label").ifBlank { type.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() } }
                    )
                )
            }
        }
        if (actions.isEmpty()) {
            actions.add(AssistantAction(AssistantActionType.SPEAK_ONLY, label = "Voice Response"))
        }

        return AiCommandResponse(
            replyText = replyText,
            spokenLanguage = spokenLanguage,
            actions = actions,
            source = ResponseSource.GEMINI_CLOUD
        )
    }
}
