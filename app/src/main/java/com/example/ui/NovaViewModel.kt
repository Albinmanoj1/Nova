package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ActionExecutionOutcome
import com.example.ai.AiCommandResponse
import com.example.ai.AssistantAction
import com.example.ai.AssistantActionType
import com.example.ai.FirebaseAiAssistantService
import com.example.ai.LanguageMode
import com.example.ai.OfflineCommandEngine
import com.example.ai.ResponseSource
import com.example.control.DeviceControlExecutor
import com.example.control.DeviceTelemetry
import com.example.control.SmartHomeController
import com.example.data.local.CommandLogItem
import com.example.data.local.LocalMediaEntity
import com.example.data.local.NovaDatabase
import com.example.data.local.NovaRepository
import com.example.data.local.SmartDeviceItem
import com.example.data.local.TriggerPhraseItem
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.WorkflowItem
import com.example.media.LocalMediaPlayerController
import com.example.media.PlaybackState
import com.example.security.CryptoManager
import com.example.security.VaultStatus
import com.example.voice.VoiceController
import com.example.voice.VoiceListeningState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "NovaViewModel"

enum class NavTab(val label: String, val malayalamLabel: String) {
    CORE("Core", "കോർ"),
    WORKFLOWS("Workflows", "വർക്ക്ഫ്ലോ"),
    DEVICES("Control", "നിയന്ത്രണം"),
    MEDIA("Media & Files", "മീഡിയ")
}

sealed interface AssistantUiState {
    data object Idle : AssistantUiState
    data class Thinking(val userCommand: String) : AssistantUiState
    data class Streaming(val userCommand: String, val partialJsonOrText: String) : AssistantUiState
    data class Ready(
        val userCommand: String,
        val response: AiCommandResponse,
        val outcomes: List<ActionExecutionOutcome>
    ) : AssistantUiState
    data class Error(val userCommand: String, val message: String) : AssistantUiState
}

class NovaViewModel(application: Application) : AndroidViewModel(application) {

    private val cryptoManager = CryptoManager()
    private val database = NovaDatabase.getInstance(application)
    private val repository = NovaRepository(database.novaDao(), cryptoManager)
    private val prefsRepository = UserPreferencesRepository(application)

    private val aiService = FirebaseAiAssistantService()
    private val offlineEngine = OfflineCommandEngine()
    val deviceExecutor = DeviceControlExecutor(application)
    private val smartHomeController = SmartHomeController(repository)
    val mediaController = LocalMediaPlayerController(application)

    val voiceController: VoiceController = VoiceController(
        context = application,
        onFinalTranscript = { transcript ->
            submitCommand(transcript)
        },
        onWakeWordDetected = { wakeWord ->
            val currentPrefs = userPreferences.value
            val isMl = offlineEngine.detectIsMalayalam(wakeWord, currentPrefs.languageMode)
            val prompt = if (isMl) "ഞാൻ കേൾക്കുന്നു, പറയൂ." else "Yes, I am listening."
            if (currentPrefs.ttsEnabled) {
                voiceController.speak(prompt, if (isMl) "ml" else "en")
            }
            voiceController.startListening(
                languageMode = currentPrefs.languageMode,
                preferOffline = currentPrefs.offlineOnly,
                wakeStandby = false
            )
        }
    )

