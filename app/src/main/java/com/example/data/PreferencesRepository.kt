package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.gendevDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "gendev_short_prefs",
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DATA_SAVER_MODE = stringPreferencesKey("data_saver_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BLOCK_ADS = booleanPreferencesKey("block_ads_trackers")
        val HIDE_CLUTTER = booleanPreferencesKey("hide_clutter")
        val AUTO_LOOP = booleanPreferencesKey("auto_loop")
        val PRELOAD_ENABLED = booleanPreferencesKey("preload_enabled")
        val PRELOAD_BATCH_SIZE = intPreferencesKey("preload_batch_size")
        val PRELOAD_WIFI_ONLY = booleanPreferencesKey("preload_wifi_only")
        val SELECTED_GOOGLE_EMAIL = stringPreferencesKey("selected_google_email")
        val TOTAL_BLOCKED = longPreferencesKey("total_blocked_all_time")
        val TOTAL_SAVED_KB = longPreferencesKey("total_saved_kb_all_time")
    }

    val preferences: Flow<UserPreferences> = context.gendevDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            UserPreferences(
                dataSaverMode = runCatching {
                    DataSaverMode.valueOf(prefs[Keys.DATA_SAVER_MODE] ?: DataSaverMode.BALANCED.name)
                }.getOrDefault(DataSaverMode.BALANCED),
                themeMode = runCatching {
                    ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
                }.getOrDefault(ThemeMode.DARK),
                blockAdsAndTrackers = prefs[Keys.BLOCK_ADS] ?: true,
                hideClutter = prefs[Keys.HIDE_CLUTTER] ?: true,
                autoLoop = prefs[Keys.AUTO_LOOP] ?: true,
                preloadEnabled = prefs[Keys.PRELOAD_ENABLED] ?: true,
                preloadBatchSize = (prefs[Keys.PRELOAD_BATCH_SIZE] ?: DEFAULT_PRELOAD_BATCH_SIZE)
                    .coerceIn(3, 15),
                preloadWifiOnly = prefs[Keys.PRELOAD_WIFI_ONLY] ?: false,
                selectedGoogleEmail = prefs[Keys.SELECTED_GOOGLE_EMAIL],
                totalBlockedAllTime = prefs[Keys.TOTAL_BLOCKED] ?: 0L,
                totalSavedKbAllTime = prefs[Keys.TOTAL_SAVED_KB] ?: 0L,
            )
        }

    suspend fun setDataSaverMode(mode: DataSaverMode) {
        context.gendevDataStore.edit { it[Keys.DATA_SAVER_MODE] = mode.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.gendevDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setBlockAdsAndTrackers(enabled: Boolean) {
        context.gendevDataStore.edit { it[Keys.BLOCK_ADS] = enabled }
    }

    suspend fun setHideClutter(enabled: Boolean) {
        context.gendevDataStore.edit { it[Keys.HIDE_CLUTTER] = enabled }
    }

    suspend fun setAutoLoop(enabled: Boolean) {
        context.gendevDataStore.edit { it[Keys.AUTO_LOOP] = enabled }
    }

    suspend fun setPreloadEnabled(enabled: Boolean) {
        context.gendevDataStore.edit { it[Keys.PRELOAD_ENABLED] = enabled }
    }

    suspend fun setPreloadBatchSize(size: Int) {
        context.gendevDataStore.edit { it[Keys.PRELOAD_BATCH_SIZE] = size.coerceIn(3, 15) }
    }

    suspend fun setPreloadWifiOnly(wifiOnly: Boolean) {
        context.gendevDataStore.edit { it[Keys.PRELOAD_WIFI_ONLY] = wifiOnly }
    }

    suspend fun setSelectedGoogleEmail(email: String?) {
        context.gendevDataStore.edit {
            if (email.isNullOrBlank()) it.remove(Keys.SELECTED_GOOGLE_EMAIL)
            else it[Keys.SELECTED_GOOGLE_EMAIL] = email.trim()
        }
    }

    suspend fun addSavings(blockedDelta: Long, savedKbDelta: Long) {
        if (blockedDelta <= 0L && savedKbDelta <= 0L) return
        context.gendevDataStore.edit { prefs ->
            prefs[Keys.TOTAL_BLOCKED] = (prefs[Keys.TOTAL_BLOCKED] ?: 0L) + blockedDelta
            prefs[Keys.TOTAL_SAVED_KB] = (prefs[Keys.TOTAL_SAVED_KB] ?: 0L) + savedKbDelta
        }
    }

    suspend fun resetStats() {
        context.gendevDataStore.edit { prefs ->
            prefs[Keys.TOTAL_BLOCKED] = 0L
            prefs[Keys.TOTAL_SAVED_KB] = 0L
        }
    }
}
