package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.CommandLogItem
import com.example.data.local.UserPreferences
import com.example.security.VaultStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultSettingsSheet(
    vaultStatus: VaultStatus,
    preferences: UserPreferences,
    malayalamVoiceReady: Boolean,
    commandLogs: List<CommandLogItem>,
    onToggleOfflineOnly: (Boolean) -> Unit,
    onToggleTts: (Boolean) -> Unit,
    onSaveWakeWords: (String, String) -> Unit,
    onClearLogs: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var wakeEn by remember(preferences.primaryWakeWordEn) { mutableStateOf(preferences.primaryWakeWordEn) }
    var wakeMl by remember(preferences.primaryWakeWordMl) { mutableStateOf(preferences.primaryWakeWordMl) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = "Encryption Vault",
                    tint = MaterialTheme.colorScheme.secondary
                )
                Column {
                    Text(
                        text = "Privacy & E2EE Vault",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Zero sign-up • Local Keystore AES-256-GCM",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // Keystore Details Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${vaultStatus.algorithm} • ${vaultStatus.providerName}",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "Key Alias: ${vaultStatus.alias}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Fingerprint: ${vaultStatus.fingerprint}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Encrypted Vault Logs: ${vaultStatus.encryptedRecordCount} • Hardware-backed: ${if (vaultStatus.isHardwareKeystore) "Active" else "Software AES"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Core Toggles
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.WifiOff, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Column {
                                Text("Offline-Only Engine", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Execute device, media, smart home & Malayalam rules locally",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = preferences.offlineOnly,
                            onCheckedChange = onToggleOfflineOnly,
                            modifier = Modifier.testTag("vault_offline_switch")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Spoken Voice Replies (TTS)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (malayalamVoiceReady) "English + Malayalam (ml-IN) voice ready"
                                    else "English voice ready (ml-IN pack optional in Android TTS settings)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = preferences.ttsEnabled,
                            onCheckedChange = onToggleTts,
                            modifier = Modifier.testTag("vault_tts_switch")
                        )
                    }
                }
            }

            // Custom Wake Words
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Hands-Free Wake Phrases", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = wakeEn,
                        onValueChange = { wakeEn = it },
                        label = { Text("English Wake Phrase") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("wake_word_en_input")
                    )
                    OutlinedTextField(
                        value = wakeMl,
                        onValueChange = { wakeMl = it },
                        label = { Text("Malayalam Wake Phrase (മലയാളം)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("wake_word_ml_input")
                    )
                    Button(
                        onClick = { onSaveWakeWords(wakeEn, wakeMl) },
                        modifier = Modifier.fillMaxWidth().testTag("save_wake_words_button")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Save Wake Phrases")
                    }
                }
            }

            // Encrypted Interaction History
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Encrypted Command History", style = MaterialTheme.typography.titleMedium)
                if (commandLogs.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onClearLogs,
                        modifier = Modifier.testTag("wipe_logs_button")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Clear logs", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Wipe")
                    }
                }
            }

            if (commandLogs.isEmpty()) {
                Text(
                    text = "No encrypted logs yet. Speak or type a command to record encrypted history.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                commandLogs.take(8).forEach { log ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(log.userText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(log.assistantReply, style = MaterialTheme.typography.bodyMedium)
                            if (log.actionsSummary.isNotBlank()) {
                                Text(
                                    text = "${log.sourceMode} • ${log.actionsSummary}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
