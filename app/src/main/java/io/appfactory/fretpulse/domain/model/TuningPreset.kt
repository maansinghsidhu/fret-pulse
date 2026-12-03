package io.appfactory.fretpulse.domain.model

import androidx.annotation.StringRes
import io.appfactory.fretpulse.R
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

enum class InstrumentKind(val label: String, val firestoreKey: String) {
    GUITAR("Guitar", "guitar"),
    BASS("Bass", "bass"),
    UKULELE("Ukulele", "ukulele"),
    VIOLIN("Violin", "custom"),
    CUSTOM("Custom", "custom"),
    ;

    @get:StringRes
    val labelRes: Int
        get() =
            when (this) {
                GUITAR -> R.string.instrument_guitar
                BASS -> R.string.instrument_bass
                UKULELE -> R.string.instrument_ukulele
                VIOLIN -> R.string.instrument_violin
                CUSTOM -> R.string.instrument_custom
            }
}

data class StringTarget(val stringNumber: Int, val noteName: String, val octave: Int, val midiNote: Int) {
    val label: String get() = "$noteName$octave"

    fun frequencyHz(referenceA4Hz: Float = 440f): Float = (referenceA4Hz * 2.0.pow((midiNote - 69) / 12.0)).toFloat()
}

data class TuningPreset(
    val id: String,
    val name: String,
    val instrument: InstrumentKind,
    val strings: List<StringTarget>,
    val isChromatic: Boolean = false,
    val isCustom: Boolean = false,
) {
    val notesCsv: String
        get() = strings.joinToString(",") { it.label }

    @get:StringRes
    val nameRes: Int?
        get() = if (isCustom) null else BuiltInTunings.labelResForId(id)
}

object NotePitchMath {
    private val NOTE_NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val FLAT_ALIASES =
        mapOf(
            "DB" to "C#",
            "EB" to "D#",
            "GB" to "F#",
            "AB" to "G#",
            "BB" to "A#",
        )

    fun parseNoteToMidi(token: String): Int? {
        val clean = token.trim().uppercase()
        val octave = if (clean.length >= 2) clean.last().digitToIntOrNull() else null
        val semitone =
            if (octave != null) {
                val rawPitch = clean.dropLast(1)
                val normalizedPitch = FLAT_ALIASES[rawPitch] ?: rawPitch
                NOTE_NAMES.indexOf(normalizedPitch)
            } else {
                -1
            }
        return if (octave != null && semitone >= 0) (octave + 1) * 12 + semitone else null
    }

    fun parseStringTarget(stringNumber: Int, token: String): StringTarget? {
        val midi = parseNoteToMidi(token) ?: return null
        val noteIndex = ((midi % 12) + 12) % 12
        val octave = (midi / 12) - 1
        return StringTarget(
            stringNumber = stringNumber,
            noteName = NOTE_NAMES[noteIndex],
            octave = octave,
            midiNote = midi,
        )
    }

    fun parseNotesCsv(csv: String): List<StringTarget> = csv.split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .mapIndexedNotNull { idx, token -> parseStringTarget(idx + 1, token) }

    fun midiToFrequency(midi: Float, referenceA4Hz: Float = 440f): Float =
        (referenceA4Hz * 2.0.pow((midi - 69.0) / 12.0)).toFloat()

    fun frequencyToMidi(frequencyHz: Float, referenceA4Hz: Float = 440f): Float {
        if (frequencyHz <= 0f || referenceA4Hz <= 0f) return 69f
        return (69.0 + 12.0 * (ln((frequencyHz / referenceA4Hz).toDouble()) / ln(2.0))).toFloat()
    }

    fun noteNameForMidi(midi: Int): String = NOTE_NAMES[((midi % 12) + 12) % 12]

    fun octaveForMidi(midi: Int): Int = (midi / 12) - 1

    fun centsBetween(detectedHz: Float, targetHz: Float): Float {
        if (detectedHz <= 0f || targetHz <= 0f) return 0f
        return (1200.0 * (ln((detectedHz / targetHz).toDouble()) / ln(2.0))).toFloat()
    }

    fun nearestChromaticNote(frequencyHz: Float, referenceA4Hz: Float = 440f): Triple<String, Int, Float> {
        val midiFloat = frequencyToMidi(frequencyHz, referenceA4Hz)
        val nearestMidi = midiFloat.roundToInt().coerceIn(12, 115)
        val targetHz = midiToFrequency(nearestMidi.toFloat(), referenceA4Hz)
        val cents = centsBetween(frequencyHz, targetHz)
        return Triple(noteNameForMidi(nearestMidi), octaveForMidi(nearestMidi), cents)
    }
}

object BuiltInTunings {
    private fun preset(id: String, name: String, instrument: InstrumentKind, vararg notes: String): TuningPreset =
        TuningPreset(
            id = id,
            name = name,
            instrument = instrument,
            strings = notes.mapIndexedNotNull { idx, n -> NotePitchMath.parseStringTarget(idx + 1, n) },
        )

    val chromatic =
        TuningPreset(
            id = "chromatic",
            name = "Chromatic",
            instrument = InstrumentKind.CUSTOM,
            strings = emptyList(),
            isChromatic = true,
        )

    val allBuiltIn: List<TuningPreset> =
        listOf(
            preset("guitar_standard", "Guitar Standard", InstrumentKind.GUITAR, "E2", "A2", "D3", "G3", "B3", "E4"),
            preset("guitar_drop_d", "Drop D", InstrumentKind.GUITAR, "D2", "A2", "D3", "G3", "B3", "E4"),
            preset("guitar_dadgad", "DADGAD", InstrumentKind.GUITAR, "D2", "A2", "D3", "G3", "A3", "D4"),
            preset("guitar_open_g", "Open G", InstrumentKind.GUITAR, "D2", "G2", "D3", "G3", "B3", "D4"),
            preset(
                "guitar_half_down",
                "Half-Step Down",
                InstrumentKind.GUITAR,
                "Eb2",
                "Ab2",
                "Db3",
                "Gb3",
                "Bb3",
                "Eb4",
            ),
            preset("bass_4_std", "Bass 4-String", InstrumentKind.BASS, "E1", "A1", "D2", "G2"),
            preset("bass_5_std", "Bass 5-String", InstrumentKind.BASS, "B0", "E1", "A1", "D2", "G2"),
            preset("ukulele_std", "Ukulele Standard", InstrumentKind.UKULELE, "G4", "C4", "E4", "A4"),
            preset("violin_std", "Violin Standard", InstrumentKind.VIOLIN, "G3", "D4", "A4", "E5"),
            chromatic,
        )

    @StringRes
    fun labelResForId(id: String): Int? = when (id) {
        "chromatic" -> R.string.tuning_chromatic
        "guitar_standard" -> R.string.tuning_guitar_standard
        "guitar_drop_d" -> R.string.tuning_guitar_drop_d
        "guitar_dadgad" -> R.string.tuning_guitar_dadgad
        "guitar_open_g" -> R.string.tuning_guitar_open_g
        "guitar_half_down" -> R.string.tuning_guitar_half_down
        "bass_4_std" -> R.string.tuning_bass_4_std
        "bass_5_std" -> R.string.tuning_bass_5_std
        "ukulele_std" -> R.string.tuning_ukulele_std
        "violin_std" -> R.string.tuning_violin_std
        else -> null
    }
}
