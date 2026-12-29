package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.SwipeUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.DoubleBlinkAction
import com.example.data.EyeAttentionStatus
import com.example.data.FocusRatioTarget
import com.example.data.SessionMetrics
import com.example.data.UserPreferences
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SaverMint
import com.example.ui.theme.ShortCrimson
import com.example.ui.theme.WarmAmber
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusScreen(
    preferences: UserPreferences,
    session: SessionMetrics,
    onSelectRatioTarget: (FocusRatioTarget) -> Unit,
    onOpenFunnyBreak: () -> Unit,
    onBackToMainFeed: () -> Unit,
    onStartBreathingBreak: () -> Unit,
    onToggleEyePause: (Boolean) -> Unit,
    onChangeEyeDelaySec: (Int) -> Unit,
    onToggleAutoSleep: (Boolean) -> Unit,
    onToggleFingerSwipe: (Boolean) -> Unit,
    onToggleAirWave: (Boolean) -> Unit,
    onToggleDoubleBlink: (Boolean) -> Unit,
    onSelectDoubleBlinkAction: (DoubleBlinkAction) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onToggleEyePause(true)
        } else {
            onToggleEyePause(false)
            onNotify(context.getString(R.string.eye_pause_permission_needed))
        }
    }
    val blinkPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onToggleDoubleBlink(true)
        } else {
            onToggleDoubleBlink(false)
            onNotify(context.getString(R.string.double_blink_permission_needed))
        }
    }

    val totalToday = (preferences.dailySkillCount + preferences.dailyFunnyCount + preferences.dailyOtherCount)
    val skillMinutes = (preferences.dailyWatchSeconds / 60L).toInt()
    val eyeStatusText = when (session.focus.eyeStatus) {
        EyeAttentionStatus.OFF -> stringResource(R.string.eye_pause_status_off)
        EyeAttentionStatus.PERMISSION_DENIED -> stringResource(R.string.eye_pause_permission_needed)
        EyeAttentionStatus.SEARCHING -> "Memindai wajah…"
        EyeAttentionStatus.WATCHING -> if (!preferences.eyePauseEnabled && preferences.doubleBlinkEnabled) {
            stringResource(R.string.double_blink_status_ready)
        } else {
            stringResource(R.string.eye_pause_status_watching)
        }
        EyeAttentionStatus.PAUSED_AWAY -> stringResource(R.string.eye_pause_status_away)
        EyeAttentionStatus.AUTO_SLEEP -> stringResource(R.string.eye_pause_status_sleeping)
    }

    val eyeStatusColor = when (session.focus.eyeStatus) {
        EyeAttentionStatus.WATCHING -> SaverMint
        EyeAttentionStatus.PAUSED_AWAY, EyeAttentionStatus.AUTO_SLEEP -> WarmAmber
        EyeAttentionStatus.PERMISSION_DENIED -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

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
                    text = stringResource(R.string.focus_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.focus_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Balance Ring Card (Dopamine-Paced Learning Loop)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                MaterialTheme.colorScheme.surfaceContainer,
                            ),
                        ),
                        shape = RoundedCornerShape(24.dp),
                    )
                    .padding(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = stringResource(R.string.focus_balance_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        FocusBalanceRing(
                            skillCount = preferences.dailySkillCount,
                            funnyCount = preferences.dailyFunnyCount,
                            otherCount = preferences.dailyOtherCount,
                            modifier = Modifier.size(112.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LegendRow(
                                label = stringResource(R.string.focus_skill_label),
                                value = "${preferences.dailySkillCount}",
                                color = SaverMint,
                            )
                            LegendRow(
                                label = stringResource(R.string.focus_funny_label),
                                value = "${preferences.dailyFunnyCount}",
                                color = ShortCrimson,
                            )
                            LegendRow(
                                label = stringResource(R.string.focus_other_label),
                                value = "${preferences.dailyOtherCount}",
                                color = WarmAmber,
                            )
                            Text(
                                text = "Total $totalToday video • ~$skillMinutes mnt • ${preferences.dailyFastSkipCount} skip cepat",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.focus_ratio_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val targets = FocusRatioTarget.entries
                        targets.forEachIndexed { index, target ->
                            SegmentedButton(
                                selected = preferences.focusRatioTarget == target,
                                onClick = { onSelectRatioTarget(target) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = targets.size),
                                modifier = Modifier.testTag("focus_ratio_${target.name.lowercase()}"),
                            ) {
                                Text(target.label)
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onStartBreathingBreak,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("focus_breath_button"),
                    ) {
                        Icon(Icons.Filled.SelfImprovement, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.focus_breath_action))
                    }
                }
            }
        }

        // Eye-Pause & Auto-Sleep Card (CameraX + Offline FaceDetector)
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = eyeStatusColor.copy(alpha = 0.16f),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (preferences.eyePauseEnabled) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = null,
                                    tint = eyeStatusColor,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.eye_pause_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = eyeStatusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = eyeStatusColor,
                            )
                        }
                        Switch(
                            checked = preferences.eyePauseEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) onToggleEyePause(true)
                                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                } else {
                                    onToggleEyePause(false)
                                }
                            },
                            modifier = Modifier.testTag("toggle_eye_pause"),
                        )
                    }

                    Text(
                        text = stringResource(R.string.eye_pause_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (preferences.eyePauseEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Toleransi menoleh",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${preferences.eyePauseDelaySec} dtk",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Slider(
                                value = preferences.eyePauseDelaySec.toFloat(),
                                onValueChange = { onChangeEyeDelaySec(it.roundToInt()) },
                                valueRange = 2f..8f,
                                steps = 5,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleAutoSleep(!preferences.autoSleepEnabled) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bedtime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.eye_pause_sleep_toggle),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.eye_pause_sleep_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = preferences.autoSleepEnabled,
                                onCheckedChange = onToggleAutoSleep,
                                modifier = Modifier.testTag("toggle_auto_sleep"),
                            )
                        }
                    }

                    // 2x Eye-Blink Control (ML Kit offline eye-open probability)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (preferences.doubleBlinkEnabled) {
                                    onToggleDoubleBlink(false)
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) onToggleDoubleBlink(true)
                                    else blinkPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Visibility,
                            contentDescription = null,
                            tint = SaverMint,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.double_blink_toggle),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.double_blink_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = preferences.doubleBlinkEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) onToggleDoubleBlink(true)
                                    else blinkPermissionLauncher.launch(Manifest.permission.CAMERA)
                                } else {
                                    onToggleDoubleBlink(false)
                                }
                            },
                            modifier = Modifier.testTag("toggle_double_blink"),
                        )
                    }

                    if (preferences.doubleBlinkEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.double_blink_action_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                val actions = DoubleBlinkAction.entries
                                actions.forEachIndexed { index, action ->
                                    SegmentedButton(
                                        selected = preferences.doubleBlinkAction == action,
                                        onClick = { onSelectDoubleBlinkAction(action) },
                                        shape = SegmentedButtonDefaults.itemShape(index = index, count = actions.size),
                                        modifier = Modifier.testTag("blink_action_${action.name.lowercase()}"),
                                    ) {
                                        Text(
                                            text = when (action) {
                                                DoubleBlinkAction.NEXT_SHORT -> "Next"
                                                DoubleBlinkAction.PLAY_PAUSE -> "Play/Jeda"
                                                DoubleBlinkAction.BOOKMARK -> "Simpan"
                                            },
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Finger Swipe & Hand-Wave Proximity Sensor Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.PanTool,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.gesture_section_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (session.focus.airWaveAvailable) {
                                    "Sensor proximity siap dipakai"
                                } else {
                                    stringResource(R.string.gesture_air_wave_unavailable)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (session.focus.airWaveAvailable) SaverMint else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.gesture_section_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleFingerSwipe(!preferences.fingerSwipeEnabled) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwipeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.gesture_finger_toggle),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.gesture_finger_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = preferences.fingerSwipeEnabled,
                            onCheckedChange = onToggleFingerSwipe,
                            modifier = Modifier.testTag("toggle_finger_swipe"),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = session.focus.airWaveAvailable) {
                                onToggleAirWave(!preferences.airWaveEnabled)
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PanTool,
                            contentDescription = null,
                            tint = SaverMint,
                            modifier = Modifier.size(21.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.gesture_air_wave_toggle),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.gesture_air_wave_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = preferences.airWaveEnabled,
                            onCheckedChange = onToggleAirWave,
                            enabled = session.focus.airWaveAvailable,
                            modifier = Modifier.testTag("toggle_air_wave"),
                        )
                    }
                }
            }
        }

        // Secondary Bonus Break: Short Lucu (NOT primary goal)
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.SentimentVerySatisfied,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.focus_funny_section_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Saran batas: ${preferences.funnyBreakLimit} video / jeda",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.focus_funny_section_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onOpenFunnyBreak,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_funny_break_button"),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Short Lucu",
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                        if (session.focus.isBreakModeActive) {
                            OutlinedButton(
                                onClick = onBackToMainFeed,
                                modifier = Modifier.testTag("back_main_feed_button"),
                            ) {
                                Text("Utama")
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FocusBalanceRing(
    skillCount: Int,
    funnyCount: Int,
    otherCount: Int,
    modifier: Modifier = Modifier,
) {
    val total = (skillCount + funnyCount + otherCount).coerceAtLeast(1)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val percentSkill = ((skillCount.toFloat() / total.toFloat()) * 100f).roundToInt()

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val stroke = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke,
            )
            if (skillCount + funnyCount + otherCount > 0) {
                var start = -90f
                val skillSweep = (skillCount.toFloat() / total) * 360f
                val funnySweep = (funnyCount.toFloat() / total) * 360f
                val otherSweep = (otherCount.toFloat() / total) * 360f
                if (skillSweep > 0f) {
                    drawArc(SaverMint, start, skillSweep, false, style = stroke)
                    start += skillSweep
                }
                if (funnySweep > 0f) {
                    drawArc(ShortCrimson, start, funnySweep, false, style = stroke)
                    start += funnySweep
                }
                if (otherSweep > 0f) {
                    drawArc(WarmAmber, start, otherSweep, false, style = stroke)
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (skillCount + funnyCount + otherCount == 0) "0%" else "$percentSkill%",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Fokus",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LegendRow(
    label: String,
    value: String,
    color: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(color, CircleShape),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
            color = color,
            fontWeight = FontWeight.Bold,
        )
    }
}
