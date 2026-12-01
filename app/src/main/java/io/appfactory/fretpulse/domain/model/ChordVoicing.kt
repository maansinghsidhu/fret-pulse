package io.appfactory.fretpulse.domain.model

enum class VoicingInstrument(val label: String) {
    GUITAR("Guitar"),
    UKULELE("Ukulele"),
    PIANO("Piano"),
}

data class FrettedVoicing(
    val chordSymbol: String,
    val instrument: VoicingInstrument,
    val stringCount: Int,
    val baseFret: Int,
    val frets: List<Int>, // -1 = muted (X), 0 = open (O), >= 1 = absolute fret
    val fingers: List<Int>, // 0 = none, 1..4 = finger
)

data class PianoVoicing(
    val chordSymbol: String,
    val highlightedSemitones: Set<Int>, // 0..23 across two octaves (C4..B5)
    val noteLabels: List<String>,
)
