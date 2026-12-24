package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appSettingsStore by preferencesDataStore(name = "archery_player_prefs")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = false,
    val timerSoundEnabled: Boolean = true,
    val timerVibrateEnabled: Boolean = true,
    val timerWarningEnabled: Boolean = true,
    val defaultPrepSec: Int = 10,
    val defaultShootSec: Int = 120,
    val defaultWarningSec: Int = 30,
    val captainCueEnabled: Boolean = true,
    val captainCueAfterSec: Int = 60,
    val captainCueMessage: String = "",
    val autoSharePdfEnabled: Boolean = false,
    val includePhotoInPdfDefault: Boolean = true,
    val scoringHapticsEnabled: Boolean = true
)

class ThemePreferences(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val dynamicColorKey = booleanPreferencesKey("dynamic_color")
    private val timerSoundKey = booleanPreferencesKey("timer_sound")
    private val timerVibrateKey = booleanPreferencesKey("timer_vibrate")
    private val timerWarningKey = booleanPreferencesKey("timer_warning")
    private val defaultPrepSecKey = intPreferencesKey("default_prep_sec")
    private val defaultShootSecKey = intPreferencesKey("default_shoot_sec")
    private val defaultWarningSecKey = intPreferencesKey("default_warning_sec")
    private val captainCueEnabledKey = booleanPreferencesKey("captain_cue_enabled")
    private val captainCueAfterSecKey = intPreferencesKey("captain_cue_after_sec")
    private val captainCueMessageKey = stringPreferencesKey("captain_cue_message")
    private val autoSharePdfKey = booleanPreferencesKey("auto_share_pdf")
    private val includePhotoInPdfKey = booleanPreferencesKey("include_photo_in_pdf")
    private val scoringHapticsKey = booleanPreferencesKey("scoring_haptics")

    val settings: Flow<AppSettings> = context.appSettingsStore.data.map { prefs ->
        val rawTheme = prefs[themeModeKey]
        AppSettings(
            themeMode = ThemeMode.entries.firstOrNull { it.name == rawTheme } ?: ThemeMode.SYSTEM,
            dynamicColorEnabled = prefs[dynamicColorKey] ?: false,
            timerSoundEnabled = prefs[timerSoundKey] ?: true,
            timerVibrateEnabled = prefs[timerVibrateKey] ?: true,
            timerWarningEnabled = prefs[timerWarningKey] ?: true,
            defaultPrepSec = (prefs[defaultPrepSecKey] ?: 10).coerceIn(5, 60),
            defaultShootSec = (prefs[defaultShootSecKey] ?: 120).coerceIn(10, 600),
            defaultWarningSec = (prefs[defaultWarningSecKey] ?: 30).coerceIn(5, 120),
            captainCueEnabled = prefs[captainCueEnabledKey] ?: true,
            captainCueAfterSec = (prefs[captainCueAfterSecKey] ?: 60).coerceIn(5, 595),
            captainCueMessage = prefs[captainCueMessageKey] ?: "",
            autoSharePdfEnabled = prefs[autoSharePdfKey] ?: false,
            includePhotoInPdfDefault = prefs[includePhotoInPdfKey] ?: true,
            scoringHapticsEnabled = prefs[scoringHapticsKey] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.appSettingsStore.edit { it[themeModeKey] = mode.name }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.appSettingsStore.edit { it[dynamicColorKey] = enabled }
    }

    suspend fun setTimerSoundEnabled(enabled: Boolean) {
        context.appSettingsStore.edit { it[timerSoundKey] = enabled }
    }

    suspend fun setTimerVibrateEnabled(enabled: Boolean) {
        context.appSettingsStore.edit { it[timerVibrateKey] = enabled }
    }

    suspend fun setTimerWarningEnabled(enabled: Boolean) {
        context.appSettingsStore.edit { it[timerWarningKey] = enabled }
    }

    suspend fun setDefaultPrepSec(seconds: Int) {
        context.appSettingsStore.edit { it[defaultPrepSecKey] = seconds.coerceIn(5, 60) }
    }

    suspend fun setDefaultShootSec(seconds: Int) {
        context.appSettingsStore.edit { it[defaultShootSecKey] = seconds.coerceIn(10, 600) }
    }

    suspend fun setDefaultWarningSec(seconds: Int) {
        context.appSettingsStore.edit { it[defaultWarningSecKey] = seconds.coerceIn(5, 120) }
    }

    suspend fun setCaptainCueEnabled(enabled: Boolean) {
        context.appSettingsStore.edit { it[captainCueEnabledKey] = enabled }
    }

    suspend fun setCaptainCueAfterSec(seconds: Int) {
        context.appSettingsStore.edit { it[captainCueAfterSecKey] = seconds.coerceIn(5, 595) }
    }

    suspend fun setCaptainCueMessage(message: String) {
        context.appSettingsStore.edit { it[captainCueMessageKey] = message.trim().take(120) }
    }

    suspend fun setAutoSharePdfEnabled(enabled: Boolean) {
        context.appSettingsStore.edit { it[autoSharePdfKey] = enabled }
    }

    suspend fun setIncludePhotoInPdfDefault(enabled: Boolean) {
        context.appSettingsStore.edit { it[includePhotoInPdfKey] = enabled }
    }

    suspend fun setScoringHapticsEnabled(enabled: Boolean) {
        context.appSettingsStore.edit { it[scoringHapticsKey] = enabled }
    }
}
