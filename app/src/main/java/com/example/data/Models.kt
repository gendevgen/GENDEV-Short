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

enum class AppDestination(val route: String) {
    SHORTS("shorts"),
    SAVED("saved"),
    DATA_SAVER("data_saver"),
    ACCOUNT("account"),
}

data class UserPreferences(
    val dataSaverMode: DataSaverMode = DataSaverMode.BALANCED,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val blockAdsAndTrackers: Boolean = true,
    val hideClutter: Boolean = true,
    val autoLoop: Boolean = true,
    val selectedGoogleEmail: String? = null,
    val totalBlockedAllTime: Long = 0L,
    val totalSavedKbAllTime: Long = 0L,
)

data class SessionMetrics(
    val blockedRequests: Long = 0L,
    val estimatedKbSaved: Long = 0L,
    val currentUrl: String = SHORTS_HOME_URL,
    val currentVideoId: String? = null,
    val currentTitle: String = "",
    val isLoading: Boolean = true,
    val loadProgress: Int = 0,
    val isOffline: Boolean = false,
    val isYouTubeSignedIn: Boolean = false,
    val isOnAuthPage: Boolean = false,
    val cacheSizeBytes: Long = 0L,
)

const val SHORTS_HOME_URL = "https://m.youtube.com/shorts"
const val GOOGLE_LOGIN_BASE_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2Fshorts"
