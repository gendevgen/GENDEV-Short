package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DataSaverOff
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AppDestination
import com.example.data.EyeAttentionStatus
import com.example.engine.EyePauseDetector
import com.example.engine.HandWaveSensor
import com.example.ui.components.CaptureKnowledgeSheet
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.DataSaverScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.SavedShortsScreen
import com.example.ui.screens.ShortsPlayerScreen

private data class NavItem(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val appNavItems = listOf(
    NavItem(
        destination = AppDestination.SHORTS,
        labelRes = R.string.nav_shorts,
        selectedIcon = Icons.Filled.PlayArrow,
        unselectedIcon = Icons.Outlined.PlayArrow,
        testTag = "nav_shorts",
    ),
    NavItem(
        destination = AppDestination.SAVED,
        labelRes = R.string.nav_saved,
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_saved",
    ),
    NavItem(
        destination = AppDestination.FOCUS,
        labelRes = R.string.nav_focus,
        selectedIcon = Icons.Filled.SelfImprovement,
        unselectedIcon = Icons.Outlined.SelfImprovement,
        testTag = "nav_focus",
    ),
    NavItem(
        destination = AppDestination.DATA_SAVER,
        labelRes = R.string.nav_data_saver,
        selectedIcon = Icons.Filled.DataSaverOn,
        unselectedIcon = Icons.Outlined.DataSaverOff,
        testTag = "nav_data_saver",
    ),
    NavItem(
        destination = AppDestination.ACCOUNT,
        labelRes = R.string.nav_account,
        selectedIcon = Icons.Filled.AccountCircle,
        unselectedIcon = Icons.Outlined.AccountCircle,
        testTag = "nav_account",
    ),
)

@Composable
fun GendevShortApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val knowledgeNotes by viewModel.knowledgeNotes.collectAsStateWithLifecycle()
    val selectedDestination by viewModel.selectedDestination.collectAsStateWithLifecycle()
    val pendingExternalUrl by viewModel.pendingExternalVideoUrl.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showCaptureSheet by remember { mutableStateOf(false) }

    // Manage offline CameraX Eye-Pause & 2x Blink lifecycle cleanly
    val eyePauseDetector = remember(context) {
        EyePauseDetector(
            context = context,
            onStatusChanged = viewModel::onEyeStatusChanged,
            onDoubleBlink = viewModel::onDoubleBlinkTriggered,
        )
    }

    LaunchedEffect(
        preferences.eyePauseEnabled,
        preferences.doubleBlinkEnabled,
        preferences.eyePauseDelaySec,
        preferences.autoSleepEnabled,
        selectedDestination,
        session.isOnAuthPage,
    ) {
        eyePauseDetector.updateConfig(
            eyePauseEnabled = preferences.eyePauseEnabled,
            doubleBlinkEnabled = preferences.doubleBlinkEnabled,
            delaySec = preferences.eyePauseDelaySec,
            autoSleep = preferences.autoSleepEnabled,
        )
        val shouldRun = (preferences.eyePauseEnabled || preferences.doubleBlinkEnabled) &&
            selectedDestination == AppDestination.SHORTS &&
            !session.isOnAuthPage
        if (shouldRun) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                eyePauseDetector.start(lifecycleOwner)
            } else {
                eyePauseDetector.stop()
                viewModel.onEyeStatusChanged(EyeAttentionStatus.PERMISSION_DENIED)
            }
        } else {
            eyePauseDetector.stop()
        }
    }

    DisposableEffect(eyePauseDetector) {
        onDispose { eyePauseDetector.stop() }
    }

    // Manage zero-permission hardware proximity Hand-Wave Sensor lifecycle
    val handWaveSensor = remember(context) {
        HandWaveSensor(
            context = context,
            onWaveNext = viewModel::onAirWaveNext,
            onWavePrev = viewModel::onAirWavePrev,
            onAvailabilityChanged = viewModel::onAirWaveAvailabilityChanged,
        )
    }

    LaunchedEffect(handWaveSensor) {
        viewModel.onAirWaveAvailabilityChanged(handWaveSensor.isAvailable)
    }

    LaunchedEffect(preferences.airWaveEnabled, selectedDestination, session.isOnAuthPage) {
        val shouldListen = preferences.airWaveEnabled &&
            selectedDestination == AppDestination.SHORTS &&
            !session.isOnAuthPage
        if (shouldListen) {
            handWaveSensor.start()
        } else {
            handWaveSensor.stop()
        }
    }

    DisposableEffect(handWaveSensor) {
        onDispose { handWaveSensor.stop() }
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val isImmersiveCleanScreen = selectedDestination == AppDestination.SHORTS &&
        session.focus.cleanScreenEnabled &&
        !session.isOnAuthPage

    val view = LocalView.current
    DisposableEffect(isImmersiveCleanScreen, view) {
        val window = (context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isImmersiveCleanScreen) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (isImmersiveCleanScreen && window != null) {
                WindowCompat.getInsetsController(window, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Back exits Clean Screen first before switching tabs
    BackHandler(enabled = isImmersiveCleanScreen) {
        viewModel.setCleanScreen(false)
    }

    // Secondary tabs return to Shorts on Back
    BackHandler(enabled = selectedDestination != AppDestination.SHORTS && !isImmersiveCleanScreen) {
        viewModel.selectDestination(AppDestination.SHORTS)
    }

    // Knowledge Vault ("Tangkap Inti") modal bottom sheet
    if (showCaptureSheet) {
        CaptureKnowledgeSheet(
            currentTitle = session.currentTitle,
            initialCategory = session.currentCategory,
            onDismiss = { showCaptureSheet = false },
            onSave = { category, t1, t2, t3, checklist, note ->
                viewModel.captureKnowledgeNote(
                    category = category,
                    takeaway1 = t1,
                    takeaway2 = t2,
                    takeaway3 = t3,
                    checklistText = checklist,
                    note = note,
                )
            },
        )
    }

    // Prompt when user clicks a long-form non-Short YouTube video
    pendingExternalUrl?.let { externalUrl ->
        AlertDialog(
            onDismissRequest = viewModel::dismissExternalVideoPrompt,
            title = { Text(stringResource(R.string.shorts_locked_notice)) },
            text = { Text(stringResource(R.string.shorts_open_video_prompt)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissExternalVideoPrompt()
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(externalUrl)))
                        }
                    },
                    modifier = Modifier.testTag("open_external_video_confirm"),
                ) {
                    Text(stringResource(R.string.shorts_open_button))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissExternalVideoPrompt) {
                    Text(stringResource(R.string.saved_cancel))
                }
            },
        )
    }

    val isCurrentBookmarked = remember(bookmarks, session.currentVideoId) {
        val currentId = session.currentVideoId
        currentId != null && bookmarks.any { it.videoId == currentId }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val isShortsTab = selectedDestination == AppDestination.SHORTS
        val navContainerColor = if (isShortsTab) Color(0xFF060609) else MaterialTheme.colorScheme.surface
        val navContentColor = if (isShortsTab) Color.White else MaterialTheme.colorScheme.onSurface

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = if (isShortsTab) Color.Black else MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (useRail || isImmersiveCleanScreen) 8.dp else 0.dp),
                )
            },
            bottomBar = {
                if (!useRail && !isImmersiveCleanScreen) {
                    NavigationBar(
                        containerColor = navContainerColor,
                        contentColor = navContentColor,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        appNavItems.forEach { item ->
                            val selected = selectedDestination == item.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(item.destination) },
                                colors = if (isShortsTab) {
                                    NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        selectedTextColor = Color.White,
                                        indicatorColor = Color(0xFF1F1F2B),
                                        unselectedIconColor = Color(0xFF8C8C9E),
                                        unselectedTextColor = Color(0xFF8C8C9E),
                                    )
                                } else {
                                    NavigationBarItemDefaults.colors()
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes),
                                    )
                                },
                                label = { Text(stringResource(item.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && !isImmersiveCleanScreen) {
                    NavigationRail(
                        containerColor = navContainerColor,
                        contentColor = navContentColor,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        Spacer(Modifier.height(12.dp))
                        appNavItems.forEach { item ->
                            val selected = selectedDestination == item.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes),
                                    )
                                },
                                label = { Text(stringResource(item.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag),
                            )
                        }
                    }
                }

                // Keep ShortsPlayerScreen mounted so WebView stays instant across tab switches
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val isShortsActive = selectedDestination == AppDestination.SHORTS

                    ShortsPlayerScreen(
                        isActive = isShortsActive,
                        preferences = preferences,
                        session = session,
                        isCurrentBookmarked = isCurrentBookmarked,
                        commands = viewModel.webViewCommands,
                        onLoadingChanged = viewModel::onWebViewLoadingChanged,
                        onUrlChanged = viewModel::onWebViewUrlChanged,
                        onTitleExtracted = viewModel::onWebViewTitleExtracted,
                        onRequestBlocked = viewModel::onRequestBlocked,
                        onNonShortIntercepted = viewModel::onNonShortLinkIntercepted,
                        onPreloadStatusReported = viewModel::onPreloadStatusReported,
                        onToggleBookmark = viewModel::toggleCurrentBookmark,
                        onOpenCaptureSheet = { showCaptureSheet = true },
                        onChronoRecall = viewModel::recallPreviousShort,
                        onOpenFunnyBreak = viewModel::openFunnyShortsBreak,
                        onDismissCooldown = viewModel::dismissCooldownBanner,
                        onStartBreathingBreak = viewModel::startBreathingBreak,
                        onStopBreathingBreak = viewModel::stopBreathingBreak,
                        onOpenShortsFeed = viewModel::openShortsFeed,
                        onReload = viewModel::reloadShorts,
                        onNextShort = viewModel::nextShort,
                        onPrevShort = viewModel::prevShort,
                        onToggleAirWave = viewModel::setAirWaveEnabled,
                        onToggleDoubleBlink = viewModel::setDoubleBlinkEnabled,
                        onToggleCleanScreen = viewModel::toggleCleanScreen,
                        onGestureFeedback = viewModel::showGestureFeedback,
                        onOpenDataSaver = { viewModel.selectDestination(AppDestination.DATA_SAVER) },
                        onNotify = viewModel::notifyMessage,
                        onCacheCleared = viewModel::refreshCacheSize,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(if (isShortsActive) 1f else 0f)
                            .graphicsLayer { alpha = if (isShortsActive) 1f else 0f },
                    )

                    if (!isShortsActive) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(2f),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            when (selectedDestination) {
                                AppDestination.SAVED -> SavedShortsScreen(
                                    preferences = preferences,
                                    knowledgeNotes = knowledgeNotes,
                                    bookmarks = bookmarks,
                                    history = history,
                                    onOpenShort = viewModel::openShortFromSaved,
                                    onOpenUrl = viewModel::openUrlInShorts,
                                    onResumeLastWatched = viewModel::resumePersistedLastShort,
                                    onToggleChecklistLine = viewModel::toggleKnowledgeChecklistLine,
                                    onDeleteKnowledgeNote = viewModel::deleteKnowledgeNote,
                                    onRemoveBookmark = viewModel::removeBookmark,
                                    onDeleteHistoryItem = viewModel::deleteHistoryItem,
                                    onClearHistory = viewModel::clearAllHistory,
                                )
                                AppDestination.FOCUS -> FocusScreen(
                                    preferences = preferences,
                                    session = session,
                                    onSelectRatioTarget = viewModel::setFocusRatioTarget,
                                    onOpenFunnyBreak = viewModel::openFunnyShortsBreak,
                                    onBackToMainFeed = viewModel::openShortsFeed,
                                    onStartBreathingBreak = viewModel::startBreathingBreak,
                                    onToggleEyePause = viewModel::setEyePauseEnabled,
                                    onChangeEyeDelaySec = viewModel::setEyePauseDelaySec,
                                    onToggleAutoSleep = viewModel::setAutoSleepEnabled,
                                    onToggleFingerSwipe = viewModel::setFingerSwipeEnabled,
                                    onToggleAirWave = viewModel::setAirWaveEnabled,
                                    onToggleDoubleBlink = viewModel::setDoubleBlinkEnabled,
                                    onSelectDoubleBlinkAction = viewModel::setDoubleBlinkAction,
                                    onNotify = viewModel::notifyMessage,
                                )
                                AppDestination.DATA_SAVER -> DataSaverScreen(
                                    preferences = preferences,
                                    session = session,
                                    onSelectMode = viewModel::setDataSaverMode,
                                    onToggleBlockTrackers = viewModel::setBlockAdsAndTrackers,
                                    onToggleHideClutter = viewModel::setHideClutter,
                                    onToggleAutoLoop = viewModel::setAutoLoop,
                                    onTogglePreloadEnabled = viewModel::setPreloadEnabled,
                                    onSelectPreloadBatchSize = viewModel::setPreloadBatchSize,
                                    onTogglePreloadWifiOnly = viewModel::setPreloadWifiOnly,
                                    onTriggerNextPreloadBatch = viewModel::triggerNextPreloadBatch,
                                    onClearCache = viewModel::clearWebViewCache,
                                    onResetStats = viewModel::resetDataSaverStats,
                                )
                                AppDestination.ACCOUNT -> AccountScreen(
                                    preferences = preferences,
                                    session = session,
                                    onGoogleAccountPicked = viewModel::onGoogleAccountPicked,
                                    onStartYouTubeLogin = viewModel::startYouTubeLogin,
                                    onLogout = viewModel::logoutAndClearSession,
                                    onSelectTheme = viewModel::setThemeMode,
                                    onNotify = viewModel::notifyMessage,
                                )
                                AppDestination.SHORTS -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}
