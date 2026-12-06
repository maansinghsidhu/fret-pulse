package io.appfactory.fretpulse.ui.viewmodels

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.appfactory.fretpulse.AppContainer
import io.appfactory.fretpulse.R
import io.appfactory.fretpulse.domain.dsp.ChordKeyBpmAnalyzer
import io.appfactory.fretpulse.domain.model.CapoRecommendation
import io.appfactory.fretpulse.domain.model.ChordEvent
import io.appfactory.fretpulse.domain.model.FocusMode
import io.appfactory.fretpulse.domain.model.SongPracticePreset
import io.appfactory.fretpulse.domain.model.SpeedRampConfig
import io.appfactory.fretpulse.domain.model.TimeSignature
import io.appfactory.fretpulse.domain.model.VoicingInstrument
import io.appfactory.fretpulse.platform.AppLocaleManager
import io.appfactory.fretpulse.platform.AppTier
import io.appfactory.fretpulse.platform.audio.LooperPlaybackSnapshot
import io.appfactory.fretpulse.platform.audio.MediaSyncPayload
import io.appfactory.fretpulse.platform.audio.PracticePlaybackService
import io.appfactory.fretpulse.platform.widget.FretPulseWidgetUpdater
import io.appfactory.fretpulse.ui.UiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID

enum class PracticeExportFormat {
    CHORD_PRO,
    PDF_SHEET,
    WAV_LOOP,
}

sealed interface LoopCommand {
    data object TogglePlay : LoopCommand

    data object JumpToA : LoopCommand

    data object SetAAtPlayhead : LoopCommand

    data object SetBAtPlayhead : LoopCommand

    data object ResetFullTrack : LoopCommand

    data object ToggleLoopMode : LoopCommand

    data class SeekMs(val positionMs: Long) : LoopCommand

    data class SetBounds(val startMs: Long, val endMs: Long) : LoopCommand

    data class SetTempoAndPitch(val speedPercent: Int? = null, val transposeSemitones: Int? = null) : LoopCommand
}

data class LooperUiState(
    val songs: List<SongPracticePreset> = emptyList(),
    val activeSong: SongPracticePreset? = null,
    val playback: LooperPlaybackSnapshot = LooperPlaybackSnapshot(),
    val tier: AppTier = AppTier.FREE,
    val speedRamp: SpeedRampConfig = SpeedRampConfig(),
    val completedLoopsInStep: Int = 0,
    val totalLoopsCompleted: Int = 0,
    val selectedVoicingInstrument: VoicingInstrument = VoicingInstrument.GUITAR,
    val capoRecommendation: CapoRecommendation? = null,
    val isLoadingTracks: Boolean = true,
    val isAnalyzingChords: Boolean = false,
    val isImportingAudio: Boolean = false,
    val isExporting: Boolean = false,
    val statusMessage: UiText? = null,
    val pendingShareIntent: Intent? = null,
) {
    val activeChord: ChordEvent?
        get() =
            activeSong?.chords?.firstOrNull { playback.positionMs in it.startMs..it.endMs }
                ?: activeSong?.chords?.firstOrNull()
}

private const val KEY_SELECTED_SONG_ID = "looper_selected_song_id"
private const val KEY_VOICING_INSTRUMENT = "looper_voicing_instrument"

