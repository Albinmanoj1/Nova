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
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WindPower
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.control.DeviceTelemetry
import com.example.data.local.SmartDeviceItem
import com.example.ui.theme.MalayalamFamily
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlScreen(
    telemetry: DeviceTelemetry,
    smartDevices: List<SmartDeviceItem>,
    onToggleFlashlight: () -> Unit,
    onSetVolumePercent: (Int) -> Unit,
    onOpenSettingsPanel: (String) -> Unit,
    onSetQuickAlarm: () -> Unit,
    onToggleSmartDevice: (SmartDeviceItem) -> Unit,
    onSetSmartDeviceLevel: (SmartDeviceItem, Int) -> Unit,
    onSaveSmartDevice: (SmartDeviceItem) -> Unit,
    onDeleteSmartDevice: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingDevice by remember { mutableStateOf<SmartDeviceItem?>(null) }
    var sliderVolume by remember(telemetry.mediaVolumePercent) { mutableIntStateOf(telemetry.mediaVolumePercent) }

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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Device & System Control", style = MaterialTheme.typography.headlineSmall)

                // System Hardware Controls Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Filled.FlashlightOn,
                                    contentDescription = null,
                                    tint = if (telemetry.isFlashlightOn) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column {
                                    Text("Flashlight / ടോർച്ച്", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (telemetry.hasFlashlightHardware) {
                                            if (telemetry.isFlashlightOn) "Active" else "Off"
                                        } else {
                                            "No flash hardware detected"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = telemetry.isFlashlightOn,
                                onCheckedChange = { onToggleFlashlight() },
                                modifier = Modifier.testTag("device_flashlight_switch")
                            )
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("Media Volume", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    text = "$sliderVolume%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = sliderVolume.toFloat(),
                                onValueChange = { sliderVolume = it.roundToInt() },
                                onValueChangeFinished = { onSetVolumePercent(sliderVolume) },
                                valueRange = 0f..100f,
                                modifier = Modifier.testTag("device_volume_slider")
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(onClick = { onOpenSettingsPanel("wifi") }) {
                                Icon(Icons.Filled.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Wi-Fi")
                            }
                            FilledTonalButton(onClick = { onOpenSettingsPanel("bluetooth") }) {
                                Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Bluetooth")
                            }
                            FilledTonalButton(onClick = { onOpenSettingsPanel("display") }) {
                                Icon(Icons.Filled.Brightness6, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Display")
                            }
                            FilledTonalButton(onClick = { onOpenSettingsPanel("battery") }) {
                                Icon(Icons.Filled.BatterySaver, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Battery")
                            }
                            FilledTonalButton(onClick = { onOpenSettingsPanel("settings") }) {
                                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Settings")
                            }
                            FilledTonalButton(onClick = onSetQuickAlarm) {
                                Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Alarm 07:00")
                            }
                        }
                    }
                }
            }
        }

        // Smart Home Header
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Smart Home Devices", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Direct toggle or LAN Home Assistant / Webhook HTTP control",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        editingDevice = SmartDeviceItem(
                            id = 0,
                            name = "",
                            nameMl = "",
                            room = "Living Room",
                            deviceType = "LIGHT",
                            isOn = false,
                            levelValue = 80,
                            endpointUrl = "",
                            authToken = "",
                            httpMethod = "POST",
                            isWebhookConnected = false
                        )
                    },
                    modifier = Modifier.testTag("add_smart_device_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Device")
                }
            }
        }

        items(smartDevices, key = { "dev_${it.id}" }) { device ->
            SmartDeviceCard(
                device = device,
                onToggle = { onToggleSmartDevice(device) },
                onLevelChange = { level -> onSetSmartDeviceLevel(device, level) },
                onEdit = { editingDevice = device },
                onDelete = { onDeleteSmartDevice(device.id) }
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    editingDevice?.let { current ->
        SmartDeviceEditorDialog(
            initial = current,
            onDismiss = { editingDevice = null },
            onSave = { updated ->
                onSaveSmartDevice(updated)
                editingDevice = null
            }
        )
    }
}

@Composable
private fun SmartDeviceCard(
    device: SmartDeviceItem,
    onToggle: () -> Unit,
    onLevelChange: (Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var localLevel by remember(device.id, device.levelValue) { mutableIntStateOf(device.levelValue) }

    val icon = when (device.deviceType) {
        "AC" -> Icons.Filled.AcUnit
        "TV" -> Icons.Filled.Tv
        "FAN" -> Icons.Filled.WindPower
        "PLUG" -> Icons.Filled.Power
        else -> Icons.Filled.Lightbulb
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (device.isOn) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            }
        ),
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .testTag("smart_device_card_${device.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (device.isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column {
                        Text(device.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${device.nameMl} • ${device.room}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = MalayalamFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = device.isOn,
                    onCheckedChange = { onToggle() },
                    modifier = Modifier.testTag("smart_device_switch_${device.id}")
                )
            }

            if (device.deviceType in listOf("LIGHT", "FAN", "AC", "TV")) {
                val isAc = device.deviceType == "AC"
                val range = if (isAc) 16f..30f else 0f..100f
                val unit = if (isAc) "°C" else "%"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Slider(
                        value = localLevel.toFloat().coerceIn(range.start, range.endInclusive),
                        onValueChange = { localLevel = it.roundToInt() },
                        onValueChangeFinished = { onLevelChange(localLevel) },
                        valueRange = range,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$localLevel$unit",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (device.isWebhookConnected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (device.isWebhookConnected) "LAN WEBHOOK" else "LOCAL NODE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (device.isWebhookConnected) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "Configure ${device.name}")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${device.name}")
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartDeviceEditorDialog(
    initial: SmartDeviceItem,
    onDismiss: () -> Unit,
    onSave: (SmartDeviceItem) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var nameMl by remember { mutableStateOf(initial.nameMl) }
    var room by remember { mutableStateOf(initial.room) }
    var deviceType by remember { mutableStateOf(initial.deviceType) }
    var endpointUrl by remember { mutableStateOf(initial.endpointUrl) }
    var authToken by remember { mutableStateOf(initial.authToken) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Add Smart Home Device" else "Configure ${initial.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Device Name (EN)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nameMl,
                    onValueChange = { nameMl = it },
                    label = { Text("Device Name (മലയാളം)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Room") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LIGHT", "AC", "FAN", "TV", "PLUG").forEach { type ->
                        FilterChip(
                            selected = deviceType == type,
                            onClick = { deviceType = type },
                            label = { Text(type) }
                        )
                    }
                }
                OutlinedTextField(
                    value = endpointUrl,
                    onValueChange = { endpointUrl = it },
                    label = { Text("LAN Webhook / Home Assistant URL (optional)") },
                    placeholder = { Text("http://192.168.1.50:8123/api/services/...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = authToken,
                    onValueChange = { authToken = it },
                    label = { Text("Bearer Token (AES-256 Encrypted)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        initial.copy(
                            name = name,
                            nameMl = nameMl,
                            room = room,
                            deviceType = deviceType,
                            endpointUrl = endpointUrl,
                            authToken = authToken,
                            isWebhookConnected = endpointUrl.isNotBlank()
                        )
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
