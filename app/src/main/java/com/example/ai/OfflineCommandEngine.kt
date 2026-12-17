package com.example.ai

import com.example.data.local.SmartDeviceItem
import com.example.data.local.TriggerPhraseItem
import com.example.data.local.WorkflowItem

class OfflineCommandEngine {

    private val malayalamRange = Regex("[\\u0D00-\\u0D7F]")
    private val manglishHints = listOf(
        "cheyyu", "cheyyuka", "aakku", "vekku", "tharakku", "thurakku",
        "koottu", "kuraykku", "paattu", "vellam", "vilakku", "nirthu"
    )

    fun detectIsMalayalam(text: String, languageMode: LanguageMode): Boolean {
        return when (languageMode) {
            LanguageMode.MALAYALAM -> true
            LanguageMode.ENGLISH -> false
            LanguageMode.AUTO -> {
                val lower = text.lowercase()
                malayalamRange.containsMatchIn(text) || manglishHints.any { it in lower }
            }
        }
    }

    /**
     * Evaluates custom voice trigger phrases and deterministic offline English/Malayalam intents.
     * Returns null only when the command has no local rule/trigger match (so cloud AI can handle open-ended queries when online).
     */
    fun matchOfflineOrTrigger(
        rawInput: String,
        languageMode: LanguageMode,
        workflows: List<WorkflowItem>,
        triggers: List<TriggerPhraseItem>,
        smartDevices: List<SmartDeviceItem>,
        forceOfflineFallback: Boolean
    ): AiCommandResponse? {
        val text = rawInput.trim()
        val lower = text.lowercase()
        val preferMl = detectIsMalayalam(text, languageMode)

        // 1. Custom Voice Trigger Phrases (exact or contained)
        val matchedTrigger = triggers.firstOrNull { trigger ->
            trigger.isEnabled && (
                lower == trigger.phrase.lowercase() ||
                    lower.contains(trigger.phrase.lowercase())
                )
        }
        if (matchedTrigger != null) {
            val action = AssistantAction(
                type = matchedTrigger.actionType,
                target = matchedTrigger.target,
                value = matchedTrigger.value,
                query = matchedTrigger.value,
                label = matchedTrigger.description.ifBlank { matchedTrigger.phrase }
            )
            val reply = if (preferMl) {
                "കസ്റ്റം ട്രിഗ്ഗർ \"${matchedTrigger.phrase}\" പ്രവർത്തിപ്പിക്കുന്നു."
            } else {
                "Executing custom trigger \"${matchedTrigger.phrase}\"."
            }
            return AiCommandResponse(
                replyText = reply,
                spokenLanguage = if (preferMl) "ml" else "en",
                actions = listOf(action),
                source = ResponseSource.OFFLINE_ENGINE
            )
        }

        // 2. Automated Workflow Triggers (English & Malayalam)
        val matchedWorkflow = workflows.firstOrNull { wf ->
            wf.isEnabled && (
                (wf.triggerPhrase.isNotBlank() && lower.contains(wf.triggerPhrase.lowercase())) ||
                    (wf.triggerPhraseMl.isNotBlank() && lower.contains(wf.triggerPhraseMl.lowercase())) ||
                    lower.contains(wf.name.lowercase()) ||
                    (wf.nameMl.isNotBlank() && lower.contains(wf.nameMl.lowercase()))
                )
        }
        if (matchedWorkflow != null) {
            val reply = if (preferMl) {
                "${matchedWorkflow.nameMl} വർക്ക്ഫ്ലോ ആരംഭിക്കുന്നു (${matchedWorkflow.steps.size} ഘട്ടങ്ങൾ)."
            } else {
                "Running ${matchedWorkflow.name} workflow (${matchedWorkflow.steps.size} steps)."
            }
            return AiCommandResponse(
                replyText = reply,
                spokenLanguage = if (preferMl) "ml" else "en",
                actions = listOf(
                    AssistantAction(
                        type = AssistantActionType.RUN_WORKFLOW,
                        target = matchedWorkflow.name,
                        label = matchedWorkflow.name
                    )
                ),
                source = ResponseSource.WORKFLOW_RUNNER
            )
        }

        // 3. Flashlight / Torch
        if (containsAny(lower, "flashlight", "torch", "ടോർച്ച്", "ഫ്ലാഷ്")) {
            val turnOff = containsAny(lower, "off", "disable", "stop", "ഓഫ്", "അണയ്ക്കൂ", "നിർത്തൂ")
            val turnOn = containsAny(lower, "on", "enable", "start", "ഓൺ", "തെളിയിക്കൂ", "ആക്കൂ")
            val value = when {
                turnOff -> "off"
                turnOn -> "on"
                else -> "toggle"
            }
            return AiCommandResponse(
                replyText = if (preferMl) {
                    if (value == "off") "ടോർച്ച് ഓഫ് ചെയ്യുന്നു." else "ടോർച്ച് ഓൺ ചെയ്യുന്നു."
                } else {
                    if (value == "off") "Turning flashlight off." else "Turning flashlight on."
                },
                spokenLanguage = if (preferMl) "ml" else "en",
                actions = listOf(
                    AssistantAction(
                        type = AssistantActionType.TOGGLE_FLASHLIGHT,
                        target = "flashlight",
                        value = value,
                        label = "Flashlight ${value.uppercase()}"
                    )
                ),
                source = ResponseSource.OFFLINE_ENGINE
            )
        }

        // 4. Volume control
        if (containsAny(lower, "volume", "sound", "mute", "unmute", "വോളിയം", "ശബ്ദം", "മ്യൂട്ട്")) {
            val percentMatch = Regex("(\\d{1,3})\\s*%?").find(lower)
            val action = when {
                containsAny(lower, "mute", "silent", "മ്യൂട്ട്") && !containsAny(lower, "unmute") ->
                    AssistantAction(AssistantActionType.ADJUST_VOLUME, target = "media", value = "mute", label = "Mute Audio")
                containsAny(lower, "unmute") ->
                    AssistantAction(AssistantActionType.ADJUST_VOLUME, target = "media", value = "unmute", label = "Unmute Audio")
                percentMatch != null -> {
                    val pct = percentMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 100) ?: 50
                    AssistantAction(AssistantActionType.SET_VOLUME_PERCENT, target = "media", value = pct.toString(), label = "Volume $pct%")
                }
                containsAny(lower, "down", "decrease", "lower", "കുറയ്", "താഴ്") ->
                    AssistantAction(AssistantActionType.ADJUST_VOLUME, target = "media", value = "down", label = "Volume Down")
                else ->
                    AssistantAction(AssistantActionType.ADJUST_VOLUME, target = "media", value = "up", label = "Volume Up")
            }
            return AiCommandResponse(
                replyText = if (preferMl) "ശബ്ദ ക്രമീകരണം അപ്ഡേറ്റ് ചെയ്യുന്നു." else "Updating device audio level.",
                spokenLanguage = if (preferMl) "ml" else "en",
                actions = listOf(action),
                source = ResponseSource.OFFLINE_ENGINE
            )
        }

