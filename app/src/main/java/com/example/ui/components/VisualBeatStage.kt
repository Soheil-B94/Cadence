package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AccentLevel
import com.example.model.TimeSignature
import com.example.ui.theme.LocalCadenceColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VisualBeatStage(
    isPlaying: Boolean,
    bpm: Int,
    timeSignature: TimeSignature,
    groupingLabel: String,
    hasMultipleGroupings: Boolean,
    beatAccents: List<AccentLevel>,
    currentBeatIndex: Int,
    currentBeatAccent: AccentLevel,
    beatTriggerId: Long,
    beatTimestampNanos: Long,
    measureCount: Long,
    visualFlashEnabled: Boolean,
    onBeatIndicatorClick: (Int) -> Unit,
    onCycleGrouping: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cadenceColors = LocalCadenceColors.current
    val pulseAnim = remember { Animatable(0f) }

    // Continuous pendulum angle synchronized to beat phase when playing
    var pendulumAngleDeg by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(beatTriggerId, isPlaying) {
        if (!isPlaying || beatTriggerId == 0L) {
            pulseAnim.snapTo(0f)
            return@LaunchedEffect
        }
        if (visualFlashEnabled && currentBeatAccent != AccentLevel.MUTED) {
            pulseAnim.snapTo(1f)
            pulseAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = (60_000 / bpm).coerceIn(70, 320))
            )
        } else {
            pulseAnim.snapTo(0f)
        }
    }

    LaunchedEffect(isPlaying, beatTriggerId, bpm) {
        if (!isPlaying) {
            pendulumAngleDeg = 0f
            return@LaunchedEffect
        }
        val beatDurationNs = (60_000_000_000.0 / bpm).coerceAtLeast(1.0)
        val swingDirection = if ((beatTriggerId % 2L) == 1L) 1f else -1f
        val maxAngle = 36f
        while (true) {
            withFrameNanos { frameNanos ->
                val elapsedNs = (frameNanos - beatTimestampNanos).coerceAtLeast(0L)
                val phase = (elapsedNs / beatDurationNs).toFloat().coerceIn(0f, 1f)
                // Smooth sinusoidal sweep from -maxAngle to +maxAngle or vice versa
                val eased = (0.5f - 0.5f * cos(phase * PI.toFloat()))
                pendulumAngleDeg = if (swingDirection > 0f) {
                    -maxAngle + (2f * maxAngle * eased)
                } else {
                    maxAngle - (2f * maxAngle * eased)
                }
            }
        }
    }

    val activePulseColor = when (currentBeatAccent) {
        AccentLevel.ACCENT -> cadenceColors.downbeatAccent
        AccentLevel.SUB_ACCENT -> cadenceColors.subAccent
        AccentLevel.NORMAL -> cadenceColors.regularBeat
        AccentLevel.MUTED -> cadenceColors.mutedBeat
    }

    val borderGlowColor by animateColorAsState(
        targetValue = if (isPlaying && visualFlashEnabled && pulseAnim.value > 0.08f) {
            activePulseColor.copy(alpha = 0.25f + 0.55f * pulseAnim.value)
        } else {
            cadenceColors.consoleBorder
        },
        animationSpec = tween(durationMillis = 80),
        label = "stageBorderGlow"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, borderGlowColor),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Stage Header: Meter badge + grouping toggle + Measure counter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, cadenceColors.consoleBorder)
                    ) {
                        Text(
                            text = timeSignature.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    if (hasMultipleGroupings) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onCycleGrouping)
                                .testTag("cycle_grouping_button"),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = stringResource(R.string.subdivision_grouping),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = groupingLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else if (timeSignature.isCompoundOrOddEighth) {
                        Text(
                            text = groupingLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Live Measure & Beat readout
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isPlaying && currentBeatIndex >= 0) {
                        Text(
                            text = "M.${measureCount.toString().padStart(2, '0')}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(activePulseColor)
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.beat_hint_tap),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Pendulum Sweep Arc & Radial Beat Shockwave Canvas
            PendulumVisualizerCanvas(
                isPlaying = isPlaying,
                pendulumAngleDeg = pendulumAngleDeg,
                pulseStrength = if (visualFlashEnabled) pulseAnim.value else 0f,
                pulseColor = activePulseColor,
                trackColor = cadenceColors.consoleBorder,
                needleIdleColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
            )

            // Interactive Visual Beat Indicators (2 to 7 pads)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                beatAccents.forEachIndexed { index, accent ->
                    BeatIndicatorPad(
                        beatNumber = index + 1,
                        accentLevel = accent,
                        isActive = isPlaying && currentBeatIndex == index,
                        onClick = { onBeatIndicatorClick(index) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PendulumVisualizerCanvas(
    isPlaying: Boolean,
    pendulumAngleDeg: Float,
    pulseStrength: Float,
    pulseColor: Color,
    trackColor: Color,
    needleIdleColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pivot = Offset(w / 2f, h * 0.92f)
        val armLength = h * 0.80f

        // Background concentric shockwave on active beat
        if (isPlaying && pulseStrength > 0.01f) {
            val maxRadius = minOf(w * 0.45f, h * 0.95f)
            val currentRadius = maxRadius * (0.28f + 0.72f * (1f - pulseStrength))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        pulseColor.copy(alpha = 0.28f * pulseStrength),
                        Color.Transparent
                    ),
                    center = Offset(w / 2f, h * 0.52f),
                    radius = currentRadius.coerceAtLeast(1f)
                ),
                radius = currentRadius,
                center = Offset(w / 2f, h * 0.52f)
            )
        }

        // Studio arc track (-36° to +36° from vertical top = -90°)
        val arcDiameter = armLength * 2f
        val arcTopLeft = Offset(pivot.x - armLength, pivot.y - armLength)
        drawArc(
            color = trackColor.copy(alpha = 0.75f),
            startAngle = -128f,
            sweepAngle = 76f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = Size(arcDiameter, arcDiameter),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        // Subtle graduation ticks along the arc
        val tickAngles = listOf(-36f, -18f, 0f, 18f, 36f)
        tickAngles.forEach { deg ->
            val rad = (deg - 90f) * (PI / 180.0)
            val innerR = armLength - 6.dp.toPx()
            val outerR = armLength + if (deg == 0f) 6.dp.toPx() else 3.dp.toPx()
            val p1 = Offset(
                pivot.x + (innerR * cos(rad)).toFloat(),
                pivot.y + (innerR * sin(rad)).toFloat()
            )
            val p2 = Offset(
                pivot.x + (outerR * cos(rad)).toFloat(),
                pivot.y + (outerR * sin(rad)).toFloat()
            )
            drawLine(
                color = if (deg == 0f) needleIdleColor.copy(alpha = 0.8f) else trackColor,
                start = p1,
                end = p2,
                strokeWidth = if (deg == 0f) 2.5.dp.toPx() else 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Pendulum arm & bob
        val rad = (pendulumAngleDeg - 90f) * (PI / 180.0)
        val tip = Offset(
            pivot.x + (armLength * cos(rad)).toFloat(),
            pivot.y + (armLength * sin(rad)).toFloat()
        )
        val activeColor = if (isPlaying) pulseColor else needleIdleColor

        drawLine(
            color = activeColor.copy(alpha = if (isPlaying) 0.95f else 0.55f),
            start = pivot,
            end = tip,
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Glowing bob at tip
        if (isPlaying && pulseStrength > 0.05f) {
            drawCircle(
                color = pulseColor.copy(alpha = 0.35f * pulseStrength),
                radius = 14.dp.toPx(),
                center = tip
            )
        }
        drawCircle(
            color = activeColor,
            radius = 7.dp.toPx(),
            center = tip
        )
        drawCircle(
            color = trackColor,
            radius = 5.dp.toPx(),
            center = pivot
        )
    }
}

@Composable
private fun BeatIndicatorPad(
    beatNumber: Int,
    accentLevel: AccentLevel,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cadenceColors = LocalCadenceColors.current

    val accentColor = when (accentLevel) {
        AccentLevel.ACCENT -> cadenceColors.downbeatAccent
        AccentLevel.SUB_ACCENT -> cadenceColors.subAccent
        AccentLevel.NORMAL -> cadenceColors.regularBeat
        AccentLevel.MUTED -> cadenceColors.mutedBeat
    }

    val scale by animateFloatAsState(
        targetValue = if (isActive && accentLevel != AccentLevel.MUTED) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "beatScale"
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            isActive && accentLevel != AccentLevel.MUTED -> accentColor.copy(alpha = 0.24f)
            accentLevel == AccentLevel.MUTED -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
        },
        animationSpec = tween(durationMillis = 80),
        label = "beatBg"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isActive && accentLevel != AccentLevel.MUTED) {
            accentColor
        } else {
            cadenceColors.consoleBorder
        },
        animationSpec = tween(durationMillis = 80),
        label = "beatBorder"
    )

    val barHeight by animateDpAsState(
        targetValue = when (accentLevel) {
            AccentLevel.ACCENT -> 30.dp
            AccentLevel.SUB_ACCENT -> 21.dp
            AccentLevel.NORMAL -> 13.dp
            AccentLevel.MUTED -> 6.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "beatBarHeight"
    )

    val cdText = "Beat $beatNumber, ${accentLevel.name.lowercase().replace('_', ' ')}"

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = cdText }
            .testTag("beat_indicator_$beatNumber"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (accentLevel == AccentLevel.MUTED) {
                                Color.Transparent
                            } else if (isActive) {
                                accentColor
                            } else {
                                accentColor.copy(alpha = 0.58f)
                            }
                        )
                        .then(
                            if (accentLevel == AccentLevel.MUTED) {
                                Modifier.border(
                                    1.dp,
                                    cadenceColors.mutedBeat,
                                    RoundedCornerShape(6.dp)
                                )
                            } else {
                                Modifier
                            }
                        )
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = beatNumber.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    isActive && accentLevel != AccentLevel.MUTED -> accentColor
                    accentLevel == AccentLevel.MUTED -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}