    val userPreferences: StateFlow<UserPreferences> = prefsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val workflows: StateFlow<List<WorkflowItem>> = repository.workflowsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val triggerPhrases: StateFlow<List<TriggerPhraseItem>> = repository.triggerPhrasesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val smartDevices: StateFlow<List<SmartDeviceItem>> = repository.smartDevicesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val commandLogs: StateFlow<List<CommandLogItem>> = repository.commandLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localMedia: StateFlow<List<LocalMediaEntity>> = repository.localMediaFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultStatus: StateFlow<VaultStatus> = repository.encryptedLogCountFlow
        .map { count -> repository.getVaultStatus(count) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), cryptoManager.getVaultStatus(0))

    val deviceTelemetry: StateFlow<DeviceTelemetry> = deviceExecutor.telemetry
    val listeningState: StateFlow<VoiceListeningState> = voiceController.listeningState
    val partialTranscript: StateFlow<String> = voiceController.partialTranscript
    val audioLevel: StateFlow<Float> = voiceController.audioLevel
    val voiceStatusMessage: StateFlow<String> = voiceController.voiceStatusMessage
    val malayalamVoiceReady: StateFlow<Boolean> = voiceController.malayalamVoiceReady
    val playbackState: StateFlow<PlaybackState> = mediaController.playbackState

    private val _selectedTab = MutableStateFlow(NavTab.CORE)
    val selectedTab: StateFlow<NavTab> = _selectedTab.asStateFlow()

    private val _assistantState = MutableStateFlow<AssistantUiState>(AssistantUiState.Idle)
    val assistantState: StateFlow<AssistantUiState> = _assistantState.asStateFlow()

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _mediaFilterCategory = MutableStateFlow("ALL")
    val mediaFilterCategory: StateFlow<String> = _mediaFilterCategory.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            deviceExecutor.refreshTelemetry()
        }
    }

    fun selectTab(tab: NavTab) {
        _selectedTab.value = tab
    }

    fun updateInputText(text: String) {
        _inputText.value = text
    }

    fun setMediaFilter(category: String) {
        _mediaFilterCategory.value = category
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun setLanguageMode(mode: LanguageMode) {
        viewModelScope.launch { prefsRepository.setLanguageMode(mode) }
    }

    fun setOfflineOnly(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setOfflineOnly(enabled) }
    }

    fun setTtsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setTtsEnabled(enabled) }
        if (!enabled) voiceController.stopSpeaking()
    }

    fun setHandsFreeWakeLoop(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setHandsFreeWakeLoop(enabled) }
        if (enabled) {
            val prefs = userPreferences.value
            voiceController.startListening(
                languageMode = prefs.languageMode,
                preferOffline = prefs.offlineOnly,
                wakeStandby = true,
                wakeWords = listOf(prefs.primaryWakeWordEn, prefs.primaryWakeWordMl)
            )
        } else {
            voiceController.stopListening()
        }
    }

    fun updateWakeWords(en: String, ml: String) {
        viewModelScope.launch { prefsRepository.setWakeWords(en, ml) }
    }

    fun startPushToTalk() {
        val prefs = userPreferences.value
        voiceController.startListening(
            languageMode = prefs.languageMode,
            preferOffline = prefs.offlineOnly,
            wakeStandby = false
        )
    }

    fun stopListening() {
        voiceController.stopListening()
    }

    fun submitCommand(rawCommand: String) {
        val command = rawCommand.trim()
        if (command.isBlank()) return
        _inputText.value = ""

        viewModelScope.launch {
            _assistantState.value = AssistantUiState.Thinking(command)
            val prefs = userPreferences.value
            val currentWorkflows = repository.getWorkflowsSnapshot()
            val currentTriggers = repository.getTriggerPhrasesSnapshot()
            val currentDevices = repository.getSmartDevicesSnapshot()
            val currentMedia = repository.getLocalMediaSnapshot()
            val isOnline = deviceExecutor.checkNetworkConnected()

            try {
                // 1. Check custom trigger phrases & local workflows first for instant zero-latency execution
                val localFastMatch = offlineEngine.matchOfflineOrTrigger(
                    rawInput = command,
                    languageMode = prefs.languageMode,
                    workflows = currentWorkflows,
                    triggers = currentTriggers,
                    smartDevices = currentDevices,
                    forceOfflineFallback = prefs.offlineOnly || !isOnline
                )

                val aiResponse = if (localFastMatch != null && (prefs.offlineOnly || !isOnline || localFastMatch.source == ResponseSource.WORKFLOW_RUNNER || isDirectCustomTrigger(command, currentTriggers))) {
                    localFastMatch
                } else if (!prefs.offlineOnly && isOnline) {
                    aiService.interpretCommand(
                        userText = command,
                        languageMode = prefs.languageMode,
                        smartDevices = currentDevices,
                        workflows = currentWorkflows,
                        triggers = currentTriggers,
                        localMediaTitles = currentMedia.map { it.title },
                        onStreamingChunk = { partial ->
                            _assistantState.value = AssistantUiState.Streaming(command, partial)
                        }
                    )
                } else {
                    localFastMatch ?: offlineEngine.matchOfflineOrTrigger(
                        rawInput = command,
                        languageMode = prefs.languageMode,
                        workflows = currentWorkflows,
                        triggers = currentTriggers,
                        smartDevices = currentDevices,
                        forceOfflineFallback = true
                    )!!
                }

                val outcomes = executeActions(aiResponse.actions, currentWorkflows, currentDevices, currentMedia)

                _assistantState.value = AssistantUiState.Ready(
                    userCommand = command,
                    response = aiResponse,
                    outcomes = outcomes
                )

                if (prefs.ttsEnabled) {
                    voiceController.speak(aiResponse.replyText, aiResponse.spokenLanguage)
                }

                repository.logEncryptedInteraction(
                    userText = command,
                    assistantReply = aiResponse.replyText,
                    languageCode = aiResponse.spokenLanguage,
                    sourceMode = aiResponse.source.name,
                    actionsSummary = outcomes.joinToString(" • ") { it.summary }
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Command interpretation timed out", e)
                _assistantState.value = AssistantUiState.Error(
                    userCommand = command,
                    message = "AI request timed out. You can retry or toggle Offline mode for instant local commands."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Command interpretation failed", e)
                _assistantState.value = AssistantUiState.Error(
                    userCommand = command,
                    message = e.localizedMessage ?: "Failed to process command with Gemini AI."
                )
            }
        }
    }

    private fun isDirectCustomTrigger(command: String, triggers: List<TriggerPhraseItem>): Boolean {
        val lower = command.lowercase().trim()
        return triggers.any { it.isEnabled && (lower == it.phrase.lowercase() || lower.contains(it.phrase.lowercase())) }
    }

    private suspend fun executeActions(
        actions: List<AssistantAction>,
        currentWorkflows: List<WorkflowItem>,
        currentDevices: List<SmartDeviceItem>,
        currentMedia: List<LocalMediaEntity>
    ): List<ActionExecutionOutcome> {
        val outcomes = mutableListOf<ActionExecutionOutcome>()

        for (action in actions) {
            when (action.type) {
                AssistantActionType.TOGGLE_FLASHLIGHT -> {
                    val (ok, msg) = deviceExecutor.setFlashlight(action.value.ifBlank { "toggle" })
                    outcomes.add(ActionExecutionOutcome(action, ok, msg))
                }
                AssistantActionType.ADJUST_VOLUME -> {
                    val (ok, msg) = deviceExecutor.adjustVolume(action.target, action.value)
                    outcomes.add(ActionExecutionOutcome(action, ok, msg))
                }
                AssistantActionType.SET_VOLUME_PERCENT -> {
                    val pct = action.value.filter { it.isDigit() }.toIntOrNull() ?: 50
                    val (ok, msg) = deviceExecutor.setVolumePercent(action.target, pct)
                    outcomes.add(ActionExecutionOutcome(action, ok, msg))
                }
                AssistantActionType.OPEN_SETTINGS_PANEL -> {
                    val (ok, msg) = deviceExecutor.openSettingsPanel(action.target)
                    outcomes.add(ActionExecutionOutcome(action, ok, msg))
                }
                AssistantActionType.SET_ALARM -> {
                    val (ok, msg) = deviceExecutor.setAlarm(action.target.ifBlank { "07:00" }, action.value)
                    outcomes.add(ActionExecutionOutcome(action, ok, msg))
                }
                AssistantActionType.SET_TIMER -> {
                    val secs = action.value.filter { it.isDigit() }.toIntOrNull() ?: 60
                    val (ok, msg) = deviceExecutor.setTimer(secs, action.query)
                    outcomes.add(ActionExecutionOutcome(action, ok, msg))
                }
                AssistantActionType.DIAL_PHONE -> {
                    val (ok, msg) = deviceExecutor.dialPhone(action.target)
                    outcomes.add(ActionExecutionOutcome(action, ok, msg))
                }
                AssistantActionType.LAUNCH_APP -> {
                    val (ok, msg) = deviceExecutor.launchAppByName(action.target)
                    outcomes.add(ActionExecutionOutcome(action, ok, msg))
                }
                AssistantActionType.PLAY_YOUTUBE -> {
                    val q = action.query.ifBlank { action.value }
                    val (ok, msg) = deviceExecutor.playOnYouTube(q)
                    outcomes.add(ActionExecutionOutcome(action, ok, msg))
                }
                AssistantActionType.PLAY_SPOTIFY -> {
                    val q = action.query.ifBlank { action.value }
                    val (ok, msg) = deviceExecutor.playOnSpotify(q)
                    outcomes.add(ActionExecutionOutcome(action, ok, msg))
                }
                AssistantActionType.PLAY_LOCAL_MEDIA -> {
                    val query = action.query.lowercase()
                    val matched = if (query.isBlank()) {
                        currentMedia.firstOrNull { it.category == "AUDIO" || it.category == "VIDEO" }
                    } else {
                        currentMedia.firstOrNull { it.title.lowercase().contains(query) }
                            ?: currentMedia.firstOrNull { it.category == "AUDIO" || it.category == "VIDEO" }
                    }
                    if (matched != null) {
                        mediaController.playItem(matched)
                        _selectedTab.value = NavTab.MEDIA
                        outcomes.add(ActionExecutionOutcome(action, true, "Playing local file: ${matched.title}"))
                    } else {
                        _selectedTab.value = NavTab.MEDIA
                        outcomes.add(ActionExecutionOutcome(action, false, "No local media files linked yet — add audio/video in Media & Files"))
                    }
                }
                AssistantActionType.OPEN_FILE_MANAGER -> {
                    _selectedTab.value = NavTab.MEDIA
                    outcomes.add(ActionExecutionOutcome(action, true, "Opened Local Media & File Manager"))
                }
                AssistantActionType.CONTROL_SMART_DEVICE -> {
                    val targetDevice = currentDevices.firstOrNull {
                        it.name.equals(action.target, ignoreCase = true) ||
                            it.name.lowercase().contains(action.target.lowercase()) ||
                            it.nameMl.lowercase().contains(action.target.lowercase())
                    }
                    if (targetDevice != null) {
                        val parts = action.value.split(":")
                        val isOn = !parts[0].equals("off", ignoreCase = true)
                        val level = parts.getOrNull(1)?.toIntOrNull()
                        val (ok, msg) = smartHomeController.setDeviceState(targetDevice, isOn, level)
                        outcomes.add(ActionExecutionOutcome(action, ok, msg))
                    } else {
                        outcomes.add(ActionExecutionOutcome(action, false, "Smart device \"${action.target}\" not found"))
                    }
                }
                AssistantActionType.RUN_WORKFLOW -> {
                    val wf = currentWorkflows.firstOrNull {
                        it.name.equals(action.target, ignoreCase = true) ||
                            it.name.lowercase().contains(action.target.lowercase()) ||
                            it.nameMl.lowercase().contains(action.target.lowercase())
                    }
                    if (wf != null) {
                        repository.markWorkflowExecuted(wf.id)
                        val subOutcomes = executeActions(wf.steps, currentWorkflows, currentDevices, currentMedia)
                        outcomes.addAll(subOutcomes)
                    } else {
                        outcomes.add(ActionExecutionOutcome(action, false, "Workflow \"${action.target}\" not found"))
                    }
                }
                AssistantActionType.SPEAK_ONLY -> {
                    outcomes.add(ActionExecutionOutcome(action, true, "Voice response delivered"))
                }
            }
        }

        return outcomes
    }

    // Direct UI Actions
    fun runWorkflowNow(workflow: WorkflowItem) {
        viewModelScope.launch {
            val devices = repository.getSmartDevicesSnapshot()
            val media = repository.getLocalMediaSnapshot()
            val allWorkflows = repository.getWorkflowsSnapshot()
            repository.markWorkflowExecuted(workflow.id)
            val outcomes = executeActions(workflow.steps, allWorkflows, devices, media)
            val isMl = userPreferences.value.languageMode == LanguageMode.MALAYALAM
            val reply = if (isMl) "${workflow.nameMl} പൂർത്തിയായി." else "${workflow.name} workflow completed."
            val response = AiCommandResponse(
                replyText = reply,
                spokenLanguage = if (isMl) "ml" else "en",
                actions = workflow.steps,
                source = ResponseSource.WORKFLOW_RUNNER
            )
            _assistantState.value = AssistantUiState.Ready(workflow.name, response, outcomes)
            _statusBanner.value = reply
            if (userPreferences.value.ttsEnabled) {
                voiceController.speak(reply, response.spokenLanguage)
            }
            repository.logEncryptedInteraction(
                userText = "[Workflow] ${workflow.name}",
                assistantReply = reply,
                languageCode = response.spokenLanguage,
                sourceMode = ResponseSource.WORKFLOW_RUNNER.name,
                actionsSummary = outcomes.joinToString(" • ") { it.summary }
            )
        }
    }

    fun toggleWorkflowEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch { repository.toggleWorkflowEnabled(id, enabled) }
    }

    fun addWorkflow(
        name: String,
        nameMl: String,
        triggerPhrase: String,
        triggerPhraseMl: String,
        description: String,
        steps: List<AssistantAction>
    ) {
        viewModelScope.launch {
            repository.addWorkflow(name, nameMl, triggerPhrase, triggerPhraseMl, description, steps)
            _statusBanner.value = "Workflow \"$name\" encrypted & saved"
        }
    }

    fun deleteWorkflow(id: Long) {
        viewModelScope.launch { repository.deleteWorkflow(id) }
    }

    fun addTriggerPhrase(
        phrase: String,
        language: String,
        actionType: AssistantActionType,
        target: String,
        value: String,
        description: String
    ) {
        viewModelScope.launch {
            repository.addTriggerPhrase(phrase, language, actionType, target, value, description)
            _statusBanner.value = "Custom trigger \"$phrase\" saved"
        }
    }

    fun deleteTriggerPhrase(id: Long) {
        viewModelScope.launch { repository.deleteTriggerPhrase(id) }
    }

    fun toggleSmartDevice(device: SmartDeviceItem) {
        viewModelScope.launch {
            val (_, msg) = smartHomeController.setDeviceState(device, !device.isOn)
            _statusBanner.value = msg
        }
    }

    fun setSmartDeviceLevel(device: SmartDeviceItem, level: Int) {
        viewModelScope.launch {
            smartHomeController.setDeviceState(device, true, level)
        }
    }

    fun saveSmartDevice(device: SmartDeviceItem) {
        viewModelScope.launch {
            repository.saveSmartDevice(device)
            _statusBanner.value = "Saved ${device.name} (credentials encrypted)"
        }
    }

    fun deleteSmartDevice(id: Long) {
        viewModelScope.launch { repository.deleteSmartDevice(id) }
    }

    fun toggleFlashlightDirect() {
        val (_, msg) = deviceExecutor.setFlashlight("toggle")
        _statusBanner.value = msg
    }

    fun adjustVolumeDirect(percent: Int) {
        deviceExecutor.setVolumePercent("media", percent)
    }

    fun openSettingsPanelDirect(target: String) {
        val (_, msg) = deviceExecutor.openSettingsPanel(target)
        _statusBanner.value = msg
    }

    fun launchYouTubeDirect(query: String) {
        val (_, msg) = deviceExecutor.playOnYouTube(query)
        _statusBanner.value = msg
    }

    fun launchSpotifyDirect(query: String) {
        val (_, msg) = deviceExecutor.playOnSpotify(query)
        _statusBanner.value = msg
    }

    fun addPickedLocalFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            uris.forEach { uri ->
                val item = mediaController.inspectPickedUri(uri)
                repository.addLocalMedia(item)
            }
            _statusBanner.value = "Added ${uris.size} file(s) to local media library"
        }
    }

    fun playLocalMediaItem(item: LocalMediaEntity) {
        mediaController.playItem(item)
    }

    fun deleteLocalMediaItem(id: Long) {
        viewModelScope.launch { repository.deleteLocalMedia(id) }
    }

    fun clearEncryptedLogs() {
        viewModelScope.launch {
            repository.clearCommandLogs()
            _statusBanner.value = "Encrypted command history wiped"
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceController.release()
        mediaController.release()
    }
}
