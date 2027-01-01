package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AppLanguage
import com.example.domain.AppSettings
import com.example.domain.SimChoice
import com.example.domain.VoicePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "marwat_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_SIM = stringPreferencesKey("default_sim")
        val LANGUAGE = stringPreferencesKey("language")
        val VOICE_PREFERENCE = stringPreferencesKey("voice_preference")
        val VOICE_REPLY = booleanPreferencesKey("voice_reply_enabled")
        val LARGE_TEXT = booleanPreferencesKey("large_text_enabled")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val simName = prefs[Keys.DEFAULT_SIM] ?: SimChoice.ASK.name
        val langName = prefs[Keys.LANGUAGE] ?: AppLanguage.ROMAN_URDU.name
        val voicePrefName = prefs[Keys.VOICE_PREFERENCE] ?: VoicePreference.AUTO.name
        AppSettings(
            defaultSim = runCatching { SimChoice.valueOf(simName) }.getOrDefault(SimChoice.ASK),
            language = runCatching { AppLanguage.valueOf(langName) }.getOrDefault(AppLanguage.ROMAN_URDU),
            voicePreference = runCatching { VoicePreference.valueOf(voicePrefName) }.getOrDefault(VoicePreference.AUTO),
            voiceReplyEnabled = prefs[Keys.VOICE_REPLY] ?: true,
            largeTextEnabled = prefs[Keys.LARGE_TEXT] ?: false
        )
    }

    suspend fun setDefaultSim(simChoice: SimChoice) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_SIM] = simChoice.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setVoicePreference(preference: VoicePreference) {
        context.settingsDataStore.edit { it[Keys.VOICE_PREFERENCE] = preference.name }
    }

    suspend fun setVoiceReplyEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.VOICE_REPLY] = enabled }
    }

    suspend fun setLargeTextEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.LARGE_TEXT] = enabled }
    }
}
