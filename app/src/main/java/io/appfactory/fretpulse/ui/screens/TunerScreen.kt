package io.appfactory.fretpulse.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.appfactory.fretpulse.R
import io.appfactory.fretpulse.domain.model.InstrumentKind
import io.appfactory.fretpulse.domain.model.StringTarget
import io.appfactory.fretpulse.ui.components.BenchSectionCard
import io.appfactory.fretpulse.ui.components.TunerOscilloscopeCanvas
import io.appfactory.fretpulse.ui.theme.LocalLuthierTokens
import io.appfactory.fretpulse.ui.theme.TabularMetricStyle
import io.appfactory.fretpulse.ui.viewmodels.TunerUiState
import io.appfactory.fretpulse.ui.viewmodels.TunerViewModel
import kotlin.math.roundToInt

@Composable
fun TunerScreen(state: TunerUiState, viewModel: TunerViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var showCustomDialog by rememberSaveable { mutableStateOf(false) }

    val micLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            viewModel.onMicPermissionStatus(granted = granted, autoStart = granted, fromUserPrompt = true)
        }

    LaunchedEffect(Unit) {
        val granted =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        viewModel.onMicPermissionStatus(granted = granted, autoStart = false, fromUserPrompt = false)
    }

    val isInTune = state.activeReading?.isInTune == true
    LaunchedEffect(isInTune, state.activeReading?.noteLabel) {
        if (isInTune) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    Column(
        modifier =
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TunerBodyContent(
            state = state,
            viewModel = viewModel,
            isInTune = isInTune,
            onRequestMic = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
            onOpenCreateDialog = { showCustomDialog = true },
        )
    }

    if (showCustomDialog) {
        CreateCustomTuningDialog(
            errorMessage = state.statusMessage?.asString(),
            onDismiss = { showCustomDialog = false },
            onSave = { name, instrument, csv ->
                viewModel.createCustomTuning(name, instrument, csv) { ok -> if (ok) showCustomDialog = false }
            },
        )
    }
}

