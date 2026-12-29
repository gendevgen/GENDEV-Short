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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
        val EYE_PAUSE_ENABLED = booleanPreferencesKey("eye_pause_enabled")
        val EYE_PAUSE_DELAY_SEC = intPreferencesKey("eye_pause_delay_sec")
        val AUTO_SLEEP_ENABLED = booleanPreferencesKey("auto_sleep_enabled")
        val FINGER_SWIPE_ENABLED = booleanPreferencesKey("finger_swipe_enabled")
        val AIR_WAVE_ENABLED = booleanPreferencesKey("air_wave_enabled")
        val DOUBLE_BLINK_ENABLED = booleanPreferencesKey("double_blink_enabled")
        val DOUBLE_BLINK_ACTION = stringPreferencesKey("double_blink_action")
        val FOCUS_RATIO_TARGET = stringPreferencesKey("focus_ratio_target")
        val FUNNY_BREAK_LIMIT = intPreferencesKey("funny_break_limit")
        val DAILY_DATE_KEY = stringPreferencesKey("daily_date_key")
        val DAILY_SKILL_COUNT = intPreferencesKey("daily_skill_count")
        val DAILY_FUNNY_COUNT = intPreferencesKey("daily_funny_count")
        val DAILY_OTHER_COUNT = intPreferencesKey("daily_other_count")
        val DAILY_FAST_SKIP_COUNT = intPreferencesKey("daily_fast_skip_count")
        val DAILY_WATCH_SECONDS = longPreferencesKey("daily_watch_seconds")
        val LAST_WATCHED_VIDEO_ID = stringPreferencesKey("last_watched_video_id")
        val LAST_WATCHED_URL = stringPreferencesKey("last_watched_url")
        val LAST_WATCHED_TITLE = stringPreferencesKey("last_watched_title")
        val LAST_WATCHED_AT = longPreferencesKey("last_watched_at")
        val SELECTED_GOOGLE_EMAIL = stringPreferencesKey("selected_google_email")
        val TOTAL_BLOCKED = longPreferencesKey("total_blocked_all_time")
        val TOTAL_SAVED_KB = longPreferencesKey("total_saved_kb_all_time")
    }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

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
                eyePauseEnabled = prefs[Keys.EYE_PAUSE_ENABLED] ?: false,
                eyePauseDelaySec = (prefs[Keys.EYE_PAUSE_DELAY_SEC] ?: 3).coerceIn(2, 8),
                autoSleepEnabled = prefs[Keys.AUTO_SLEEP_ENABLED] ?: true,
                fingerSwipeEnabled = prefs[Keys.FINGER_SWIPE_ENABLED] ?: true,
                airWaveEnabled = prefs[Keys.AIR_WAVE_ENABLED] ?: false,
                doubleBlinkEnabled = prefs[Keys.DOUBLE_BLINK_ENABLED] ?: false,
                doubleBlinkAction = runCatching {
                    DoubleBlinkAction.valueOf(prefs[Keys.DOUBLE_BLINK_ACTION] ?: DoubleBlinkAction.NEXT_SHORT.name)
                }.getOrDefault(DoubleBlinkAction.NEXT_SHORT),
                focusRatioTarget = runCatching {
                    FocusRatioTarget.valueOf(prefs[Keys.FOCUS_RATIO_TARGET] ?: FocusRatioTarget.FOCUSED.name)
                }.getOrDefault(FocusRatioTarget.FOCUSED),
                funnyBreakLimit = (prefs[Keys.FUNNY_BREAK_LIMIT] ?: 5).coerceIn(2, 15),
                dailyDateKey = todayKey(),
                dailySkillCount = if (prefs[Keys.DAILY_DATE_KEY] == todayKey()) prefs[Keys.DAILY_SKILL_COUNT] ?: 0 else 0,
                dailyFunnyCount = if (prefs[Keys.DAILY_DATE_KEY] == todayKey()) prefs[Keys.DAILY_FUNNY_COUNT] ?: 0 else 0,
                dailyOtherCount = if (prefs[Keys.DAILY_DATE_KEY] == todayKey()) prefs[Keys.DAILY_OTHER_COUNT] ?: 0 else 0,
                dailyFastSkipCount = if (prefs[Keys.DAILY_DATE_KEY] == todayKey()) prefs[Keys.DAILY_FAST_SKIP_COUNT] ?: 0 else 0,
                dailyWatchSeconds = if (prefs[Keys.DAILY_DATE_KEY] == todayKey()) prefs[Keys.DAILY_WATCH_SECONDS] ?: 0L else 0L,
                lastWatchedVideoId = prefs[Keys.LAST_WATCHED_VIDEO_ID],
                lastWatchedUrl = prefs[Keys.LAST_WATCHED_URL],
                lastWatchedTitle = prefs[Keys.LAST_WATCHED_TITLE],
                lastWatchedAt = prefs[Keys.LAST_WATCHED_AT] ?: 0L,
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

    suspend fun setEyePauseEnabled(enabled: Boolean) {
        context.gendevDataStore.edit { it[Keys.EYE_PAUSE_ENABLED] = enabled }
    }

    suspend fun setEyePauseDelaySec(seconds: Int) {
        context.gendevDataStore.edit { it[Keys.EYE_PAUSE_DELAY_SEC] = seconds.coerceIn(2, 8) }
    }

    suspend fun setAutoSleepEnabled(enabled: Boolean) {
        context.gendevDataStore.edit { it[Keys.AUTO_SLEEP_ENABLED] = enabled }
    }

    suspend fun setFingerSwipeEnabled(enabled: Boolean) {
        context.gendevDataStore.edit { it[Keys.FINGER_SWIPE_ENABLED] = enabled }
    }

    suspend fun setAirWaveEnabled(enabled: Boolean) {
        context.gendevDataStore.edit { it[Keys.AIR_WAVE_ENABLED] = enabled }
    }

    suspend fun setDoubleBlinkEnabled(enabled: Boolean) {
        context.gendevDataStore.edit { it[Keys.DOUBLE_BLINK_ENABLED] = enabled }
    }

    suspend fun setDoubleBlinkAction(action: DoubleBlinkAction) {
        context.gendevDataStore.edit { it[Keys.DOUBLE_BLINK_ACTION] = action.name }
    }

    suspend fun setFocusRatioTarget(target: FocusRatioTarget) {
        context.gendevDataStore.edit { it[Keys.FOCUS_RATIO_TARGET] = target.name }
    }

    suspend fun recordDailyShortWatch(
        category: ShortCategory,
        isFastSkip: Boolean,
        elapsedSeconds: Long,
    ) {
        val today = todayKey()
        context.gendevDataStore.edit { prefs ->
            val sameDay = prefs[Keys.DAILY_DATE_KEY] == today
            prefs[Keys.DAILY_DATE_KEY] = today
            val baseSkill = if (sameDay) prefs[Keys.DAILY_SKILL_COUNT] ?: 0 else 0
            val baseFunny = if (sameDay) prefs[Keys.DAILY_FUNNY_COUNT] ?: 0 else 0
            val baseOther = if (sameDay) prefs[Keys.DAILY_OTHER_COUNT] ?: 0 else 0
            val baseSkips = if (sameDay) prefs[Keys.DAILY_FAST_SKIP_COUNT] ?: 0 else 0
            val baseSecs = if (sameDay) prefs[Keys.DAILY_WATCH_SECONDS] ?: 0L else 0L

            when {
                category.isSkill -> prefs[Keys.DAILY_SKILL_COUNT] = baseSkill + 1
                category.isFunny -> prefs[Keys.DAILY_FUNNY_COUNT] = baseFunny + 1
                else -> prefs[Keys.DAILY_OTHER_COUNT] = baseOther + 1
            }
            if (isFastSkip) prefs[Keys.DAILY_FAST_SKIP_COUNT] = baseSkips + 1
            if (elapsedSeconds > 0L) prefs[Keys.DAILY_WATCH_SECONDS] = baseSecs + elapsedSeconds.coerceAtMost(300L)
        }
    }

    suspend fun saveLastWatchedShort(videoId: String, url: String, title: String) {
        context.gendevDataStore.edit { prefs ->
            prefs[Keys.LAST_WATCHED_VIDEO_ID] = videoId
            prefs[Keys.LAST_WATCHED_URL] = url
            prefs[Keys.LAST_WATCHED_TITLE] = title
            prefs[Keys.LAST_WATCHED_AT] = System.currentTimeMillis()
        }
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
