package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ai.LanguageMode
import com.example.ai.ResponseSource
import com.example.control.DeviceTelemetry
import com.example.data.local.UserPreferences
import com.example.ui.AssistantUiState
import com.example.ui.components.JarvisOrb
import com.example.ui.theme.MalayalamFamily
import com.example.voice.VoiceListeningState

@Composable
fun CoreScreen(
    assistantState: AssistantUiState,
    preferences: UserPreferences,
    telemetry: DeviceTelemetry,
    listeningState: VoiceListeningState,
    partialTranscript: String,
    audioLevel: Float,
    voiceStatusMessage: String,
    inputText: String,
    onInputTextChange: (String) -> Unit,
    onSubmitCommand: (String) -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onLanguageSelected: (LanguageMode) -> Unit,
    onToggleHandsFree: (Boolean) -> Unit,
    onToggleOffline: (Boolean) -> Unit,
    onOpenVaultSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var micPermissionError by remember { mutableStateOf<String?>(null) }
    var pendingHandsFreeRequest by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionError = null
            if (pendingHandsFreeRequest) {
                pendingHandsFreeRequest = false
                onToggleHandsFree(true)
            } else {
                onStartListening()
            }
        } else {
            pendingHandsFreeRequest = false
            micPermissionError = "Microphone permission denied. You can grant it in Settings or type commands below."
        }
    }

    fun requestMicAndRun(handsFree: Boolean) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            micPermissionError = null
            if (handsFree) {
                onToggleHandsFree(!preferences.handsFreeWakeLoop)
            } else {
                if (listeningState == VoiceListeningState.LISTENING) {
                    onStopListening()
                } else {
                    onStartListening()
                }
            }
        } else {
            pendingHandsFreeRequest = handsFree
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val quickPrompts = remember {
        listOf(
            "ടോർച്ച് ഓൺ ചെയ്യൂ" to "Flashlight ON (ML)",
            "യൂട്യൂബിൽ മലയാളം പാട്ട് വെക്കൂ" to "YouTube Malayalam",
            "Play Aavesham on Spotify" to "Spotify",
            "Turn on Living Room Light" to "Smart Home",
            "Good morning" to "Morning Workflow",
            "വൈഫൈ സെറ്റിംഗ്സ് തുറക്കൂ" to "Wi-Fi Settings (ML)"
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Telemetry & Security Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "NOVA ASSIST",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Bilingual EN • മലയാളം Command Core",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (preferences.offlineOnly || !telemetry.isNetworkConnected) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onToggleOffline(!preferences.offlineOnly) }
                            .testTag("offline_mode_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (preferences.offlineOnly) Icons.Filled.WifiOff else Icons.Filled.Bolt,
                                contentDescription = "Toggle offline mode",
                                tint = if (preferences.offlineOnly || !telemetry.isNetworkConnected) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when {
                                    preferences.offlineOnly -> "OFFLINE"
                                    telemetry.isNetworkConnected -> "AI READY"
                                    else -> "NO NET"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (preferences.offlineOnly || !telemetry.isNetworkConnected) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                }
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenVaultSheet,
                        modifier = Modifier.testTag("vault_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = "Open Encryption Vault & Settings",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Hero Orb Stage with HUD Backdrop
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = MaterialTheme.shapes.large
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hud_backdrop),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .alpha(0.30f)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.25f),
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Status Badges Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(
                            icon = Icons.Filled.Lock,
                            text = "E2EE AES-256",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        StatusBadge(
                            icon = Icons.Filled.Hearing,
                            text = if (preferences.handsFreeWakeLoop) "WAKE ACTIVE" else "NO SIGN-UP",
                            tint = if (preferences.handsFreeWakeLoop) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                        )
                    }

                    JarvisOrb(
                        listeningState = listeningState,
                        isThinking = assistantState is AssistantUiState.Thinking || assistantState is AssistantUiState.Streaming,
                        audioLevel = audioLevel,
                        onClick = { requestMicAndRun(handsFree = false) }
                    )

                    Text(
                        text = when {
                            partialTranscript.isNotBlank() && listeningState == VoiceListeningState.LISTENING -> "\"$partialTranscript\""
                            voiceStatusMessage.isNotBlank() && listeningState != VoiceListeningState.IDLE -> voiceStatusMessage
                            preferences.handsFreeWakeLoop -> "Say \"${preferences.primaryWakeWordEn}\" or \"${preferences.primaryWakeWordMl}\""
                            else -> "Tap orb to speak in English or മലയാളം"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    // Language & Hands-Free Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LanguageMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.languageMode == mode,
                                onClick = { onLanguageSelected(mode) },
                                label = {
                                    Text(
                                        text = if (mode == LanguageMode.MALAYALAM) "മലയാളം" else mode.label,
                                        fontFamily = if (mode == LanguageMode.MALAYALAM) MalayalamFamily else null
                                    )
                                },
                                leadingIcon = if (preferences.languageMode == mode) {
                                    { Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("lang_chip_${mode.name.lowercase()}")
                            )
                        }

                        FilterChip(
                            selected = preferences.handsFreeWakeLoop,
                            onClick = { requestMicAndRun(handsFree = true) },
                            label = { Text("Hands-Free") },
                            leadingIcon = {
                                Icon(Icons.Filled.Hearing, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.testTag("hands_free_chip")
                        )
                    }
                }
            }

            if (micPermissionError != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = micPermissionError.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Assistant Output Card
            AnimatedVisibility(visible = assistantState !is AssistantUiState.Idle) {
                when (assistantState) {
                    is AssistantUiState.Thinking -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Processing: \"${assistantState.userCommand}\"",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    is AssistantUiState.Streaming -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "GEMINI STREAM • \"${assistantState.userCommand}\"",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text(
                                    text = "Synthesizing bilingual action plan...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is AssistantUiState.Ready -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                    MaterialTheme.shapes.medium
                                )
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "\"${assistantState.userCommand}\"",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    val sourceBadge = when (assistantState.response.source) {
                                        ResponseSource.GEMINI_CLOUD -> "GEMINI AI"
                                        ResponseSource.OFFLINE_ENGINE -> "OFFLINE"
                                        ResponseSource.WORKFLOW_RUNNER -> "WORKFLOW"
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = sourceBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = assistantState.response.replyText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = if (assistantState.response.spokenLanguage == "ml") MalayalamFamily else null,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                assistantState.outcomes.forEach { outcome ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (outcome.success) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                            contentDescription = null,
                                            tint = if (outcome.success) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = outcome.summary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is AssistantUiState.Error -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Command Failed: \"${assistantState.userCommand}\"",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = assistantState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    AssistantUiState.Idle -> Unit
                }
            }

            // Bilingual Quick Prompts
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Quick Voice & Text Commands (EN / മലയാളം)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickPrompts.forEachIndexed { idx, (command, _) ->
                        AssistChip(
                            onClick = { onSubmitCommand(command) },
                            label = {
                                Text(
                                    text = command,
                                    fontFamily = if (command.any { it in '\u0D00'..'\u0D7F' }) MalayalamFamily else null
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                labelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("quick_prompt_chip_$idx")
                        )
                    }
                }
            }

            // Command Input Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputTextChange,
                    placeholder = {
                        Text("Ask Nova in English or മലയാളം...")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSubmitCommand(inputText) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("command_input_field")
                )

                FilledIconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSubmitCommand(inputText)
                        } else {
                            requestMicAndRun(handsFree = false)
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (listeningState == VoiceListeningState.LISTENING) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .testTag("send_or_mic_button")
                ) {
                    Icon(
                        imageVector = when {
                            inputText.isNotBlank() -> Icons.AutoMirrored.Filled.Send
                            listeningState == VoiceListeningState.LISTENING -> Icons.Filled.Stop
                            else -> Icons.Filled.Mic
                        },
                        contentDescription = if (inputText.isNotBlank()) "Send command" else "Voice input"
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun StatusBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: androidx.compose.ui.graphics.Color
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
            Text(text = text, style = MaterialTheme.typography.labelSmall, color = tint)
        }
    }
}
