package com.example.control

import android.util.Log
import com.example.data.local.NovaRepository
import com.example.data.local.SmartDeviceItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "SmartHomeController"

class SmartHomeController(private val repository: NovaRepository) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    suspend fun setDeviceState(
        device: SmartDeviceItem,
        isOn: Boolean,
        levelValue: Int? = null
    ): Pair<Boolean, String> {
        val updatedLevel = levelValue ?: device.levelValue
        repository.updateSmartDeviceState(device.id, isOn, updatedLevel)

        if (device.endpointUrl.isBlank()) {
            val statusStr = if (isOn) "ON ($updatedLevel)" else "OFF"
            return true to "${device.name} -> $statusStr (Local Node)"
        }

        // Real LAN / Home Assistant / Webhook HTTP call
        return withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject().apply {
                    put("device", device.name)
                    put("state", if (isOn) "on" else "off")
                    put("level", updatedLevel)
                }.toString()

                val requestBuilder = Request.Builder()
                    .url(device.endpointUrl)
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))

                if (device.authToken.isNotBlank()) {
                    requestBuilder.addHeader("Authorization", "Bearer ${device.authToken}")
                }

                client.newCall(requestBuilder.build()).execute().use { response ->
                    if (response.isSuccessful) {
                        true to "${device.name} updated via LAN webhook (HTTP ${response.code})"
                    } else {
                        false to "${device.name} webhook failed (HTTP ${response.code})"
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Smart home webhook error for ${device.name}", e)
                false to "${device.name} saved locally; webhook unreachable (${e.localizedMessage ?: "network error"})"
            }
        }
    }
}
