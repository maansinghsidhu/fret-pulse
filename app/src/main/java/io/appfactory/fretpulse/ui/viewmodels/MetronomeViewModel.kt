package io.appfactory.fretpulse.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.appfactory.fretpulse.AppContainer
import io.appfactory.fretpulse.domain.metronome.TapTempoTracker
import io.appfactory.fretpulse.domain.model.BeatAccent
import io.appfactory.fretpulse.domain.model.Subdivision
import io.appfactory.fretpulse.domain.model.TimeSignature
import io.appfactory.fretpulse.platform.audio.MetronomeEngineConfig
import io.appfactory.fretpulse.platform.widget.FretPulseWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class MetronomeUiState(
    val isPlaying: Boolean = false,
    val bpm: Int = 100,
    val tempoMarking: String = "Moderato",
    val timeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
    val accents: List<BeatAccent> = TimeSignature.FOUR_FOUR.defaultAccents(),
    val subdivision: Subdivision = Subdivision.QUARTER,
    val currentBeatIndex: Int = -1,
    val currentSubdivisionIndex: Int = 0,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val tapCount: Int = 0,
)

class MetronomeViewModel(
    private val container: AppContainer,
    private val clockMs: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val tapTempoTracker = TapTempoTracker()
    private val liveState = MutableStateFlow(LiveMetronomeState())
    private var sessionStartMs: Long = 0L

    val uiState: StateFlow<MetronomeUiState> =
        combine(
            container.preferencesRepository.settings,
            liveState,
        ) { settings, live ->
            val accents =
                if (
                    live.customAccents != null &&
                    live.customAccents.size == settings.metronomeTimeSignature.beatsPerBar
                ) {
                    live.customAccents
                } else {
                    settings.metronomeTimeSignature.defaultAccents()
                }
            MetronomeUiState(
                isPlaying = live.isPlaying,
                bpm = settings.metronomeBpm,
                tempoMarking = TapTempoTracker.tempoMarking(settings.metronomeBpm),
                timeSignature = settings.metronomeTimeSignature,
                accents = accents,
                subdivision = settings.metronomeSubdivision,
                currentBeatIndex = live.currentBeatIndex,
                currentSubdivisionIndex = live.currentSubdivisionIndex,
                soundEnabled = settings.metronomeSoundEnabled,
                hapticsEnabled = settings.metronomeHapticsEnabled,
                tapCount = live.tapCount,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MetronomeUiState())

    fun togglePlay() {
        if (uiState.value.isPlaying) stopMetronome() else startMetronome()
    }

    fun updateMetronomeConfig(
        bpm: Int? = null,
        timeSignature: TimeSignature? = null,
        subdivision: Subdivision? = null,
        soundEnabled: Boolean? = null,
        hapticsEnabled: Boolean? = null,
    ) {
        val clampedBpm = bpm?.coerceIn(20, 320)
        val freshAccents = timeSignature?.defaultAccents()
        if (freshAccents != null) {
            liveState.update { it.copy(customAccents = freshAccents) }
        }
        viewModelScope.launch {
            container.preferencesRepository.updateMetronome(
                bpm = clampedBpm,
                timeSignature = timeSignature,
                subdivision = subdivision,
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
            )
            val snap = uiState.value
            container.metronomeAudioEngine.updateConfig(
                MetronomeEngineConfig(
                    bpm = clampedBpm ?: snap.bpm,
                    accents = freshAccents ?: snap.accents,
                    subdivision = subdivision ?: snap.subdivision,
                    soundEnabled = soundEnabled ?: snap.soundEnabled,
                    hapticsEnabled = hapticsEnabled ?: snap.hapticsEnabled,
                ),
            )
        }
    }

    fun onTapTempo() {
        val estimated = tapTempoTracker.recordTap(clockMs())
        liveState.update { it.copy(tapCount = tapTempoTracker.tapCount()) }
        if (estimated != null) {
            updateMetronomeConfig(bpm = estimated)
        }
    }

    fun cycleBeatAccent(beatIndex: Int) {
        val cur = uiState.value.accents.toMutableList()
        if (beatIndex !in cur.indices) return
        cur[beatIndex] = cur[beatIndex].next()
        liveState.update { it.copy(customAccents = cur) }
        val snap = uiState.value
        container.metronomeAudioEngine.updateConfig(
            MetronomeEngineConfig(
                bpm = snap.bpm,
                accents = cur,
                subdivision = snap.subdivision,
                soundEnabled = snap.soundEnabled,
                hapticsEnabled = snap.hapticsEnabled,
            ),
        )
    }

    private fun startMetronome() {
        sessionStartMs = clockMs()
        val snap = uiState.value
        liveState.update { it.copy(isPlaying = true, currentBeatIndex = 0, currentSubdivisionIndex = 0) }
        container.metronomeAudioEngine.start(
            scope = viewModelScope,
            initialConfig =
            MetronomeEngineConfig(
                bpm = snap.bpm,
                accents = snap.accents,
                subdivision = snap.subdivision,
                soundEnabled = snap.soundEnabled,
                hapticsEnabled = snap.hapticsEnabled,
            ),
            onTick = { tick ->
                liveState.update {
                    it.copy(
                        currentBeatIndex = tick.beatIndex,
                        currentSubdivisionIndex = tick.subdivisionIndex,
                    )
                }
            },
        )
    }

    private fun stopMetronome() {
        container.metronomeAudioEngine.stop()
        liveState.update { it.copy(isPlaying = false, currentBeatIndex = -1, currentSubdivisionIndex = 0) }
        val elapsedMs = (clockMs() - sessionStartMs).coerceAtLeast(0L)
        if (elapsedMs >= 30_000L) {
            val mins = (elapsedMs / 60_000L).toInt().coerceAtLeast(1)
            viewModelScope.launch {
                container.practiceRepository.recordPracticeSession(mins, LocalDate.now().toString())
                FretPulseWidgetUpdater.refreshAll(container.appContext)
            }
        }
    }

    override fun onCleared() {
        container.metronomeAudioEngine.stop()
        super.onCleared()
    }

    private data class LiveMetronomeState(
        val isPlaying: Boolean = false,
        val currentBeatIndex: Int = -1,
        val currentSubdivisionIndex: Int = 0,
        val customAccents: List<BeatAccent>? = null,
        val tapCount: Int = 0,
    )

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = MetronomeViewModel(container) as T
        }
    }
}
