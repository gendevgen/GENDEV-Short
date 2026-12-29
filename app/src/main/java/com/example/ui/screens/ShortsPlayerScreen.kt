package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.DataSaverMode
import com.example.data.SHORTS_HOME_URL
import com.example.data.SessionMetrics
import com.example.data.UserPreferences
import com.example.engine.ShortsScriptInjector
import com.example.engine.ShortsUrlPolicy
import com.example.ui.WebViewCommand
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SaverMint
import com.example.ui.theme.ShortCrimson
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import org.json.JSONObject
import java.io.ByteArrayInputStream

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
    onOpenShortsFeed: () -> Unit,
    onReload: () -> Unit,
    onNextShort: () -> Unit,
    onPrevShort: () -> Unit,
    onOpenDataSaver: () -> Unit,
    onNotify: (String) -> Unit,
    onCacheCleared: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val currentPrefs by rememberUpdatedState(preferences)
    val currentSession by rememberUpdatedState(session)
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var controlsExpanded by remember { mutableStateOf(false) }
    var hasPageError by remember { mutableStateOf(false) }

    // Keep WebView alive while switching tabs, pausing/resuming playback smoothly
    LaunchedEffect(isActive, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (isActive) {
            wv.onResume()
            wv.evaluateJavascript(ShortsScriptInjector.RESUME_VIDEOS_SCRIPT, null)
            wv.evaluateJavascript(
                ShortsScriptInjector.buildOptimizationScript(
                    mode = currentPrefs.dataSaverMode,
                    hideClutter = currentPrefs.hideClutter,
                    autoLoop = currentPrefs.autoLoop,
                ),
                null,
            )
            if (!currentSession.isOnAuthPage) {
                val activePreload = currentPrefs.preloadEnabled && !currentSession.preload.pausedForCellular
                wv.evaluateJavascript(
                    ShortsScriptInjector.buildPreloaderScript(
                        batchNumber = currentSession.preload.batchNumber,
                        batchSize = currentPrefs.preloadBatchSize,
                        enabled = activePreload,
                        dataSaverMode = currentPrefs.dataSaverMode,
                    ),
                    null,
                )
            }
        } else {
            wv.evaluateJavascript(ShortsScriptInjector.STOP_PRELOADER_SCRIPT, null)
            wv.evaluateJavascript(ShortsScriptInjector.PAUSE_VIDEOS_SCRIPT, null)
            wv.onPause()
            CookieManager.getInstance().flush()
        }
    }

    // Periodically poll real batch preload progress while Shorts screen is visible
    LaunchedEffect(isActive, webViewRef, preferences.preloadEnabled, session.isOnAuthPage) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!isActive || !preferences.preloadEnabled || session.isOnAuthPage) return@LaunchedEffect
        while (true) {
            delay(2_500L)
            if (!currentSession.preload.pausedForCellular && !currentSession.isOnAuthPage) {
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

    // Update cache mode dynamically when Data Saver mode changes
    LaunchedEffect(preferences.dataSaverMode, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        wv.settings.cacheMode = when (preferences.dataSaverMode) {
            DataSaverMode.NORMAL -> WebSettings.LOAD_DEFAULT
            DataSaverMode.BALANCED, DataSaverMode.EXTREME -> WebSettings.LOAD_CACHE_ELSE_NETWORK
        }
        wv.evaluateJavascript(
            ShortsScriptInjector.buildOptimizationScript(
                mode = preferences.dataSaverMode,
                hideClutter = preferences.hideClutter,
                autoLoop = preferences.autoLoop,
            ),
            null,
        )
    }

    // Handle imperative commands from ViewModel
    LaunchedEffect(commands, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        commands.collect { command ->
            when (command) {
                is WebViewCommand.LoadUrl -> {
                    hasPageError = false
                    wv.loadUrl(command.url)
                }
                WebViewCommand.Reload -> {
                    hasPageError = false
                    val url = wv.url
                    if (url.isNullOrBlank()) wv.loadUrl(SHORTS_HOME_URL) else wv.reload()
                }
                WebViewCommand.NextShort -> {
                    wv.evaluateJavascript(ShortsScriptInjector.NEXT_SHORT_SCRIPT, null)
                }
                WebViewCommand.PrevShort -> {
                    wv.evaluateJavascript(ShortsScriptInjector.PREV_SHORT_SCRIPT, null)
                }
                WebViewCommand.ApplyOptimizations -> {
                    wv.evaluateJavascript(
                        ShortsScriptInjector.buildOptimizationScript(
                            mode = currentPrefs.dataSaverMode,
                            hideClutter = currentPrefs.hideClutter,
                            autoLoop = currentPrefs.autoLoop,
                        ),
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

    BackHandler(enabled = isActive && (webViewRef?.canGoBack() == true || session.isOnAuthPage)) {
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0F)),
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .testTag("shorts_webview"),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.parseColor("#0A0A0F"))
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    overScrollMode = View.OVER_SCROLL_NEVER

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
                        cacheMode = when (currentPrefs.dataSaverMode) {
                            DataSaverMode.NORMAL -> WebSettings.LOAD_DEFAULT
                            else -> WebSettings.LOAD_CACHE_ELSE_NETWORK
                        }
                        userAgentString = ShortsUrlPolicy.cleanUserAgent(userAgentString)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            safeBrowsingEnabled = true
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            onLoadingChanged(newProgress < 100, newProgress)
                            if (newProgress >= 75 && view != null && !ShortsUrlPolicy.isAuthUrl(view.url)) {
                                view.evaluateJavascript(
                                    ShortsScriptInjector.buildOptimizationScript(
                                        mode = currentPrefs.dataSaverMode,
                                        hideClutter = currentPrefs.hideClutter,
                                        autoLoop = currentPrefs.autoLoop,
                                    ),
                                    null,
                                )
                            }
                        }

                        override fun onReceivedTitle(view: WebView?, title: String?) {
                            val clean = title.orEmpty().replace(Regex("""\s*-\s*YouTube\s*$""", RegexOption.IGNORE_CASE), "").trim()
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
                            if (ShortsUrlPolicy.isAuthUrl(targetUrl)) {
                                return false
                            }
                            if (ShortsUrlPolicy.isShortsOrRootUrl(targetUrl)) {
                                return false
                            }
                            if (ShortsUrlPolicy.isNonShortYouTubeContent(targetUrl)) {
                                val normalized = targetUri.path.orEmpty()
                                if (normalized == "/" || normalized.startsWith("/feed")) {
                                    // Keep user inside Shorts feed cleanly
                                    view?.loadUrl(SHORTS_HOME_URL)
                                    onNotify("Gendev Short fokus hanya pada video Shorts.")
                                } else {
                                    onNonShortIntercepted(targetUrl)
                                }
                                return true
                            }
                            // Open external non-Google links safely outside the lightweight WebView
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, targetUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            }
                            return true
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            hasPageError = false
                            if (url != null) {
                                onUrlChanged(url, "")
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            CookieManager.getInstance().flush()
                            if (url != null) {
                                onUrlChanged(url, view?.title.orEmpty())
                            }
                            if (view != null && !ShortsUrlPolicy.isAuthUrl(url)) {
                                view.evaluateJavascript(
                                    ShortsScriptInjector.buildOptimizationScript(
                                        mode = currentPrefs.dataSaverMode,
                                        hideClutter = currentPrefs.hideClutter,
                                        autoLoop = currentPrefs.autoLoop,
                                    ),
                                    null,
                                )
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
                                onUrlChanged(url, "")
                                if (view != null && !ShortsUrlPolicy.isAuthUrl(url)) {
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
                    }

                    webViewRef = this
                    loadUrl(SHORTS_HOME_URL)
                }
            },
        )

        // Slim loading indicator at top edge
        if (session.isLoading && session.loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { session.loadProgress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .height(2.5.dp),
                color = ShortCrimson,
                trackColor = Color.Transparent,
            )
        }

        // Offline / error overlay
        if (hasPageError || (session.isOffline && session.isLoading)) {
            ShortsOfflineState(
                onRetry = onReload,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Floating slim glass HUD — keeps vertical video dominant
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Brand + Data Saver pill
                Surface(
                    shape = CircleShape,
                    color = Color(0xCC121219),
                    tonalElevation = 4.dp,
                    modifier = Modifier.clickable { onOpenDataSaver() }.testTag("hud_saver_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    when (preferences.dataSaverMode) {
                                        DataSaverMode.EXTREME -> SaverMint
                                        DataSaverMode.BALANCED -> SaverMint.copy(alpha = 0.85f)
                                        DataSaverMode.NORMAL -> ShortCrimson
                                    },
                                ),
                        )
                        Text(
                            text = if (session.isOnAuthPage) "Login Google" else "Gendev",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                        )
                        if (!session.isOnAuthPage) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = stringResource(R.string.cd_data_saver_icon),
                                tint = SaverMint,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = when (preferences.dataSaverMode) {
                                    DataSaverMode.NORMAL -> "NORM"
                                    DataSaverMode.BALANCED -> "${session.blockedRequests}"
                                    DataSaverMode.EXTREME -> "MAX"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = SaverMint,
                                maxLines = 1,
                            )
                            if (preferences.preloadEnabled) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(12.dp)
                                        .background(Color.White.copy(alpha = 0.24f)),
                                )
                                Text(
                                    text = "B${session.preload.batchNumber} ${session.preload.preparedInBatch}/${session.preload.batchSize}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                    color = if (session.preload.pausedForCellular) Color(0xFFFFB74D) else Color.White.copy(alpha = 0.92f),
                                    maxLines = 1,
                                    modifier = Modifier.testTag("hud_preload_badge"),
                                )
                            }
                        }
                    }
                }

                // Right quick actions pill
                Surface(
                    shape = CircleShape,
                    color = Color(0xCC121219),
                    tonalElevation = 4.dp,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AnimatedVisibility(
                            visible = controlsExpanded,
                            enter = fadeIn() + expandHorizontally(),
                            exit = fadeOut() + shrinkHorizontally(),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onOpenShortsFeed,
                                    modifier = Modifier.testTag("shorts_home_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Home,
                                        contentDescription = stringResource(R.string.shorts_action_home),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = onToggleBookmark,
                                    modifier = Modifier.testTag("shorts_bookmark_button"),
                                ) {
                                    Icon(
                                        imageVector = if (isCurrentBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = stringResource(
                                            if (isCurrentBookmarked) R.string.shorts_action_bookmarked else R.string.shorts_action_bookmark,
                                        ),
                                        tint = if (isCurrentBookmarked) ShortCrimson else Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val shareUrl = ShortsUrlPolicy.normalizeShortUrl(session.currentUrl)
                                        shareShortUrl(context, shareUrl)
                                    },
                                    modifier = Modifier.testTag("shorts_share_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = stringResource(R.string.shorts_action_share),
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val shareUrl = ShortsUrlPolicy.normalizeShortUrl(session.currentUrl)
                                        copyToClipboard(context, shareUrl)
                                        onNotify(context.getString(R.string.shorts_link_copied))
                                    },
                                    modifier = Modifier.testTag("shorts_copy_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = stringResource(R.string.shorts_link_copied),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = onReload,
                                    modifier = Modifier.testTag("shorts_reload_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = stringResource(R.string.shorts_action_reload),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { controlsExpanded = !controlsExpanded },
                            modifier = Modifier.testTag("shorts_toggle_controls_button"),
                        ) {
                            Icon(
                                imageVector = if (controlsExpanded) Icons.Filled.Close else Icons.Outlined.Tune,
                                contentDescription = stringResource(
                                    if (controlsExpanded) R.string.shorts_controls_collapse else R.string.shorts_controls_expand,
                                ),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Helpful banner during Google Login flow
            AnimatedVisibility(visible = session.isOnAuthPage) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xE616161F),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Selesaikan login Google untuk sinkronisasi Shorts",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                runCatching {
                                    val i = Intent(Intent.ACTION_VIEW, Uri.parse(session.currentUrl))
                                    context.startActivity(i)
                                }
                            },
                            modifier = Modifier.testTag("auth_open_browser_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Browser")
                        }
                        TextButton(
                            onClick = onOpenShortsFeed,
                            modifier = Modifier.testTag("auth_back_shorts_button"),
                        ) {
                            Text("Shorts")
                        }
                    }
                }
            }
        }

        // Compact floating vertical step controls (bottom-end) when expanded
        AnimatedVisibility(
            visible = controlsExpanded && !session.isOnAuthPage,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 92.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xCC121219),
                tonalElevation = 6.dp,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onPrevShort,
                        modifier = Modifier.testTag("shorts_prev_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.shorts_action_prev),
                            tint = Color.White,
                        )
                    }
                    IconButton(
                        onClick = onNextShort,
                        modifier = Modifier.testTag("shorts_next_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.shorts_action_next),
                            tint = Color.White,
                        )
                    }
                }
            }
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
                    Icon(
                        imageVector = Icons.Filled.WifiOff,
                        contentDescription = null,
                        tint = ShortCrimson,
                        modifier = Modifier.size(34.dp),
                    )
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
                Text(
                    text = stringResource(R.string.shorts_retry),
                    fontWeight = FontWeight.SemiBold,
                )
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
