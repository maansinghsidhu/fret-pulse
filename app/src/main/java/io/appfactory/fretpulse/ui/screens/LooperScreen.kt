package io.appfactory.fretpulse.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import java.util.Locale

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
                text = msg,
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
            Text("Preparing offline acoustic practice tracks...", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun EmptyLooperCard(onImportAudio: () -> Unit) {
    BenchSectionCard {
        Text("No audio track loaded", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "Import any local WAV, MP3, M4A, FLAC, or OGG file for unlimited offline A-B looping.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(onClick = onImportAudio, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.AudioFile, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Import Audio")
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
                text = "A-B Practice Looper",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Unlimited full-track offline slow-downer & chord lab",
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
            Text("Import")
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
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete ${song.title}")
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
            OutlinedButton(
                onClick = { viewModel.dispatch(LoopCommand.SetAAtPlayhead) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text("Set A") }
            OutlinedButton(
                onClick = { viewModel.dispatch(LoopCommand.SetBAtPlayhead) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text("Set B") }
            OutlinedButton(
                onClick = { viewModel.dispatch(LoopCommand.ResetFullTrack) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text("Full Track") }
        }
    }
}

@Composable
private fun LooperTransportButtons(isPlaying: Boolean, loopEnabled: Boolean, onDispatch: (LoopCommand) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { onDispatch(LoopCommand.JumpToA) },
            modifier = Modifier.weight(1f).heightIn(min = 50.dp),
        ) {
            Icon(Icons.Outlined.Replay, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Jump A")
        }
        Button(
            onClick = { onDispatch(LoopCommand.TogglePlay) },
            modifier = Modifier.weight(1.3f).heightIn(min = 50.dp),
            colors =
            ButtonDefaults.buttonColors(
                containerColor =
                if (isPlaying) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            ),
        ) {
            Icon(if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isPlaying) "Pause" else "Play Loop")
        }
        FilterChip(
            selected = loopEnabled,
            onClick = { onDispatch(LoopCommand.ToggleLoopMode) },
            leadingIcon = { Icon(Icons.Outlined.Loop, contentDescription = null) },
            label = { Text(if (loopEnabled) "Loop" else "Once") },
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
    BenchSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("WSOLA Tempo", style = MaterialTheme.typography.titleMedium)
            Text(
                text = String.format(Locale.US, "%.2fx (%d%%)", speedPercent / 100f, speedPercent),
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
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Slow down 5 percent" },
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
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Speed up 5 percent" },
            ) { Text("+5%", style = TabularMetricStyle) }
        }
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                "Pitch Transpose",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
            OutlinedButton(
                onClick = { onSetTranspose(transposeSemitones - 1) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Transpose down 1 semitone" },
            ) { Text("-1 st", style = TabularMetricStyle) }
            Text(
                text = if (transposeSemitones > 0) "+$transposeSemitones st" else "$transposeSemitones st",
                style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.align(Alignment.CenterVertically),
            )
            OutlinedButton(
                onClick = { onSetTranspose(transposeSemitones + 1) },
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Transpose up 1 semitone" },
            ) { Text("+1 st", style = TabularMetricStyle) }
            if (transposeSemitones != 0) {
                OutlinedButton(
                    onClick = { onSetTranspose(0) },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Reset transpose" },
                ) { Text("0") }
            }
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
                Text("DSP Chord, Key & BPM Lab", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.width(8.dp))
                ProBadge()
            }
            if (isPro) {
                OutlinedButton(
                    onClick = viewModel::analyzeChordsAndBpm,
                    enabled = !state.isAnalyzingChords,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.AutoGraph, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (state.isAnalyzingChords) "Analyzing..." else "Analyze")
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (!isPro) {
            ProPreviewUnlockBar(
                featureTitle = "Chromagram Chord & Capo Extractor",
                description = "Auto-detect chords, key, BPM, smart capo shapes, and live voicings offline.",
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
        TabularMetricChip("BPM", "${song.bpm}")
        TabularMetricChip("KEY", song.keySignature)
        TabularMetricChip(
            "CAPO",
            state.capoRecommendation?.let { if (it.capoFret == 0) "Open" else "Fret ${it.capoFret}" } ?: "Open",
        )
    }
    state.capoRecommendation?.let { capo ->
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Smart Capo: ${capo.summary}",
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
                    label = { Text(inst.label, style = MaterialTheme.typography.labelSmall) },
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("HPSS Focus Isolator & Speed-Ramp", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.width(8.dp))
            ProBadge()
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (!isPro) {
            ProPreviewUnlockBar(
                featureTitle = "Focus Isolator & Speed-Ramp Trainer",
                description = "Solo/mute vocals, drums, or bass via on-device HPSS & step speed automatically.",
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
                        label = { Text(mode.label, style = MaterialTheme.typography.bodySmall) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            if (state.playback.isProcessingFocus) {
                Text(
                    text = "Separating harmonic/percussive stems offline...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Progressive Speed-Ramp Trainer", style = MaterialTheme.typography.titleSmall)
                    val rampText =
                        "${state.speedRamp.startPercent}% → ${state.speedRamp.targetPercent}% " +
                            "(+${state.speedRamp.stepPercent}% every ${state.speedRamp.loopsPerStep} loops) · " +
                            "Loop ${state.completedLoopsInStep}/${state.speedRamp.loopsPerStep}"
                    Text(
                        text = rampText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.speedRamp.enabled,
                    onCheckedChange = { enabled -> viewModel.configureSpeedRamp(enabled) },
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
    var titleDraft by rememberSaveable(song.id) { mutableStateOf(song.title) }
    var notesDraft by rememberSaveable(song.id) { mutableStateOf(song.notes) }

    BenchSectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Export Sheet & Practice Notes", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.width(8.dp))
            ProBadge()
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (isPro) {
            ExportButtonsRow(isExporting = state.isExporting, onExport = viewModel::exportPracticeAsset)
        } else {
            ProPreviewUnlockBar(
                featureTitle = "ChordPro, PDF Sheet & Loop Clip Export",
                description = "Export printable practice charts and slowed/transposed A-B WAV stems.",
                onUnlockPreview = { viewModel.handleUtilityAction(unlockPro = true) },
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = titleDraft,
            onValueChange = { titleDraft = it },
            label = { Text("Preset Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = notesDraft,
            onValueChange = { notesDraft = it },
            label = { Text("Practice Notes / Fingering Reminders") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = { viewModel.updatePresetOrDelete(title = titleDraft, notes = notesDraft) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(Icons.Outlined.Save, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save Song Practice Preset")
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
            Text(".cho", style = MaterialTheme.typography.labelLarge)
        }
        OutlinedButton(
            onClick = { onExport(PracticeExportFormat.PDF_SHEET) },
            enabled = !isExporting,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text("PDF", style = MaterialTheme.typography.labelLarge)
        }
        OutlinedButton(
            onClick = { onExport(PracticeExportFormat.WAV_LOOP) },
            enabled = !isExporting,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Icon(Icons.Outlined.AudioFile, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text("WAV Loop", style = MaterialTheme.typography.labelLarge)
        }
    }
}
