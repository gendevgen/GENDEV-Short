package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwipeUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.EyeAttentionStatus
import com.example.data.SHORTS_HOME_URL
import com.example.data.SessionMetrics
import com.example.data.UserPreferences
import com.example.engine.ShortsScriptInjector
import com.example.engine.ShortsUrlPolicy
import com.example.ui.WebViewCommand
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SaverMint
import com.example.ui.theme.ShortCrimson
import com.example.ui.theme.WarmAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import org.json.JSONObject
import java.io.ByteArrayInputStream

private val OverlayGlass = Color(0x8809090E)
private val OverlayGlassSubtle = Color(0x5A09090E)

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ShortsPlayerScreen(
    isActive: Boolean,
    preferences: UserPreferences,
    session: SessionMetrics,
    isCurrentBookmarked: Boolean,
    commands: SharedFlow<WebViewCommand>,
    onLoadingChanged: (Boolean, Int) -> Unit,
    onUrlChanged: (String, String) -> Unit,
    onTitleExtracted: (String) -> Unit,
    onRequestBlocked: (Long) -> Unit,
    onNonShortIntercepted: (String) -> Unit,
    onPreloadStatusReported: (batchNumber: Int, prepared: Int, discovered: Int, isPreparing: Boolean) -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenCaptureSheet: () -> Unit,
    onChronoRecall: () -> Unit,
    onOpenFunnyBreak: () -> Unit,
    onDismissCooldown: () -> Unit,
    onStartBreathingBreak: () -> Unit,
    onStopBreathingBreak: () -> Unit,
    onOpenShortsFeed: () -> Unit,
    onReload: () -> Unit,
    onNextShort: () -> Unit,
    onPrevShort: () -> Unit,
    onToggleAirWave: (Boolean) -> Unit,
    onToggleDoubleBlink: (Boolean) -> Unit,
    onToggleCleanScreen: () -> Unit,
    onGestureFeedback: (String) -> Unit,
    onOpenDataSaver: () -> Unit,
    onNotify: (String) -> Unit,
    onCacheCleared: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val currentPrefs by rememberUpdatedState(preferences)
    val currentSession by rememberUpdatedState(session)
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showToolsSheet by remember { mutableStateOf(false) }
    var hasPageError by remember { mutableStateOf(false) }
    var isVideoPlaying by remember { mutableStateOf(true) }
    var lastSwipeMs by remember { mutableStateOf(0L) }

    val isCleanScreen = session.focus.cleanScreenEnabled && !session.isOnAuthPage

    val blinkCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onToggleDoubleBlink(true)
        } else {
            onToggleDoubleBlink(false)
            onNotify(context.getString(R.string.double_blink_permission_needed))
        }
    }

    // Keep WebView alive across tab switches with clean pause/resume
    LaunchedEffect(isActive, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (isActive) {
            wv.onResume()
            wv.evaluateJavascript(ShortsScriptInjector.RESUME_VIDEOS_SCRIPT, null)
            isVideoPlaying = true
        } else {
            wv.evaluateJavascript(ShortsScriptInjector.STOP_PRELOADER_SCRIPT, null)
            wv.evaluateJavascript(ShortsScriptInjector.PAUSE_VIDEOS_SCRIPT, null)
            wv.onPause()
            isVideoPlaying = false
            CookieManager.getInstance().flush()
        }
    }

    // Gentle low-frequency polling for real preload progress & playback state sync
    LaunchedEffect(isActive, webViewRef, session.isOnAuthPage) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!isActive || session.isOnAuthPage) return@LaunchedEffect
        while (true) {
            delay(5_000L)
            wv.evaluateJavascript(ShortsScriptInjector.QUERY_PLAYBACK_STATE_SCRIPT) { raw ->
                val cleaned = raw?.trim()?.removePrefix("\"")?.removeSuffix("\"")
                when (cleaned) {
                    "playing" -> isVideoPlaying = true
                    "paused" -> isVideoPlaying = false
                }
            }
            if (currentPrefs.preloadEnabled && !currentSession.preload.pausedForCellular) {
                wv.evaluateJavascript(ShortsScriptInjector.GET_PRELOAD_STATUS_SCRIPT) { raw ->
                    val decoded = decodeJsJsonString(raw) ?: return@evaluateJavascript
                    runCatching {
                        val obj = JSONObject(decoded)
                        onPreloadStatusReported(
                            obj.optInt("batchNumber", currentSession.preload.batchNumber),
                            obj.optInt("prepared", 0),
                            obj.optInt("discovered", 0),
                            obj.optBoolean("isPreparing", false),
                        )
                    }
                }
            }
        }
    }

    // Handle imperative commands from ViewModel
    LaunchedEffect(commands, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        commands.collect { command ->
            when (command) {
                is WebViewCommand.LoadUrl -> {
                    hasPageError = false
                    isVideoPlaying = true
                    wv.loadUrl(command.url)
                }
                WebViewCommand.Reload -> {
                    hasPageError = false
                    isVideoPlaying = true
                    val url = wv.url
                    if (url.isNullOrBlank()) wv.loadUrl(SHORTS_HOME_URL) else wv.reload()
                }
                WebViewCommand.NextShort -> {
                    isVideoPlaying = true
                    wv.evaluateJavascript(ShortsScriptInjector.NEXT_SHORT_SCRIPT, null)
                }
                WebViewCommand.PrevShort -> {
                    isVideoPlaying = true
                    wv.evaluateJavascript(ShortsScriptInjector.PREV_SHORT_SCRIPT, null)
                }
                WebViewCommand.PausePlayback -> {
                    isVideoPlaying = false
                    wv.evaluateJavascript(ShortsScriptInjector.PAUSE_VIDEOS_SCRIPT, null)
                }
                WebViewCommand.ResumePlayback -> {
                    isVideoPlaying = true
                    wv.evaluateJavascript(ShortsScriptInjector.RESUME_VIDEOS_SCRIPT, null)
                }
                WebViewCommand.TogglePlayPause -> {
                    wv.evaluateJavascript(ShortsScriptInjector.TOGGLE_PLAY_PAUSE_SCRIPT) { raw ->
                        val cleaned = raw?.trim()?.removePrefix("\"")?.removeSuffix("\"")
                        isVideoPlaying = when (cleaned) {
                            "playing" -> true
                            "paused" -> false
                            else -> !isVideoPlaying
                        }
                    }
                }
                WebViewCommand.ApplyOptimizations -> {
                    wv.evaluateJavascript(
                        ShortsScriptInjector.buildOptimizationScript(
                            mode = currentPrefs.dataSaverMode,
                            hideClutter = currentPrefs.hideClutter,
                            autoLoop = currentPrefs.autoLoop,
                            cleanScreen = currentSession.focus.cleanScreenEnabled,
                        ),
                        null,
                    )
                }
                is WebViewCommand.SetCleanScreen -> {
                    wv.evaluateJavascript(
                        ShortsScriptInjector.buildCleanScreenScript(command.enabled),
                        null,
                    )
                }
                WebViewCommand.ClearCache -> {
                    wv.clearCache(true)
                    onCacheCleared()
                }
                WebViewCommand.ClearCookiesAndLogout -> {
                    val cm = CookieManager.getInstance()
                    cm.removeAllCookies {
                        cm.flush()
                        wv.post {
                            wv.clearHistory()
                            wv.loadUrl(SHORTS_HOME_URL)
                        }
                    }
                }
                is WebViewCommand.SyncPreloader -> {
                    wv.evaluateJavascript(
                        ShortsScriptInjector.buildPreloaderScript(
                            batchNumber = command.batchNumber,
                            batchSize = command.batchSize,
                            enabled = command.active,
                            dataSaverMode = currentPrefs.dataSaverMode,
                        ),
                        null,
                    )
                }
            }
        }
    }

    BackHandler(enabled = isActive && !isCleanScreen && (webViewRef?.canGoBack() == true || session.isOnAuthPage)) {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onOpenShortsFeed()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            CookieManager.getInstance().flush()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    fun togglePlayPause() {
        val wv = webViewRef ?: return
        wv.evaluateJavascript(ShortsScriptInjector.TOGGLE_PLAY_PAUSE_SCRIPT) { raw ->
            val cleaned = raw?.trim()?.removePrefix("\"")?.removeSuffix("\"")
            isVideoPlaying = when (cleaned) {
                "playing" -> true
                "paused" -> false
                else -> !isVideoPlaying
            }
        }
    }

    if (showToolsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showToolsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Alat Shorts",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "B${session.preload.batchNumber} ${session.preload.preparedInBatch}/${session.preload.batchSize} • ${session.blockedRequests} blok",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                SheetActionRow(
                    icon = if (session.focus.cleanScreenEnabled) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                    iconTint = SaverMint,
                    title = if (session.focus.cleanScreenEnabled) {
                        stringResource(R.string.clean_screen_exit)
                    } else {
                        stringResource(R.string.clean_screen_enable)
                    },
                    subtitle = stringResource(R.string.clean_screen_desc),
                    onClick = {
                        showToolsSheet = false
                        onToggleCleanScreen()
                    },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SheetCompactButton(
                        icon = Icons.Filled.KeyboardArrowUp,
                        label = "Sebelumnya",
                        onClick = {
                            showToolsSheet = false
                            onPrevShort()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SheetCompactButton(
                        icon = if (isVideoPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        label = if (isVideoPlaying) "Jeda" else "Putar",
                        onClick = {
                            showToolsSheet = false
                            togglePlayPause()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SheetCompactButton(
                        icon = Icons.Filled.KeyboardArrowDown,
                        label = "Berikutnya",
                        onClick = {
                            showToolsSheet = false
                            onNextShort()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                SheetActionRow(
                    icon = Icons.Filled.AutoAwesome,
                    iconTint = SaverMint,
                    title = "Tangkap Inti ke Vault",
                    subtitle = "Simpan 3 poin penting & checklist aksi",
                    onClick = {
                        showToolsSheet = false
                        onOpenCaptureSheet()
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.Replay,
                    iconTint = MaterialTheme.colorScheme.onSurface,
                    title = "Chrono-Recall",
                    subtitle = "Kembali ke Short sebelumnya yang sempat lewat",
                    onClick = {
                        showToolsSheet = false
                        onChronoRecall()
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.PanTool,
                    iconTint = if (preferences.airWaveEnabled) SaverMint else MaterialTheme.colorScheme.onSurface,
                    title = if (preferences.airWaveEnabled) "Sensor Usap Tangan: AKTIF" else "Aktifkan Sensor Usap Tangan",
                    subtitle = "1× usap di atas sensor HP = Next Short • 2× = Sebelumnya",
                    onClick = {
                        showToolsSheet = false
                        onToggleAirWave(!preferences.airWaveEnabled)
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.Visibility,
                    iconTint = if (preferences.doubleBlinkEnabled) SaverMint else MaterialTheme.colorScheme.onSurface,
                    title = if (preferences.doubleBlinkEnabled) {
                        "2× Kedip Mata: AKTIF (${preferences.doubleBlinkAction.label})"
                    } else {
                        "Aktifkan 2× Kedip Mata"
                    },
                    subtitle = "Kedip 2× cepat untuk ${preferences.doubleBlinkAction.label} (offline kamera depan)",
                    onClick = {
                        showToolsSheet = false
                        if (preferences.doubleBlinkEnabled) {
                            onToggleDoubleBlink(false)
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) onToggleDoubleBlink(true)
                            else blinkCameraLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.SentimentVerySatisfied,
                    iconTint = WarmAmber,
                    title = "Bonus Short Lucu (Jeda)",
                    subtitle = "Penyegar singkat setelah sesi fokus",
                    onClick = {
                        showToolsSheet = false
                        onOpenFunnyBreak()
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.Home,
                    iconTint = MaterialTheme.colorScheme.onSurface,
                    title = "Kembali ke Feed Utama",
                    subtitle = "Muat ulang aliran Shorts standar",
                    onClick = {
                        showToolsSheet = false
                        onOpenShortsFeed()
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.Bolt,
                    iconTint = SaverMint,
                    title = "Hemat Data & Batch Preload",
                    subtitle = "Kelola 3 profil hemat kuota dan batch 10 video",
                    onClick = {
                        showToolsSheet = false
                        onOpenDataSaver()
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SheetCompactButton(
                        icon = Icons.Filled.Share,
                        label = "Bagikan",
                        onClick = {
                            showToolsSheet = false
                            shareShortUrl(context, ShortsUrlPolicy.normalizeShortUrl(session.currentUrl))
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SheetCompactButton(
                        icon = Icons.Outlined.ContentCopy,
                        label = "Salin Link",
                        onClick = {
                            showToolsSheet = false
                            copyToClipboard(context, ShortsUrlPolicy.normalizeShortUrl(session.currentUrl))
                            onNotify(context.getString(R.string.shorts_link_copied))
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SheetCompactButton(
                        icon = Icons.Filled.Refresh,
                        label = "Muat Ulang",
                        onClick = {
                            showToolsSheet = false
                            onReload()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    // TRUE FULL-SCREEN TIKTOK-STYLE EDGE-TO-EDGE LAYOUT:
    // WebView always fills 100% width & height with zero bulky bars eating up the video!
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // 1. Edge-to-Edge Full-Screen Shorts WebView
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = if (session.isOnAuthPage) 52.dp else 0.dp)
                .testTag("shorts_webview"),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    setLayerType(View.LAYER_TYPE_NONE, null)
                    overScrollMode = View.OVER_SCROLL_NEVER

                    val gestureDetector = GestureDetector(
                        ctx,
                        object : GestureDetector.SimpleOnGestureListener() {
                            override fun onFling(
                                e1: MotionEvent?,
                                e2: MotionEvent,
                                velocityX: Float,
                                velocityY: Float,
                            ): Boolean {
                                if (!currentPrefs.fingerSwipeEnabled || currentSession.isOnAuthPage) {
                                    return false
                                }
                                val start = e1 ?: return false
                                val diffY = e2.y - start.y
                                val diffX = e2.x - start.x
                                val isVertical = kotlin.math.abs(diffY) > kotlin.math.abs(diffX) * 1.4f
                                if (!isVertical) return false

                                val now = System.currentTimeMillis()
                                if (now - lastSwipeMs < 650L) return false

                                when {
                                    diffY < -110f && velocityY < -1100f -> {
                                        lastSwipeMs = now
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onNextShort()
                                        onGestureFeedback(ctx.getString(R.string.gesture_feedback_next))
                                    }
                                    diffY > 110f && velocityY > 1100f -> {
                                        lastSwipeMs = now
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onPrevShort()
                                        onGestureFeedback(ctx.getString(R.string.gesture_feedback_prev))
                                    }
                                }
                                return false
                            }
                        },
                    )
                    setOnTouchListener { _, event ->
                        gestureDetector.onTouchEvent(event)
                        false
                    }

                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(this, true)

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        @Suppress("DEPRECATION")
                        databaseEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        setSupportZoom(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                        javaScriptCanOpenWindowsAutomatically = false
                        allowFileAccess = false
                        allowContentAccess = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        cacheMode = WebSettings.LOAD_DEFAULT
                        userAgentString = ShortsUrlPolicy.cleanUserAgent(userAgentString)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            safeBrowsingEnabled = true
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            onLoadingChanged(newProgress < 100, newProgress)
                        }

                        override fun onReceivedTitle(view: WebView?, title: String?) {
                            val clean = title.orEmpty()
                                .replace(Regex("""\s*-\s*YouTube\s*$""", RegexOption.IGNORE_CASE), "")
                                .trim()
                            if (clean.isNotBlank() && !clean.equals("YouTube", ignoreCase = true)) {
                                onTitleExtracted(clean)
                            }
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString() ?: return null
                            val savedKb = ShortsUrlPolicy.shouldBlockRequest(
                                url = reqUrl,
                                mode = currentPrefs.dataSaverMode,
                                blockTrackers = currentPrefs.blockAdsAndTrackers,
                                isAuthFlow = currentSession.isOnAuthPage,
                            )
                            if (savedKb > 0L) {
                                onRequestBlocked(savedKb)
                                return WebResourceResponse(
                                    "text/plain",
                                    "utf-8",
                                    ByteArrayInputStream(ByteArray(0)),
                                )
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val targetUri = request?.url ?: return false
                            val targetUrl = targetUri.toString()

                            if (targetUrl.startsWith("intent://") || targetUrl.startsWith("vnd.youtube://")) {
                                return true
                            }
                            if (ShortsUrlPolicy.isAuthUrl(targetUrl)) return false
                            if (ShortsUrlPolicy.isShortsOrRootUrl(targetUrl)) return false
                            if (ShortsUrlPolicy.isNonShortYouTubeContent(targetUrl)) {
                                val normalized = targetUri.path.orEmpty()
                                if (normalized == "/" || normalized.startsWith("/feed")) {
                                    view?.loadUrl(SHORTS_HOME_URL)
                                    onNotify("Gendev Short fokus hanya pada video Shorts.")
                                } else {
                                    onNonShortIntercepted(targetUrl)
                                }
                                return true
                            }
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, targetUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                            return true
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            hasPageError = false
                            if (url != null) onUrlChanged(url, "")
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            CookieManager.getInstance().flush()
                            if (url != null) onUrlChanged(url, view?.title.orEmpty())
                            if (view != null && !ShortsUrlPolicy.isAuthUrl(url)) {
                                view.evaluateJavascript(
                                    ShortsScriptInjector.buildOptimizationScript(
                                        mode = currentPrefs.dataSaverMode,
                                        hideClutter = currentPrefs.hideClutter,
                                        autoLoop = currentPrefs.autoLoop,
                                        cleanScreen = currentSession.focus.cleanScreenEnabled,
                                    ),
                                    null,
                                )
                                view.postDelayed(
                                    {
                                        val activePreload = currentPrefs.preloadEnabled && !currentSession.preload.pausedForCellular
                                        view.evaluateJavascript(
                                            ShortsScriptInjector.buildPreloaderScript(
                                                batchNumber = currentSession.preload.batchNumber,
                                                batchSize = currentPrefs.preloadBatchSize,
                                                enabled = activePreload,
                                                dataSaverMode = currentPrefs.dataSaverMode,
                                            ),
                                            null,
                                        )
                                    },
                                    2_500L,
                                )
                                view.evaluateJavascript(ShortsScriptInjector.EXTRACT_TITLE_SCRIPT) { raw ->
                                    val decoded = raw?.trim()?.removePrefix("\"")?.removeSuffix("\"")
                                        ?.replace("\\\"", "\"")
                                        .orEmpty()
                                    if (decoded.isNotBlank() && decoded != "null") {
                                        onTitleExtracted(decoded)
                                    }
                                }
                            }
                        }

                        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                            super.doUpdateVisitedHistory(view, url, isReload)
                            if (url != null) {
                                isVideoPlaying = true
                                onUrlChanged(url, "")
                                if (view != null && !ShortsUrlPolicy.isAuthUrl(url)) {
                                    view.evaluateJavascript(
                                        ShortsScriptInjector.buildCleanScreenScript(
                                            currentSession.focus.cleanScreenEnabled,
                                        ),
                                        null,
                                    )
                                    view.evaluateJavascript(ShortsScriptInjector.EXTRACT_TITLE_SCRIPT) { raw ->
                                        val decoded = raw?.trim()?.removePrefix("\"")?.removeSuffix("\"")
                                            ?.replace("\\\"", "\"")
                                            .orEmpty()
                                        if (decoded.isNotBlank() && decoded != "null") {
                                            onTitleExtracted(decoded)
                                        }
                                    }
                                }
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            super.onReceivedError(view, request, error)
                            if (request?.isForMainFrame == true) {
                                hasPageError = true
                            }
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?,
                        ): Boolean {
                            hasPageError = true
                            return true
                        }
                    }

                    webViewRef = this
                    loadUrl(SHORTS_HOME_URL)
                }
            },
        )

        // 2. Slim loading line right at top edge
        if (session.isLoading && session.loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { session.loadProgress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopCenter),
                color = ShortCrimson,
                trackColor = Color.Transparent,
            )
        }

        // 3. Dedicated slim bar ONLY while signing into Google Account
        if (session.isOnAuthPage) {
            Surface(
                color = Color(0xFF0E0E14),
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .align(Alignment.TopCenter),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Login Akun Google",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(session.currentUrl)))
                            }
                        },
                        modifier = Modifier.testTag("auth_open_browser_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Browser", maxLines = 1)
                    }
                    TextButton(
                        onClick = onOpenShortsFeed,
                        modifier = Modifier.testTag("auth_back_shorts_button"),
                    ) {
                        Text("Selesai", maxLines = 1)
                    }
                }
            }
        }

        // 4. Translucent Floating Top Chrome (hidden in Clean Screen mode!)
        if (!session.isOnAuthPage) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                // Top-left ultra-minimal status & batch pill
                AnimatedVisibility(
                    visible = !isCleanScreen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = OverlayGlass,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onOpenDataSaver() }
                            .testTag("hud_saver_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            session.focus.isBreakModeActive -> WarmAmber
                                            preferences.eyePauseEnabled && session.focus.eyeStatus == EyeAttentionStatus.PAUSED_AWAY -> WarmAmber
                                            isVideoPlaying -> SaverMint
                                            else -> ShortCrimson
                                        },
                                    ),
                            )
                            Text(
                                text = when {
                                    session.focus.isBreakModeActive -> "Jeda Lucu"
                                    preferences.preloadEnabled -> "B${session.preload.batchNumber} ${session.preload.preparedInBatch}/${session.preload.batchSize}"
                                    else -> "Gendev"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Top-right Clean Screen toggle (38dp visual circle inside 48dp touch target)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(48.dp)
                        .clickable { onToggleCleanScreen() }
                        .testTag("shorts_clean_screen_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (isCleanScreen) OverlayGlassSubtle else OverlayGlass),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isCleanScreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            contentDescription = stringResource(
                                if (isCleanScreen) R.string.clean_screen_exit else R.string.clean_screen_enable,
                            ),
                            tint = if (isCleanScreen) Color.White.copy(alpha = 0.78f) else SaverMint,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }

        // 5. Transient floating feedback chips (never push or shrink the video)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 56.dp, start = 16.dp, end = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AnimatedVisibility(
                visible = !session.focus.gestureFeedbackText.isNullOrBlank() && !session.isOnAuthPage,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(shape = CircleShape, color = Color(0xCC0A2E25)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.SwipeUp, contentDescription = null, tint = SaverMint, modifier = Modifier.size(14.dp))
                        Text(
                            text = session.focus.gestureFeedbackText.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = SaverMint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = preferences.eyePauseEnabled &&
                    session.focus.eyeStatus == EyeAttentionStatus.PAUSED_AWAY &&
                    !session.isOnAuthPage,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(shape = CircleShape, color = Color(0xCC2B2007)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(14.dp))
                        Text(
                            text = stringResource(R.string.eye_pause_status_away),
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmAmber,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = session.focus.showCooldownBanner && !session.isOnAuthPage && !isCleanScreen,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xDD1A1826)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.focus_cooldown_title),
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = 4.dp),
                        )
                        TextButton(onClick = onStartBreathingBreak) { Text("Jeda", color = SaverMint) }
                        TextButton(onClick = onDismissCooldown) { Text("Tutup", color = Color(0xFFA0A0B2)) }
                    }
                }
            }
        }

        // 6. Sleek TikTok-Style Vertical Right-Edge Action Rail (hidden in Clean Screen!)
        AnimatedVisibility(
            visible = !isCleanScreen && !session.isOnAuthPage,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 6.dp, bottom = 14.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                FloatingRailIcon(
                    icon = if (isVideoPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isVideoPlaying) "Jeda video" else "Putar video",
                    tint = Color.White,
                    containerColor = if (isVideoPlaying) OverlayGlass else ShortCrimson.copy(alpha = 0.88f),
                    testTag = "shorts_play_pause_button",
                    onClick = { togglePlayPause() },
                )
                FloatingRailIcon(
                    icon = Icons.Filled.AutoAwesome,
                    contentDescription = stringResource(R.string.vault_capture_action),
                    tint = SaverMint,
                    containerColor = OverlayGlass,
                    testTag = "shorts_capture_button",
                    onClick = onOpenCaptureSheet,
                )
                FloatingRailIcon(
                    icon = if (isCurrentBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = stringResource(
                        if (isCurrentBookmarked) R.string.shorts_action_bookmarked else R.string.shorts_action_bookmark,
                    ),
                    tint = if (isCurrentBookmarked) ShortCrimson else Color.White,
                    containerColor = OverlayGlass,
                    testTag = "shorts_bookmark_button",
                    onClick = onToggleBookmark,
                )
                FloatingRailIcon(
                    icon = Icons.Filled.Replay,
                    contentDescription = stringResource(R.string.chrono_recall_action),
                    tint = Color.White,
                    containerColor = OverlayGlass,
                    testTag = "shorts_chrono_recall_button",
                    onClick = onChronoRecall,
                )
                FloatingRailIcon(
                    icon = Icons.Filled.MoreHoriz,
                    contentDescription = stringResource(R.string.shorts_controls_expand),
                    tint = Color.White,
                    containerColor = OverlayGlass,
                    testTag = "shorts_toggle_controls_button",
                    onClick = { showToolsSheet = true },
                )
            }
        }

        // 7. Offline / error overlay
        if (hasPageError || (session.isOffline && session.isLoading)) {
            ShortsOfflineState(
                onRetry = onReload,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 8. Auto-Sleep OLED dim overlay
        if (session.focus.eyeStatus == EyeAttentionStatus.AUTO_SLEEP && preferences.autoSleepEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF0050508))
                    .clickable {
                        isVideoPlaying = true
                        webViewRef?.evaluateJavascript(ShortsScriptInjector.RESUME_VIDEOS_SCRIPT, null)
                        onNotify("Layar bangun — lanjut menonton.")
                    }
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Filled.Bedtime, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(44.dp))
                    Text(
                        text = stringResource(R.string.eye_pause_status_sleeping),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                    Text(
                        text = "Wajah tidak terdeteksi selama 30 detik. Ketuk layar untuk melanjutkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA0A0B2),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // 9. Breathing Break 30s calm overlay
        if (session.focus.breathingSecondsLeft > 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xEC090D12))
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Filled.SelfImprovement, contentDescription = null, tint = SaverMint, modifier = Modifier.size(48.dp))
                    Text(text = "Tarik napas pelan…", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text(
                        text = "${session.focus.breathingSecondsLeft}s",
                        style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMono),
                        color = SaverMint,
                    )
                    TextButton(onClick = onStopBreathingBreak) {
                        Text("Selesai Lebih Awal", color = Color(0xFFA0A0B2))
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingRailIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    containerColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(containerColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SheetCompactButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

@Composable
private fun ShortsOfflineState(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(Color(0xFF0A0A0F))
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = ShortCrimson.copy(alpha = 0.16f),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.WifiOff, contentDescription = null, tint = ShortCrimson, modifier = Modifier.size(34.dp))
                }
            }
            Text(
                text = stringResource(R.string.shorts_offline_title),
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.shorts_offline_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFA0A0B2),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = ShortCrimson),
                modifier = Modifier.testTag("shorts_retry_button"),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(text = stringResource(R.string.shorts_retry), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun shareShortUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.shorts_share_chooser)))
    }
}

private fun copyToClipboard(context: Context, url: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("YouTube Short", url))
}

private fun decodeJsJsonString(raw: String?): String? {
    if (raw.isNullOrBlank() || raw == "null" || raw == "\"\"") return null
    val trimmed = raw.trim()
    val unwrapped = if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
        runCatching { JSONObject("{\"v\":$trimmed}").getString("v") }.getOrNull()
    } else {
        trimmed
    }
    return unwrapped?.takeIf { it.startsWith("{") && it.endsWith("}") }
}
