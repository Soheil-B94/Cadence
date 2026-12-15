package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.TempoConstants
import com.example.model.TimeSignature
import com.example.ui.theme.LocalCadenceColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

@Composable
fun TempoControlSection(
    bpm: Int,
    timeSignature: TimeSignature,
    onBpmChange: (Int) -> Unit,
    onNudgeBpm: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val cadenceColors = LocalCadenceColors.current
    val tempoMarking = TempoConstants.italianMarking(bpm)
    val noteLegend = if (timeSignature.isCompoundOrOddEighth) {
        "♪ = $bpm  •  ${stringResource(R.string.note_eighth_label)}"
    } else {
        "♩ = $bpm  •  ${stringResource(R.string.note_quarter_label)}"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, cadenceColors.consoleBorder),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top BPM Readout + Italian Tempo Marking
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = bpm.toString(),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("bpm_readout")
                    )
                    Text(
                        text = stringResource(R.string.bpm_unit),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = tempoMarking,
                            style = MaterialTheme.typography.titleMedium,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = noteLegend,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Adjustable Tempo Slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val sliderDescription = stringResource(R.string.tempo_slider_label)
                Slider(
                    value = bpm.toFloat(),
                    onValueChange = { onBpmChange(it.roundToInt()) },
                    valueRange = TempoConstants.MIN_BPM.toFloat()..TempoConstants.MAX_BPM.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = cadenceColors.consoleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = sliderDescription }
                        .testTag("tempo_slider")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${TempoConstants.MIN_BPM}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "265",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${TempoConstants.MAX_BPM}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Precision Step Buttons (-5, -1, +1, +5) with hold-to-repeat
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NudgeTempoButton(
                    label = "-5",
                    contentDesc = stringResource(R.string.tempo_decrease_five),
                    enabled = bpm > TempoConstants.MIN_BPM,
                    onStep = { onNudgeBpm(-5) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bpm_minus_5")
                )
                NudgeTempoButton(
                    label = "-1",
                    contentDesc = stringResource(R.string.tempo_decrease_one),
                    enabled = bpm > TempoConstants.MIN_BPM,
                    onStep = { onNudgeBpm(-1) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bpm_minus_1")
                )
                NudgeTempoButton(
                    label = "+1",
                    contentDesc = stringResource(R.string.tempo_increase_one),
                    enabled = bpm < TempoConstants.MAX_BPM,
                    onStep = { onNudgeBpm(1) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bpm_plus_1")
                )
                NudgeTempoButton(
                    label = "+5",
                    contentDesc = stringResource(R.string.tempo_increase_five),
                    enabled = bpm < TempoConstants.MAX_BPM,
                    onStep = { onNudgeBpm(5) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bpm_plus_5")
                )
            }
        }
    }
}

@Composable
private fun NudgeTempoButton(
    label: String,
    contentDesc: String,
    enabled: Boolean,
    onStep: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }

    LaunchedEffect(interactionSource, enabled) {
        if (!enabled) return@LaunchedEffect
        interactionSource.interactions.collectLatest { interaction ->
            if (interaction is PressInteraction.Press) {
                delay(380)
                while (true) {
                    onStep()
                    delay(85)
                }
            }
        }
    }

    FilledTonalButton(
        onClick = onStep,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(vertical = 10.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .semantics { contentDescription = contentDesc }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge
        )
    }
}
