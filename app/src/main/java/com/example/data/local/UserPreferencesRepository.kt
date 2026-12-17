package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.LanguageMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.novaDataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_settings")

data class UserPreferences(
    val languageMode: LanguageMode = LanguageMode.AUTO,
    val offlineOnly: Boolean = false,
    val handsFreeWakeLoop: Boolean = false,
    val ttsEnabled: Boolean = true,
    val primaryWakeWordEn: String = "Hey Nova",
    val primaryWakeWordMl: String = "ഹേ നോവ"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE_MODE = stringPreferencesKey("language_mode")
        val OFFLINE_ONLY = booleanPreferencesKey("offline_only")
        val HANDS_FREE_WAKE = booleanPreferencesKey("hands_free_wake")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val WAKE_WORD_EN = stringPreferencesKey("wake_word_en")
        val WAKE_WORD_ML = stringPreferencesKey("wake_word_ml")
    }

    val preferencesFlow: Flow<UserPreferences> = context.novaDataStore.data.map { prefs ->
        val langName = prefs[Keys.LANGUAGE_MODE] ?: LanguageMode.AUTO.name
        val lang = runCatching { LanguageMode.valueOf(langName) }.getOrDefault(LanguageMode.AUTO)
        UserPreferences(
            languageMode = lang,
            offlineOnly = prefs[Keys.OFFLINE_ONLY] ?: false,
            handsFreeWakeLoop = prefs[Keys.HANDS_FREE_WAKE] ?: false,
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            primaryWakeWordEn = prefs[Keys.WAKE_WORD_EN] ?: "Hey Nova",
            primaryWakeWordMl = prefs[Keys.WAKE_WORD_ML] ?: "ഹേ നോവ"
        )
    }

    suspend fun setLanguageMode(mode: LanguageMode) {
        context.novaDataStore.edit { it[Keys.LANGUAGE_MODE] = mode.name }
    }

    suspend fun setOfflineOnly(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.OFFLINE_ONLY] = enabled }
    }

    suspend fun setHandsFreeWakeLoop(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.HANDS_FREE_WAKE] = enabled }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setWakeWords(en: String, ml: String) {
        context.novaDataStore.edit {
            if (en.isNotBlank()) it[Keys.WAKE_WORD_EN] = en.trim()
            if (ml.isNotBlank()) it[Keys.WAKE_WORD_ML] = ml.trim()
        }
    }
}
