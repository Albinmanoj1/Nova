package com.example.control

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "DeviceControlExecutor"

data class DeviceTelemetry(
    val mediaVolumePercent: Int = 50,
    val ringVolumePercent: Int = 50,
    val isFlashlightOn: Boolean = false,
    val hasFlashlightHardware: Boolean = false,
    val isNetworkConnected: Boolean = false
)

class DeviceControlExecutor(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _telemetry = MutableStateFlow(readInitialTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private fun findTorchCameraId(): String? {
        return runCatching {
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    private fun readInitialTelemetry(): DeviceTelemetry {
        val mediaMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val mediaCur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val ringMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING).coerceAtLeast(1)
        val ringCur = audioManager.getStreamVolume(AudioManager.STREAM_RING)
        return DeviceTelemetry(
            mediaVolumePercent = (mediaCur * 100) / mediaMax,
            ringVolumePercent = (ringCur * 100) / ringMax,
            isFlashlightOn = false,
            hasFlashlightHardware = findTorchCameraId() != null,
            isNetworkConnected = checkNetworkConnected()
        )
    }

    fun refreshTelemetry() {
        val currentFlash = _telemetry.value.isFlashlightOn
        _telemetry.value = readInitialTelemetry().copy(isFlashlightOn = currentFlash)
    }

    fun checkNetworkConnected(): Boolean {
        return runCatching {
            val network = connectivityManager.activeNetwork ?: return false
            val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }

    fun setFlashlight(mode: String): Pair<Boolean, String> {
        val targetOn = when (mode.lowercase()) {
            "on", "true", "enable" -> true
            "off", "false", "disable" -> false
            else -> !_telemetry.value.isFlashlightOn
        }
        val cameraId = findTorchCameraId()
        if (cameraId == null) {
            _telemetry.value = _telemetry.value.copy(hasFlashlightHardware = false, isFlashlightOn = false)
            return false to "Camera flash hardware unavailable on this device"
        }
        return try {
            cameraManager.setTorchMode(cameraId, targetOn)
            _telemetry.value = _telemetry.value.copy(isFlashlightOn = targetOn, hasFlashlightHardware = true)
            true to if (targetOn) "Flashlight turned ON" else "Flashlight turned OFF"
        } catch (e: Exception) {
            Log.e(TAG, "Torch toggle failed", e)
            false to (e.localizedMessage ?: "Flashlight toggle failed")
        }
    }

    fun adjustVolume(streamTarget: String, direction: String): Pair<Boolean, String> {
        val stream = resolveStream(streamTarget)
        return try {
            when (direction.lowercase()) {
                "up", "increase" -> {
                    audioManager.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    refreshTelemetry()
                    true to "Increased ${streamLabel(stream)} volume to ${_telemetry.value.mediaVolumePercent}%"
                }
                "down", "decrease" -> {
                    audioManager.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    refreshTelemetry()
                    true to "Decreased ${streamLabel(stream)} volume to ${_telemetry.value.mediaVolumePercent}%"
                }
                "mute" -> {
                    audioManager.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                    refreshTelemetry()
                    true to "${streamLabel(stream)} muted"
                }
                "unmute" -> {
                    audioManager.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                    refreshTelemetry()
                    true to "${streamLabel(stream)} unmuted"
                }
                else -> false to "Unknown volume direction: $direction"
            }
        } catch (e: Exception) {
            Log.e(TAG, "Volume adjustment failed", e)
            false to (e.localizedMessage ?: "Volume change blocked by Do Not Disturb policy")
        }
    }

    fun setVolumePercent(streamTarget: String, percent: Int): Pair<Boolean, String> {
        val stream = resolveStream(streamTarget)
        val clamped = percent.coerceIn(0, 100)
        return try {
            val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)
            val targetIndex = ((clamped / 100f) * max).toInt().coerceIn(0, max)
            audioManager.setStreamVolume(stream, targetIndex, AudioManager.FLAG_SHOW_UI)
            refreshTelemetry()
            true to "Set ${streamLabel(stream)} volume to $clamped%"
        } catch (e: Exception) {
            Log.e(TAG, "setVolumePercent failed", e)
            false to (e.localizedMessage ?: "Unable to change volume")
        }
    }

    fun openSettingsPanel(target: String): Pair<Boolean, String> {
        val key = target.lowercase().trim()
        val intent = when {
            key.contains("wifi") || key.contains("internet") -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                } else {
                    Intent(Settings.ACTION_WIFI_SETTINGS)
                }
            }
            key.contains("volume") -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_VOLUME)
                } else {
                    Intent(Settings.ACTION_SOUND_SETTINGS)
                }
            }
            key.contains("nfc") -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_NFC)
                } else {
                    Intent(Settings.ACTION_NFC_SETTINGS)
                }
            }
            key.contains("bluetooth") -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            key.contains("display") || key.contains("bright") -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            key.contains("sound") || key.contains("dnd") -> Intent(Settings.ACTION_SOUND_SETTINGS)
            key.contains("battery") -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            else -> Intent(Settings.ACTION_SETTINGS)
        }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        return launchIntentSafely(intent, "Opened ${key.ifBlank { "device" }} settings")
    }

    fun setAlarm(timeHhMm: String, label: String): Pair<Boolean, String> {
        val parts = timeHhMm.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 7
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Nova Assist Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntentSafely(intent, "Alarm configured for %02d:%02d".format(hour, minute))
    }

    fun setTimer(seconds: Int, label: String): Pair<Boolean, String> {
        val clamped = seconds.coerceAtLeast(5)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, clamped)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Nova Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntentSafely(intent, "Timer set for ${clamped}s")
    }

    fun dialPhone(numberOrQuery: String): Pair<Boolean, String> {
        val sanitized = numberOrQuery.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        val uri = if (sanitized.isNotBlank()) Uri.parse("tel:$sanitized") else Uri.parse("tel:")
        val intent = Intent(Intent.ACTION_DIAL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntentSafely(intent, "Opened dialer")
    }

    fun launchAppByName(appName: String): Pair<Boolean, String> {
        val query = appName.lowercase().trim()
        val pm = appContext.packageManager
        val knownPackages = mapOf(
            "youtube" to "com.google.android.youtube",
            "spotify" to "com.spotify.music",
            "chrome" to "com.android.chrome",
            "whatsapp" to "com.whatsapp",
            "settings" to "com.android.settings"
        )
        val directPkg = knownPackages.entries.firstOrNull { query.contains(it.key) }?.value
        if (directPkg != null) {
            pm.getLaunchIntentForPackage(directPkg)?.let {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return launchIntentSafely(it, "Launched $appName")
            }
        }
        val mainIntent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        val apps = pm.queryIntentActivities(mainIntent, 0)
        val match = apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase().contains(query)
        }
        if (match != null) {
            val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return launchIntentSafely(launch, "Launched ${match.loadLabel(pm)}")
            }
        }
        return false to "App \"$appName\" is not installed on this device"
    }

    fun playOnYouTube(query: String): Pair<Boolean, String> {
        val cleanQuery = query.trim().ifBlank { "Malayalam trending songs" }
        val encoded = Uri.encode(cleanQuery)
        val ytUrl = Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        val pm = appContext.packageManager

        val ytPackageIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra("query", cleanQuery)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (ytPackageIntent.resolveActivity(pm) != null) {
            return launchIntentSafely(ytPackageIntent, "Playing \"$cleanQuery\" in YouTube app")
        }

        val webIntent = Intent(Intent.ACTION_VIEW, ytUrl).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntentSafely(webIntent, "Opened YouTube search for \"$cleanQuery\"")
    }

    fun playOnSpotify(query: String): Pair<Boolean, String> {
        val cleanQuery = query.trim().ifBlank { "Malayalam hits" }
        val encoded = Uri.encode(cleanQuery)
        val pm = appContext.packageManager

        val spotifyUriIntent = Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:$encoded")).apply {
            setPackage("com.spotify.music")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (spotifyUriIntent.resolveActivity(pm) != null) {
            return launchIntentSafely(spotifyUriIntent, "Searching \"$cleanQuery\" in Spotify")
        }

        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/search/$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntentSafely(webIntent, "Opened Spotify web player for \"$cleanQuery\"")
    }

    private fun launchIntentSafely(intent: Intent, successMessage: String): Pair<Boolean, String> {
        return try {
            appContext.startActivity(intent)
            true to successMessage
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch intent: ${intent.action}", e)
            false to "No compatible handler installed (${e.localizedMessage ?: "error"})"
        }
    }

    private fun resolveStream(target: String): Int {
        val t = target.lowercase()
        return when {
            t.contains("ring") -> AudioManager.STREAM_RING
            t.contains("alarm") -> AudioManager.STREAM_ALARM
            else -> AudioManager.STREAM_MUSIC
        }
    }

    private fun streamLabel(stream: Int): String = when (stream) {
        AudioManager.STREAM_RING -> "Ringtone"
        AudioManager.STREAM_ALARM -> "Alarm"
        else -> "Media"
    }
}
