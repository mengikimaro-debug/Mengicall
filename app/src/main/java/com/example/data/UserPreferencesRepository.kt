package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.mengiPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mengicall_user_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class MengiPreferences(
    val isDarkMode: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val useDynamicSystemColors: Boolean = true,
    val autoBlockUnknown: Boolean = true,
    val autoBlockFiveCallsEnabled: Boolean = true,
    val instantIncomingScreenEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val popupStaysPopup: Boolean = true,
    val highQualityRecording: Boolean = true,
    val screenShieldEnabled: Boolean = false,
    val simSelectionMode: SimSelectionMode = SimSelectionMode.ASK_EVERY_TIME,
    val autoUpdateEnabled: Boolean = true,
    val githubRepo: String = "",
    val messagePopupViewEnabled: Boolean = true,
    val preferMengitexApp: Boolean = true,
    val hideSavedCallerNumberInCalls: Boolean = false,
    val autoCallerIdLookupEnabled: Boolean = true
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("is_dark_mode")
        val THEME_MODE = stringPreferencesKey("app_theme_mode")
        val DYNAMIC_SYSTEM_COLORS = booleanPreferencesKey("use_dynamic_system_colors")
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
        val MESSAGE_POPUP_VIEW = booleanPreferencesKey("message_popup_view_enabled")
        val PREFER_MENGITEX_APP = booleanPreferencesKey("prefer_mengitex_app")
        val HIDE_SAVED_CALLER_NUMBER = booleanPreferencesKey("hide_saved_caller_number_in_calls")
        val AUTO_CALLER_ID_LOOKUP = booleanPreferencesKey("auto_caller_id_lookup_enabled")
    }

    private val safeDataFlow: Flow<Preferences> = context.mengiPrefsDataStore.data
        .catch { err ->
            if (err is CancellationException) throw err
            emit(emptyPreferences())
        }

    val hiddenCallLogKeysFlow: Flow<Set<String>> = safeDataFlow.map { prefs ->
        prefs[Keys.HIDDEN_CALL_LOG_KEYS] ?: emptySet()
    }

    val preferencesFlow: Flow<MengiPreferences> = safeDataFlow.map { prefs ->
        val simModeName = prefs[Keys.SIM_SELECTION_MODE]
        val simMode = runCatching {
            if (simModeName != null) SimSelectionMode.valueOf(simModeName) else SimSelectionMode.ASK_EVERY_TIME
        }.getOrDefault(SimSelectionMode.ASK_EVERY_TIME)

        val savedThemeModeName = prefs[Keys.THEME_MODE]
        val resolvedThemeMode = runCatching {
            if (savedThemeModeName != null) AppThemeMode.valueOf(savedThemeModeName) else AppThemeMode.SYSTEM
        }.getOrDefault(AppThemeMode.SYSTEM)

        MengiPreferences(
            isDarkMode = prefs[Keys.DARK_MODE] ?: true,
            themeMode = resolvedThemeMode,
            useDynamicSystemColors = prefs[Keys.DYNAMIC_SYSTEM_COLORS] ?: true,
            autoBlockUnknown = prefs[Keys.AUTO_BLOCK_UNKNOWN] ?: true,
            autoBlockFiveCallsEnabled = prefs[Keys.AUTO_BLOCK_FIVE_CALLS] ?: true,
            instantIncomingScreenEnabled = prefs[Keys.INSTANT_INCOMING_SCREEN] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            popupStaysPopup = prefs[Keys.POPUP_STAYS_POPUP] ?: true,
            highQualityRecording = prefs[Keys.HIGH_QUALITY_RECORDING] ?: true,
            screenShieldEnabled = prefs[Keys.SCREEN_SHIELD_ENABLED] ?: false,
            simSelectionMode = simMode,
            autoUpdateEnabled = prefs[Keys.AUTO_UPDATE_ENABLED] ?: true,
            githubRepo = prefs[Keys.GITHUB_REPO] ?: "",
            messagePopupViewEnabled = prefs[Keys.MESSAGE_POPUP_VIEW] ?: true,
            preferMengitexApp = prefs[Keys.PREFER_MENGITEX_APP] ?: true,
            hideSavedCallerNumberInCalls = prefs[Keys.HIDE_SAVED_CALLER_NUMBER] ?: false,
            autoCallerIdLookupEnabled = prefs[Keys.AUTO_CALLER_ID_LOOKUP] ?: true
        )
    }

    suspend fun getSnapshot(): MengiPreferences = runCatching { preferencesFlow.first() }
        .getOrDefault(MengiPreferences())

    suspend fun setDarkMode(enabled: Boolean) {
        context.mengiPrefsDataStore.edit {
            it[Keys.DARK_MODE] = enabled
            it[Keys.THEME_MODE] = if (enabled) AppThemeMode.DARK.name else AppThemeMode.LIGHT.name
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.mengiPrefsDataStore.edit {
            it[Keys.THEME_MODE] = mode.name
            if (mode == AppThemeMode.DARK) it[Keys.DARK_MODE] = true
            else if (mode == AppThemeMode.LIGHT) it[Keys.DARK_MODE] = false
        }
    }

    suspend fun setUseDynamicSystemColors(enabled: Boolean) {
        context.mengiPrefsDataStore.edit { it[Keys.DYNAMIC_SYSTEM_COLORS] = enabled }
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

    suspend fun setMessagePopupViewEnabled(enabled: Boolean) {
        context.mengiPrefsDataStore.edit { it[Keys.MESSAGE_POPUP_VIEW] = enabled }
    }

    suspend fun setPreferMengitexApp(enabled: Boolean) {
        context.mengiPrefsDataStore.edit { it[Keys.PREFER_MENGITEX_APP] = enabled }
    }

    suspend fun setHideSavedCallerNumberInCalls(enabled: Boolean) {
        context.mengiPrefsDataStore.edit { it[Keys.HIDE_SAVED_CALLER_NUMBER] = enabled }
    }

    suspend fun setAutoCallerIdLookupEnabled(enabled: Boolean) {
        context.mengiPrefsDataStore.edit { it[Keys.AUTO_CALLER_ID_LOOKUP] = enabled }
    }

    suspend fun restoreFromBackup(restored: MengiPreferences) {
        context.mengiPrefsDataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = restored.isDarkMode
            prefs[Keys.THEME_MODE] = restored.themeMode.name
            prefs[Keys.DYNAMIC_SYSTEM_COLORS] = restored.useDynamicSystemColors
            prefs[Keys.AUTO_BLOCK_UNKNOWN] = restored.autoBlockUnknown
            prefs[Keys.AUTO_BLOCK_FIVE_CALLS] = restored.autoBlockFiveCallsEnabled
            prefs[Keys.INSTANT_INCOMING_SCREEN] = restored.instantIncomingScreenEnabled
            prefs[Keys.VIBRATION_ENABLED] = restored.vibrationEnabled
            prefs[Keys.POPUP_STAYS_POPUP] = restored.popupStaysPopup
            prefs[Keys.HIGH_QUALITY_RECORDING] = restored.highQualityRecording
            prefs[Keys.SCREEN_SHIELD_ENABLED] = restored.screenShieldEnabled
            prefs[Keys.SIM_SELECTION_MODE] = restored.simSelectionMode.name
            prefs[Keys.MESSAGE_POPUP_VIEW] = restored.messagePopupViewEnabled
            prefs[Keys.PREFER_MENGITEX_APP] = restored.preferMengitexApp
            prefs[Keys.HIDE_SAVED_CALLER_NUMBER] = restored.hideSavedCallerNumberInCalls
            prefs[Keys.AUTO_CALLER_ID_LOOKUP] = restored.autoCallerIdLookupEnabled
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
