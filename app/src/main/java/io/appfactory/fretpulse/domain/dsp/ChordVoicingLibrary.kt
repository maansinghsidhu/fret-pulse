package io.appfactory.fretpulse.domain.dsp

import io.appfactory.fretpulse.domain.model.ChordQuality
import io.appfactory.fretpulse.domain.model.FrettedVoicing
import io.appfactory.fretpulse.domain.model.PianoVoicing
import io.appfactory.fretpulse.domain.model.VoicingInstrument

/**
 * Generates accurate Guitar, Ukulele, and Piano chord voicing diagrams for any root and quality.
 */
object ChordVoicingLibrary {
    private val NOTE_NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    // Standard Guitar open MIDI notes: E2(40), A2(45), D3(50), G3(55), B3(59), E4(64)
    private val GUITAR_OPEN_MIDI = intArrayOf(40, 45, 50, 55, 59, 64)

    // Standard Ukulele open MIDI notes: G4(67), C4(60), E4(64), A4(69)
    private val UKULELE_OPEN_MIDI = intArrayOf(67, 60, 64, 69)

    private val OPEN_GUITAR_VOICINGS: Map<String, FrettedVoicing> =
        mapOf(
            "C" to guitar("C", 1, listOf(-1, 3, 2, 0, 1, 0), listOf(0, 3, 2, 0, 1, 0)),
            "Cm" to guitar("Cm", 3, listOf(-1, 3, 5, 5, 4, 3), listOf(0, 1, 3, 4, 2, 1)),
            "C7" to guitar("C7", 1, listOf(-1, 3, 2, 3, 1, 0), listOf(0, 3, 2, 4, 1, 0)),
            "Cmaj7" to guitar("Cmaj7", 1, listOf(-1, 3, 2, 0, 0, 0), listOf(0, 3, 2, 0, 0, 0)),
            "D" to guitar("D", 1, listOf(-1, -1, 0, 2, 3, 2), listOf(0, 0, 0, 1, 3, 2)),
            "Dm" to guitar("Dm", 1, listOf(-1, -1, 0, 2, 3, 1), listOf(0, 0, 0, 2, 3, 1)),
            "D7" to guitar("D7", 1, listOf(-1, -1, 0, 2, 1, 2), listOf(0, 0, 0, 2, 1, 3)),
            "Dm7" to guitar("Dm7", 1, listOf(-1, -1, 0, 2, 1, 1), listOf(0, 0, 0, 2, 1, 1)),
            "Dsus4" to guitar("Dsus4", 1, listOf(-1, -1, 0, 2, 3, 3), listOf(0, 0, 0, 1, 2, 3)),
            "E" to guitar("E", 1, listOf(0, 2, 2, 1, 0, 0), listOf(0, 2, 3, 1, 0, 0)),
            "Em" to guitar("Em", 1, listOf(0, 2, 2, 0, 0, 0), listOf(0, 2, 3, 0, 0, 0)),
            "E7" to guitar("E7", 1, listOf(0, 2, 0, 1, 0, 0), listOf(0, 2, 0, 1, 0, 0)),
            "Em7" to guitar("Em7", 1, listOf(0, 2, 2, 0, 3, 0), listOf(0, 1, 2, 0, 3, 0)),
            "F" to guitar("F", 1, listOf(1, 3, 3, 2, 1, 1), listOf(1, 3, 4, 2, 1, 1)),
            "Fmaj7" to guitar("Fmaj7", 1, listOf(-1, -1, 3, 2, 1, 0), listOf(0, 0, 3, 2, 1, 0)),
            "G" to guitar("G", 1, listOf(3, 2, 0, 0, 0, 3), listOf(2, 1, 0, 0, 0, 3)),
            "G7" to guitar("G7", 1, listOf(3, 2, 0, 0, 0, 1), listOf(3, 2, 0, 0, 0, 1)),
            "A" to guitar("A", 1, listOf(-1, 0, 2, 2, 2, 0), listOf(0, 0, 1, 2, 3, 0)),
            "Am" to guitar("Am", 1, listOf(-1, 0, 2, 2, 1, 0), listOf(0, 0, 2, 3, 1, 0)),
            "A7" to guitar("A7", 1, listOf(-1, 0, 2, 0, 2, 0), listOf(0, 0, 2, 0, 3, 0)),
            "Am7" to guitar("Am7", 1, listOf(-1, 0, 2, 0, 1, 0), listOf(0, 0, 2, 0, 1, 0)),
            "Asus4" to guitar("Asus4", 1, listOf(-1, 0, 2, 2, 3, 0), listOf(0, 0, 1, 2, 3, 0)),
            "B7" to guitar("B7", 1, listOf(-1, 2, 1, 2, 0, 2), listOf(0, 2, 1, 3, 0, 4)),
            "Bm" to guitar("Bm", 2, listOf(-1, 2, 4, 4, 3, 2), listOf(0, 1, 3, 4, 2, 1)),
        )

    fun guitarVoicing(symbol: String, rootPitchClass: Int, quality: ChordQuality): FrettedVoicing {
        OPEN_GUITAR_VOICINGS[symbol]?.let { return it }
        // Transposable E-shape / A-shape barre generator for all remaining keys/qualities
        val eFret = ((rootPitchClass - 4) % 12 + 12) % 12
        val aFret = ((rootPitchClass - 9) % 12 + 12) % 12
        return if (eFret in 1..6) {
            buildEBarreGuitar(symbol, eFret, quality)
        } else {
            val fret = if (aFret == 0) 12 else aFret
            buildABarreGuitar(symbol, fret.coerceIn(1, 9), quality)
        }
    }

