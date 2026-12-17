package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DevicesOther
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.ui.NavTab
import com.example.ui.NovaViewModel
import com.example.ui.components.VaultSettingsSheet
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.CoreScreen
import com.example.ui.screens.MediaFilesScreen
import com.example.ui.screens.WorkflowsScreen
import com.example.ui.theme.NovaAssistTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            NovaAssistTheme {
                NovaAssistApp()
            }
        }
    }
}

@Composable
fun NovaAssistApp(
    viewModel: NovaViewModel = viewModel()
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val assistantState by viewModel.assistantState.collectAsStateWithLifecycle()
    val preferences by viewModel.userPreferences.collectAsStateWithLifecycle()
    val telemetry by viewModel.deviceTelemetry.collectAsStateWithLifecycle()
    val listeningState by viewModel.listeningState.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val voiceStatusMessage by viewModel.voiceStatusMessage.collectAsStateWithLifecycle()
    val malayalamVoiceReady by viewModel.malayalamVoiceReady.collectAsStateWithLifecycle()
    val inputText by viewModel.inputText.collectAsStateWithLifecycle()
    val workflows by viewModel.workflows.collectAsStateWithLifecycle()
    val triggers by viewModel.triggerPhrases.collectAsStateWithLifecycle()
    val smartDevices by viewModel.smartDevices.collectAsStateWithLifecycle()
    val localMedia by viewModel.localMedia.collectAsStateWithLifecycle()
    val mediaFilter by viewModel.mediaFilterCategory.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val vaultStatus by viewModel.vaultStatus.collectAsStateWithLifecycle()
    val commandLogs by viewModel.commandLogs.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var showVaultSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    BackHandler(enabled = selectedTab != NavTab.CORE) {
        viewModel.selectTab(NavTab.CORE)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NavTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NavTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        NavTab.CORE -> CoreScreen(
                            assistantState = assistantState,
                            preferences = preferences,
                            telemetry = telemetry,
                            listeningState = listeningState,
                            partialTranscript = partialTranscript,
                            audioLevel = audioLevel,
                            voiceStatusMessage = voiceStatusMessage,
                            inputText = inputText,
                            onInputTextChange = viewModel::updateInputText,
                            onSubmitCommand = viewModel::submitCommand,
                            onStartListening = viewModel::startPushToTalk,
                            onStopListening = viewModel::stopListening,
                            onLanguageSelected = viewModel::setLanguageMode,
                            onToggleHandsFree = viewModel::setHandsFreeWakeLoop,
                            onToggleOffline = viewModel::setOfflineOnly,
                            onOpenVaultSheet = { showVaultSheet = true }
                        )

                        NavTab.WORKFLOWS -> WorkflowsScreen(
                            workflows = workflows,
                            triggers = triggers,
                            onRunWorkflow = viewModel::runWorkflowNow,
                            onToggleWorkflow = viewModel::toggleWorkflowEnabled,
                            onAddWorkflow = viewModel::addWorkflow,
                            onDeleteWorkflow = viewModel::deleteWorkflow,
                            onAddTrigger = viewModel::addTriggerPhrase,
                            onDeleteTrigger = viewModel::deleteTriggerPhrase
                        )

                        NavTab.DEVICES -> ControlScreen(
                            telemetry = telemetry,
                            smartDevices = smartDevices,
                            onToggleFlashlight = viewModel::toggleFlashlightDirect,
                            onSetVolumePercent = viewModel::adjustVolumeDirect,
                            onOpenSettingsPanel = viewModel::openSettingsPanelDirect,
                            onSetQuickAlarm = { viewModel.deviceExecutor.setAlarm("07:00", "Nova Alarm") },
                            onToggleSmartDevice = viewModel::toggleSmartDevice,
                            onSetSmartDeviceLevel = viewModel::setSmartDeviceLevel,
                            onSaveSmartDevice = viewModel::saveSmartDevice,
                            onDeleteSmartDevice = viewModel::deleteSmartDevice
                        )

                        NavTab.MEDIA -> MediaFilesScreen(
                            localMedia = localMedia,
                            filterCategory = mediaFilter,
                            playbackState = playbackState,
                            onSelectFilter = viewModel::setMediaFilter,
                            onPickFiles = viewModel::addPickedLocalFiles,
                            onPlayLocalItem = viewModel::playLocalMediaItem,
                            onOpenExternally = { item -> viewModel.mediaController.openExternally(item) },
                            onTogglePlayPause = viewModel.mediaController::togglePlayPause,
                            onSeekTo = viewModel.mediaController::seekTo,
                            onStopPlayback = viewModel.mediaController::stop,
                            onDeleteLocalItem = viewModel::deleteLocalMediaItem,
                            onLaunchYouTube = viewModel::launchYouTubeDirect,
                            onLaunchSpotify = viewModel::launchSpotifyDirect
                        )
                    }
                }
            }
        }
    }

    if (showVaultSheet) {
        VaultSettingsSheet(
            vaultStatus = vaultStatus,
            preferences = preferences,
            malayalamVoiceReady = malayalamVoiceReady,
            commandLogs = commandLogs,
            onToggleOfflineOnly = viewModel::setOfflineOnly,
            onToggleTts = viewModel::setTtsEnabled,
            onSaveWakeWords = viewModel::updateWakeWords,
            onClearLogs = viewModel::clearEncryptedLogs,
            onDismiss = { showVaultSheet = false }
        )
    }
}

private fun tabIcon(tab: NavTab, selected: Boolean) = when (tab) {
    NavTab.CORE -> if (selected) Icons.Filled.GraphicEq else Icons.Outlined.GraphicEq
    NavTab.WORKFLOWS -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
    NavTab.DEVICES -> if (selected) Icons.Filled.DevicesOther else Icons.Outlined.DevicesOther
    NavTab.MEDIA -> if (selected) Icons.Filled.LibraryMusic else Icons.Outlined.LibraryMusic
}
