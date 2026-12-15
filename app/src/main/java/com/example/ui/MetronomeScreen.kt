package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconToggleButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.AccentLevel
import com.example.model.SoundProfile
import com.example.model.TimeSignature
import com.example.ui.components.TempoControlSection
import com.example.ui.components.TimeSignatureSelector
import com.example.ui.components.TransportBar
import com.example.ui.components.VisualBeatStage
import com.example.ui.theme.LocalCadenceColors
import kotlinx.coroutines.launch

@Composable
fun MetronomeRoute(
    viewModel: MetronomeViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val view = LocalView.current
    DisposableEffect(view, uiState.isPlaying) {
        view.keepScreenOn = uiState.isPlaying
        onDispose {
            view.keepScreenOn = false
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.onAppBackgrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onAppBackgrounded()
        }
    }

    val haptic = LocalHapticFeedback.current
    LaunchedEffect(uiState.beatTriggerId) {
        if (uiState.isPlaying &&
            uiState.hapticEnabled &&
            uiState.beatTriggerId > 0L &&
            uiState.currentBeatAccent != AccentLevel.MUTED
        ) {
            val type = if (uiState.currentBeatAccent == AccentLevel.ACCENT) {
                HapticFeedbackType.LongPress
            } else {
                HapticFeedbackType.TextHandleMove
            }
            haptic.performHapticFeedback(type)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val noFlashMsg = stringResource(R.string.camera_flash_unavailable)

    MetronomeScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onTogglePlayPause = viewModel::togglePlayPause,
        onBpmChange = viewModel::setBpm,
        onNudgeBpm = viewModel::nudgeBpm,
        onSelectTimeSignature = viewModel::selectTimeSignature,
        onCycleGrouping = viewModel::cycleGrouping,
        onCycleBeatAccent = viewModel::cycleBeatAccent,
        onTapTempo = viewModel::tapTempo,
        onSelectSoundProfile = viewModel::selectSoundProfile,
        onToggleVisualFlash = viewModel::toggleVisualFlash,
        onToggleCameraFlash = {
            val willEnable = !uiState.cameraFlashEnabled
            viewModel.toggleCameraFlash()
            if (willEnable && !uiState.isCameraFlashAvailable) {
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(noFlashMsg)
                }
            }
        },
        onToggleHaptic = viewModel::toggleHaptic,
        modifier = modifier
    )
}

