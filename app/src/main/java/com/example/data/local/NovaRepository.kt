package com.example.data.local

import com.example.ai.AssistantAction
import com.example.ai.AssistantActionType
import com.example.security.CryptoManager
import com.example.security.VaultStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

data class WorkflowItem(
    val id: Long,
    val name: String,
    val nameMl: String,
    val triggerPhrase: String,
    val triggerPhraseMl: String,
    val description: String,
    val steps: List<AssistantAction>,
    val isEnabled: Boolean,
    val runCount: Int,
    val lastRunAt: Long
)

data class TriggerPhraseItem(
    val id: Long,
    val phrase: String,
    val language: String,
    val actionType: AssistantActionType,
    val target: String,
    val value: String,
    val description: String,
    val isEnabled: Boolean
)

data class SmartDeviceItem(
    val id: Long,
    val name: String,
    val nameMl: String,
    val room: String,
    val deviceType: String,
    val isOn: Boolean,
    val levelValue: Int,
    val endpointUrl: String,
    val authToken: String,
    val httpMethod: String,
    val isWebhookConnected: Boolean
)

data class CommandLogItem(
    val id: Long,
    val userText: String,
    val assistantReply: String,
    val languageCode: String,
    val sourceMode: String,
    val actionsSummary: String,
    val timestamp: Long
)