    fun ukuleleVoicing(symbol: String, rootPitchClass: Int, quality: ChordQuality): FrettedVoicing {
        val intervals = qualityIntervals(quality)
        val frets = MutableList(4) { 0 }
        val fingers = MutableList(4) { 0 }
        for (s in 0 until 4) {
            val openPc = UKULELE_OPEN_MIDI[s] % 12
            val targetPcs = intervals.map { (rootPitchClass + it) % 12 }
            val bestFret = (0..6).firstOrNull { f -> ((openPc + f) % 12) in targetPcs } ?: 0
            frets[s] = bestFret
            fingers[s] = if (bestFret == 0) 0 else bestFret.coerceAtMost(4)
        }
        val nonZero = frets.filter { it > 0 }
        val base = if ((nonZero.maxOrNull() ?: 0) > 4) nonZero.minOrNull() ?: 1 else 1
        return FrettedVoicing(symbol, VoicingInstrument.UKULELE, 4, base, frets, fingers)
    }

    fun pianoVoicing(symbol: String, rootPitchClass: Int, quality: ChordQuality): PianoVoicing {
        val normRoot = ((rootPitchClass % 12) + 12) % 12
        val intervals = qualityIntervals(quality)
        val keys = intervals.map { normRoot + it }.toSet()
        val labels = keys.sorted().map { NOTE_NAMES[((it % 12) + 12) % 12] }
        return PianoVoicing(symbol, keys, labels)
    }

    private fun buildEBarreGuitar(symbol: String, fret: Int, quality: ChordQuality): FrettedVoicing {
        val frets =
            when (quality) {
                ChordQuality.MAJOR -> listOf(fret, fret + 2, fret + 2, fret + 1, fret, fret)
                ChordQuality.MINOR -> listOf(fret, fret + 2, fret + 2, fret, fret, fret)
                ChordQuality.DOMINANT_SEVEN -> listOf(fret, fret + 2, fret, fret + 1, fret, fret)
                ChordQuality.MINOR_SEVEN -> listOf(fret, fret + 2, fret, fret, fret, fret)
                ChordQuality.MAJOR_SEVEN -> listOf(fret, -1, fret + 1, fret + 1, fret, -1)
                ChordQuality.SUS4 -> listOf(fret, fret + 2, fret + 2, fret + 2, fret, fret)
                ChordQuality.DIMINISHED -> listOf(-1, -1, fret + 1, fret + 2, fret + 1, fret + 2)
            }
        val fingers = frets.map { f ->
            when {
                f < 0 -> 0
                f == fret -> 1
                f == fret + 1 -> 2
                else -> 3
            }
        }
        return FrettedVoicing(symbol, VoicingInstrument.GUITAR, 6, fret, frets, fingers)
    }

    private fun buildABarreGuitar(symbol: String, fret: Int, quality: ChordQuality): FrettedVoicing {
        val frets =
            when (quality) {
                ChordQuality.MAJOR -> listOf(-1, fret, fret + 2, fret + 2, fret + 2, fret)
                ChordQuality.MINOR -> listOf(-1, fret, fret + 2, fret + 2, fret + 1, fret)
                ChordQuality.DOMINANT_SEVEN -> listOf(-1, fret, fret + 2, fret, fret + 2, fret)
                ChordQuality.MINOR_SEVEN -> listOf(-1, fret, fret + 2, fret, fret + 1, fret)
                ChordQuality.MAJOR_SEVEN -> listOf(-1, fret, fret + 2, fret + 1, fret + 2, fret)
                ChordQuality.SUS4 -> listOf(-1, fret, fret + 2, fret + 2, fret + 3, fret)
                ChordQuality.DIMINISHED -> listOf(-1, fret, fret + 1, fret + 2, fret + 1, -1)
            }
        val fingers = frets.map { f ->
            when {
                f < 0 -> 0
                f == fret -> 1
                f == fret + 1 -> 2
                f == fret + 2 -> 3
                else -> 4
            }
        }
        return FrettedVoicing(symbol, VoicingInstrument.GUITAR, 6, fret, frets, fingers)
    }

    private fun qualityIntervals(quality: ChordQuality): List<Int> = when (quality) {
        ChordQuality.MAJOR -> listOf(0, 4, 7)
        ChordQuality.MINOR -> listOf(0, 3, 7)
        ChordQuality.DOMINANT_SEVEN -> listOf(0, 4, 7, 10)
        ChordQuality.MINOR_SEVEN -> listOf(0, 3, 7, 10)
        ChordQuality.MAJOR_SEVEN -> listOf(0, 4, 7, 11)
        ChordQuality.SUS4 -> listOf(0, 5, 7)
        ChordQuality.DIMINISHED -> listOf(0, 3, 6)
    }

    private fun guitar(symbol: String, baseFret: Int, frets: List<Int>, fingers: List<Int>): FrettedVoicing =
        FrettedVoicing(symbol, VoicingInstrument.GUITAR, 6, baseFret, frets, fingers)

    fun openStringsMidi(instrument: VoicingInstrument): IntArray = when (instrument) {
        VoicingInstrument.GUITAR -> GUITAR_OPEN_MIDI
        VoicingInstrument.UKULELE -> UKULELE_OPEN_MIDI
        VoicingInstrument.PIANO -> intArrayOf()
    }
}
