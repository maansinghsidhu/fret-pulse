package io.appfactory.fretpulse.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.appfactory.fretpulse.AppContainer
import io.appfactory.fretpulse.R
import io.appfactory.fretpulse.data.repository.CustomTuningValidationException
import io.appfactory.fretpulse.data.repository.CustomTuningValidationReason
import io.appfactory.fretpulse.domain.dsp.PitchDetector
import io.appfactory.fretpulse.domain.dsp.PitchReading
import io.appfactory.fretpulse.domain.model.BuiltInTunings
import io.appfactory.fretpulse.domain.model.InstrumentKind
import io.appfactory.fretpulse.domain.model.StringTarget
import io.appfactory.fretpulse.domain.model.TuningPreset
import io.appfactory.fretpulse.platform.audio.TunerMicError
import io.appfactory.fretpulse.platform.widget.FretPulseWidgetUpdater
import io.appfactory.fretpulse.ui.UiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

data class TunerUiState(
    val tunings: List<TuningPreset> = BuiltInTunings.allBuiltIn,
    val selectedTuning: TuningPreset = BuiltInTunings.allBuiltIn.first(),
    val referenceA4Hz: Float = 440f,
    val strobeEnabled: Boolean = true,
    val isListeningMic: Boolean = false,
    val hasMicPermission: Boolean = false,
    val activeReading: PitchReading? = null,
    val selectedTargetString: StringTarget? = null,
    val lastLockedNote: String = "E2",
    val statusMessage: UiText? = null,
)

