package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NovaDao {

    // Workflows
    @Query("SELECT * FROM workflows ORDER BY id ASC")
    fun observeWorkflows(): Flow<List<WorkflowEntity>>

    @Query("SELECT * FROM workflows")
    suspend fun getWorkflowsOnce(): List<WorkflowEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkflow(workflow: WorkflowEntity): Long

    @Update
    suspend fun updateWorkflow(workflow: WorkflowEntity)

    @Query("DELETE FROM workflows WHERE id = :id")
    suspend fun deleteWorkflowById(id: Long)

    // Custom Trigger Phrases
    @Query("SELECT * FROM trigger_phrases ORDER BY id DESC")
    fun observeTriggerPhrases(): Flow<List<TriggerPhraseEntity>>

    @Query("SELECT * FROM trigger_phrases")
    suspend fun getTriggerPhrasesOnce(): List<TriggerPhraseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTriggerPhrase(trigger: TriggerPhraseEntity): Long

    @Update
    suspend fun updateTriggerPhrase(trigger: TriggerPhraseEntity)

    @Query("DELETE FROM trigger_phrases WHERE id = :id")
    suspend fun deleteTriggerPhraseById(id: Long)

    // Smart Home Devices
    @Query("SELECT * FROM smart_devices ORDER BY room ASC, id ASC")
    fun observeSmartDevices(): Flow<List<SmartDeviceEntity>>

    @Query("SELECT * FROM smart_devices")
    suspend fun getSmartDevicesOnce(): List<SmartDeviceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSmartDevice(device: SmartDeviceEntity): Long

    @Update
    suspend fun updateSmartDevice(device: SmartDeviceEntity)

    @Query("DELETE FROM smart_devices WHERE id = :id")
    suspend fun deleteSmartDeviceById(id: Long)

    // Encrypted Command Logs
    @Query("SELECT * FROM command_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeCommandLogs(): Flow<List<CommandLogEntity>>

    @Query("SELECT COUNT(*) FROM command_logs")
    fun observeCommandLogCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommandLog(log: CommandLogEntity): Long

    @Query("DELETE FROM command_logs")
    suspend fun clearCommandLogs()

    // Local Media / File Manager Index
    @Query("SELECT * FROM local_media ORDER BY addedAt DESC")
    fun observeLocalMedia(): Flow<List<LocalMediaEntity>>

    @Query("SELECT * FROM local_media")
    suspend fun getLocalMediaOnce(): List<LocalMediaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocalMedia(item: LocalMediaEntity): Long

    @Query("DELETE FROM local_media WHERE id = :id")
    suspend fun deleteLocalMediaById(id: Long)

    @Query("DELETE FROM local_media WHERE uriString = :uriString")
    suspend fun deleteLocalMediaByUri(uriString: String)
}