        // 5. YouTube playback
        if (containsAny(lower, "youtube", "യൂട്യൂബ്", "യൂട്യൂബിൽ")) {
            val query = extractMediaQuery(text, listOf("play", "search", "open", "on youtube", "in youtube", "youtube", "യൂട്യൂബിൽ", "യൂട്യൂബ്", "വെക്കൂ", "കാണിക്കൂ", "പ്ലേ", "ചെയ്യൂ"))
                .ifBlank { "Malayalam trending music" }
            return AiCommandResponse(
                replyText = if (preferMl) "യൂട്യൂബിൽ \"$query\" പ്ലേ ചെയ്യുന്നു." else "Opening YouTube for \"$query\".",
                spokenLanguage = if (preferMl) "ml" else "en",
                actions = listOf(
                    AssistantAction(
                        type = AssistantActionType.PLAY_YOUTUBE,
                        target = "youtube",
                        query = query,
                        label = "YouTube: $query"
                    )
                ),
                source = ResponseSource.OFFLINE_ENGINE
            )
        }

        // 6. Spotify playback
        if (containsAny(lower, "spotify", "സ്പോട്ടിഫൈ")) {
            val query = extractMediaQuery(text, listOf("play", "on spotify", "in spotify", "spotify", "സ്പോട്ടിഫൈയിൽ", "സ്പോട്ടിഫൈ", "പാട്ട്", "വെക്കൂ", "പ്ലേ", "ചെയ്യൂ"))
                .ifBlank { "Malayalam hits" }
            return AiCommandResponse(
                replyText = if (preferMl) "സ്പോട്ടിഫൈയിൽ \"$query\" പ്ലേ ചെയ്യുന്നു." else "Playing \"$query\" on Spotify.",
                spokenLanguage = if (preferMl) "ml" else "en",
                actions = listOf(
                    AssistantAction(
                        type = AssistantActionType.PLAY_SPOTIFY,
                        target = "spotify",
                        query = query,
                        label = "Spotify: $query"
                    )
                ),
                source = ResponseSource.OFFLINE_ENGINE
            )
        }

