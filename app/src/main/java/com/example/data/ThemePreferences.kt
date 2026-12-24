package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.util.WhistleSoundPlayer.WhistleType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.appSettingsStore by preferencesDataStore(name = "archery_player_prefs")

data class CaptainCueItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val afterSec: Int = 60,
    val message: String = "",
    val enabled: Boolean = true
)

data class AppSettings(
    val appLanguage: AppLanguage = AppLanguage.ARABIC,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = false,
    val timerSoundEnabled: Boolean = true,
    val whistleType: WhistleType = WhistleType.PEA_WHISTLE,
    val timerVibrateEnabled: Boolean = true,
    val timerWarningEnabled: Boolean = true,
    val defaultPrepSec: Int = 10,
    val defaultShootSec: Int = 120,
    val defaultWarningSec: Int = 30,
    val captainCueEnabled: Boolean = true,
    val captainCueAfterSec: Int = 60,
    val captainCueMessage: String = "",
    val captainCues: List<CaptainCueItem> = listOf(CaptainCueItem(id = "default_1", afterSec = 60, message = "", enabled = true)),
    val autoSharePdfEnabled: Boolean = false,
    val includePhotoInPdfDefault: Boolean = true,
    val scoringHapticsEnabled: Boolean = true
)

private const val CUE_ROW_SEP = "\n"
private const val CUE_COL_SEP = "\u001F" // safe unit separator unlikely in user text

private fun encodeCaptainCues(cues: List<CaptainCueItem>): String =
    cues.take(8).joinToString(CUE_ROW_SEP) { cue ->
        val safeId = cue.id.replace(CUE_COL_SEP, "").replace(CUE_ROW_SEP, "").ifBlank { UUID.randomUUID().toString().take(8) }
        val safeMsg = cue.message.replace(CUE_COL_SEP, " ").replace(CUE_ROW_SEP, " ").trim().take(120)
        listOf(safeId, cue.afterSec.coerceIn(5, 595).toString(), if (cue.enabled) "1" else "0", safeMsg).joinToString(CUE_COL_SEP)
    }

private fun decodeCaptainCues(encoded: String?, fallbackAfterSec: Int, fallbackMessage: String): List<CaptainCueItem> {
    if (encoded == null) {
        return listOf(CaptainCueItem(id = "default_1", afterSec = fallbackAfterSec, message = fallbackMessage, enabled = true))
    }
    if (encoded.isBlank()) return emptyList()
    return encoded.split(CUE_ROW_SEP).mapNotNull { row ->
        val parts = row.split(CUE_COL_SEP)
        if (parts.size < 3) return@mapNotNull null
        val id = parts[0].ifBlank { UUID.randomUUID().toString().take(8) }
        val sec = parts[1].toIntOrNull()?.coerceIn(5, 595) ?: return@mapNotNull null
        val enabled = parts[2] == "1"
        val msg = parts.getOrElse(3) { "" }
        CaptainCueItem(id = id, afterSec = sec, message = msg, enabled = enabled)
    }.take(8)
}

class ThemePreferences(private val context: Context) {
    private val appLanguageKey = stringPreferencesKey("app_language")
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val dynamicColorKey = booleanPreferencesKey("dynamic_color")
    private val timerSoundKey = booleanPreferencesKey("timer_sound")
    private val whistleTypeKey = stringPreferencesKey("whistle_type")
    private val timerVibrateKey = booleanPreferencesKey("timer_vibrate")
    private val timerWarningKey = booleanPreferencesKey("timer_warning")
    private val defaultPrepSecKey = intPreferencesKey("default_prep_sec")
    private val defaultShootSecKey = intPreferencesKey("default_shoot_sec")
    private val defaultWarningSecKey = intPreferencesKey("default_warning_sec")
    private val captainCueEnabledKey = booleanPreferencesKey("captain_cue_enabled")
    private val captainCueAfterSecKey = intPreferencesKey("captain_cue_after_sec")
    private val captainCueMessageKey = stringPreferencesKey("captain_cue_message")
    private val captainCuesEncodedKey = stringPreferencesKey("captain_cues_encoded")
    private val autoSharePdfKey = booleanPreferencesKey("auto_share_pdf")
    private val includePhotoInPdfKey = booleanPreferencesKey("include_photo_in_pdf")
    private val scoringHapticsKey = booleanPreferencesKey("scoring_haptics")

    val settings: Flow<AppSettings> = context.appSettingsStore.data.map { prefs ->
        val rawLang = prefs[appLanguageKey]
        val rawTheme = prefs[themeModeKey]
        val legacyAfterSec = (prefs[captainCueAfterSecKey] ?: 60).coerceIn(5, 595)
        val legacyMsg = prefs[captainCueMessageKey] ?: ""
        val decodedCues = decodeCaptainCues(prefs[captainCuesEncodedKey], legacyAfterSec, legacyMsg)
        val savedWhistle = WhistleType.safeFrom(prefs[whistleTypeKey])
        AppSettings(
            appLanguage = AppLanguage.safeFrom(rawLang),
            themeMode = ThemeMode.entries.firstOrNull { it.name == rawTheme } ?: ThemeMode.SYSTEM,
            dynamicColorEnabled = prefs[dynamicColorKey] ?: false,
            timerSoundEnabled = prefs[timerSoundKey] ?: true,
            whistleType = savedWhistle,
            timerVibrateEnabled = prefs[timerVibrateKey] ?: true,
            timerWarningEnabled = prefs[timerWarningKey] ?: true,
            defaultPrepSec = (prefs[defaultPrepSecKey] ?: 10).coerceIn(5, 60),
            defaultShootSec = (prefs[defaultShootSecKey] ?: 120).coerceIn(10, 600),
            defaultWarningSec = (prefs[defaultWarningSecKey] ?: 30).coerceIn(5, 120),
            captainCueEnabled = prefs[captainCueEnabledKey] ?: true,
            captainCueAfterSec = legacyAfterSec,
            captainCueMessage = legacyMsg,
            captainCues = decodedCues,
            autoSharePdfEnabled = prefs[autoSharePdfKey] ?: false,
            includePhotoInPdfDefault = prefs[includePhotoInPdfKey] ?: true,
            scoringHapticsEnabled = prefs[scoringHapticsKey] ?: true
        )
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.appSettingsStore.edit { it[appLanguageKey] = language.name }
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

    suspend fun setWhistleType(type: WhistleType) {
        context.appSettingsStore.edit {
            it[whistleTypeKey] = type.name
            it[timerSoundKey] = type != WhistleType.MUTED
        }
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

    suspend fun setCaptainCues(cues: List<CaptainCueItem>) {
        val limited = cues.take(8)
        context.appSettingsStore.edit {
            it[captainCuesEncodedKey] = encodeCaptainCues(limited)
            limited.firstOrNull()?.let { first ->
                it[captainCueAfterSecKey] = first.afterSec.coerceIn(5, 595)
                it[captainCueMessageKey] = first.message.trim().take(120)
            }
        }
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