private class LooperCoordinator(
    private val container: AppContainer,
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val savedStateHandle: SavedStateHandle,
    private val stateRef: () -> LooperUiState,
    private val localFlow: MutableStateFlow<LocalLooperState>,
) {
    var playStartedAtMs: Long = 0L

    suspend fun loadSong(song: SongPracticePreset) {
        savedStateHandle[KEY_SELECTED_SONG_ID] = song.id
        localFlow.update { it.copy(selectedSongId = song.id) }
        val loaded = container.audioLooperEngine.loadWavFile(song.audioFilePath)
        if (loaded != null) {
            container.audioLooperEngine.updateParameters(
                loopStartMs = song.loopStartMs,
                loopEndMs = song.loopEndMs,
                loopEnabled = true,
                speedPercent = song.speedPercent,
                transposeSemitones = song.transposeSemitones,
            )
            val safeFocus =
                if (song.focusMode.isPro && stateRef().tier != AppTier.PRO) {
                    FocusMode.FULL_MIX
                } else {
                    song.focusMode
                }
            if (safeFocus != FocusMode.FULL_MIX) {
                container.audioLooperEngine.setFocusMode(scope, safeFocus)
            }
        }
    }

    fun handleLoopWrap() {
        val curSpeed = stateRef().playback.speedPercent
        var steppedSpeed: Int? = null
        localFlow.update { currentState ->
            val cfg = currentState.speedRamp
            val (nextSpeed, nextStepLoops) = cfg.nextSpeedPercent(curSpeed, currentState.completedLoopsInStep)
            if (cfg.enabled && nextSpeed != curSpeed) steppedSpeed = nextSpeed
            currentState.copy(
                completedLoopsInStep = nextStepLoops,
                totalLoopsCompleted = currentState.totalLoopsCompleted + 1,
            )
        }
        steppedSpeed?.let { nextSpeed ->
            container.audioLooperEngine.updateParameters(speedPercent = nextSpeed)
            persistSong { it.copy(speedPercent = nextSpeed) }
        }
    }

    fun persistSong(transform: (SongPracticePreset) -> SongPracticePreset) {
        val active = stateRef().activeSong ?: return
        scope.launch {
            container.practiceRepository.saveSong(transform(active).copy(updatedAtMs = System.currentTimeMillis()))
        }
    }

    fun syncMediaNotification(
        title: String,
        isPlaying: Boolean,
        speedOverride: Int? = null,
        positionOverride: Long? = null,
    ) {
        val snap = stateRef().playback
        PracticePlaybackService.syncNotification(
            container.appContext,
            MediaSyncPayload(
                title = title,
                isPlaying = isPlaying,
                speedPercent = speedOverride ?: snap.speedPercent,
                positionMs = positionOverride ?: snap.positionMs,
                durationMs = snap.durationMs,
            ),
        )
    }

    fun recordSessionIfMeaningful() {
        val elapsedMs = (System.currentTimeMillis() - playStartedAtMs).coerceAtLeast(0L)
        if (elapsedMs >= 30_000L) {
            val mins = (elapsedMs / 60_000L).toInt().coerceAtLeast(1)
            scope.launch {
                container.practiceRepository.recordPracticeSession(mins, LocalDate.now().toString())
                FretPulseWidgetUpdater.refreshAll(container.appContext)
            }
        }
    }

    fun togglePlayback() {
        val active = stateRef().activeSong ?: return
        val snap = stateRef().playback
        if (snap.isPlaying) {
            container.audioLooperEngine.pause()
            syncMediaNotification(active.title, false)
            recordSessionIfMeaningful()
        } else {
            playStartedAtMs = System.currentTimeMillis()
            container.audioLooperEngine.start(scope) { handleLoopWrap() }
            syncMediaNotification(active.title, true)
        }
    }

    fun jumpToAAndSync() {
        val snap = stateRef().playback
        container.audioLooperEngine.seekTo(snap.loopStartMs)
        val active = stateRef().activeSong
        if (active != null && snap.isPlaying) {
            syncMediaNotification(active.title, true, positionOverride = snap.loopStartMs)
        }
    }

    fun applyBounds(startMs: Long, endMs: Long) {
        container.audioLooperEngine.updateParameters(loopStartMs = startMs, loopEndMs = endMs)
        persistSong { it.copy(loopStartMs = startMs, loopEndMs = endMs) }
    }

    fun applyTempoAndPitch(speedPercent: Int?, transposeSemitones: Int?) {
        val spd = speedPercent?.coerceIn(35, 150)
        val tr = transposeSemitones?.coerceIn(-12, 12)
        container.audioLooperEngine.updateParameters(speedPercent = spd, transposeSemitones = tr)
        persistSong {
            it.copy(speedPercent = spd ?: it.speedPercent, transposeSemitones = tr ?: it.transposeSemitones)
        }
        val snap = stateRef().playback
        val active = stateRef().activeSong
        if (snap.isPlaying && active != null && spd != null) {
            syncMediaNotification(active.title, true, spd)
        }
    }
}

