package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.AssistantAction
import com.example.ai.AssistantActionType
import com.example.data.local.TriggerPhraseItem
import com.example.data.local.WorkflowItem
import com.example.ui.theme.MalayalamFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkflowsScreen(
    workflows: List<WorkflowItem>,
    triggers: List<TriggerPhraseItem>,
    onRunWorkflow: (WorkflowItem) -> Unit,
    onToggleWorkflow: (Long, Boolean) -> Unit,
    onAddWorkflow: (String, String, String, String, String, List<AssistantAction>) -> Unit,
    onDeleteWorkflow: (Long) -> Unit,
    onAddTrigger: (String, String, AssistantActionType, String, String, String) -> Unit,
    onDeleteTrigger: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddWorkflowDialog by remember { mutableStateOf(false) }
    var showAddTriggerDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Automated Workflows", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Offline-ready multi-step routines triggered by voice",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showAddWorkflowDialog = true },
                        modifier = Modifier.testTag("add_workflow_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Workflow")
                    }
                }
            }
        }

        items(workflows, key = { "wf_${it.id}" }) { wf ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .testTag("workflow_card_${wf.id}")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(wf.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    wf.nameMl,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = MalayalamFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Switch(
                            checked = wf.isEnabled,
                            onCheckedChange = { onToggleWorkflow(wf.id, it) }
                        )
                    }

                    Text(
                        text = wf.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "EN: \"${wf.triggerPhrase}\"",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (wf.triggerPhraseMl.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "ML: \"${wf.triggerPhraseMl}\"",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = MalayalamFamily,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        wf.steps.forEach { step ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = step.label.ifBlank { step.type.name },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Executed ${wf.runCount}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onDeleteWorkflow(wf.id) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete workflow ${wf.name}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { onRunWorkflow(wf) },
                                modifier = Modifier.testTag("run_workflow_${wf.id}")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Run")
                            }
                        }
                    }
                }
            }
        }

        // Custom Voice Trigger Words Header
        item {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Custom Voice Trigger Words", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Instant English & മലയാളം phrase shortcuts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = { showAddTriggerDialog = true },
                    modifier = Modifier.testTag("add_trigger_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Trigger")
                }
            }
        }

        items(triggers, key = { "tr_${it.id}" }) { trigger ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Filled.RecordVoiceOver,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column {
                            Text(
                                text = "\"${trigger.phrase}\"",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = if (trigger.language == "ML") MalayalamFamily else null
                            )
                            Text(
                                text = "${trigger.language} • ${trigger.description.ifBlank { trigger.actionType.name }}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { onDeleteTrigger(trigger.id) }) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Delete trigger ${trigger.phrase}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAddWorkflowDialog) {
        AddWorkflowDialog(
            onDismiss = { showAddWorkflowDialog = false },
            onSave = { name, nameMl, trigEn, trigMl, desc, steps ->
                onAddWorkflow(name, nameMl, trigEn, trigMl, desc, steps)
                showAddWorkflowDialog = false
            }
        )
    }

    if (showAddTriggerDialog) {
        AddTriggerDialog(
            onDismiss = { showAddTriggerDialog = false },
            onSave = { phrase, lang, actionType, target, value, desc ->
                onAddTrigger(phrase, lang, actionType, target, value, desc)
                showAddTriggerDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddWorkflowDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, List<AssistantAction>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var nameMl by remember { mutableStateOf("") }
    var triggerEn by remember { mutableStateOf("") }
    var triggerMl by remember { mutableStateOf("") }

    val availableStepPresets = remember {
        listOf(
            AssistantAction(AssistantActionType.TOGGLE_FLASHLIGHT, value = "on", label = "Flashlight ON"),
            AssistantAction(AssistantActionType.SET_VOLUME_PERCENT, target = "media", value = "80", label = "Volume 80%"),
            AssistantAction(AssistantActionType.CONTROL_SMART_DEVICE, target = "Living Room Light", value = "on", label = "Living Room Light ON"),
            AssistantAction(AssistantActionType.CONTROL_SMART_DEVICE, target = "Bedroom AC", value = "on:22", label = "Bedroom AC 22°C"),
            AssistantAction(AssistantActionType.PLAY_SPOTIFY, query = "Malayalam hits", label = "Play Spotify Hits"),
            AssistantAction(AssistantActionType.PLAY_YOUTUBE, query = "Malayalam music", label = "Open YouTube"),
            AssistantAction(AssistantActionType.OPEN_SETTINGS_PANEL, target = "wifi", label = "Wi-Fi Panel")
        )
    }
    val selectedSteps = remember { mutableStateListOf<AssistantAction>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Encrypted Workflow") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Workflow Name (EN)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nameMl,
                    onValueChange = { nameMl = it },
                    label = { Text("Workflow Name (മലയാളം)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = triggerEn,
                    onValueChange = { triggerEn = it },
                    label = { Text("Voice Trigger (EN)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = triggerMl,
                    onValueChange = { triggerMl = it },
                    label = { Text("Voice Trigger (ML)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Select Steps:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableStepPresets.forEach { preset ->
                        val selected = selectedSteps.contains(preset)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (selected) selectedSteps.remove(preset) else selectedSteps.add(preset)
                            },
                            label = { Text(preset.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && triggerEn.isNotBlank() && selectedSteps.isNotEmpty(),
                onClick = {
                    onSave(
                        name,
                        nameMl,
                        triggerEn,
                        triggerMl,
                        "${selectedSteps.size}-step custom automated workflow",
                        selectedSteps.toList()
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTriggerDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, AssistantActionType, String, String, String) -> Unit
) {
    var phrase by remember { mutableStateOf("") }
    var language by remember { mutableStateOf("ML") }
    var selectedType by remember { mutableStateOf(AssistantActionType.PLAY_YOUTUBE) }
    var target by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }

    val actionChoices = remember {
        listOf(
            AssistantActionType.PLAY_YOUTUBE to "YouTube",
            AssistantActionType.PLAY_SPOTIFY to "Spotify",
            AssistantActionType.TOGGLE_FLASHLIGHT to "Flashlight",
            AssistantActionType.SET_VOLUME_PERCENT to "Volume %",
            AssistantActionType.CONTROL_SMART_DEVICE to "Smart Device",
            AssistantActionType.OPEN_SETTINGS_PANEL to "Settings"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Trigger Word") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    label = { Text("Spoken Phrase (EN or മലയാളം)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("EN", "ML").forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { language = lang },
                            label = { Text(if (lang == "ML") "മലയാളം" else "English") }
                        )
                    }
                }
                Text("Action:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    actionChoices.forEach { (type, title) ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(title) }
                        )
                    }
                }
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("Target (e.g. Living Room Light / wifi)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("Query or Value (e.g. song name / on / 80)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = phrase.isNotBlank(),
                onClick = {
                    val desc = "${selectedType.name.replace('_', ' ').lowercase()} ${value.ifBlank { target }}".trim()
                    onSave(phrase, language, selectedType, target, value, desc)
                }
            ) {
                Text("Save Trigger")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