        // 7. Local Media & File Management
        if (containsAny(lower, "local", "file", "files", "storage", "ലോക്കൽ", "ഫയൽ", "ഫയലുകൾ")) {
            val isPlay = containsAny(lower, "play", "song", "music", "video", "പാട്ട്", "വീഡിയോ", "പ്ലേ", "വെക്കൂ")
            val query = extractMediaQuery(text, listOf("play", "open", "local", "file", "files", "music", "video", "ലോക്കൽ", "ഫയൽ", "പാട്ട്", "പ്ലേ", "ചെയ്യൂ"))
            return AiCommandResponse(
                replyText = if (preferMl) {
                    if (isPlay) "ലോക്കൽ മീഡിയ പ്ലേ ചെയ്യുന്നു." else "ലോക്കൽ ഫയൽ മാനേജർ തുറക്കുന്നു."
                } else {
                    if (isPlay) "Playing from your local media library." else "Opening local file manager."
                },
                spokenLanguage = if (preferMl) "ml" else "en",
                actions = listOf(
                    AssistantAction(
                        type = if (isPlay) AssistantActionType.PLAY_LOCAL_MEDIA else AssistantActionType.OPEN_FILE_MANAGER,
                        query = query,
                        label = if (isPlay) "Play Local Media" else "Local File Manager"
                    )
                ),
                source = ResponseSource.OFFLINE_ENGINE
            )
        }

        // 8. Smart Home Devices
        val matchedDevice = smartDevices.firstOrNull { device ->
            lower.contains(device.name.lowercase()) ||
                (device.nameMl.isNotBlank() && lower.contains(device.nameMl.lowercase())) ||
                (device.deviceType == "AC" && containsAny(lower, "ac", "air conditioner", "എസി")) ||
                (device.deviceType == "TV" && containsAny(lower, "tv", "television", "ടിവി")) ||
                (device.deviceType == "FAN" && containsAny(lower, "fan", "ഫാൻ")) ||
                (device.deviceType == "LIGHT" && containsAny(lower, "light", "lamp", "ലൈറ്റ്", "ലാമ്പ്", "വിളക്ക്"))
        }
        if (matchedDevice != null) {
            val turnOff = containsAny(lower, "off", "stop", "close", "ഓഫ്", "അണയ്ക്കൂ", "നിർത്തൂ")
            val numMatch = Regex("(\\d{1,3})").find(lower)
            val valStr = when {
                turnOff -> "off"
                numMatch != null -> "on:${numMatch.groupValues[1]}"
                else -> "on"
            }
            return AiCommandResponse(
                replyText = if (preferMl) {
                    "${matchedDevice.nameMl} ${if (turnOff) "ഓഫ്" else "ഓൺ"} ചെയ്യുന്നു."
                } else {
                    "Setting ${matchedDevice.name} ${if (turnOff) "off" else "on"}."
                },
                spokenLanguage = if (preferMl) "ml" else "en",
                actions = listOf(
                    AssistantAction(
                        type = AssistantActionType.CONTROL_SMART_DEVICE,
                        target = matchedDevice.name,
                        value = valStr,
                        label = "${matchedDevice.name} -> $valStr"
                    )
                ),
                source = ResponseSource.OFFLINE_ENGINE
            )
        }

