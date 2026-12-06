package io.appfactory.fretpulse.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.appfactory.fretpulse.R
import io.appfactory.fretpulse.domain.model.BeatAccent
import io.appfactory.fretpulse.domain.model.Subdivision
import io.appfactory.fretpulse.domain.model.TimeSignature
import io.appfactory.fretpulse.ui.components.BenchSectionCard
import io.appfactory.fretpulse.ui.theme.LocalLuthierTokens
import io.appfactory.fretpulse.ui.theme.TabularMetricLtrStyle
import io.appfactory.fretpulse.ui.theme.TabularMetricStyle
import io.appfactory.fretpulse.ui.viewmodels.MetronomeUiState
import io.appfactory.fretpulse.ui.viewmodels.MetronomeViewModel
import kotlin.math.roundToInt

@Composable
fun MetronomeScreen(state: MetronomeUiState, viewModel: MetronomeViewModel, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    Column(
        modifier =
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(
                text = stringResource(R.string.metronome_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.metronome_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        BeatAccentSequencerCard(
            accents = state.accents,
            activeBeatIndex = state.currentBeatIndex,
            isPlaying = state.isPlaying,
            onCycleBeat = { idx ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.cycleBeatAccent(idx)
            },
        )

        BpmTempoBenchCard(
            state = state,
            onSetBpm = { bpm -> viewModel.updateMetronomeConfig(bpm = bpm) },
            onSelectSignature = { sig -> viewModel.updateMetronomeConfig(timeSignature = sig) },
            onSelectSubdivision = { sub -> viewModel.updateMetronomeConfig(subdivision = sub) },
        )

        MetronomeTransportRow(
            isPlaying = state.isPlaying,
            tapCount = state.tapCount,
            onTapTempo = viewModel::onTapTempo,
            onTogglePlay = viewModel::togglePlay,
        )

        MetronomeSensoryToggles(
            soundEnabled = state.soundEnabled,
            hapticsEnabled = state.hapticsEnabled,
            onToggleSound = { viewModel.updateMetronomeConfig(soundEnabled = !state.soundEnabled) },
            onToggleHaptics = { viewModel.updateMetronomeConfig(hapticsEnabled = !state.hapticsEnabled) },
        )
    }
}

@Composable
private fun MetronomeTransportRow(
    isPlaying: Boolean,
    tapCount: Int,
    onTapTempo: () -> Unit,
    onTogglePlay: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val tapScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.55f),
        label = "tapTempoScale",
    )

    val tapPadCd = stringResource(R.string.metronome_tap_pad_cd)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onTapTempo()
            },
            interactionSource = interactionSource,
            modifier =
            Modifier
                .weight(1f)
                .heightIn(min = 84.dp)
                .scale(tapScale)
                .semantics { contentDescription = tapPadCd },
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.TouchApp, contentDescription = null)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    stringResource(R.string.metronome_tap_tempo),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                if (tapCount > 0) {
                    Text(
                        text = stringResource(R.string.metronome_tap_count_format, tapCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Button(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onTogglePlay()
            },
            modifier = Modifier.weight(1f).heightIn(min = 84.dp),
            shape = MaterialTheme.shapes.large,
            colors =
            ButtonDefaults.buttonColors(
                containerColor =
                if (isPlaying) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            ),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    if (isPlaying) {
                        stringResource(R.string.metronome_stop_pulse)
                    } else {
                        stringResource(R.string.metronome_start_pulse)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun MetronomeSensoryToggles(
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = soundEnabled,
            onClick = onToggleSound,
            leadingIcon = {
                Icon(
                    if (soundEnabled) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                    contentDescription = null,
                )
            },
            label = {
                Text(
                    if (soundEnabled) {
                        stringResource(R.string.metronome_sound_on)
                    } else {
                        stringResource(R.string.metronome_sound_muted)
                    },
                )
            },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        )
        FilterChip(
            selected = hapticsEnabled,
            onClick = onToggleHaptics,
            leadingIcon = { Icon(Icons.Outlined.Vibration, contentDescription = null) },
            label = {
                Text(
                    if (hapticsEnabled) {
                        stringResource(R.string.metronome_haptics_on)
                    } else {
                        stringResource(R.string.metronome_haptics_off)
                    },
                )
            },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BeatAccentSequencerCard(
    accents: List<BeatAccent>,
    activeBeatIndex: Int,
    isPlaying: Boolean,
    onCycleBeat: (Int) -> Unit,
) {
    BenchSectionCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.metronome_beat_accents_title), style = MaterialTheme.typography.titleMedium)
            Text(
                text =
                if (isPlaying && activeBeatIndex >= 0) {
                    stringResource(R.string.metronome_beat_active_format, activeBeatIndex + 1)
                } else {
                    stringResource(R.string.metronome_ready)
                },
                style = TabularMetricStyle,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            accents.forEachIndexed { idx, accent ->
                BeatAccentBar(
                    beatIndex = idx,
                    accent = accent,
                    isLit = isPlaying && idx == activeBeatIndex,
                    onClick = { onCycleBeat(idx) },
                )
            }
        }
    }
}

@Composable
private fun BeatAccentBar(
    beatIndex: Int,
    accent: BeatAccent,
    isLit: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalLuthierTokens.current
    val barColor by animateColorAsState(
        targetValue = beatBarFillColor(beatIndex, accent, isLit),
        label = "beatBarColor$beatIndex",
    )
    val textColor =
        if (isLit) {
            if (tokens.isDark) Color(0xFF181715) else Color.White
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    val heightDp = beatBarHeight(accent)
    val accentLabel = stringResource(accent.labelRes)
    val accentCd = stringResource(R.string.metronome_beat_accent_cd_format, beatIndex + 1, accentLabel)
    Box(
        modifier =
        modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .height(60.dp)
            .semantics { contentDescription = accentCd }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier =
            Modifier
                .widthIn(min = 48.dp)
                .height(heightDp)
                .clip(RoundedCornerShape(8.dp))
                .background(barColor)
                .border(
                    1.dp,
                    if (isLit) tokens.oscilloscopeAmber else MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(8.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (accent == BeatAccent.MUTE) "×" else "${beatIndex + 1}",
                style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                color = textColor,
            )
        }
    }
}

@Composable
private fun beatBarFillColor(beatIndex: Int, accent: BeatAccent, isLit: Boolean): Color {
    val tokens = LocalLuthierTokens.current
    return when {
        isLit && beatIndex == 0 -> tokens.textEmerald
        isLit -> tokens.textAmber
        accent == BeatAccent.ACCENT -> MaterialTheme.colorScheme.primaryContainer
        accent == BeatAccent.MEDIUM -> MaterialTheme.colorScheme.surfaceContainerHigh
        accent == BeatAccent.NORMAL -> MaterialTheme.colorScheme.surfaceContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
}

private fun beatBarHeight(accent: BeatAccent) = when (accent) {
    BeatAccent.ACCENT -> 56.dp
    BeatAccent.MEDIUM -> 48.dp
    BeatAccent.NORMAL -> 48.dp
    BeatAccent.MUTE -> 48.dp
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BpmTempoBenchCard(
    state: MetronomeUiState,
    onSetBpm: (Int) -> Unit,
    onSelectSignature: (TimeSignature) -> Unit,
    onSelectSubdivision: (Subdivision) -> Unit,
) {
    val sliderCd = stringResource(R.string.metronome_tempo_slider_cd_format, state.bpm)
    BenchSectionCard {
        BpmHeaderRow(state = state, onSetBpm = onSetBpm)
        Slider(
            value = state.bpm.toFloat(),
            onValueChange = { onSetBpm(it.roundToInt()) },
            valueRange = 20f..320f,
            modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .semantics { contentDescription = sliderCd },
        )
        Text(
            stringResource(R.string.metronome_meter_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TimeSignature.entries.forEach { sig ->
                FilterChip(
                    selected = state.timeSignature == sig,
                    onClick = { onSelectSignature(sig) },
                    label = { Text(sig.label, style = TabularMetricLtrStyle) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            stringResource(R.string.metronome_subdivision_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Subdivision.entries.forEach { sub ->
                FilterChip(
                    selected = state.subdivision == sub,
                    onClick = { onSelectSubdivision(sub) },
                    label = { Text("${sub.symbol} ${sub.label}", style = TabularMetricLtrStyle) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
private fun BpmHeaderRow(state: MetronomeUiState, onSetBpm: (Int) -> Unit) {
    val dec5Cd = stringResource(R.string.metronome_decrease_5_cd)
    val inc5Cd = stringResource(R.string.metronome_increase_5_cd)
    val dec1Cd = stringResource(R.string.metronome_decrease_1_cd)
    val inc1Cd = stringResource(R.string.metronome_increase_1_cd)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${state.bpm}",
                style = TabularMetricStyle.copy(fontSize = 58.sp, lineHeight = 60.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text =
                stringResource(
                    R.string.metronome_bpm_subtitle_format,
                    state.tempoMarking,
                    state.timeSignature.label,
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onSetBpm(state.bpm - 5) },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = dec5Cd },
                ) { Text("-5", style = TabularMetricLtrStyle) }
                OutlinedButton(
                    onClick = { onSetBpm(state.bpm + 5) },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = inc5Cd },
                ) { Text("+5", style = TabularMetricLtrStyle) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onSetBpm(state.bpm - 1) },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = dec1Cd },
                ) { Text("-1", style = TabularMetricLtrStyle) }
                OutlinedButton(
                    onClick = { onSetBpm(state.bpm + 1) },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = inc1Cd },
                ) { Text("+1", style = TabularMetricLtrStyle) }
            }
        }
    }
}