@Composable
private fun TunerBodyContent(
    state: TunerUiState,
    viewModel: TunerViewModel,
    isInTune: Boolean,
    onRequestMic: () -> Unit,
    onOpenCreateDialog: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    TunerHeaderRow(
        referenceA4Hz = state.referenceA4Hz,
        strobeEnabled = state.strobeEnabled,
        onAdjustA4 = { delta -> viewModel.updateTunerConfig(referenceA4DeltaHz = delta) },
        onToggleStrobe = { viewModel.updateTunerConfig(strobeEnabled = !state.strobeEnabled) },
    )
    TuningPresetStrip(
        state = state,
        onSelectTuning = { id -> viewModel.updateTunerConfig(tuningId = id) },
        onDeleteCustom = viewModel::deleteCustomTuning,
        onOpenCreateDialog = onOpenCreateDialog,
    )
    TunerDialSection(state = state, isInTune = isInTune)
    if (!state.selectedTuning.isChromatic && state.selectedTuning.strings.isNotEmpty()) {
        StringPegBenchCard(
            strings = state.selectedTuning.strings,
            activeTarget = state.selectedTargetString,
            referenceA4Hz = state.referenceA4Hz,
            onTapString = { target ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.pluckOrTestTarget(target, playAudio = true)
            },
        )
    }
    TunerTransportCard(
        state = state,
        onToggleMic = {
            if (state.isListeningMic || state.hasMicPermission) viewModel.toggleMicListening() else onRequestMic()
        },
        onBenchTest = { cents ->
            val target =
                state.selectedTargetString
                    ?: state.selectedTuning.strings.firstOrNull()
                    ?: StringTarget(1, "A", 4, 69)
            viewModel.pluckOrTestTarget(target, playAudio = false, detuneCents = cents)
        },
    )
    state.statusMessage?.let { msg ->
        Text(
            text = msg.asString(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun TunerDialSection(state: TunerUiState, isInTune: Boolean) {
    val tokens = LocalLuthierTokens.current
    BenchSectionCard {
        TunerOscilloscopeCanvas(
            noteName = state.activeReading?.noteName ?: state.selectedTargetString?.noteName ?: "—",
            octave = state.activeReading?.octave ?: state.selectedTargetString?.octave,
            frequencyHz = state.activeReading?.frequencyHz,
            centsOffset = state.activeReading?.centsOffset,
            confidence = state.activeReading?.confidence ?: 0f,
            isInTune = isInTune,
            strobeEnabled = state.strobeEnabled,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val reading = state.activeReading
            val lockLabel =
                when {
                    reading == null -> stringResource(R.string.tuner_prompt_idle)
                    isInTune -> stringResource(R.string.tuner_lock_in_tune_format, reading.noteLabel)
                    reading.centsOffset < 0f -> stringResource(R.string.tuner_status_flat)
                    else -> stringResource(R.string.tuner_status_sharp)
                }
            Text(
                text = lockLabel,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isInTune) tokens.textEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = state.selectedTuning.nameRes?.let { stringResource(it) } ?: state.selectedTuning.name,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TunerHeaderRow(
    referenceA4Hz: Float,
    strobeEnabled: Boolean,
    onAdjustA4: (Float) -> Unit,
    onToggleStrobe: () -> Unit,
) {
    val decreaseCd = stringResource(R.string.tuner_a4_decrease_cd)
    val increaseCd = stringResource(R.string.tuner_a4_increase_cd)
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column {
            Text(
                text = stringResource(R.string.tuner_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.tuner_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OutlinedButton(
                onClick = { onAdjustA4(-1f) },
                modifier =
                Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = decreaseCd },
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Text("-", style = TabularMetricStyle)
            }
            Text(
                text = stringResource(R.string.tuner_a4_label_format, referenceA4Hz.roundToInt()),
                style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.CenterVertically).padding(horizontal = 4.dp),
            )
            OutlinedButton(
                onClick = { onAdjustA4(1f) },
                modifier =
                Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = increaseCd },
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Text("+", style = TabularMetricStyle)
            }
            FilterChip(
                selected = strobeEnabled,
                onClick = onToggleStrobe,
                label = { Text(stringResource(R.string.tuner_strobe), style = MaterialTheme.typography.labelMedium) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
private fun TuningPresetStrip(
    state: TunerUiState,
    onSelectTuning: (String) -> Unit,
    onDeleteCustom: (String) -> Unit,
    onOpenCreateDialog: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        state.tunings.forEach { preset ->
            val presetLabel = preset.nameRes?.let { stringResource(it) } ?: preset.name
            FilterChip(
                selected = preset.id == state.selectedTuning.id,
                onClick = { onSelectTuning(preset.id) },
                label = { Text(presetLabel, style = MaterialTheme.typography.bodySmall) },
                trailingIcon =
                if (preset.isCustom) {
                    {
                        IconButton(onClick = { onDeleteCustom(preset.id) }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.tuner_delete_cd_format, presetLabel),
                            )
                        }
                    }
                } else {
                    null
                },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
        OutlinedButton(onClick = onOpenCreateDialog, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.tuner_custom_button), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun StringPegBenchCard(
    strings: List<StringTarget>,
    activeTarget: StringTarget?,
    referenceA4Hz: Float,
    onTapString: (StringTarget) -> Unit,
) {
    BenchSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.tuner_pegs_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.AutoMirrored.Outlined.VolumeUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.tuner_pegs_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                strings.forEach { target ->
                    val isSelected = activeTarget?.stringNumber == target.stringNumber
                    val bg =
                        if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    val borderColor =
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    val hz = target.frequencyHz(referenceA4Hz).roundToInt()
                    val pegCd = stringResource(R.string.tuner_peg_cd_format, target.stringNumber, target.label, hz)
                    Column(
                        modifier =
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                            .semantics {
                                contentDescription = pegCd
                            }
                            .clickable { onTapString(target) }
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = target.label,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color =
                            if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        Text(
                            text = stringResource(R.string.tuner_hz_format, hz),
                            style = TabularMetricStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TunerTransportCard(state: TunerUiState, onToggleMic: () -> Unit, onBenchTest: (Float) -> Unit) {
    BenchSectionCard {
        Button(
            onClick = onToggleMic,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            colors =
            ButtonDefaults.buttonColors(
                containerColor =
                if (state.isListeningMic) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.primary
                },
            ),
        ) {
            Icon(if (state.isListeningMic) Icons.Outlined.MicOff else Icons.Outlined.Mic, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text =
                if (state.isListeningMic) {
                    stringResource(R.string.tuner_mic_stop)
                } else {
                    stringResource(R.string.tuner_mic_start)
                },
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.tuner_calibrator_title),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                -15f to stringResource(R.string.tuner_test_flat),
                0f to stringResource(R.string.tuner_test_lock),
                15f to stringResource(R.string.tuner_test_sharp),
            ).forEach { (cents, label) ->
                OutlinedButton(
                    onClick = { onBenchTest(cents) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateCustomTuningDialog(
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (String, InstrumentKind, String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("Open D") }
    var notesCsv by rememberSaveable { mutableStateOf("D2,A2,D3,F#3,A3,D4") }
    var instrument by rememberSaveable { mutableStateOf(InstrumentKind.GUITAR) }
    var showError by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tuner_dialog_title), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        showError = false
                    },
                    label = { Text(stringResource(R.string.tuner_dialog_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notesCsv,
                    onValueChange = {
                        notesCsv = it
                        showError = false
                    },
                    label = { Text(stringResource(R.string.tuner_dialog_notes_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (showError && !errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(InstrumentKind.GUITAR, InstrumentKind.BASS, InstrumentKind.UKULELE, InstrumentKind.CUSTOM)
                        .forEach { kind ->
                            FilterChip(
                                selected = instrument == kind,
                                onClick = { instrument = kind },
                                label = { Text(stringResource(kind.labelRes)) },
                            )
                        }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    showError = true
                    onSave(name, instrument, notesCsv)
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.tuner_dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