        // 9. Settings Panels (Wi-Fi, Bluetooth, Display, Battery, Sound)
        if (containsAny(lower, "wifi", "wi-fi", "വൈഫൈ", "bluetooth", "ബ്ലൂടൂത്ത്", "settings", "സെറ്റിംഗ്സ്", "brightness", "display", "battery", "ബാറ്ററി")) {
            val panel = when {
                containsAny(lower, "wifi", "wi-fi", "വൈഫൈ") -> "wifi"
                containsAny(lower, "bluetooth", "ബ്ലൂടൂത്ത്") -> "bluetooth"
                containsAny(lower, "brightness", "display") -> "display"
                containsAny(lower, "battery", "ബാറ്ററി") -> "battery"
                else -> "settings"
            }
            return AiCommandResponse(
                replyText = if (preferMl) "$panel സെറ്റിംഗ്സ് തുറക്കുന്നു." else "Opening $panel settings.",
                spokenLanguage = if (preferMl) "ml" else "en",
                actions = listOf(
                    AssistantAction(
                        type = AssistantActionType.OPEN_SETTINGS_PANEL,
                        target = panel,
                        label = "Open ${panel.uppercase()} Settings"
                    )
                ),
                source = ResponseSource.OFFLINE_ENGINE
            )
        }

        // 10. Alarm / Timer
        if (containsAny(lower, "alarm", "അലാറം")) {
            val timeMatch = Regex("(\\d{1,2})[:.](\\d{2})").find(lower)
            val hour = timeMatch?.groupValues?.get(1)?.padStart(2, '0') ?: "07"
            val minute = timeMatch?.groupValues?.get(2) ?: "00"
            return AiCommandResponse(
                replyText = if (preferMl) "$hour:$minute നു അലാറം സെറ്റ് ചെയ്യുന്നു." else "Setting alarm for $hour:$minute.",
                spokenLanguage = if (preferMl) "ml" else "en",
                actions = listOf(
                    AssistantAction(
                        type = AssistantActionType.SET_ALARM,
                        target = "$hour:$minute",
                        value = "Nova Alarm",
                        label = "Alarm $hour:$minute"
                    )
                ),
                source = ResponseSource.OFFLINE_ENGINE
            )
        }

        // 11. Generic Play Song / Video fallback
        if (containsAny(lower, "play ", "പാട്ട്", "വീഡിയോ")) {
            val query = extractMediaQuery(text, listOf("play", "song", "video", "music", "പാട്ട്", "വീഡിയോ", "പ്ലേ", "വെക്കൂ", "ചെയ്യൂ"))
                .ifBlank { "Malayalam songs" }
            return AiCommandResponse(
                replyText = if (preferMl) "യൂട്യൂബിൽ \"$query\" തിരയുന്നു." else "Playing \"$query\" on YouTube.",
                spokenLanguage = if (preferMl) "ml" else "en",
                actions = listOf(
                    AssistantAction(
                        type = AssistantActionType.PLAY_YOUTUBE,
                        query = query,
                        label = "YouTube: $query"
                    )
                ),
                source = ResponseSource.OFFLINE_ENGINE
            )
        }

        if (forceOfflineFallback) {
            val reply = if (preferMl) {
                "ഓഫ്‌ലൈൻ മോഡിൽ: \"$text\" എന്നതിന് പൊരുത്തപ്പെടുന്ന ഉപകരണ നിയന്ത്രണങ്ങളോ കസ്റ്റം ട്രിഗ്ഗറുകളോ കണ്ടെത്തിയില്ല. ഇന്റർനെറ്റ് ഓണാക്കി വീണ്ടും ശ്രമിക്കാം അല്ലെങ്കിൽ കസ്റ്റം ട്രിഗ്ഗർ ചേർക്കാം."
            } else {
                "Offline engine couldn't match a built-in command or custom trigger for \"$text\". Try a device, YouTube/Spotify, smart home, or workflow command, or switch to Online AI."
            }
            return AiCommandResponse(
                replyText = reply,
                spokenLanguage = if (preferMl) "ml" else "en",
                actions = listOf(AssistantAction(AssistantActionType.SPEAK_ONLY, label = "Offline Notice")),
                source = ResponseSource.OFFLINE_ENGINE
            )
        }

        return null
    }

    private fun containsAny(text: String, vararg needles: String): Boolean {
        return needles.any { text.contains(it) }
    }

    private fun extractMediaQuery(raw: String, stripTokens: List<String>): String {
        var result = raw
        stripTokens.forEach { token ->
            result = result.replace(Regex("(?i)\\b${Regex.escape(token)}\\b"), " ")
            result = result.replace(token, " ")
        }
        return result.replace(Regex("\\s+"), " ").trim()
    }
}