internal data class LocalLooperState(
    val selectedSongId: String? = null,
    val speedRamp: SpeedRampConfig = SpeedRampConfig(),
    val completedLoopsInStep: Int = 0,
    val totalLoopsCompleted: Int = 0,
    val selectedVoicingInstrument: VoicingInstrument = VoicingInstrument.GUITAR,
    val isLoadingTracks: Boolean = true,
    val isAnalyzingChords: Boolean = false,
    val isImportingAudio: Boolean = false,
    val isExporting: Boolean = false,
    val statusMessage: UiText? = null,
    val pendingShareIntent: Intent? = null,
)

class LooperViewModel(
    private val container: AppContainer,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val localState =
        MutableStateFlow(
            LocalLooperState(
                selectedSongId = savedStateHandle[KEY_SELECTED_SONG_ID],
                selectedVoicingInstrument =
                savedStateHandle
                    .get<String>(KEY_VOICING_INSTRUMENT)
                    ?.let { name -> VoicingInstrument.entries.firstOrNull { it.name == name } }
                    ?: VoicingInstrument.GUITAR,
            ),
        )
    private val coordinator =
        LooperCoordinator(container, viewModelScope, savedStateHandle, { uiState.value }, localState)

    val uiState: StateFlow<LooperUiState> =
        combine(
            container.practiceRepository.songs,
            container.audioLooperEngine.snapshot,
            container.entitlementRepository.tier,
            localState,
        ) { songs, playback, tier, local ->
            val active = songs.firstOrNull { it.id == local.selectedSongId } ?: songs.firstOrNull()
            val capo =
                if (active != null && active.chords.isNotEmpty()) {
                    ChordKeyBpmAnalyzer.suggestCapo(active.chords)
                } else {
                    null
                }
            LooperUiState(
                songs = songs,
                activeSong = active,
                playback = playback,
                tier = tier,
                speedRamp = local.speedRamp,
                completedLoopsInStep = local.completedLoopsInStep,
                totalLoopsCompleted = local.totalLoopsCompleted,
                selectedVoicingInstrument = local.selectedVoicingInstrument,
                capoRecommendation = capo,
                isLoadingTracks = local.isLoadingTracks,
                isAnalyzingChords = local.isAnalyzingChords,
                isImportingAudio = local.isImportingAudio,
                isExporting = local.isExporting,
                statusMessage = local.statusMessage,
                pendingShareIntent = local.pendingShareIntent,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LooperUiState())

    init {
        container.practiceTransportBridge.onTogglePlayPause = { dispatch(LoopCommand.TogglePlay) }
        container.practiceTransportBridge.onJumpToLoopStart = { dispatch(LoopCommand.JumpToA) }
        container.practiceTransportBridge.onStepSpeedDown = {
            dispatch(LoopCommand.SetTempoAndPitch(speedPercent = uiState.value.playback.speedPercent - 5))
        }
        container.practiceTransportBridge.onStopPlayback = { container.audioLooperEngine.pause() }

        viewModelScope.launch {
            runCatching { container.practiceRepository.ensureSeeded() }
            val initialSongs = container.practiceRepository.songs.first()
            if (initialSongs.isNotEmpty()) {
                val target =
                    localState.value.selectedSongId
                        ?.let { savedId -> initialSongs.firstOrNull { it.id == savedId } }
                        ?: initialSongs.first()
                coordinator.loadSong(target)
            } else {
                container.audioLooperEngine.clear()
            }
            localState.update { it.copy(isLoadingTracks = false) }
        }
    }

    fun selectSong(songId: String) {
        val song = uiState.value.songs.firstOrNull { it.id == songId } ?: return
        viewModelScope.launch {
            container.audioLooperEngine.pause()
            coordinator.loadSong(song)
        }
    }

    fun importAudioUri(uri: Uri) {
        viewModelScope.launch {
            localState.update { it.copy(isImportingAudio = true, statusMessage = null) }
            val id = "song_${UUID.randomUUID()}"
            val targetWavFile =
                withContext(Dispatchers.IO) {
                    val tracksDir = File(container.appContext.filesDir, "tracks").apply { mkdirs() }
                    File(tracksDir, "$id.wav")
                }
            val result = container.audioDecoder.importAudioUri(uri, targetWavFile)
            result.onSuccess { asset ->
                val locCtx = AppLocaleManager.wrapContext(container.appContext)
                val now = System.currentTimeMillis()
                val durMs = asset.durationMs
                val newSong =
                    SongPracticePreset(
                        id = id,
                        title = asset.title,
                        artist = locCtx.getString(R.string.looper_imported_artist),
                        audioFilePath = asset.wavFile.absolutePath,
                        durationMs = durMs,
                        bpm = 100,
                        timeSignature = TimeSignature.FOUR_FOUR,
                        keySignature = "—",
                        capoFret = 0,
                        tuningId = "guitar_standard",
                        loopStartMs = 0L,
                        loopEndMs = durMs,
                        loopBars = 4,
                        speedPercent = 100,
                        transposeSemitones = 0,
                        focusMode = FocusMode.FULL_MIX,
                        waveformPeaks = asset.waveformPeaks,
                        chords = emptyList(),
                        notes = "",
                        isDemoSeed = false,
                        createdAtMs = now,
                        updatedAtMs = now,
                    )
                container.practiceRepository.saveSong(newSong)
                coordinator.loadSong(newSong)
                localState.update {
                    it.copy(
                        isImportingAudio = false,
                        statusMessage = UiText.Resource(R.string.looper_status_loaded_format, newSong.title),
                    )
                }
            }.onFailure { err ->
                val msg =
                    err.message?.let { UiText.Dynamic(it) }
                        ?: UiText.Resource(R.string.looper_status_decode_failed)
                localState.update {
                    it.copy(
                        isImportingAudio = false,
                        statusMessage = msg,
                    )
                }
            }
        }
    }

    fun dispatch(command: LoopCommand) {
        val snap = uiState.value.playback
        when (command) {
            LoopCommand.TogglePlay -> coordinator.togglePlayback()
            LoopCommand.JumpToA -> coordinator.jumpToAAndSync()
            LoopCommand.SetAAtPlayhead -> {
                val safeEnd = (snap.loopEndMs - 300L).coerceAtLeast(0L)
                coordinator.applyBounds(snap.positionMs.coerceAtMost(safeEnd), snap.loopEndMs)
            }
            LoopCommand.SetBAtPlayhead -> {
                val minEnd = (snap.loopStartMs + 300L).coerceAtMost(snap.durationMs)
                coordinator.applyBounds(snap.loopStartMs, snap.positionMs.coerceAtLeast(minEnd))
            }
            LoopCommand.ResetFullTrack -> coordinator.applyBounds(0L, snap.durationMs)
            LoopCommand.ToggleLoopMode ->
                container.audioLooperEngine.updateParameters(loopEnabled = !snap.loopEnabled)
            is LoopCommand.SeekMs -> container.audioLooperEngine.seekTo(command.positionMs)
            is LoopCommand.SetBounds -> coordinator.applyBounds(command.startMs, command.endMs)
            is LoopCommand.SetTempoAndPitch ->
                coordinator.applyTempoAndPitch(command.speedPercent, command.transposeSemitones)
        }
    }

    fun selectFocusMode(mode: FocusMode) {
        if (mode.isPro && uiState.value.tier != AppTier.PRO) {
            localState.update {
                it.copy(statusMessage = UiText.Resource(R.string.looper_status_focus_pro))
            }
        } else {
            container.audioLooperEngine.setFocusMode(viewModelScope, mode)
            coordinator.persistSong { it.copy(focusMode = mode) }
        }
    }

    fun analyzeChordsAndBpm() {
        val active = uiState.value.activeSong
        val audio = container.audioLooperEngine.currentAudioData()
        if (uiState.value.tier != AppTier.PRO) {
            localState.update {
                it.copy(
                    statusMessage = UiText.Resource(R.string.looper_status_chord_pro),
                )
            }
        } else if (active != null && audio != null) {
            val songId = active.id
            viewModelScope.launch {
                localState.update { it.copy(isAnalyzingChords = true, statusMessage = null) }
                try {
                    val outcome =
                        runCatching {
                            val refA4 = container.preferencesRepository.settings.first().referenceA4Hz
                            val analysis =
                                withContext(Dispatchers.Default) {
                                    ChordKeyBpmAnalyzer.analyze(audio.toMono(), audio.sampleRate, refA4)
                                }
                            val latest =
                                container.practiceRepository.getSongById(songId)
                                    ?: uiState.value.songs.firstOrNull { it.id == songId }
                            if (latest != null) {
                                container.practiceRepository.saveSong(
                                    latest.copy(
                                        bpm = analysis.detectedBpm,
                                        keySignature = analysis.detectedKey,
                                        capoFret = analysis.capoRecommendation.capoFret,
                                        chords = analysis.chords,
                                        updatedAtMs = System.currentTimeMillis(),
                                    ),
                                )
                                val locCtx = AppLocaleManager.wrapContext(container.appContext)
                                val capo = analysis.capoRecommendation
                                val capoSummary =
                                    when {
                                        capo.simplifiedProgression.isEmpty() ->
                                            locCtx.getString(R.string.looper_capo_none)
                                        capo.capoFret == 0 ->
                                            locCtx.getString(
                                                R.string.looper_capo_open_format,
                                                capo.simplifiedProgression.joinToString(" · "),
                                            )
                                        else ->
                                            locCtx.getString(
                                                R.string.looper_capo_fret_summary_format,
                                                capo.capoFret,
                                                capo.simplifiedProgression.joinToString(" · "),
                                            )
                                    }
                                localState.update {
                                    it.copy(
                                        statusMessage =
                                        UiText.Resource(
                                            R.string.looper_status_analysis_format,
                                            analysis.detectedBpm,
                                            analysis.detectedKey,
                                            capoSummary,
                                        ),
                                    )
                                }
                            }
                        }
                    val err = outcome.exceptionOrNull()
                    if (err is CancellationException) throw err
                    if (err != null) {
                        val msg =
                            err.message?.takeIf { it.isNotBlank() }?.let { UiText.Dynamic(it) }
                                ?: UiText.Resource(R.string.looper_status_decode_failed)
                        localState.update { it.copy(statusMessage = msg) }
                    }
                } finally {
                    localState.update { it.copy(isAnalyzingChords = false) }
                }
            }
        }
    }

    fun configureSpeedRamp(enabled: Boolean, instrument: VoicingInstrument? = null) {
        if (instrument != null) {
            savedStateHandle[KEY_VOICING_INSTRUMENT] = instrument.name
            localState.update { it.copy(selectedVoicingInstrument = instrument) }
            return
        }
        if (enabled && uiState.value.tier != AppTier.PRO) {
            localState.update {
                it.copy(statusMessage = UiText.Resource(R.string.looper_status_ramp_pro))
            }
        } else {
            val next = localState.value.speedRamp.copy(enabled = enabled)
            localState.update { it.copy(speedRamp = next, completedLoopsInStep = 0) }
            if (enabled) {
                dispatch(LoopCommand.SetTempoAndPitch(speedPercent = next.startPercent))
            }
        }
    }

    fun updatePresetOrDelete(title: String? = null, notes: String? = null, deleteSongId: String? = null) {
        if (deleteSongId != null) {
            viewModelScope.launch {
                if (uiState.value.activeSong?.id == deleteSongId) container.audioLooperEngine.pause()
                container.practiceRepository.deleteSong(deleteSongId)
                val remaining = container.practiceRepository.songs.first()
                if (remaining.isNotEmpty()) {
                    coordinator.loadSong(remaining.first())
                } else {
                    savedStateHandle[KEY_SELECTED_SONG_ID] = null
                    localState.update { it.copy(selectedSongId = null) }
                    container.audioLooperEngine.clear()
                }
            }
        } else if (title != null && notes != null && title.trim().isNotEmpty()) {
            coordinator.persistSong { it.copy(title = title.trim().take(120), notes = notes.take(2000)) }
            localState.update { it.copy(statusMessage = UiText.Resource(R.string.looper_status_saved_preset)) }
        }
    }

    fun exportPracticeAsset(format: PracticeExportFormat) {
        val song = uiState.value.activeSong
        if (uiState.value.tier != AppTier.PRO) {
            localState.update {
                it.copy(statusMessage = UiText.Resource(R.string.looper_status_export_pro))
            }
        } else if (song != null) {
            viewModelScope.launch {
                localState.update { it.copy(isExporting = true) }
                val locCtx = AppLocaleManager.wrapContext(container.appContext)
                val exportResult =
                    when (format) {
                        PracticeExportFormat.CHORD_PRO ->
                            container.practiceExporter.exportChordPro(song).map { it to "text/plain" }
                        PracticeExportFormat.PDF_SHEET ->
                            container.practiceExporter.exportPdfSheet(song).map { it to "application/pdf" }
                        PracticeExportFormat.WAV_LOOP -> {
                            val audio = container.audioLooperEngine.currentAudioData()
                            if (audio == null) {
                                Result.failure(
                                    IllegalStateException(locCtx.getString(R.string.looper_status_audio_not_loaded)),
                                )
                            } else {
                                container.practiceExporter.exportLoopClipWav(song, audio).map { it to "audio/wav" }
                            }
                        }
                    }
                exportResult.onSuccess { (file, mime) ->
                    val shareTitle = locCtx.getString(R.string.looper_status_share_title_format, file.name)
                    val share = container.practiceExporter.shareFileIntent(file, mime, shareTitle)
                    localState.update {
                        it.copy(
                            isExporting = false,
                            pendingShareIntent = share,
                            statusMessage = UiText.Resource(R.string.looper_status_exported_format, file.name),
                        )
                    }
                }.onFailure { err ->
                    localState.update {
                        it.copy(
                            isExporting = false,
                            statusMessage =
                            err.message?.takeIf { m -> m.isNotBlank() }?.let { msg -> UiText.Dynamic(msg) }
                                ?: UiText.Resource(R.string.looper_status_export_failed),
                        )
                    }
                }
            }
        }
    }

    fun handleUtilityAction(unlockPro: Boolean = false, consumeShare: Boolean = false) {
        if (consumeShare) {
            localState.update { it.copy(pendingShareIntent = null) }
        }
        if (unlockPro) {
            viewModelScope.launch {
                container.entitlementRepository.setPreviewTier(AppTier.PRO)
                localState.update { it.copy(statusMessage = UiText.Resource(R.string.looper_status_pro_enabled)) }
            }
        }
    }

    override fun onCleared() {
        container.audioLooperEngine.pause()
        container.practiceTransportBridge.onTogglePlayPause = {}
        container.practiceTransportBridge.onJumpToLoopStart = {}
        container.practiceTransportBridge.onStepSpeedDown = {}
        container.practiceTransportBridge.onStopPlayback = {}
        PracticePlaybackService.stopNotification(container.appContext)
        super.onCleared()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LooperViewModel(container, createSavedStateHandle())
            }
        }
    }
}
