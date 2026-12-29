package com.example.data

enum class DataSaverMode {
    NORMAL,
    BALANCED,
    EXTREME,
}

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

enum class ShortCategory(val label: String, val isSkill: Boolean, val isFunny: Boolean) {
    CODING("Coding", isSkill = true, isFunny = false),
    BELAJAR("Belajar", isSkill = true, isFunny = false),
    BISNIS("Bisnis", isSkill = true, isFunny = false),
    PRODUKTIVITAS("Produktivitas", isSkill = true, isFunny = false),
    TIPS("Tips", isSkill = true, isFunny = false),
    KESEHATAN("Kesehatan", isSkill = true, isFunny = false),
    UMUM("Umum", isSkill = false, isFunny = false),
    LUCU("Lucu", isSkill = false, isFunny = true),
}

enum class FocusRatioTarget(val label: String, val skillsPerBreak: Int) {
    BALANCED("1 : 1", 1),
    FOCUSED("2 : 1", 2),
    DEEP("3 : 1", 3),
}

enum class EyeAttentionStatus {
    OFF,
    PERMISSION_DENIED,
    SEARCHING,
    WATCHING,
    PAUSED_AWAY,
    AUTO_SLEEP,
}

enum class DoubleBlinkAction(val label: String) {
    NEXT_SHORT("Next Short"),
    PLAY_PAUSE("Play / Pause"),
    BOOKMARK("Simpan"),
}

enum class AppDestination(val route: String) {
    SHORTS("shorts"),
    SAVED("saved"),
    FOCUS("focus"),
    DATA_SAVER("data_saver"),
    ACCOUNT("account"),
}

data class UserPreferences(
    val dataSaverMode: DataSaverMode = DataSaverMode.BALANCED,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val blockAdsAndTrackers: Boolean = true,
    val hideClutter: Boolean = true,
    val autoLoop: Boolean = true,
    val preloadEnabled: Boolean = true,
    val preloadBatchSize: Int = DEFAULT_PRELOAD_BATCH_SIZE,
    val preloadWifiOnly: Boolean = false,
    val eyePauseEnabled: Boolean = false,
    val eyePauseDelaySec: Int = 3,
    val autoSleepEnabled: Boolean = true,
    val fingerSwipeEnabled: Boolean = true,
    val airWaveEnabled: Boolean = false,
    val doubleBlinkEnabled: Boolean = false,
    val doubleBlinkAction: DoubleBlinkAction = DoubleBlinkAction.NEXT_SHORT,
    val focusRatioTarget: FocusRatioTarget = FocusRatioTarget.FOCUSED,
    val funnyBreakLimit: Int = 5,
    val dailyDateKey: String = "",
    val dailySkillCount: Int = 0,
    val dailyFunnyCount: Int = 0,
    val dailyOtherCount: Int = 0,
    val dailyFastSkipCount: Int = 0,
    val dailyWatchSeconds: Long = 0L,
    val lastWatchedVideoId: String? = null,
    val lastWatchedUrl: String? = null,
    val lastWatchedTitle: String? = null,
    val lastWatchedAt: Long = 0L,
    val selectedGoogleEmail: String? = null,
    val totalBlockedAllTime: Long = 0L,
    val totalSavedKbAllTime: Long = 0L,
)

data class PreloadState(
    val batchNumber: Int = 1,
    val batchSize: Int = DEFAULT_PRELOAD_BATCH_SIZE,
    val positionInBatch: Int = 0,
    val preparedInBatch: Int = 0,
    val discoveredInBatch: Int = 0,
    val totalWatchedInSession: Int = 0,
    val isPreparing: Boolean = false,
    val pausedForCellular: Boolean = false,
)

data class ChronoEntry(
    val videoId: String,
    val url: String,
    val title: String,
    val category: ShortCategory,
    val visitedAt: Long,
)

data class FocusSessionState(
    val consecutiveFunnyCount: Int = 0,
    val consecutiveFastSkips: Int = 0,
    val isBreakModeActive: Boolean = false,
    val showCooldownBanner: Boolean = false,
    val breathingSecondsLeft: Int = 0,
    val eyeStatus: EyeAttentionStatus = EyeAttentionStatus.OFF,
    val airWaveAvailable: Boolean = true,
    val gestureFeedbackText: String? = null,
    val cleanScreenEnabled: Boolean = false,
    val recentChronoStack: List<ChronoEntry> = emptyList(),
    val previousShort: ChronoEntry? = null,
)

data class SessionMetrics(
    val blockedRequests: Long = 0L,
    val estimatedKbSaved: Long = 0L,
    val currentUrl: String = SHORTS_HOME_URL,
    val currentVideoId: String? = null,
    val currentTitle: String = "",
    val currentCategory: ShortCategory = ShortCategory.UMUM,
    val isLoading: Boolean = true,
    val loadProgress: Int = 0,
    val isOffline: Boolean = false,
    val isOnWifi: Boolean = true,
    val isYouTubeSignedIn: Boolean = false,
    val isOnAuthPage: Boolean = false,
    val cacheSizeBytes: Long = 0L,
    val preload: PreloadState = PreloadState(),
    val focus: FocusSessionState = FocusSessionState(),
)

const val DEFAULT_PRELOAD_BATCH_SIZE = 10
const val SHORTS_HOME_URL = "https://m.youtube.com/shorts"
const val FUNNY_SHORTS_BREAK_URL = "https://m.youtube.com/hashtag/shortslucu"
const val GOOGLE_LOGIN_BASE_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2Fshorts"
