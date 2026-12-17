package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "workflows")
data class WorkflowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val nameMl: String,
    val triggerPhrase: String,
    val triggerPhraseMl: String,
    val description: String,
    val encryptedStepsJson: String,
    val isEnabled: Boolean = true,
    val runCount: Int = 0,
    val lastRunAt: Long = 0L
)

@Entity(tableName = "trigger_phrases")
data class TriggerPhraseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val phrase: String,
    val language: String, // "EN", "ML", "BOTH"
    val actionType: String,
    val encryptedTarget: String,
    val encryptedValue: String,
    val description: String,
    val isEnabled: Boolean = true
)

@Entity(tableName = "smart_devices")
data class SmartDeviceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val nameMl: String,
    val room: String,
    val deviceType: String, // LIGHT, AC, PLUG, TV, FAN, LOCK
    val isOn: Boolean = false,
    val levelValue: Int = 80,
    val endpointUrl: String = "",
    val encryptedAuthToken: String = "",
    val httpMethod: String = "POST",
    val isWebhookConnected: Boolean = false
)

@Entity(tableName = "command_logs")
data class CommandLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val encryptedUserText: String,
    val encryptedAssistantReply: String,
    val languageCode: String,
    val sourceMode: String,
    val actionsSummary: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_media")
data class LocalMediaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val uriString: String,
    val mimeType: String,
    val category: String, // AUDIO, VIDEO, DOCUMENT, OTHER
    val sizeBytes: Long = 0L,
    val addedAt: Long = System.currentTimeMillis()
)