@Composable
fun MetronomeScreen(
    uiState: MetronomeUiState,
    onTogglePlayPause: () -> Unit,
    onBpmChange: (Int) -> Unit,
    onNudgeBpm: (Int) -> Unit,
    onSelectTimeSignature: (TimeSignature) -> Unit,
    onCycleGrouping: () -> Unit,
    onCycleBeatAccent: (Int) -> Unit,
    onTapTempo: () -> Unit,
    onSelectSoundProfile: (SoundProfile) -> Unit,
    onToggleVisualFlash: () -> Unit,
    onToggleCameraFlash: () -> Unit,
    onToggleHaptic: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    val primaryGlow = MaterialTheme.colorScheme.primary
    val bgColor = MaterialTheme.colorScheme.background

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = bgColor,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(color = bgColor)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryGlow.copy(alpha = if (uiState.isPlaying) 0.14f else 0.06f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.18f),
                            radius = size.maxDimension * 0.6f
                        )
                    )
                }
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                val isWideLayout = maxWidth >= 680.dp

                if (isWideLayout) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 1040.dp)
                            .align(Alignment.TopCenter),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        StudioHeaderBar(
                            isPlaying = uiState.isPlaying,
                            visualFlashEnabled = uiState.visualFlashEnabled,
                            cameraFlashEnabled = uiState.cameraFlashEnabled,
                            hapticEnabled = uiState.hapticEnabled,
                            onToggleVisualFlash = onToggleVisualFlash,
                            onToggleCameraFlash = onToggleCameraFlash,
                            onToggleHaptic = onToggleHaptic
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                VisualBeatStage(
                                    isPlaying = uiState.isPlaying,
                                    bpm = uiState.bpm,
                                    timeSignature = uiState.timeSignature,
                                    groupingLabel = uiState.activeGroupingLabel,
                                    hasMultipleGroupings = uiState.hasMultipleGroupings,
                                    beatAccents = uiState.beatAccents,
                                    currentBeatIndex = uiState.currentBeatIndex,
                                    currentBeatAccent = uiState.currentBeatAccent,
                                    beatTriggerId = uiState.beatTriggerId,
                                    beatTimestampNanos = uiState.beatTimestampNanos,
                                    measureCount = uiState.measureCount,
                                    visualFlashEnabled = uiState.visualFlashEnabled,
                                    onBeatIndicatorClick = onCycleBeatAccent,
                                    onCycleGrouping = onCycleGrouping
                                )

                                TimeSignatureSelector(
                                    selectedTimeSignature = uiState.timeSignature,
                                    onSelectTimeSignature = onSelectTimeSignature
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                TempoControlSection(
                                    bpm = uiState.bpm,
                                    timeSignature = uiState.timeSignature,
                                    onBpmChange = onBpmChange,
                                    onNudgeBpm = onNudgeBpm
                                )

                                TransportBar(
                                    isPlaying = uiState.isPlaying,
                                    soundProfile = uiState.soundProfile,
                                    onSelectSoundProfile = onSelectSoundProfile,
                                    onTapTempo = onTapTempo,
                                    onTogglePlayPause = onTogglePlayPause
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 560.dp)
                            .align(Alignment.TopCenter)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StudioHeaderBar(
                            isPlaying = uiState.isPlaying,
                            visualFlashEnabled = uiState.visualFlashEnabled,
                            cameraFlashEnabled = uiState.cameraFlashEnabled,
                            hapticEnabled = uiState.hapticEnabled,
                            onToggleVisualFlash = onToggleVisualFlash,
                            onToggleCameraFlash = onToggleCameraFlash,
                            onToggleHaptic = onToggleHaptic
                        )

                        VisualBeatStage(
                            isPlaying = uiState.isPlaying,
                            bpm = uiState.bpm,
                            timeSignature = uiState.timeSignature,
                            groupingLabel = uiState.activeGroupingLabel,
                            hasMultipleGroupings = uiState.hasMultipleGroupings,
                            beatAccents = uiState.beatAccents,
                            currentBeatIndex = uiState.currentBeatIndex,
                            currentBeatAccent = uiState.currentBeatAccent,
                            beatTriggerId = uiState.beatTriggerId,
                            beatTimestampNanos = uiState.beatTimestampNanos,
                            measureCount = uiState.measureCount,
                            visualFlashEnabled = uiState.visualFlashEnabled,
                            onBeatIndicatorClick = onCycleBeatAccent,
                            onCycleGrouping = onCycleGrouping
                        )

                        TimeSignatureSelector(
                            selectedTimeSignature = uiState.timeSignature,
                            onSelectTimeSignature = onSelectTimeSignature
                        )

                        TempoControlSection(
                            bpm = uiState.bpm,
                            timeSignature = uiState.timeSignature,
                            onBpmChange = onBpmChange,
                            onNudgeBpm = onNudgeBpm
                        )

                        Spacer(modifier = Modifier.weight(1f, fill = false))

                        TransportBar(
                            isPlaying = uiState.isPlaying,
                            soundProfile = uiState.soundProfile,
                            onSelectSoundProfile = onSelectSoundProfile,
                            onTapTempo = onTapTempo,
                            onTogglePlayPause = onTogglePlayPause
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioHeaderBar(
    isPlaying: Boolean,
    visualFlashEnabled: Boolean,
    cameraFlashEnabled: Boolean,
    hapticEnabled: Boolean,
    onToggleVisualFlash: () -> Unit,
    onToggleCameraFlash: () -> Unit,
    onToggleHaptic: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cadenceColors = LocalCadenceColors.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.app_name).uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, cadenceColors.consoleBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isPlaying) cadenceColors.liveIndicator
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                        )
                        Text(
                            text = if (isPlaying) {
                                stringResource(R.string.status_playing)
                            } else {
                                stringResource(R.string.status_ready)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedIconToggleButton(
                checked = visualFlashEnabled,
                onCheckedChange = { onToggleVisualFlash() },
                colors = IconButtonDefaults.outlinedIconToggleButtonColors(
                    checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                border = BorderStroke(1.dp, cadenceColors.consoleBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_visual_flash")
            ) {
                Icon(
                    imageVector = if (visualFlashEnabled) Icons.Rounded.LightMode else Icons.Outlined.LightMode,
                    contentDescription = stringResource(R.string.visual_flash_label)
                )
            }

            OutlinedIconToggleButton(
                checked = cameraFlashEnabled,
                onCheckedChange = { onToggleCameraFlash() },
                colors = IconButtonDefaults.outlinedIconToggleButtonColors(
                    checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (cameraFlashEnabled) MaterialTheme.colorScheme.secondary else cadenceColors.consoleBorder
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_camera_flash")
            ) {
                Icon(
                    imageVector = if (cameraFlashEnabled) Icons.Rounded.FlashlightOn else Icons.Outlined.FlashlightOff,
                    contentDescription = stringResource(R.string.camera_flash_label)
                )
            }

            OutlinedIconToggleButton(
                checked = hapticEnabled,
                onCheckedChange = { onToggleHaptic() },
                colors = IconButtonDefaults.outlinedIconToggleButtonColors(
                    checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                border = BorderStroke(1.dp, cadenceColors.consoleBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_haptic")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Vibration,
                    contentDescription = stringResource(R.string.haptic_beat_label)
                )
            }
        }
    }
}
