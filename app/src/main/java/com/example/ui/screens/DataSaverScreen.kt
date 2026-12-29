package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DataSaverMode
import com.example.data.SessionMetrics
import com.example.data.UserPreferences
import com.example.engine.FormatUtils
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SaverMint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataSaverScreen(
    preferences: UserPreferences,
    session: SessionMetrics,
    onSelectMode: (DataSaverMode) -> Unit,
    onToggleBlockTrackers: (Boolean) -> Unit,
    onToggleHideClutter: (Boolean) -> Unit,
    onToggleAutoLoop: (Boolean) -> Unit,
    onTogglePreloadEnabled: (Boolean) -> Unit,
    onSelectPreloadBatchSize: (Int) -> Unit,
    onTogglePreloadWifiOnly: (Boolean) -> Unit,
    onTriggerNextPreloadBatch: () -> Unit,
    onClearCache: () -> Unit,
    onResetStats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = stringResource(R.string.saver_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.saver_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Hero telemetry card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.surfaceContainer,
                            ),
                        ),
                        shape = RoundedCornerShape(24.dp),
                    )
                    .padding(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = SaverMint.copy(alpha = 0.2f),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.DataSaverOn,
                                    contentDescription = stringResource(R.string.cd_data_saver_icon),
                                    tint = SaverMint,
                                )
                            }
                        }
                        Column {
                            Text(
                                text = when (preferences.dataSaverMode) {
                                    DataSaverMode.NORMAL -> stringResource(R.string.shorts_mode_normal)
                                    DataSaverMode.BALANCED -> stringResource(R.string.shorts_mode_balanced)
                                    DataSaverMode.EXTREME -> stringResource(R.string.shorts_mode_extreme)
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${session.blockedRequests} request dihentikan sesi ini",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricTile(
                            label = stringResource(R.string.saver_stat_session),
                            value = FormatUtils.formatKbSaved(session.estimatedKbSaved),
                            accent = SaverMint,
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = stringResource(R.string.saver_stat_total),
                            value = FormatUtils.formatKbSaved(preferences.totalSavedKbAllTime + session.estimatedKbSaved),
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = stringResource(R.string.saver_stat_blocked),
                            value = "${preferences.totalBlockedAllTime + session.blockedRequests}",
                            accent = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Smart Batch Preload (Rolling Queue up to 10 Videos)
        item {
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.preload_section_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        item {
            val preload = session.preload
            val targetSize = preferences.preloadBatchSize.coerceAtLeast(1)
            val progress = (preload.preparedInBatch.toFloat() / targetSize.toFloat()).coerceIn(0f, 1f)
            val statusLabel = when {
                !preferences.preloadEnabled -> stringResource(R.string.preload_status_disabled)
                preload.pausedForCellular -> stringResource(R.string.preload_status_wifi_paused)
                preload.isPreparing -> stringResource(R.string.preload_status_preparing)
                preload.preparedInBatch >= targetSize -> stringResource(R.string.preload_status_ready)
                else -> "Menunggu antrean Shorts"
            }

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.QueuePlayNext,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Batch #${preload.batchNumber} • $statusLabel",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Posisi ${preload.positionInBatch}/$targetSize • Lanjut otomatis di $targetSize",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${preload.preparedInBatch}/$targetSize",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = SaverMint,
                                maxLines = 1,
                            )
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                            color = if (preload.pausedForCellular) MaterialTheme.colorScheme.tertiary else SaverMint,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        )

                        Text(
                            text = stringResource(R.string.preload_section_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.preload_batch_size_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val sizes = listOf(3, 5, 10)
                            sizes.forEachIndexed { index, size ->
                                SegmentedButton(
                                    selected = preferences.preloadBatchSize == size,
                                    onClick = { onSelectPreloadBatchSize(size) },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = sizes.size),
                                    modifier = Modifier.testTag("preload_batch_size_$size"),
                                ) {
                                    Text("$size Video")
                                }
                            }
                        }
                    }

                    OptimizationToggleRow(
                        icon = Icons.Filled.QueuePlayNext,
                        title = stringResource(R.string.preload_toggle_enable),
                        description = stringResource(R.string.preload_toggle_enable_desc),
                        checked = preferences.preloadEnabled,
                        onCheckedChange = onTogglePreloadEnabled,
                        testTag = "toggle_preload_enabled",
                    )
                    OptimizationToggleRow(
                        icon = Icons.Filled.Wifi,
                        title = stringResource(R.string.preload_toggle_wifi_only),
                        description = stringResource(R.string.preload_toggle_wifi_only_desc),
                        checked = preferences.preloadWifiOnly,
                        onCheckedChange = onTogglePreloadWifiOnly,
                        testTag = "toggle_preload_wifi_only",
                    )

                    OutlinedButton(
                        onClick = onTriggerNextPreloadBatch,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("preload_next_batch_button"),
                    ) {
                        Icon(Icons.Filled.QueuePlayNext, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.preload_refill_button))
                    }
                }
            }
        }

        // Network profiles
        item {
            Text(
                text = stringResource(R.string.saver_mode_section),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SaverProfileCard(
                    title = stringResource(R.string.shorts_mode_normal),
                    description = stringResource(R.string.saver_normal_desc),
                    icon = Icons.Filled.Speed,
                    selected = preferences.dataSaverMode == DataSaverMode.NORMAL,
                    onClick = { onSelectMode(DataSaverMode.NORMAL) },
                    testTag = "saver_mode_normal",
                )
                SaverProfileCard(
                    title = stringResource(R.string.shorts_mode_balanced),
                    description = stringResource(R.string.saver_balanced_desc),
                    icon = Icons.Filled.Shield,
                    selected = preferences.dataSaverMode == DataSaverMode.BALANCED,
                    onClick = { onSelectMode(DataSaverMode.BALANCED) },
                    testTag = "saver_mode_balanced",
                )
                SaverProfileCard(
                    title = stringResource(R.string.shorts_mode_extreme),
                    description = stringResource(R.string.saver_extreme_desc),
                    icon = Icons.Filled.Bolt,
                    selected = preferences.dataSaverMode == DataSaverMode.EXTREME,
                    onClick = { onSelectMode(DataSaverMode.EXTREME) },
                    testTag = "saver_mode_extreme",
                )
            }
        }

        // Extra optimization switches
        item {
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.saver_options_section),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OptimizationToggleRow(
                        icon = Icons.Filled.Shield,
                        title = stringResource(R.string.saver_opt_block_trackers),
                        description = stringResource(R.string.saver_opt_block_trackers_desc),
                        checked = preferences.blockAdsAndTrackers,
                        onCheckedChange = onToggleBlockTrackers,
                        testTag = "toggle_block_trackers",
                    )
                    OptimizationToggleRow(
                        icon = Icons.Filled.VisibilityOff,
                        title = stringResource(R.string.saver_opt_hide_clutter),
                        description = stringResource(R.string.saver_opt_hide_clutter_desc),
                        checked = preferences.hideClutter,
                        onCheckedChange = onToggleHideClutter,
                        testTag = "toggle_hide_clutter",
                    )
                    OptimizationToggleRow(
                        icon = Icons.Filled.Loop,
                        title = stringResource(R.string.saver_opt_auto_loop),
                        description = stringResource(R.string.saver_opt_auto_loop_desc),
                        checked = preferences.autoLoop,
                        onCheckedChange = onToggleAutoLoop,
                        testTag = "toggle_auto_loop",
                    )
                }
            }
        }

        // Storage & cache card
        item {
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.saver_cache_section),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.saver_cache_size_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = FormatUtils.formatBytes(session.cacheSizeBytes),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onClearCache,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("clear_cache_button"),
                        ) {
                            Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Bersihkan",
                                maxLines = 1,
                            )
                        }
                        OutlinedButton(
                            onClick = onResetStats,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reset_stats_button"),
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Reset Stats",
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                ),
                color = accent,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SaverProfileCard(
    title: String,
    description: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        ),
        border = if (selected) BorderStroke(1.5.dp, SaverMint) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) SaverMint.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) SaverMint else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = SaverMint,
                )
            }
        }
    }
}

@Composable
private fun OptimizationToggleRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
