package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.mengiPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mengicall_user_settings"
)

data class MengiPreferences(
    val isDarkMode: Boolean = true,
    val autoBlockUnknown: Boolean = true,
    val autoBlockFiveCallsEnabled: Boolean = true,
    val instantIncomingScreenEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val popupStaysPopup: Boolean = true,
    val highQualityRecording: Boolean = true,
    val screenShieldEnabled: Boolean = false,
    val simSelectionMode: SimSelectionMode = SimSelectionMode.ASK_EVERY_TIME,
    val autoUpdateEnabled: Boolean = true,
    val githubRepo: String = ""
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("is_dark_mode")
        val AUTO_BLOCK_UNKNOWN = booleanPreferencesKey("auto_block_unknown")
        val AUTO_BLOCK_FIVE_CALLS = booleanPreferencesKey("auto_block_five_calls")
        val INSTANT_INCOMING_SCREEN = booleanPreferencesKey("instant_incoming_screen")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val POPUP_STAYS_POPUP = booleanPreferencesKey("popup_stays_popup")
        val HIGH_QUALITY_RECORDING = booleanPreferencesKey("high_quality_recording")
        val SCREEN_SHIELD_ENABLED = booleanPreferencesKey("screen_shield_opt_in_v2")
        val SIM_SELECTION_MODE = stringPreferencesKey("sim_selection_mode")
        val HIDDEN_CALL_LOG_KEYS = stringSetPreferencesKey("hidden_call_log_keys")
        val AUTO_UPDATE_ENABLED = booleanPreferencesKey("auto_update_enabled")
        val GITHUB_REPO = stringPreferencesKey("github_repo_slug")
    }

    val hiddenCallLogKeysFlow: Flow<Set<String>> = context.mengiPrefsDataStore.data.map { prefs ->
        prefs[Keys.HIDDEN_CALL_LOG_KEYS] ?: emptySet()
    }

    val preferencesFlow: Flow<MengiPreferences> = context.mengiPrefsDataStore.data.map { prefs ->
        val simModeName = prefs[Keys.SIM_SELECTION_MODE]
        val simMode = runCatching {
            if (simModeName != null) SimSelectionMode.valueOf(simModeName) else SimSelectionMode.ASK_EVERY_TIME
        }.getOrDefault(SimSelectionMode.ASK_EVERY_TIME)

        MengiPreferences(
            isDarkMode = prefs[Keys.DARK_MODE] ?: true,
            autoBlockUnknown = prefs[Keys.AUTO_BLOCK_UNKNOWN] ?: true,
            autoBlockFiveCallsEnabled = prefs[Keys.AUTO_BLOCK_FIVE_CALLS] ?: true,
            instantIncomingScreenEnabled = prefs[Keys.INSTANT_INCOMING_SCREEN] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            popupStaysPopup = prefs[Keys.POPUP_STAYS_POPUP] ?: true,
            highQualityRecording = prefs[Keys.HIGH_QUALITY_RECORDING] ?: true,
            screenShieldEnabled = prefs[Keys.SCREEN_SHIELD_ENABLED] ?: false,
            simSelectionMode = simMode,
            autoUpdateEnabled = prefs[Keys.AUTO_UPDATE_ENABLED] ?: true,
            githubRepo = prefs[Keys.GITHUB_REPO] ?: ""
        )
    }

    suspend fun getSnapshot(): MengiPreferences = preferencesFlow.first()

    suspend fun setDarkMode(enabled: Boolean) {
        context.mengiPrefsDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setAutoBlockUnknown(enabled: Boolean) {
        context.mengiPrefsDataStore.edit { it[Keys.AUTO_BLOCK_UNKNOWN] = enabled }
    }

    suspend fun setAutoBlockFiveCallsEnabled(enabled: Boolean) {
        context.mengiPrefsDataStore.edit { it[Keys.AUTO_BLOCK_FIVE_CALLS] = enabled }
    }

    suspend fun setInstantIncomingScreenEnabled(enabled: Boolean) {
        context.mengiPrefsDataStore.edit { it[Keys.INSTANT_INCOMING_SCREEN] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.mengiPrefsDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setPopupStaysPopup(enabled: Boolean) {
        context.mengiPrefsDataStore.edit { it[Keys.POPUP_STAYS_POPUP] = enabled }
    }

    suspend fun setHighQualityRecording(enabled: Boolean) {
        context.mengiPrefsDataStore.edit { it[Keys.HIGH_QUALITY_RECORDING] = enabled }
    }

    suspend fun setScreenShieldEnabled(enabled: Boolean) {
        context.mengiPrefsDataStore.edit { it[Keys.SCREEN_SHIELD_ENABLED] = enabled }
    }

    suspend fun setSimSelectionMode(mode: SimSelectionMode) {
        context.mengiPrefsDataStore.edit { it[Keys.SIM_SELECTION_MODE] = mode.name }
    }

    suspend fun setAutoUpdateEnabled(enabled: Boolean) {
        context.mengiPrefsDataStore.edit { it[Keys.AUTO_UPDATE_ENABLED] = enabled }
    }

    suspend fun setGithubRepo(repoSlug: String) {
        context.mengiPrefsDataStore.edit { it[Keys.GITHUB_REPO] = repoSlug.trim() }
    }

    suspend fun restoreFromBackup(restored: MengiPreferences) {
        context.mengiPrefsDataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = restored.isDarkMode
            prefs[Keys.AUTO_BLOCK_UNKNOWN] = restored.autoBlockUnknown
            prefs[Keys.AUTO_BLOCK_FIVE_CALLS] = restored.autoBlockFiveCallsEnabled
            prefs[Keys.INSTANT_INCOMING_SCREEN] = restored.instantIncomingScreenEnabled
            prefs[Keys.VIBRATION_ENABLED] = restored.vibrationEnabled
            prefs[Keys.POPUP_STAYS_POPUP] = restored.popupStaysPopup
            prefs[Keys.HIGH_QUALITY_RECORDING] = restored.highQualityRecording
            prefs[Keys.SCREEN_SHIELD_ENABLED] = restored.screenShieldEnabled
            prefs[Keys.SIM_SELECTION_MODE] = restored.simSelectionMode.name
        }
    }

    suspend fun addHiddenCallLogKeys(keys: Set<String>) {
        if (keys.isEmpty()) return
        context.mengiPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_CALL_LOG_KEYS] ?: emptySet()
            prefs[Keys.HIDDEN_CALL_LOG_KEYS] = (current + keys).toList().takeLast(1500).toSet()
        }
    }
}
