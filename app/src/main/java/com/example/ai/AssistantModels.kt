package com.example.ai

enum class LanguageMode(val label: String, val malayalamLabel: String, val speechLocale: String) {
    AUTO("Auto", "ഓട്ടോ", "en-IN"),
    ENGLISH("English", "ഇംഗ്ലീഷ്", "en-IN"),
    MALAYALAM("Malayalam", "മലയാളം", "ml-IN")
}

enum class AssistantActionType {
    TOGGLE_FLASHLIGHT,
    ADJUST_VOLUME,
    SET_VOLUME_PERCENT,
    OPEN_SETTINGS_PANEL,
    SET_ALARM,
    SET_TIMER,
    DIAL_PHONE,
    LAUNCH_APP,
    PLAY_YOUTUBE,
    PLAY_SPOTIFY,
    PLAY_LOCAL_MEDIA,
    CONTROL_SMART_DEVICE,
    RUN_WORKFLOW,
    OPEN_FILE_MANAGER,
    SPEAK_ONLY
}

data class AssistantAction(
    val type: AssistantActionType,
    val target: String = "",
    val value: String = "",
    val query: String = "",
    val label: String = ""
)

data class ActionExecutionOutcome(
    val action: AssistantAction,
    val success: Boolean,
    val summary: String
)

enum class ResponseSource {
    GEMINI_CLOUD,
    OFFLINE_ENGINE,
    WORKFLOW_RUNNER
}

data class AiCommandResponse(
    val replyText: String,
    val spokenLanguage: String,
    val actions: List<AssistantAction>,
    val source: ResponseSource
)
