package com.example.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppDestination
import com.example.data.ChronoEntry
import com.example.data.DataSaverMode
import com.example.data.DEFAULT_PRELOAD_BATCH_SIZE
import com.example.data.DoubleBlinkAction
import com.example.data.EyeAttentionStatus
import com.example.data.FUNNY_SHORTS_BREAK_URL
import com.example.data.FocusRatioTarget
import com.example.data.KnowledgeNoteEntity
import com.example.data.KnowledgeRepository
import com.example.data.PreloadState
import com.example.data.PreferencesRepository
import com.example.data.SHORTS_HOME_URL
import com.example.data.SavedShortEntity
import com.example.data.SessionMetrics
import com.example.data.ShortCategory
import com.example.data.ShortRepository
import com.example.data.ThemeMode
import com.example.data.UserPreferences
import com.example.engine.CacheUtils
import com.example.engine.PreloadBatchTracker
import com.example.engine.ShortsUrlPolicy
import com.example.engine.TopicClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    data object PausePlayback : WebViewCommand
    data object ResumePlayback : WebViewCommand
    data object TogglePlayPause : WebViewCommand
    data object ApplyOptimizations : WebViewCommand
    data class SetCleanScreen(val enabled: Boolean) : WebViewCommand
    data object ClearCache : WebViewCommand
    data object ClearCookiesAndLogout : WebViewCommand
    data class SyncPreloader(val batchNumber: Int, val batchSize: Int, val active: Boolean) : WebViewCommand
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val prefsRepository = PreferencesRepository(application)
    private val shortRepository = ShortRepository(database.shortDao())
    private val knowledgeRepository = KnowledgeRepository(database.knowledgeNoteDao())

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

    val knowledgeNotes: StateFlow<List<KnowledgeNoteEntity>> = knowledgeRepository.notes
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val _selectedDestination = MutableStateFlow(AppDestination.SHORTS)
    val selectedDestination: StateFlow<AppDestination> = _selectedDestination.asStateFlow()

    private val batchTracker = PreloadBatchTracker(DEFAULT_PRELOAD_BATCH_SIZE)

    private val _session = MutableStateFlow(
        SessionMetrics(
            isOffline = !isNetworkConnected(application),
            isOnWifi = isWifiConnected(application),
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

    private var lastVideoIdSeen: String? = null
    private var lastVideoStartMs: Long = 0L
    private var lastEyeAutoPaused = false
    private var breathingJob: Job? = null
    private var gestureFeedbackJob: Job? = null

    init {
        refreshCacheSize()
        refreshYouTubeSessionStatus()
        viewModelScope.launch {
            preferences.collect { prefs ->
                batchTracker.updateBatchSize(prefs.preloadBatchSize)
                val snap = batchTracker.snapshot()
                val onWifi = isWifiConnected(getApplication())
                val pausedForCellular = prefs.preloadEnabled && prefs.preloadWifiOnly && !onWifi
                _session.update {
                    it.copy(
                        isOnWifi = onWifi,
                        preload = it.preload.copy(
                            batchNumber = snap.batchNumber,
                            batchSize = prefs.preloadBatchSize,
                            positionInBatch = snap.positionInBatch,
                            totalWatchedInSession = snap.totalWatched,
                            pausedForCellular = pausedForCellular,
                        ),
                    )
                }
            }
        }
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
        val onWifi = isWifiConnected(getApplication())
        val prefs = preferences.value
        val pausedForCellular = prefs.preloadEnabled && prefs.preloadWifiOnly && !onWifi
        val now = System.currentTimeMillis()
        val isBreak = _session.value.focus.isBreakModeActive ||
            url.lowercase().contains("/hashtag/shortslucu") ||
            url.lowercase().contains("/hashtag/lucu")

        var updatedBatch = batchTracker.snapshot()
        var category = _session.value.currentCategory
        var newChronoStack = _session.value.focus.recentChronoStack
        var newPreviousShort = _session.value.focus.previousShort
        var consecutiveFunny = _session.value.focus.consecutiveFunnyCount
        var consecutiveSkips = _session.value.focus.consecutiveFastSkips
        var showCooldown = _session.value.focus.showCooldownBanner

        if (videoId != null && !isAuth) {
            val canonical = ShortsUrlPolicy.normalizeShortUrl(url)
            category = TopicClassifier.classify(titleHint, url, forceFunnyIfBreak = isBreak)
            batchTracker.updateBatchSize(prefs.preloadBatchSize)
            updatedBatch = batchTracker.onVideoVisited(videoId)

            val prevId = lastVideoIdSeen
            if (prevId != null && prevId != videoId) {
                val elapsedSec = ((now - lastVideoStartMs) / 1000L).coerceAtLeast(0L)
                val isFastSkip = elapsedSec in 1L..3L
                if (isFastSkip) {
                    consecutiveSkips += 1
                } else {
                    consecutiveSkips = 0
                }

                // Track previous Short for instant Chrono-Recall
                val prevEntry = newChronoStack.firstOrNull { it.videoId == prevId }
                    ?: ChronoEntry(
                        videoId = prevId,
                        url = ShortsUrlPolicy.normalizeShortUrl("https://m.youtube.com/shorts/$prevId"),
                        title = _session.value.currentTitle.ifBlank { "YouTube Short #$prevId" },
                        category = _session.value.currentCategory,
                        visitedAt = lastVideoStartMs.takeIf { it > 0L } ?: now,
                    )
                newPreviousShort = prevEntry

                viewModelScope.launch {
                    prefsRepository.recordDailyShortWatch(
                        category = _session.value.currentCategory,
                        isFastSkip = isFastSkip,
                        elapsedSeconds = elapsedSec,
                    )
                }

                if (category.isFunny) {
                    consecutiveFunny += 1
                } else if (category.isSkill) {
                    consecutiveFunny = 0
                    showCooldown = false
                }

                if (consecutiveFunny >= prefs.funnyBreakLimit || consecutiveSkips >= 5) {
                    showCooldown = true
                }
            }

            if (prevId != videoId) {
                lastVideoIdSeen = videoId
                lastVideoStartMs = now
                val entry = ChronoEntry(
                    videoId = videoId,
                    url = canonical,
                    title = titleHint.ifBlank { "YouTube Short #$videoId" },
                    category = category,
                    visitedAt = now,
                )
                newChronoStack = (listOf(entry) + newChronoStack.filterNot { it.videoId == videoId }).take(15)
                viewModelScope.launch {
                    shortRepository.recordWatch(videoId, canonical, titleHint)
                    prefsRepository.saveLastWatchedShort(videoId, canonical, entry.title)
                }
            }
        }

        _session.update {
            it.copy(
                currentUrl = url,
                currentVideoId = videoId ?: it.currentVideoId.takeIf { _ -> !isAuth },
                currentTitle = titleHint.ifBlank { it.currentTitle },
                currentCategory = if (videoId != null) category else it.currentCategory,
                isOnAuthPage = isAuth,
                isYouTubeSignedIn = signedIn,
                isOffline = !isNetworkConnected(getApplication()),
                isOnWifi = onWifi,
                preload = it.preload.copy(
                    batchNumber = updatedBatch.batchNumber,
                    batchSize = updatedBatch.batchSize,
                    positionInBatch = updatedBatch.positionInBatch,
                    totalWatchedInSession = updatedBatch.totalWatched,
                    preparedInBatch = if (updatedBatch.rolloverTriggered) 0 else it.preload.preparedInBatch,
                    discoveredInBatch = if (updatedBatch.rolloverTriggered) 0 else it.preload.discoveredInBatch,
                    isPreparing = if (updatedBatch.rolloverTriggered) prefs.preloadEnabled && !pausedForCellular else it.preload.isPreparing,
                    pausedForCellular = pausedForCellular,
                ),
                focus = it.focus.copy(
                    consecutiveFunnyCount = consecutiveFunny,
                    consecutiveFastSkips = consecutiveSkips,
                    isBreakModeActive = isBreak && !isAuth,
                    showCooldownBanner = showCooldown,
                    recentChronoStack = newChronoStack,
                    previousShort = newPreviousShort,
                ),
            )
        }

        if (updatedBatch.rolloverTriggered && prefs.preloadEnabled && !pausedForCellular) {
            _webViewCommands.tryEmit(
                WebViewCommand.SyncPreloader(
                    batchNumber = updatedBatch.batchNumber,
                    batchSize = updatedBatch.batchSize,
                    active = true,
                ),
            )
            _snackbarMessages.tryEmit(
                "Batch #${updatedBatch.batchNumber}: menyiapkan ${updatedBatch.batchSize} Short berikutnya",
            )
        }
    }

    fun onWebViewTitleExtracted(title: String) {
        if (title.isBlank()) return
        val currentId = _session.value.currentVideoId
        val currentUrl = _session.value.currentUrl
        val category = TopicClassifier.classify(
            title = title,
            url = currentUrl,
            forceFunnyIfBreak = _session.value.focus.isBreakModeActive,
        )
        _session.update { state ->
            val updatedStack = state.focus.recentChronoStack.map {
                if (it.videoId == currentId) it.copy(title = title, category = category) else it
            }
            state.copy(
                currentTitle = title,
                currentCategory = category,
                focus = state.focus.copy(recentChronoStack = updatedStack),
            )
        }
        if (currentId != null) {
            val canonical = ShortsUrlPolicy.normalizeShortUrl(currentUrl)
            viewModelScope.launch {
                shortRepository.recordWatch(currentId, canonical, title)
                prefsRepository.saveLastWatchedShort(currentId, canonical, title)
            }
        }
    }

    fun onPreloadStatusReported(
        batchNumber: Int,
        prepared: Int,
        discovered: Int,
        isPreparing: Boolean,
    ) {
        val prefs = preferences.value
        val onWifi = isWifiConnected(getApplication())
        val pausedForCellular = prefs.preloadEnabled && prefs.preloadWifiOnly && !onWifi
        _session.update {
            it.copy(
                isOnWifi = onWifi,
                preload = it.preload.copy(
                    batchNumber = batchNumber.coerceAtLeast(it.preload.batchNumber),
                    batchSize = prefs.preloadBatchSize,
                    preparedInBatch = prepared.coerceIn(0, prefs.preloadBatchSize),
                    discoveredInBatch = discovered.coerceIn(0, prefs.preloadBatchSize),
                    isPreparing = isPreparing && !pausedForCellular,
                    pausedForCellular = pausedForCellular,
                ),
            )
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

    // --- Chrono-Recall ---
    fun recallPreviousShort() {
        val prev = _session.value.focus.previousShort
        if (prev != null) {
            _selectedDestination.value = AppDestination.SHORTS
            _webViewCommands.tryEmit(WebViewCommand.LoadUrl(prev.url))
            _snackbarMessages.tryEmit("Chrono-Recall: kembali ke \"${prev.title.take(36)}\"")
            return
        }
        val persistedUrl = preferences.value.lastWatchedUrl
        if (!persistedUrl.isNullOrBlank()) {
            _selectedDestination.value = AppDestination.SHORTS
            _webViewCommands.tryEmit(WebViewCommand.LoadUrl(persistedUrl))
            _snackbarMessages.tryEmit("Chrono-Recall: melanjutkan Short terakhir")
            return
        }
        _snackbarMessages.tryEmit("Belum ada Short sebelumnya untuk dipanggil ulang.")
    }

    fun resumePersistedLastShort() {
        val url = preferences.value.lastWatchedUrl ?: return
        _selectedDestination.value = AppDestination.SHORTS
        _webViewCommands.tryEmit(WebViewCommand.LoadUrl(url))
    }

    // --- Knowledge Vault ("Tangkap Inti") ---
    fun captureKnowledgeNote(
        category: ShortCategory,
        takeaway1: String,
        takeaway2: String,
        takeaway3: String,
        checklistText: String,
        note: String,
    ) {
        val state = _session.value
        val videoId = state.currentVideoId ?: ShortsUrlPolicy.extractShortId(state.currentUrl) ?: "note_${System.currentTimeMillis()}"
        val url = ShortsUrlPolicy.normalizeShortUrl(state.currentUrl)
        val title = state.currentTitle.ifBlank { "YouTube Short #$videoId" }
        val lines = checklistText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        viewModelScope.launch {
            knowledgeRepository.saveNote(
                videoId = videoId,
                url = url,
                title = title,
                category = category,
                takeaway1 = takeaway1.ifBlank { "Poin penting dari \"$title\"" },
                takeaway2 = takeaway2,
                takeaway3 = takeaway3,
                checklistLines = lines,
                note = note,
            )
            _snackbarMessages.emit("Inti video tersimpan di Knowledge Vault")
        }
    }

    fun toggleKnowledgeChecklistLine(note: KnowledgeNoteEntity, lineIndex: Int) {
        viewModelScope.launch {
            knowledgeRepository.toggleChecklistLine(note.id, note.checklistRaw, lineIndex)
        }
    }

    fun deleteKnowledgeNote(noteId: Long) {
        viewModelScope.launch {
            knowledgeRepository.deleteNote(noteId)
            _snackbarMessages.emit("Catatan Vault dihapus")
        }
    }

    // --- Dopamine-Paced Learning Loop & Bonus Short Lucu ---
    fun setFocusRatioTarget(target: FocusRatioTarget) {
        viewModelScope.launch {
            prefsRepository.setFocusRatioTarget(target)
        }
    }

    fun openFunnyShortsBreak() {
        _selectedDestination.value = AppDestination.SHORTS
        _session.update {
            it.copy(
                focus = it.focus.copy(
                    isBreakModeActive = true,
                    showCooldownBanner = false,
                ),
            )
        }
        _webViewCommands.tryEmit(WebViewCommand.LoadUrl(FUNNY_SHORTS_BREAK_URL))
        _snackbarMessages.tryEmit("Mode Jeda: Short Lucu (maks ${preferences.value.funnyBreakLimit} video)")
    }

    fun dismissCooldownBanner() {
        _session.update {
            it.copy(
                focus = it.focus.copy(
                    showCooldownBanner = false,
                    consecutiveFastSkips = 0,
                ),
            )
        }
    }

    fun startBreathingBreak() {
        breathingJob?.cancel()
        _webViewCommands.tryEmit(WebViewCommand.PausePlayback)
        _session.update {
            it.copy(
                focus = it.focus.copy(
                    breathingSecondsLeft = 30,
                    showCooldownBanner = false,
                ),
            )
        }
        breathingJob = viewModelScope.launch {
            for (sec in 29 downTo 0) {
                delay(1_000L)
                _session.update {
                    it.copy(focus = it.focus.copy(breathingSecondsLeft = sec))
                }
            }
            _webViewCommands.tryEmit(WebViewCommand.ResumePlayback)
        }
    }

    fun stopBreathingBreak() {
        breathingJob?.cancel()
        _session.update { it.copy(focus = it.focus.copy(breathingSecondsLeft = 0)) }
        _webViewCommands.tryEmit(WebViewCommand.ResumePlayback)
    }

    // --- Eye-Pause & Auto-Sleep ---
    fun setEyePauseEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setEyePauseEnabled(enabled)
            if (!enabled) {
                lastEyeAutoPaused = false
                _session.update { it.copy(focus = it.focus.copy(eyeStatus = EyeAttentionStatus.OFF)) }
                _webViewCommands.tryEmit(WebViewCommand.ResumePlayback)
            }
        }
    }

    fun setEyePauseDelaySec(seconds: Int) {
        viewModelScope.launch {
            prefsRepository.setEyePauseDelaySec(seconds)
        }
    }

    fun setAutoSleepEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setAutoSleepEnabled(enabled)
        }
    }

    fun setFingerSwipeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setFingerSwipeEnabled(enabled)
        }
    }

    fun setAirWaveEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setAirWaveEnabled(enabled)
            if (enabled) {
                showGestureFeedback("Sensor usap tangan aktif")
            }
        }
    }

    fun setDoubleBlinkEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setDoubleBlinkEnabled(enabled)
            if (enabled) {
                showGestureFeedback("Kontrol 2× kedip aktif")
            } else if (!preferences.value.eyePauseEnabled) {
                lastEyeAutoPaused = false
                _session.update { it.copy(focus = it.focus.copy(eyeStatus = EyeAttentionStatus.OFF)) }
            }
        }
    }

    fun setDoubleBlinkAction(action: DoubleBlinkAction) {
        viewModelScope.launch {
            prefsRepository.setDoubleBlinkAction(action)
        }
    }

    fun onDoubleBlinkTriggered() {
        when (preferences.value.doubleBlinkAction) {
            DoubleBlinkAction.NEXT_SHORT -> {
                _webViewCommands.tryEmit(WebViewCommand.NextShort)
                showGestureFeedback("2× Kedip → Next Short")
            }
            DoubleBlinkAction.PLAY_PAUSE -> {
                _webViewCommands.tryEmit(WebViewCommand.TogglePlayPause)
                showGestureFeedback("2× Kedip → Putar / Jeda")
            }
            DoubleBlinkAction.BOOKMARK -> {
                toggleCurrentBookmark()
                showGestureFeedback("2× Kedip → Bookmark")
            }
        }
    }

    fun onAirWaveAvailabilityChanged(available: Boolean) {
        _session.update { it.copy(focus = it.focus.copy(airWaveAvailable = available)) }
    }

    fun onAirWaveNext() {
        _webViewCommands.tryEmit(WebViewCommand.NextShort)
        showGestureFeedback("Usap tangan → Next Short")
    }

    fun onAirWavePrev() {
        _webViewCommands.tryEmit(WebViewCommand.PrevShort)
        showGestureFeedback("Usap tangan 2× → Sebelumnya")
    }

    fun toggleCleanScreen() {
        setCleanScreen(!_session.value.focus.cleanScreenEnabled)
    }

    fun setCleanScreen(enabled: Boolean) {
        _session.update { it.copy(focus = it.focus.copy(cleanScreenEnabled = enabled)) }
        _webViewCommands.tryEmit(WebViewCommand.SetCleanScreen(enabled))
        showGestureFeedback(if (enabled) "Layar bersih aktif" else "Kontrol ditampilkan")
    }

    fun showGestureFeedback(text: String) {
        gestureFeedbackJob?.cancel()
        _session.update { it.copy(focus = it.focus.copy(gestureFeedbackText = text)) }
        gestureFeedbackJob = viewModelScope.launch {
            delay(1_300L)
            _session.update { it.copy(focus = it.focus.copy(gestureFeedbackText = null)) }
        }
    }

    fun onEyeStatusChanged(status: EyeAttentionStatus) {
        _session.update { it.copy(focus = it.focus.copy(eyeStatus = status)) }
        when (status) {
            EyeAttentionStatus.PAUSED_AWAY, EyeAttentionStatus.AUTO_SLEEP -> {
                if (!lastEyeAutoPaused) {
                    lastEyeAutoPaused = true
                    _webViewCommands.tryEmit(WebViewCommand.PausePlayback)
                }
            }
            EyeAttentionStatus.WATCHING -> {
                if (lastEyeAutoPaused) {
                    lastEyeAutoPaused = false
                    _webViewCommands.tryEmit(WebViewCommand.ResumePlayback)
                }
            }
            else -> Unit
        }
    }

    // --- Existing Controls ---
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

    fun openUrlInShorts(url: String) {
        _selectedDestination.value = AppDestination.SHORTS
        _webViewCommands.tryEmit(WebViewCommand.LoadUrl(url))
    }

    fun openShortsFeed() {
        _selectedDestination.value = AppDestination.SHORTS
        _session.update {
            it.copy(
                focus = it.focus.copy(
                    isBreakModeActive = false,
                    consecutiveFunnyCount = 0,
                    showCooldownBanner = false,
                ),
            )
        }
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

    fun setPreloadEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setPreloadEnabled(enabled)
            val snap = batchTracker.snapshot()
            val canRun = enabled && !(preferences.value.preloadWifiOnly && !isWifiConnected(getApplication()))
            _webViewCommands.tryEmit(WebViewCommand.SyncPreloader(snap.batchNumber, snap.batchSize, canRun))
        }
    }

    fun setPreloadBatchSize(size: Int) {
        viewModelScope.launch {
            val safe = size.coerceIn(3, 15)
            batchTracker.updateBatchSize(safe)
            prefsRepository.setPreloadBatchSize(safe)
            val snap = batchTracker.snapshot()
            val canRun = preferences.value.preloadEnabled &&
                !(preferences.value.preloadWifiOnly && !isWifiConnected(getApplication()))
            _webViewCommands.tryEmit(WebViewCommand.SyncPreloader(snap.batchNumber, safe, canRun))
            _snackbarMessages.tryEmit("Ukuran batch preload diatur ke $safe video")
        }
    }

    fun setPreloadWifiOnly(wifiOnly: Boolean) {
        viewModelScope.launch {
            prefsRepository.setPreloadWifiOnly(wifiOnly)
            val snap = batchTracker.snapshot()
            val canRun = preferences.value.preloadEnabled && !(wifiOnly && !isWifiConnected(getApplication()))
            _webViewCommands.tryEmit(WebViewCommand.SyncPreloader(snap.batchNumber, snap.batchSize, canRun))
        }
    }

    fun triggerNextPreloadBatch() {
        val prefs = preferences.value
        if (!prefs.preloadEnabled) {
            _snackbarMessages.tryEmit("Aktifkan Batch Preload terlebih dahulu.")
            return
        }
        val onWifi = isWifiConnected(getApplication())
        if (prefs.preloadWifiOnly && !onWifi) {
            _snackbarMessages.tryEmit("Preload dijeda karena mode Hanya Wi-Fi aktif.")
            return
        }
        val next = batchTracker.triggerManualNextBatch()
        _session.update {
            it.copy(
                preload = PreloadState(
                    batchNumber = next.batchNumber,
                    batchSize = next.batchSize,
                    positionInBatch = 0,
                    preparedInBatch = 0,
                    discoveredInBatch = 0,
                    totalWatchedInSession = next.totalWatched,
                    isPreparing = true,
                    pausedForCellular = false,
                ),
            )
        }
        _webViewCommands.tryEmit(WebViewCommand.SyncPreloader(next.batchNumber, next.batchSize, true))
        _snackbarMessages.tryEmit("Menyiapkan batch #${next.batchNumber} (${next.batchSize} video berikutnya)")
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

    private fun isWifiConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    override fun onCleared() {
        breathingJob?.cancel()
        gestureFeedbackJob?.cancel()
        flushSavings()
        super.onCleared()
    }
}