class TunerViewModel(
    private val container: AppContainer,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val ephemeralState =
        MutableStateFlow(
            EphemeralTunerState(
                lastLockedNote = savedStateHandle[KEY_LAST_LOCKED_NOTE] ?: "E2",
            ),
        )
    private val benchPitchDetector = PitchDetector(sampleRate = 44_100)
    private var lastSavedLockAtMs = 0L

    val uiState: StateFlow<TunerUiState> =
        combine(
            container.practiceRepository.allTunings,
            container.preferencesRepository.settings,
            ephemeralState,
        ) { tunings, settings, eph ->
            val selected =
                tunings.firstOrNull { it.id == settings.selectedTuningId }
                    ?: tunings.firstOrNull()
                    ?: BuiltInTunings.chromatic
            TunerUiState(
                tunings = tunings,
                selectedTuning = selected,
                referenceA4Hz = settings.referenceA4Hz,
                strobeEnabled = settings.strobeRingEnabled,
                isListeningMic = eph.isListeningMic,
                hasMicPermission = eph.hasMicPermission,
                activeReading = eph.activeReading,
                selectedTargetString = eph.selectedTargetString ?: selected.strings.firstOrNull(),
                lastLockedNote = eph.lastLockedNote,
                statusMessage = eph.statusMessage,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TunerUiState())

    fun onMicPermissionStatus(granted: Boolean, autoStart: Boolean = false, fromUserPrompt: Boolean = false) {
        val deniedNotice =
            if (!granted && fromUserPrompt) {
                UiText.Resource(R.string.tuner_status_mic_denied)
            } else {
                null
            }
        ephemeralState.update { it.copy(hasMicPermission = granted, statusMessage = deniedNotice ?: it.statusMessage) }
        if (granted && autoStart && !uiState.value.isListeningMic) {
            toggleMicListening()
        }
    }

    fun toggleMicListening() {
        if (uiState.value.isListeningMic) {
            container.tunerSource.stop()
            ephemeralState.update { it.copy(isListeningMic = false) }
        } else {
            ephemeralState.update { it.copy(isListeningMic = true, statusMessage = null) }
            container.tunerSource.startListening(
                scope = viewModelScope,
                referenceA4HzProvider = { uiState.value.referenceA4Hz },
                activeTuningProvider = { uiState.value.selectedTuning },
                onReading = { reading -> handleDetectedReading(reading) },
                onError = { err ->
                    val status =
                        when (err) {
                            TunerMicError.Unavailable -> UiText.Resource(R.string.tuner_status_mic_unavailable)
                            is TunerMicError.StreamInterrupted ->
                                UiText.Resource(R.string.tuner_status_mic_interrupted_format, err.code)
                        }
                    ephemeralState.update { it.copy(isListeningMic = false, statusMessage = status) }
                },
            )
        }
    }

    fun updateTunerConfig(
        tuningId: String? = null,
        referenceA4DeltaHz: Float? = null,
        strobeEnabled: Boolean? = null,
    ) {
        viewModelScope.launch {
            val nextA4 = referenceA4DeltaHz?.let { (uiState.value.referenceA4Hz + it).coerceIn(415f, 466f) }
            container.preferencesRepository.updateTuner(
                referenceA4Hz = nextA4,
                selectedTuningId = tuningId,
                strobeRingEnabled = strobeEnabled,
            )
            if (tuningId != null) {
                val chosen = uiState.value.tunings.firstOrNull { it.id == tuningId }
                ephemeralState.update { it.copy(selectedTargetString = chosen?.strings?.firstOrNull()) }
            }
        }
    }

    fun pluckOrTestTarget(target: StringTarget, playAudio: Boolean = true, detuneCents: Float = 0f) {
        val snapshot = uiState.value
        val refA4 = snapshot.referenceA4Hz
        val activeTuning = snapshot.selectedTuning
        val baseFreq = target.frequencyHz(refA4)
        val freq = (baseFreq * 2.0.pow(detuneCents / 1200.0)).toFloat()
        ephemeralState.update { it.copy(selectedTargetString = target) }
        if (playAudio) {
            container.referenceTonePlayer.playTone(viewModelScope, freq)
        }
        if (!snapshot.isListeningMic || detuneCents != 0f) {
            viewModelScope.launch {
                val reading =
                    withContext(Dispatchers.Default) {
                        val sampleRate = 44_100
                        val buf =
                            FloatArray(4096) { i ->
                                val t = i.toFloat() / sampleRate
                                (0.65 * sin(2.0 * PI * freq * t) + 0.25 * sin(4.0 * PI * freq * t)).toFloat()
                            }
                        benchPitchDetector.detect(
                            samples = buf,
                            referenceA4Hz = refA4,
                            activeTuning = activeTuning,
                        )
                    }
                handleDetectedReading(reading)
            }
        }
    }

    fun createCustomTuning(
        name: String,
        instrument: InstrumentKind,
        notesCsv: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val res =
                container.practiceRepository.saveCustomTuning(
                    name = name,
                    instrument = instrument,
                    notesCsv = notesCsv,
                    referenceA4Hz = uiState.value.referenceA4Hz,
                )
            res.onSuccess { created ->
                container.preferencesRepository.updateTuner(selectedTuningId = created.id)
                ephemeralState.update {
                    it.copy(
                        selectedTargetString = created.strings.firstOrNull(),
                        statusMessage = UiText.Resource(R.string.tuner_status_saved_format, created.name),
                    )
                }
                onComplete(true)
            }.onFailure { err ->
                val msg =
                    when ((err as? CustomTuningValidationException)?.reason) {
                        CustomTuningValidationReason.EMPTY_NAME -> UiText.Resource(R.string.tuner_status_empty_name)
                        CustomTuningValidationReason.INVALID_NOTES ->
                            UiText.Resource(R.string.tuner_status_invalid_notes)
                        null ->
                            err.message?.let { UiText.Dynamic(it) }
                                ?: UiText.Resource(R.string.tuner_status_invalid_notes)
                    }
                ephemeralState.update { it.copy(statusMessage = msg) }
                onComplete(false)
            }
        }
    }

    fun deleteCustomTuning(tuningId: String) {
        viewModelScope.launch {
            container.practiceRepository.deleteCustomTuning(tuningId)
            if (uiState.value.selectedTuning.id == tuningId) {
                container.preferencesRepository.updateTuner(selectedTuningId = "guitar_standard")
            }
        }
    }

    private fun handleDetectedReading(reading: PitchReading?) {
        ephemeralState.update { current ->
            val lockedLabel = if (reading?.isInTune == true) reading.noteLabel else current.lastLockedNote
            savedStateHandle[KEY_LAST_LOCKED_NOTE] = lockedLabel
            current.copy(
                activeReading = reading,
                selectedTargetString = reading?.matchedString ?: current.selectedTargetString,
                lastLockedNote = lockedLabel,
            )
        }
        if (reading?.isInTune == true) {
            val now = System.currentTimeMillis()
            if (now - lastSavedLockAtMs > 2_000L) {
                lastSavedLockAtMs = now
                viewModelScope.launch {
                    container.practiceRepository.updateLastTunedNote(reading.noteLabel)
                    FretPulseWidgetUpdater.refreshAll(container.appContext)
                }
            }
        }
    }

    override fun onCleared() {
        container.tunerSource.stop()
        container.referenceTonePlayer.stop()
        super.onCleared()
    }

    private data class EphemeralTunerState(
        val isListeningMic: Boolean = false,
        val hasMicPermission: Boolean = false,
        val activeReading: PitchReading? = null,
        val selectedTargetString: StringTarget? = null,
        val lastLockedNote: String = "E2",
        val statusMessage: UiText? = null,
    )

    companion object {
        private const val KEY_LAST_LOCKED_NOTE = "tuner_last_locked_note"

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TunerViewModel(container, createSavedStateHandle())
            }
        }
    }
}
