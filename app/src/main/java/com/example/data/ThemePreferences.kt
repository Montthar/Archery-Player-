package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appSettingsStore by preferencesDataStore(name = "archery_player_prefs")

class ThemePreferences(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val timerSoundKey = booleanPreferencesKey("timer_sound")
    private val timerVibrateKey = booleanPreferencesKey("timer_vibrate")
    private val autoSharePdfKey = booleanPreferencesKey("auto_share_pdf")

    val themeMode: Flow<ThemeMode> = context.appSettingsStore.data.map { prefs ->
        val raw = prefs[themeModeKey]
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val timerSoundEnabled: Flow<Boolean> = context.appSettingsStore.data.map { prefs ->
        prefs[timerSoundKey] ?: true
    }

    val timerVibrateEnabled: Flow<Boolean> = context.appSettingsStore.data.map { prefs ->
        prefs[timerVibrateKey] ?: true
    }

    val autoSharePdfEnabled: Flow<Boolean> = context.appSettingsStore.data.map { prefs ->
        prefs[autoSharePdfKey] ?: false
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.appSettingsStore.edit { it[themeModeKey] = mode.name }
    }

    suspend fun setTimerSoundEnabled(enabled: Boolean) {
        context.appSettingsStore.edit { it[timerSoundKey] = enabled }
    }

    suspend fun setTimerVibrateEnabled(enabled: Boolean) {
        context.appSettingsStore.edit { it[timerVibrateKey] = enabled }
    }

    suspend fun setAutoSharePdfEnabled(enabled: Boolean) {
        context.appSettingsStore.edit { it[autoSharePdfKey] = enabled }
    }
}
