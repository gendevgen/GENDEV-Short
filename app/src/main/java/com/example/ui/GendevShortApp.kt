package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DataSaverOff
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AppDestination
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.DataSaverScreen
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
        selectedIcon = Icons.Filled.Bookmark,
        unselectedIcon = Icons.Outlined.BookmarkBorder,
        testTag = "nav_saved",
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
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val selectedDestination by viewModel.selectedDestination.collectAsStateWithLifecycle()
    val pendingExternalUrl by viewModel.pendingExternalVideoUrl.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Secondary tabs return to Shorts on Back
    BackHandler(enabled = selectedDestination != AppDestination.SHORTS) {
        viewModel.selectDestination(AppDestination.SHORTS)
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

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (useRail) 8.dp else 0.dp),
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        appNavItems.forEach { item ->
                            val selected = selectedDestination == item.destination
                            NavigationBarItem(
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
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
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
                        onOpenShortsFeed = viewModel::openShortsFeed,
                        onReload = viewModel::reloadShorts,
                        onNextShort = viewModel::nextShort,
                        onPrevShort = viewModel::prevShort,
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
                                    bookmarks = bookmarks,
                                    history = history,
                                    onOpenShort = viewModel::openShortFromSaved,
                                    onRemoveBookmark = viewModel::removeBookmark,
                                    onDeleteHistoryItem = viewModel::deleteHistoryItem,
                                    onClearHistory = viewModel::clearAllHistory,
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
