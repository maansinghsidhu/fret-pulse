package io.appfactory.fretpulse.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.appfactory.fretpulse.R
import io.appfactory.fretpulse.domain.model.FocusMode
import io.appfactory.fretpulse.domain.model.SongPracticePreset
import io.appfactory.fretpulse.domain.model.VoicingInstrument
import io.appfactory.fretpulse.platform.AppTier
import io.appfactory.fretpulse.ui.components.BenchSectionCard
import io.appfactory.fretpulse.ui.components.ChordDiagramCanvas
import io.appfactory.fretpulse.ui.components.PianoKeyboardTitle
import io.appfactory.fretpulse.ui.components.ProBadge
import io.appfactory.fretpulse.ui.components.ProPreviewUnlockBar
import io.appfactory.fretpulse.ui.components.TabularMetricChip
import io.appfactory.fretpulse.ui.components.WaveformLooperCanvas
import io.appfactory.fretpulse.ui.theme.TabularMetricStyle
import io.appfactory.fretpulse.ui.viewmodels.LoopCommand
import io.appfactory.fretpulse.ui.viewmodels.LooperUiState
import io.appfactory.fretpulse.ui.viewmodels.LooperViewModel
import io.appfactory.fretpulse.ui.viewmodels.PracticeExportFormat

@Composable
fun LooperScreen(state: LooperUiState, viewModel: LooperViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val isPro = state.tier == AppTier.PRO
    val activeSong = state.activeSong

    val audioPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.importAudioUri(uri)
        }

    LaunchedEffect(state.pendingShareIntent) {
        val intent = state.pendingShareIntent ?: return@LaunchedEffect
        runCatching { context.startActivity(intent) }
        viewModel.handleUtilityAction(consumeShare = true)
    }

    Column(
        modifier =
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LooperHeaderRow(state.isImportingAudio) { audioPicker.launch(arrayOf("audio/*")) }
        TrackSelectorStrip(
            songs = state.songs,
            activeSongId = activeSong?.id,
            onSelectSong = viewModel::selectSong,
            onDeleteSong = { id -> viewModel.updatePresetOrDelete(deleteSongId = id) },
        )
        when {
            activeSong != null -> LooperActiveDeckContent(state, activeSong, isPro, viewModel)
            state.isLoadingTracks -> LoadingLooperCard()
            else -> EmptyLooperCard(onImportAudio = { audioPicker.launch(arrayOf("audio/*")) })
        }
        state.statusMessage?.let { msg ->
            Text(
                text = msg.asString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun LooperActiveDeckContent(
    state: LooperUiState,
    song: SongPracticePreset,
    isPro: Boolean,
    viewModel: LooperViewModel,
) {
    LooperWaveformAndTransportCard(state, song, isPro, viewModel)
    TimeStretchAndTransposeCard(
        speedPercent = state.playback.speedPercent,
        transposeSemitones = state.playback.transposeSemitones,
        onSetSpeed = { pct -> viewModel.dispatch(LoopCommand.SetTempoAndPitch(speedPercent = pct)) },
        onSetTranspose = { st -> viewModel.dispatch(LoopCommand.SetTempoAndPitch(transposeSemitones = st)) },
    )
    ProChordLabCard(state, song, isPro, viewModel)
    ProFocusAndRampCard(state, isPro, viewModel)
    ProExportAndNotesCard(state, song, isPro, viewModel)
}

@Composable
private fun LoadingLooperCard() {
    BenchSectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(modifier = Modifier.height(24.dp).width(24.dp), strokeWidth = 2.5.dp)
            Text(stringResource(R.string.looper_loading_tracks), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun EmptyLooperCard(onImportAudio: () -> Unit) {
    BenchSectionCard {
        Text(stringResource(R.string.looper_empty_title), style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            stringResource(R.string.looper_empty_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(onClick = onImportAudio, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.AudioFile, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.looper_import_audio))
        }
    }
}

@Composable
private fun LooperHeaderRow(isImporting: Boolean, onImportAudio: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.looper_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.looper_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Button(onClick = onImportAudio, enabled = !isImporting, modifier = Modifier.heightIn(min = 48.dp)) {
            if (isImporting) {
                CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Outlined.AudioFile, contentDescription = null)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.looper_import_short))
        }
    }
}

@Composable
private fun TrackSelectorStrip(
    songs: List<SongPracticePreset>,
    activeSongId: String?,
    onSelectSong: (String) -> Unit,
    onDeleteSong: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        songs.forEach { song ->
            FilterChip(
                selected = song.id == activeSongId,
                onClick = { onSelectSong(song.id) },
                label = { Text(song.title, style = MaterialTheme.typography.bodySmall) },
                trailingIcon =
                if (!song.isDemoSeed) {
                    {
                        IconButton(onClick = { onDeleteSong(song.id) }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.looper_delete_song_cd_format, song.title),
                            )
                        }
                    }
                } else {
                    null
                },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
private fun LooperWaveformAndTransportCard(
    state: LooperUiState,
    song: SongPracticePreset,
    isPro: Boolean,
    viewModel: LooperViewModel,
) {
    BenchSectionCard {
        WaveformLooperCanvas(
            peaks = song.waveformPeaks,
            durationMs = state.playback.durationMs.coerceAtLeast(song.durationMs),
            positionMs = state.playback.positionMs,
            loopStartMs = state.playback.loopStartMs,
            loopEndMs = state.playback.loopEndMs,
            loopEnabled = state.playback.loopEnabled,
            chords = song.chords,
            isPro = isPro,
            onSeekMs = { ms -> viewModel.dispatch(LoopCommand.SeekMs(ms)) },
            onLoopRangeChange = { a, b -> viewModel.dispatch(LoopCommand.SetBounds(a, b)) },
            onChordClick = { chord -> viewModel.dispatch(LoopCommand.SeekMs(chord.startMs)) },
        )
        Spacer(modifier = Modifier.height(12.dp))
        LooperTransportButtons(
            isPlaying = state.playback.isPlaying,
            loopEnabled = state.playback.loopEnabled,
            onDispatch = viewModel::dispatch,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val compactPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            OutlinedButton(
                onClick = { viewModel.dispatch(LoopCommand.SetAAtPlayhead) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                contentPadding = compactPadding,
            ) {
                Text(
                    stringResource(R.string.looper_set_a),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(
                onClick = { viewModel.dispatch(LoopCommand.SetBAtPlayhead) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                contentPadding = compactPadding,
            ) {
                Text(
                    stringResource(R.string.looper_set_b),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(
                onClick = { viewModel.dispatch(LoopCommand.ResetFullTrack) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                contentPadding = compactPadding,
            ) {
                Text(
                    stringResource(R.string.looper_full_track),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LooperTransportButtons(isPlaying: Boolean, loopEnabled: Boolean, onDispatch: (LoopCommand) -> Unit) {
    val compactPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { onDispatch(LoopCommand.JumpToA) },
            modifier = Modifier.weight(1f).heightIn(min = 50.dp),
            contentPadding = compactPadding,
        ) {
            Icon(Icons.Outlined.Replay, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                stringResource(R.string.looper_jump_a),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Button(
            onClick = { onDispatch(LoopCommand.TogglePlay) },
            modifier = Modifier.weight(1.25f).heightIn(min = 50.dp),
            contentPadding = compactPadding,
            colors =
            ButtonDefaults.buttonColors(
                containerColor =
                if (isPlaying) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            ),
        ) {
            Icon(if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                if (isPlaying) {
                    stringResource(R.string.looper_pause)
                } else {
                    stringResource(R.string.looper_play_loop)
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FilterChip(
            selected = loopEnabled,
            onClick = { onDispatch(LoopCommand.ToggleLoopMode) },
            leadingIcon = { Icon(Icons.Outlined.Loop, contentDescription = null) },
            label = {
                Text(
                    if (loopEnabled) {
                        stringResource(R.string.looper_mode_loop)
                    } else {
                        stringResource(R.string.looper_mode_once)
                    },
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            modifier = Modifier.heightIn(min = 50.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeStretchAndTransposeCard(
    speedPercent: Int,
    transposeSemitones: Int,
    onSetSpeed: (Int) -> Unit,
    onSetTranspose: (Int) -> Unit,
) {
    val speedDownCd = stringResource(R.string.looper_speed_down_cd)
    val speedUpCd = stringResource(R.string.looper_speed_up_cd)
    BenchSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.looper_wsola_tempo), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(R.string.looper_speed_readout_format, speedPercent / 100f, speedPercent),
                style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OutlinedButton(
                onClick = { onSetSpeed(speedPercent - 5) },
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = speedDownCd },
            ) { Text("-5%", style = TabularMetricStyle) }
            listOf(50, 75, 100, 125).forEach { pct ->
                FilterChip(
                    selected = speedPercent == pct,
                    onClick = { onSetSpeed(pct) },
                    label = { Text("$pct%", style = TabularMetricStyle) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            OutlinedButton(
                onClick = { onSetSpeed(speedPercent + 5) },
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = speedUpCd },
            ) { Text("+5%", style = TabularMetricStyle) }
        }
        Spacer(modifier = Modifier.height(12.dp))
        PitchTransposeRow(transposeSemitones = transposeSemitones, onSetTranspose = onSetTranspose)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PitchTransposeRow(transposeSemitones: Int, onSetTranspose: (Int) -> Unit) {
    val transposeDownCd = stringResource(R.string.looper_transpose_down_cd)
    val transposeUpCd = stringResource(R.string.looper_transpose_up_cd)
    val transposeResetCd = stringResource(R.string.looper_transpose_reset_cd)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.looper_pitch_transpose),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.align(Alignment.CenterVertically),
        )
        OutlinedButton(
            onClick = { onSetTranspose(transposeSemitones - 1) },
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = transposeDownCd },
        ) { Text(stringResource(R.string.looper_transpose_value_format, -1), style = TabularMetricStyle) }
        Text(
            text =
            if (transposeSemitones > 0) {
                stringResource(R.string.looper_transpose_pos_format, transposeSemitones)
            } else {
                stringResource(R.string.looper_transpose_value_format, transposeSemitones)
            },
            style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.align(Alignment.CenterVertically),
        )
        OutlinedButton(
            onClick = { onSetTranspose(transposeSemitones + 1) },
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = transposeUpCd },
        ) { Text(stringResource(R.string.looper_transpose_pos_format, 1), style = TabularMetricStyle) }
        if (transposeSemitones != 0) {
            OutlinedButton(
                onClick = { onSetTranspose(0) },
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = transposeResetCd },
            ) { Text("0") }
        }
    }
}

@Composable
private fun ProChordLabCard(
    state: LooperUiState,
    song: SongPracticePreset,
    isPro: Boolean,
    viewModel: LooperViewModel,
) {
    BenchSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.looper_chord_lab_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(8.dp))
                ProBadge()
            }
            if (isPro) {
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = viewModel::analyzeChordsAndBpm,
                    enabled = !state.isAnalyzingChords,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.AutoGraph, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        if (state.isAnalyzingChords) {
                            stringResource(R.string.looper_analyzing)
                        } else {
                            stringResource(R.string.looper_analyze)
                        },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (!isPro) {
            ProPreviewUnlockBar(
                featureTitle = stringResource(R.string.looper_chord_unlock_title),
                description = stringResource(R.string.looper_chord_unlock_desc),
                onUnlockPreview = { viewModel.handleUtilityAction(unlockPro = true) },
            )
        } else {
            ProChordLabContent(state = state, song = song, viewModel = viewModel)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProChordLabContent(state: LooperUiState, song: SongPracticePreset, viewModel: LooperViewModel) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TabularMetricChip(stringResource(R.string.looper_chip_bpm), "${song.bpm}")
        TabularMetricChip(stringResource(R.string.looper_chip_key), song.keySignature)
        TabularMetricChip(
            stringResource(R.string.looper_chip_capo),
            state.capoRecommendation?.let {
                if (it.capoFret == 0) {
                    stringResource(R.string.looper_capo_open)
                } else {
                    stringResource(R.string.looper_capo_fret_format, it.capoFret)
                }
            } ?: stringResource(R.string.looper_capo_open),
        )
    }
    state.capoRecommendation?.let { capo ->
        Spacer(modifier = Modifier.height(6.dp))
        val capoSummary =
            when {
                capo.simplifiedProgression.isEmpty() -> stringResource(R.string.looper_capo_none)
                capo.capoFret == 0 ->
                    stringResource(R.string.looper_capo_open_format, capo.simplifiedProgression.joinToString(" · "))
                else ->
                    stringResource(
                        R.string.looper_capo_fret_summary_format,
                        capo.capoFret,
                        capo.simplifiedProgression.joinToString(" · "),
                    )
            }
        Text(
            text = stringResource(R.string.looper_smart_capo_format, capoSummary),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    state.activeChord?.let { currentChord ->
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = PianoKeyboardTitle(currentChord),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            VoicingInstrument.entries.forEach { inst ->
                FilterChip(
                    selected = state.selectedVoicingInstrument == inst,
                    onClick = { viewModel.configureSpeedRamp(state.speedRamp.enabled, instrument = inst) },
                    label = { Text(stringResource(inst.labelRes), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        ChordDiagramCanvas(chord = currentChord, instrument = state.selectedVoicingInstrument)
    }
}

@Composable
private fun ProFocusAndRampCard(state: LooperUiState, isPro: Boolean, viewModel: LooperViewModel) {
    BenchSectionCard {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.looper_focus_ramp_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(modifier = Modifier.width(8.dp))
            ProBadge()
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (!isPro) {
            ProPreviewUnlockBar(
                featureTitle = stringResource(R.string.looper_focus_unlock_title),
                description = stringResource(R.string.looper_focus_unlock_desc),
                onUnlockPreview = { viewModel.handleUtilityAction(unlockPro = true) },
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FocusMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.playback.focusMode == mode,
                        onClick = { viewModel.selectFocusMode(mode) },
                        label = { Text(stringResource(mode.labelRes), style = MaterialTheme.typography.bodySmall) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            if (state.playback.isProcessingFocus) {
                Text(
                    text = stringResource(R.string.looper_separating_stems),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(
                        value = state.speedRamp.enabled,
                        role = Role.Switch,
                        onValueChange = { enabled -> viewModel.configureSpeedRamp(enabled) },
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.looper_speed_ramp_title), style = MaterialTheme.typography.titleSmall)
                    val rampText =
                        stringResource(
                            R.string.looper_speed_ramp_format,
                            state.speedRamp.startPercent,
                            state.speedRamp.targetPercent,
                            state.speedRamp.stepPercent,
                            state.speedRamp.loopsPerStep,
                            state.completedLoopsInStep,
                            state.speedRamp.loopsPerStep,
                        )
                    Text(
                        text = rampText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = state.speedRamp.enabled,
                    onCheckedChange = null,
                )
            }
        }
    }
}

@Composable
private fun ProExportAndNotesCard(
    state: LooperUiState,
    song: SongPracticePreset,
    isPro: Boolean,
    viewModel: LooperViewModel,
) {
    var titleDraft by rememberSaveable(song.id, song.title) {
        mutableStateOf(song.title.take(MAX_PRESET_TITLE_CHARS))
    }
    var notesDraft by rememberSaveable(song.id, song.notes) {
        mutableStateOf(song.notes.take(MAX_PRESET_NOTES_CHARS))
    }

    BenchSectionCard {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.looper_export_notes_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(modifier = Modifier.width(8.dp))
            ProBadge()
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (isPro) {
            ExportButtonsRow(isExporting = state.isExporting, onExport = viewModel::exportPracticeAsset)
        } else {
            ProPreviewUnlockBar(
                featureTitle = stringResource(R.string.looper_export_unlock_title),
                description = stringResource(R.string.looper_export_unlock_desc),
                onUnlockPreview = { viewModel.handleUtilityAction(unlockPro = true) },
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = titleDraft,
            onValueChange = { titleDraft = it.take(MAX_PRESET_TITLE_CHARS) },
            label = { Text(stringResource(R.string.looper_preset_title_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = notesDraft,
            onValueChange = { notesDraft = it.take(MAX_PRESET_NOTES_CHARS) },
            label = { Text(stringResource(R.string.looper_notes_label)) },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = { viewModel.updatePresetOrDelete(title = titleDraft, notes = notesDraft) },
            enabled = titleDraft.trim().isNotEmpty(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(Icons.Outlined.Save, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.looper_save_preset))
        }
    }
}

@Composable
private fun ExportButtonsRow(isExporting: Boolean, onExport: (PracticeExportFormat) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { onExport(PracticeExportFormat.CHORD_PRO) },
            enabled = !isExporting,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Icon(Icons.Outlined.Share, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.looper_export_cho), style = MaterialTheme.typography.labelLarge)
        }
        OutlinedButton(
            onClick = { onExport(PracticeExportFormat.PDF_SHEET) },
            enabled = !isExporting,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.looper_export_pdf), style = MaterialTheme.typography.labelLarge)
        }
        OutlinedButton(
            onClick = { onExport(PracticeExportFormat.WAV_LOOP) },
            enabled = !isExporting,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Icon(Icons.Outlined.AudioFile, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.looper_export_wav), style = MaterialTheme.typography.labelLarge)
        }
    }
}

private const val MAX_PRESET_TITLE_CHARS = 120
private const val MAX_PRESET_NOTES_CHARS = 2_000
