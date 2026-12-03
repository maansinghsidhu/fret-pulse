package io.appfactory.fretpulse.domain.model

import androidx.annotation.StringRes
import io.appfactory.fretpulse.R
import kotlinx.serialization.Serializable

enum class FocusMode(val label: String, val description: String, val isPro: Boolean = true) {
    FULL_MIX("Full Mix", "Unprocessed stereo master", isPro = false),
    CENTER_SOLO("Center Solo", "Isolate center-panned lead/vocals", isPro = true),
    BACKING_TRACK("Backing (-Lead)", "Attenuate center lead & preserve bass", isPro = true),
    HARMONIC_SOLO("Harmonic (HPSS)", "Sustain chords & melody, drop drums", isPro = true),
    PERCUSSIVE_SOLO("Percussive (HPSS)", "Isolate drums & pick transients", isPro = true),
    BASS_FOCUS("Bass (<260 Hz)", "Low-pass isolate bass & kick groove", isPro = true),
    ;

    @get:StringRes
    val labelRes: Int
        get() =
            when (this) {
                FULL_MIX -> R.string.focus_full_mix_label
                CENTER_SOLO -> R.string.focus_center_solo_label
                BACKING_TRACK -> R.string.focus_backing_track_label
                HARMONIC_SOLO -> R.string.focus_harmonic_solo_label
                PERCUSSIVE_SOLO -> R.string.focus_percussive_solo_label
                BASS_FOCUS -> R.string.focus_bass_focus_label
            }

    companion object {
        fun fromName(raw: String): FocusMode = entries.firstOrNull { it.name == raw } ?: FULL_MIX
    }
}

@Serializable
data class ChordEvent(
    val startMs: Long,
    val endMs: Long,
    val symbol: String,
    val rootPitchClass: Int,
    val quality: ChordQuality,
    val confidence: Float,
)

@Serializable
enum class ChordQuality(val suffix: String, val displayName: String) {
    MAJOR("", "Major"),
    MINOR("m", "Minor"),
    DOMINANT_SEVEN("7", "Dominant 7th"),
    MINOR_SEVEN("m7", "Minor 7th"),
    MAJOR_SEVEN("maj7", "Major 7th"),
    SUS4("sus4", "Suspended 4th"),
    DIMINISHED("dim", "Diminished"),
    ;

    @get:StringRes
    val displayNameRes: Int
        get() =
            when (this) {
                MAJOR -> R.string.chord_quality_major
                MINOR -> R.string.chord_quality_minor
                DOMINANT_SEVEN -> R.string.chord_quality_dom7
                MINOR_SEVEN -> R.string.chord_quality_min7
                MAJOR_SEVEN -> R.string.chord_quality_maj7
                SUS4 -> R.string.chord_quality_sus4
                DIMINISHED -> R.string.chord_quality_dim
            }
}

@Serializable
data class CapoRecommendation(
    val capoFret: Int,
    val simplifiedProgression: List<String>,
    val playabilityScore: Float,
    val summary: String,
)

data class SpeedRampConfig(
    val enabled: Boolean = false,
    val startPercent: Int = 65,
    val targetPercent: Int = 100,
    val stepPercent: Int = 5,
    val loopsPerStep: Int = 2,
) {
    fun nextSpeedPercent(currentPercent: Int, completedLoopsInStep: Int): Pair<Int, Int> {
        if (!enabled) return currentPercent to completedLoopsInStep
        val nextLoops = completedLoopsInStep + 1
        return if (nextLoops >= loopsPerStep.coerceAtLeast(1)) {
            val stepped = (currentPercent + stepPercent.coerceAtLeast(1)).coerceAtMost(targetPercent)
            stepped to 0
        } else {
            currentPercent to nextLoops
        }
    }
}

data class SongPracticePreset(
    val id: String,
    val title: String,
    val artist: String,
    val audioFilePath: String,
    val durationMs: Long,
    val bpm: Int,
    val timeSignature: TimeSignature,
    val keySignature: String,
    val capoFret: Int,
    val tuningId: String,
    val loopStartMs: Long,
    val loopEndMs: Long,
    val loopBars: Int,
    val speedPercent: Int,
    val transposeSemitones: Int,
    val focusMode: FocusMode,
    val waveformPeaks: List<Float>,
    val chords: List<ChordEvent>,
    val notes: String,
    val isDemoSeed: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

data class PracticeStats(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val totalPracticeMinutes: Int = 0,
    val totalSessions: Int = 0,
    val lastPracticeDate: String = "",
    val lastTunedNote: String = "E2",
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    ;

    @get:StringRes
    val labelRes: Int
        get() =
            when (this) {
                SYSTEM -> R.string.theme_system
                LIGHT -> R.string.theme_light
                DARK -> R.string.theme_dark
            }

    companion object {
        fun fromName(raw: String?): ThemeMode = entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = false,
    val referenceA4Hz: Float = 440f,
    val selectedTuningId: String = "guitar_standard",
    val strobeRingEnabled: Boolean = true,
    val metronomeBpm: Int = 100,
    val metronomeTimeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
    val metronomeSubdivision: Subdivision = Subdivision.QUARTER,
    val metronomeHapticsEnabled: Boolean = true,
    val metronomeSoundEnabled: Boolean = true,
    val cloudSyncEnabled: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
)