class NovaRepository(
    private val dao: NovaDao,
    private val cryptoManager: CryptoManager
) {

    val workflowsFlow: Flow<List<WorkflowItem>> = dao.observeWorkflows().map { list ->
        list.map { entity ->
            val rawSteps = cryptoManager.decrypt(entity.encryptedStepsJson)
            WorkflowItem(
                id = entity.id,
                name = entity.name,
                nameMl = entity.nameMl,
                triggerPhrase = entity.triggerPhrase,
                triggerPhraseMl = entity.triggerPhraseMl,
                description = entity.description,
                steps = parseActionsJson(rawSteps),
                isEnabled = entity.isEnabled,
                runCount = entity.runCount,
                lastRunAt = entity.lastRunAt
            )
        }
    }

    val triggerPhrasesFlow: Flow<List<TriggerPhraseItem>> = dao.observeTriggerPhrases().map { list ->
        list.map { entity ->
            val type = runCatching { AssistantActionType.valueOf(entity.actionType) }
                .getOrDefault(AssistantActionType.SPEAK_ONLY)
            TriggerPhraseItem(
                id = entity.id,
                phrase = entity.phrase,
                language = entity.language,
                actionType = type,
                target = cryptoManager.decrypt(entity.encryptedTarget),
                value = cryptoManager.decrypt(entity.encryptedValue),
                description = entity.description,
                isEnabled = entity.isEnabled
            )
        }
    }

    val smartDevicesFlow: Flow<List<SmartDeviceItem>> = dao.observeSmartDevices().map { list ->
        list.map { entity ->
            SmartDeviceItem(
                id = entity.id,
                name = entity.name,
                nameMl = entity.nameMl,
                room = entity.room,
                deviceType = entity.deviceType,
                isOn = entity.isOn,
                levelValue = entity.levelValue,
                endpointUrl = entity.endpointUrl,
                authToken = cryptoManager.decrypt(entity.encryptedAuthToken),
                httpMethod = entity.httpMethod,
                isWebhookConnected = entity.isWebhookConnected
            )
        }
    }

    val commandLogsFlow: Flow<List<CommandLogItem>> = dao.observeCommandLogs().map { list ->
        list.map { entity ->
            CommandLogItem(
                id = entity.id,
                userText = cryptoManager.decrypt(entity.encryptedUserText),
                assistantReply = cryptoManager.decrypt(entity.encryptedAssistantReply),
                languageCode = entity.languageCode,
                sourceMode = entity.sourceMode,
                actionsSummary = entity.actionsSummary,
                timestamp = entity.timestamp
            )
        }
    }

    val localMediaFlow: Flow<List<LocalMediaEntity>> = dao.observeLocalMedia()

    val encryptedLogCountFlow: Flow<Int> = dao.observeCommandLogCount()

    fun getVaultStatus(recordCount: Int): VaultStatus = cryptoManager.getVaultStatus(recordCount)

    suspend fun ensureSeeded() {
        if (dao.getWorkflowsOnce().isEmpty()) {
            seedDefaultWorkflows()
        }
        if (dao.getTriggerPhrasesOnce().isEmpty()) {
            seedDefaultTriggers()
        }
        if (dao.getSmartDevicesOnce().isEmpty()) {
            seedDefaultSmartDevices()
        }
    }

    private suspend fun seedDefaultWorkflows() {
        val morningSteps = listOf(
            AssistantAction(AssistantActionType.SET_VOLUME_PERCENT, value = "70", label = "Media volume 70%"),
            AssistantAction(AssistantActionType.CONTROL_SMART_DEVICE, target = "Living Room Light", value = "on", label = "Living Room Light ON"),
            AssistantAction(AssistantActionType.CONTROL_SMART_DEVICE, target = "Kitchen Kettle", value = "on", label = "Kitchen Kettle ON"),
            AssistantAction(AssistantActionType.PLAY_SPOTIFY, query = "Malayalam morning acoustic", label = "Play Morning Playlist")
        )
        val focusSteps = listOf(
            AssistantAction(AssistantActionType.SET_VOLUME_PERCENT, value = "20", label = "Media volume 20%"),
            AssistantAction(AssistantActionType.CONTROL_SMART_DEVICE, target = "Desk Lamp", value = "on:45", label = "Desk Lamp 45%"),
            AssistantAction(AssistantActionType.CONTROL_SMART_DEVICE, target = "Smart TV", value = "off", label = "Smart TV OFF"),
            AssistantAction(AssistantActionType.OPEN_SETTINGS_PANEL, target = "sound", label = "Sound & DND Panel")
        )
        val cinemaSteps = listOf(
            AssistantAction(AssistantActionType.CONTROL_SMART_DEVICE, target = "Living Room Light", value = "on:15", label = "Dim Living Room 15%"),
            AssistantAction(AssistantActionType.CONTROL_SMART_DEVICE, target = "Smart TV", value = "on", label = "Smart TV ON"),
            AssistantAction(AssistantActionType.SET_VOLUME_PERCENT, value = "85", label = "Media volume 85%"),
            AssistantAction(AssistantActionType.PLAY_YOUTUBE, query = "Malayalam 4K trailer", label = "Launch YouTube")
        )
        val nightSteps = listOf(
            AssistantAction(AssistantActionType.TOGGLE_FLASHLIGHT, value = "off", label = "Flashlight OFF"),
            AssistantAction(AssistantActionType.CONTROL_SMART_DEVICE, target = "Living Room Light", value = "off", label = "Living Room Light OFF"),
            AssistantAction(AssistantActionType.CONTROL_SMART_DEVICE, target = "Bedroom AC", value = "on:23", label = "Bedroom AC 23°C"),
            AssistantAction(AssistantActionType.SET_ALARM, target = "07:00", value = "Morning Wakeup", label = "Set 7:00 AM Alarm")
        )

        dao.insertWorkflow(
            WorkflowEntity(
                name = "Morning Routine",
                nameMl = "പ്രഭാത ദിനചര്യ",
                triggerPhrase = "good morning",
                triggerPhraseMl = "സുപ്രഭാതം",
                description = "Sets volume 70%, switches on lights & kettle, starts morning music.",
                encryptedStepsJson = cryptoManager.encrypt(serializeActionsJson(morningSteps))
            )
        )
        dao.insertWorkflow(
            WorkflowEntity(
                name = "Deep Focus",
                nameMl = "ഫോക്കസ് മോഡ്",
                triggerPhrase = "focus mode",
                triggerPhraseMl = "ഫോക്കസ് മോഡ്",
                description = "Lowers volume, sets desk lamp to 45%, turns off TV, opens sound panel.",
                encryptedStepsJson = cryptoManager.encrypt(serializeActionsJson(focusSteps))
            )
        )
        dao.insertWorkflow(
            WorkflowEntity(
                name = "Movie Night",
                nameMl = "സിനിമ സമയം",
                triggerPhrase = "movie time",
                triggerPhraseMl = "സിനിമ സമയം",
                description = "Dims lights to 15%, powers Smart TV, boosts volume, opens YouTube.",
                encryptedStepsJson = cryptoManager.encrypt(serializeActionsJson(cinemaSteps))
            )
        )
        dao.insertWorkflow(
            WorkflowEntity(
                name = "Night Shutdown",
                nameMl = "രാത്രി മോഡ്",
                triggerPhrase = "good night",
                triggerPhraseMl = "ശുഭരാത്രി",
                description = "Turns off living room light & torch, cools bedroom AC to 23°C, sets 7 AM alarm.",
                encryptedStepsJson = cryptoManager.encrypt(serializeActionsJson(nightSteps))
            )
        )
    }

    private suspend fun seedDefaultTriggers() {
        val defaults = listOf(
            TriggerPhraseEntity(
                phrase = "ടോർച്ച് ഓൺ ചെയ്യൂ",
                language = "ML",
                actionType = AssistantActionType.TOGGLE_FLASHLIGHT.name,
                encryptedTarget = cryptoManager.encrypt("flashlight"),
                encryptedValue = cryptoManager.encrypt("on"),
                description = "Turns device flashlight ON (Malayalam trigger)"
            ),
            TriggerPhraseEntity(
                phrase = "യൂട്യൂബ് പാട്ട് വെക്കൂ",
                language = "ML",
                actionType = AssistantActionType.PLAY_YOUTUBE.name,
                encryptedTarget = cryptoManager.encrypt("youtube"),
                encryptedValue = cryptoManager.encrypt("Malayalam hit songs"),
                description = "Plays Malayalam hit songs on YouTube"
            ),
            TriggerPhraseEntity(
                phrase = "stealth mode",
                language = "EN",
                actionType = AssistantActionType.SET_VOLUME_PERCENT.name,
                encryptedTarget = cryptoManager.encrypt("media"),
                encryptedValue = cryptoManager.encrypt("0"),
                description = "Mutes media volume immediately"
            ),
            TriggerPhraseEntity(
                phrase = "spotify chill",
                language = "EN",
                actionType = AssistantActionType.PLAY_SPOTIFY.name,
                encryptedTarget = cryptoManager.encrypt("spotify"),
                encryptedValue = cryptoManager.encrypt("chill lofi Malayalam"),
                description = "Opens Spotify chill playlist"
            )
        )
        defaults.forEach { dao.insertTriggerPhrase(it) }
    }

    private suspend fun seedDefaultSmartDevices() {
        val devices = listOf(
            SmartDeviceEntity(
                name = "Living Room Light",
                nameMl = "ലിവിംഗ് റൂം ലൈറ്റ്",
                room = "Living Room",
                deviceType = "LIGHT",
                isOn = true,
                levelValue = 80
            ),
            SmartDeviceEntity(
                name = "Bedroom AC",
                nameMl = "ബെഡ്റൂം എസി",
                room = "Bedroom",
                deviceType = "AC",
                isOn = false,
                levelValue = 23
            ),
            SmartDeviceEntity(
                name = "Desk Lamp",
                nameMl = "ഡെസ്ക് ലാമ്പ്",
                room = "Workspace",
                deviceType = "LIGHT",
                isOn = true,
                levelValue = 65
            ),
            SmartDeviceEntity(
                name = "Smart TV",
                nameMl = "സ്മാർട്ട് ടിവി",
                room = "Living Room",
                deviceType = "TV",
                isOn = false,
                levelValue = 50
            ),
            SmartDeviceEntity(
                name = "Kitchen Kettle",
                nameMl = "കിച്ചൻ കെറ്റിൽ",
                room = "Kitchen",
                deviceType = "PLUG",
                isOn = false,
                levelValue = 100
            ),
            SmartDeviceEntity(
                name = "Ceiling Fan",
                nameMl = "സീലിംഗ് ഫാൻ",
                room = "Bedroom",
                deviceType = "FAN",
                isOn = true,
                levelValue = 60
            )
        )
        devices.forEach { dao.insertSmartDevice(it) }
    }

    suspend fun addWorkflow(
        name: String,
        nameMl: String,
        triggerPhrase: String,
        triggerPhraseMl: String,
        description: String,
        steps: List<AssistantAction>
    ) {
        dao.insertWorkflow(
            WorkflowEntity(
                name = name.trim(),
                nameMl = nameMl.trim().ifEmpty { name.trim() },
                triggerPhrase = triggerPhrase.trim().lowercase(),
                triggerPhraseMl = triggerPhraseMl.trim(),
                description = description.trim(),
                encryptedStepsJson = cryptoManager.encrypt(serializeActionsJson(steps))
            )
        )
    }

    suspend fun markWorkflowExecuted(workflowId: Long) {
        val current = dao.getWorkflowsOnce().find { it.id == workflowId } ?: return
        dao.updateWorkflow(
            current.copy(
                runCount = current.runCount + 1,
                lastRunAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleWorkflowEnabled(workflowId: Long, enabled: Boolean) {
        val current = dao.getWorkflowsOnce().find { it.id == workflowId } ?: return
        dao.updateWorkflow(current.copy(isEnabled = enabled))
    }

    suspend fun deleteWorkflow(workflowId: Long) {
        dao.deleteWorkflowById(workflowId)
    }

    suspend fun addTriggerPhrase(
        phrase: String,
        language: String,
        actionType: AssistantActionType,
        target: String,
        value: String,
        description: String
    ) {
        dao.insertTriggerPhrase(
            TriggerPhraseEntity(
                phrase = phrase.trim(),
                language = language,
                actionType = actionType.name,
                encryptedTarget = cryptoManager.encrypt(target.trim()),
                encryptedValue = cryptoManager.encrypt(value.trim()),
                description = description.trim()
            )
        )
    }

    suspend fun deleteTriggerPhrase(id: Long) {
        dao.deleteTriggerPhraseById(id)
    }

    suspend fun saveSmartDevice(device: SmartDeviceItem) {
        val entity = SmartDeviceEntity(
            id = device.id,
            name = device.name.trim(),
            nameMl = device.nameMl.trim().ifEmpty { device.name.trim() },
            room = device.room.trim().ifEmpty { "Home" },
            deviceType = device.deviceType,
            isOn = device.isOn,
            levelValue = device.levelValue,
            endpointUrl = device.endpointUrl.trim(),
            encryptedAuthToken = cryptoManager.encrypt(device.authToken.trim()),
            httpMethod = device.httpMethod,
            isWebhookConnected = device.endpointUrl.isNotBlank()
        )
        dao.insertSmartDevice(entity)
    }

    suspend fun updateSmartDeviceState(id: Long, isOn: Boolean, levelValue: Int? = null) {
        val current = dao.getSmartDevicesOnce().find { it.id == id } ?: return
        dao.updateSmartDevice(
            current.copy(
                isOn = isOn,
                levelValue = levelValue ?: current.levelValue
            )
        )
    }

    suspend fun deleteSmartDevice(id: Long) {
        dao.deleteSmartDeviceById(id)
    }

    suspend fun getSmartDevicesSnapshot(): List<SmartDeviceItem> {
        return dao.getSmartDevicesOnce().map { entity ->
            SmartDeviceItem(
                id = entity.id,
                name = entity.name,
                nameMl = entity.nameMl,
                room = entity.room,
                deviceType = entity.deviceType,
                isOn = entity.isOn,
                levelValue = entity.levelValue,
                endpointUrl = entity.endpointUrl,
                authToken = cryptoManager.decrypt(entity.encryptedAuthToken),
                httpMethod = entity.httpMethod,
                isWebhookConnected = entity.isWebhookConnected
            )
        }
    }

    suspend fun getWorkflowsSnapshot(): List<WorkflowItem> {
        return dao.getWorkflowsOnce().map { entity ->
            WorkflowItem(
                id = entity.id,
                name = entity.name,
                nameMl = entity.nameMl,
                triggerPhrase = entity.triggerPhrase,
                triggerPhraseMl = entity.triggerPhraseMl,
                description = entity.description,
                steps = parseActionsJson(cryptoManager.decrypt(entity.encryptedStepsJson)),
                isEnabled = entity.isEnabled,
                runCount = entity.runCount,
                lastRunAt = entity.lastRunAt
            )
        }
    }

    suspend fun getTriggerPhrasesSnapshot(): List<TriggerPhraseItem> {
        return dao.getTriggerPhrasesOnce().map { entity ->
            TriggerPhraseItem(
                id = entity.id,
                phrase = entity.phrase,
                language = entity.language,
                actionType = runCatching { AssistantActionType.valueOf(entity.actionType) }
                    .getOrDefault(AssistantActionType.SPEAK_ONLY),
                target = cryptoManager.decrypt(entity.encryptedTarget),
                value = cryptoManager.decrypt(entity.encryptedValue),
                description = entity.description,
                isEnabled = entity.isEnabled
            )
        }
    }

    suspend fun logEncryptedInteraction(
        userText: String,
        assistantReply: String,
        languageCode: String,
        sourceMode: String,
        actionsSummary: String
    ) {
        dao.insertCommandLog(
            CommandLogEntity(
                encryptedUserText = cryptoManager.encrypt(userText),
                encryptedAssistantReply = cryptoManager.encrypt(assistantReply),
                languageCode = languageCode,
                sourceMode = sourceMode,
                actionsSummary = actionsSummary
            )
        )
    }

    suspend fun clearCommandLogs() = dao.clearCommandLogs()

    suspend fun addLocalMedia(item: LocalMediaEntity) = dao.insertLocalMedia(item)

    suspend fun deleteLocalMedia(id: Long) = dao.deleteLocalMediaById(id)

    suspend fun getLocalMediaSnapshot(): List<LocalMediaEntity> = dao.getLocalMediaOnce()

    private fun serializeActionsJson(actions: List<AssistantAction>): String {
        val array = JSONArray()
        actions.forEach { action ->
            val obj = JSONObject().apply {
                put("type", action.type.name)
                put("target", action.target)
                put("value", action.value)
                put("query", action.query)
                put("label", action.label)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun parseActionsJson(json: String): List<AssistantAction> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { idx ->
                val obj = array.optJSONObject(idx) ?: return@mapNotNull null
                val type = runCatching {
                    AssistantActionType.valueOf(obj.optString("type"))
                }.getOrNull() ?: return@mapNotNull null
                AssistantAction(
                    type = type,
                    target = obj.optString("target"),
                    value = obj.optString("value"),
                    query = obj.optString("query"),
                    label = obj.optString("label")
                )
            }
        }.getOrDefault(emptyList())
    }
}
