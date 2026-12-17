package com.example

import com.example.ai.AssistantActionType
import com.example.ai.LanguageMode
import com.example.ai.OfflineCommandEngine
import com.example.data.local.SmartDeviceItem
import com.example.data.local.TriggerPhraseItem
import com.example.data.local.WorkflowItem
import com.example.security.CryptoManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaCoreUnitTest {

    private val engine = OfflineCommandEngine()

    private val sampleDevices = listOf(
        SmartDeviceItem(1L, "Living Room Light", "ലിവിംഗ് റൂം ലൈറ്റ്", "Living Room", "LIGHT", false, 80, "", "", "POST", false),
        SmartDeviceItem(2L, "Bedroom AC", "ബെഡ്റൂം എസി", "Bedroom", "AC", false, 23, "", "", "POST", false)
    )

    private val sampleWorkflows = listOf(
        WorkflowItem(
            id = 1L,
            name = "Morning Routine",
            nameMl = "പ്രഭാത ദിനചര്യ",
            triggerPhrase = "good morning",
            triggerPhraseMl = "സുപ്രഭാതം",
            description = "Morning workflow",
            steps = emptyList(),
            isEnabled = true,
            runCount = 0,
            lastRunAt = 0L
        )
    )

    private val sampleTriggers = listOf(
        TriggerPhraseItem(
            id = 1L,
            phrase = "ടോർച്ച് ഓൺ ചെയ്യൂ",
            language = "ML",
            actionType = AssistantActionType.TOGGLE_FLASHLIGHT,
            target = "flashlight",
            value = "on",
            description = "Malayalam torch trigger",
            isEnabled = true
        )
    )

    @Test
    fun `malayalam custom trigger executes offline`() {
        val res = engine.matchOfflineOrTrigger(
            rawInput = "ടോർച്ച് ഓൺ ചെയ്യൂ",
            languageMode = LanguageMode.AUTO,
            workflows = sampleWorkflows,
            triggers = sampleTriggers,
            smartDevices = sampleDevices,
            forceOfflineFallback = true
        )
        assertNotNull(res)
        assertEquals("ml", res!!.spokenLanguage)
        assertEquals(AssistantActionType.TOGGLE_FLASHLIGHT, res.actions.first().type)
        assertEquals("on", res.actions.first().value)
    }

    @Test
    fun `malayalam workflow trigger matches offline`() {
        val res = engine.matchOfflineOrTrigger(
            rawInput = "സുപ്രഭാതം",
            languageMode = LanguageMode.MALAYALAM,
            workflows = sampleWorkflows,
            triggers = sampleTriggers,
            smartDevices = sampleDevices,
            forceOfflineFallback = true
        )
        assertNotNull(res)
        assertEquals(AssistantActionType.RUN_WORKFLOW, res!!.actions.first().type)
        assertEquals("Morning Routine", res.actions.first().target)
    }

    @Test
    fun `youtube and spotify commands parse cleanly`() {
        val yt = engine.matchOfflineOrTrigger(
            rawInput = "Play Illuminati on YouTube",
            languageMode = LanguageMode.ENGLISH,
            workflows = sampleWorkflows,
            triggers = sampleTriggers,
            smartDevices = sampleDevices,
            forceOfflineFallback = true
        )
        assertEquals(AssistantActionType.PLAY_YOUTUBE, yt?.actions?.first()?.type)
        assertTrue(yt?.actions?.first()?.query?.contains("Illuminati") == true)

        val sp = engine.matchOfflineOrTrigger(
            rawInput = "Play Aavesham on Spotify",
            languageMode = LanguageMode.ENGLISH,
            workflows = sampleWorkflows,
            triggers = sampleTriggers,
            smartDevices = sampleDevices,
            forceOfflineFallback = true
        )
        assertEquals(AssistantActionType.PLAY_SPOTIFY, sp?.actions?.first()?.type)
    }

    @Test
    fun `smart home malayalam command toggles device`() {
        val res = engine.matchOfflineOrTrigger(
            rawInput = "ബെഡ്റൂം എസി ഓൺ ചെയ്യൂ",
            languageMode = LanguageMode.AUTO,
            workflows = sampleWorkflows,
            triggers = sampleTriggers,
            smartDevices = sampleDevices,
            forceOfflineFallback = true
        )
        assertNotNull(res)
        assertEquals(AssistantActionType.CONTROL_SMART_DEVICE, res!!.actions.first().type)
        assertEquals("Bedroom AC", res.actions.first().target)
        assertEquals("on", res.actions.first().value)
    }

    @Test
    fun `cryptoManager encrypts and decrypts roundtrip`() {
        val crypto = CryptoManager()
        val secret = "Malayalam voice secret: ഹേ നോവ • Bearer token_123"
        val encrypted = crypto.encrypt(secret)
        assertNotEquals(secret, encrypted)
        assertTrue(encrypted.startsWith("enc_v1:"))
        assertEquals(secret, crypto.decrypt(encrypted))
    }
}
