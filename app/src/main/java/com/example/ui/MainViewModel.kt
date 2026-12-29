package com.example.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppDestination
import com.example.data.DataSaverMode
import com.example.data.PreferencesRepository
import com.example.data.SHORTS_HOME_URL
import com.example.data.SavedShortEntity
import com.example.data.SessionMetrics
import com.example.data.ShortRepository
import com.example.data.ThemeMode
import com.example.data.UserPreferences
import com.example.engine.CacheUtils
import com.example.engine.ShortsUrlPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface WebViewCommand {
    data class LoadUrl(val url: String) : WebViewCommand
    data object Reload : WebViewCommand
    data object NextShort : WebViewCommand
    data object PrevShort : WebViewCommand
    data object ApplyOptimizations : WebViewCommand
    data object ClearCache : WebViewCommand
    data object ClearCookiesAndLogout : WebViewCommand
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepository = PreferencesRepository(application)
    private val shortRepository = ShortRepository(AppDatabase.getInstance(application).shortDao())

    val preferences: StateFlow<UserPreferences> = prefsRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UserPreferences(),
        )

    val bookmarks: StateFlow<List<SavedShortEntity>> = shortRepository.bookmarks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val history: StateFlow<List<SavedShortEntity>> = shortRepository.history
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val _selectedDestination = MutableStateFlow(AppDestination.SHORTS)
    val selectedDestination: StateFlow<AppDestination> = _selectedDestination.asStateFlow()

    private val _session = MutableStateFlow(
        SessionMetrics(
            isOffline = !isNetworkConnected(application),
            isYouTubeSignedIn = ShortsUrlPolicy.hasActiveYouTubeSession(),
        ),
    )
    val session: StateFlow<SessionMetrics> = _session.asStateFlow()

    private val _pendingExternalVideoUrl = MutableStateFlow<String?>(null)
    val pendingExternalVideoUrl: StateFlow<String?> = _pendingExternalVideoUrl.asStateFlow()

    private val _webViewCommands = MutableSharedFlow<WebViewCommand>(extraBufferCapacity = 16)
    val webViewCommands: SharedFlow<WebViewCommand> = _webViewCommands.asSharedFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var pendingBlockedDelta = 0L
    private var pendingSavedKbDelta = 0L

    init {
        refreshCacheSize()
        refreshYouTubeSessionStatus()
    }

    fun selectDestination(destination: AppDestination) {
        _selectedDestination.value = destination
        if (destination == AppDestination.DATA_SAVER) {
            refreshCacheSize()
        } else if (destination == AppDestination.ACCOUNT) {
            refreshYouTubeSessionStatus()
        }
    }

    fun onWebViewLoadingChanged(isLoading: Boolean, progress: Int) {
        _session.update {
            it.copy(
                isLoading = isLoading,
                loadProgress = progress,
                isOffline = !isNetworkConnected(getApplication()),
            )
        }
    }

    fun onWebViewUrlChanged(url: String, titleHint: String) {
        val videoId = ShortsUrlPolicy.extractShortId(url)
        val isAuth = ShortsUrlPolicy.isAuthUrl(url)
        val signedIn = ShortsUrlPolicy.hasActiveYouTubeSession()
        _session.update {
            it.copy(
                currentUrl = url,
                currentVideoId = videoId ?: it.currentVideoId.takeIf { _ -> !isAuth },
                currentTitle = titleHint.ifBlank { it.currentTitle },
                isOnAuthPage = isAuth,
                isYouTubeSignedIn = signedIn,
                isOffline = !isNetworkConnected(getApplication()),
            )
        }
        if (videoId != null) {
            val canonical = ShortsUrlPolicy.normalizeShortUrl(url)
            viewModelScope.launch {
                shortRepository.recordWatch(videoId, canonical, titleHint)
            }
        }
    }

    fun onWebViewTitleExtracted(title: String) {
        if (title.isBlank()) return
        val currentId = _session.value.currentVideoId
        val currentUrl = _session.value.currentUrl
        _session.update { it.copy(currentTitle = title) }
        if (currentId != null) {
            viewModelScope.launch {
                shortRepository.recordWatch(currentId, ShortsUrlPolicy.normalizeShortUrl(currentUrl), title)
            }
        }
    }

    fun onRequestBlocked(estimatedKb: Long) {
        _session.update {
            it.copy(
                blockedRequests = it.blockedRequests + 1L,
                estimatedKbSaved = it.estimatedKbSaved + estimatedKb,
            )
        }
        pendingBlockedDelta += 1L
        pendingSavedKbDelta += estimatedKb
        if (pendingBlockedDelta >= 5L) {
            flushSavings()
        }
    }

    fun flushSavings() {
        val blocked = pendingBlockedDelta
        val kb = pendingSavedKbDelta
        if (blocked <= 0L && kb <= 0L) return
        pendingBlockedDelta = 0L
        pendingSavedKbDelta = 0L
        viewModelScope.launch {
            prefsRepository.addSavings(blocked, kb)
        }
    }

    fun onNonShortLinkIntercepted(url: String) {
        _pendingExternalVideoUrl.value = url
    }

    fun dismissExternalVideoPrompt() {
        _pendingExternalVideoUrl.value = null
    }

    fun handleIncomingDeepLink(url: String) {
        val target = ShortsUrlPolicy.normalizeShortUrl(url)
        _selectedDestination.value = AppDestination.SHORTS
        _webViewCommands.tryEmit(WebViewCommand.LoadUrl(target))
    }

    fun openShortFromSaved(entity: SavedShortEntity) {
        _selectedDestination.value = AppDestination.SHORTS
        _webViewCommands.tryEmit(WebViewCommand.LoadUrl(entity.url))
    }

    fun openShortsFeed() {
        _selectedDestination.value = AppDestination.SHORTS
        _webViewCommands.tryEmit(WebViewCommand.LoadUrl(SHORTS_HOME_URL))
    }

    fun reloadShorts() {
        _session.update { it.copy(isOffline = !isNetworkConnected(getApplication())) }
        _webViewCommands.tryEmit(WebViewCommand.Reload)
    }

    fun nextShort() {
        _webViewCommands.tryEmit(WebViewCommand.NextShort)
    }

    fun prevShort() {
        _webViewCommands.tryEmit(WebViewCommand.PrevShort)
    }

    fun toggleCurrentBookmark() {
        val state = _session.value
        val videoId = state.currentVideoId ?: ShortsUrlPolicy.extractShortId(state.currentUrl)
        if (videoId == null) {
            _snackbarMessages.tryEmit("Putar sebuah Short terlebih dahulu untuk menyimpan.")
            return
        }
        val url = ShortsUrlPolicy.normalizeShortUrl(state.currentUrl)
        viewModelScope.launch {
            val saved = shortRepository.toggleBookmark(videoId, url, state.currentTitle)
            _snackbarMessages.emit(
                if (saved) "Short disimpan ke daftar lokal" else "Short dihapus dari simpanan",
            )
        }
    }

    fun removeBookmark(videoId: String) {
        viewModelScope.launch {
            shortRepository.removeBookmark(videoId)
            _snackbarMessages.emit("Short dihapus dari simpanan")
        }
    }

    fun deleteHistoryItem(videoId: String) {
        viewModelScope.launch {
            shortRepository.deleteHistoryItem(videoId)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            shortRepository.clearAllHistory()
            _snackbarMessages.emit("Riwayat tontonan dibersihkan")
        }
    }

    fun setDataSaverMode(mode: DataSaverMode) {
        viewModelScope.launch {
            prefsRepository.setDataSaverMode(mode)
            _webViewCommands.tryEmit(WebViewCommand.ApplyOptimizations)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepository.setThemeMode(mode) }
    }

    fun setBlockAdsAndTrackers(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setBlockAdsAndTrackers(enabled)
            _webViewCommands.tryEmit(WebViewCommand.ApplyOptimizations)
        }
    }

    fun setHideClutter(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setHideClutter(enabled)
            _webViewCommands.tryEmit(WebViewCommand.ApplyOptimizations)
        }
    }

    fun setAutoLoop(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setAutoLoop(enabled)
            _webViewCommands.tryEmit(WebViewCommand.ApplyOptimizations)
        }
    }

    fun onGoogleAccountPicked(email: String) {
        viewModelScope.launch {
            prefsRepository.setSelectedGoogleEmail(email)
            _snackbarMessages.emit("Akun dipilih: $email")
        }
    }

    fun startYouTubeLogin(useEmailHint: Boolean = true) {
        val email = if (useEmailHint) preferences.value.selectedGoogleEmail else null
        val loginUrl = ShortsUrlPolicy.buildGoogleLoginUrl(email)
        _selectedDestination.value = AppDestination.SHORTS
        _webViewCommands.tryEmit(WebViewCommand.LoadUrl(loginUrl))
    }

    fun logoutAndClearSession() {
        viewModelScope.launch {
            prefsRepository.setSelectedGoogleEmail(null)
            _webViewCommands.tryEmit(WebViewCommand.ClearCookiesAndLogout)
            _session.update { it.copy(isYouTubeSignedIn = false, isOnAuthPage = false) }
            _snackbarMessages.emit("Sesi akun berhasil dibersihkan")
        }
    }

    fun clearWebViewCache() {
        _webViewCommands.tryEmit(WebViewCommand.ClearCache)
        viewModelScope.launch {
            _snackbarMessages.emit("Cache dibersihkan")
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                CacheUtils.calculateCacheSizeBytes(getApplication())
            }
            _session.update { it.copy(cacheSizeBytes = bytes) }
        }
    }

    fun refreshYouTubeSessionStatus() {
        _session.update {
            it.copy(isYouTubeSignedIn = ShortsUrlPolicy.hasActiveYouTubeSession())
        }
    }

    fun resetDataSaverStats() {
        pendingBlockedDelta = 0L
        pendingSavedKbDelta = 0L
        _session.update { it.copy(blockedRequests = 0L, estimatedKbSaved = 0L) }
        viewModelScope.launch {
            prefsRepository.resetStats()
            _snackbarMessages.emit("Statistik hemat data direset")
        }
    }

    fun notifyMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    private fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    override fun onCleared() {
        flushSavings()
        super.onCleared()
    }
}
