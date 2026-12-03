package io.appfactory.fretpulse.domain.model

import androidx.annotation.StringRes
import io.appfactory.fretpulse.R

enum class TimeSignature(val label: String, val beatsPerBar: Int, val noteValue: Int) {
    TWO_FOUR("2/4", 2, 4),
    THREE_FOUR("3/4", 3, 4),
    FOUR_FOUR("4/4", 4, 4),
    FIVE_FOUR("5/4", 5, 4),
    SIX_EIGHT("6/8", 6, 8),
    SEVEN_EIGHT("7/8", 7, 8),
    NINE_EIGHT("9/8", 9, 8),
    TWELVE_EIGHT("12/8", 12, 8),
    ;

    fun defaultAccents(): List<BeatAccent> = List(beatsPerBar) { idx ->
        when {
            idx == 0 -> BeatAccent.ACCENT
            (this == SIX_EIGHT || this == NINE_EIGHT || this == TWELVE_EIGHT) && idx % 3 == 0 ->
                BeatAccent.MEDIUM
            this == SEVEN_EIGHT && (idx == 3 || idx == 5) -> BeatAccent.MEDIUM
            this == FIVE_FOUR && idx == 3 -> BeatAccent.MEDIUM
            else -> BeatAccent.NORMAL
        }
    }

    companion object {
        fun fromLabel(label: String): TimeSignature = entries.firstOrNull { it.label == label } ?: FOUR_FOUR
    }
}

enum class BeatAccent {
    ACCENT,
    MEDIUM,
    NORMAL,
    MUTE,
    ;

    @get:StringRes
    val labelRes: Int
        get() =
            when (this) {
                ACCENT -> R.string.beat_accent_accent
                MEDIUM -> R.string.beat_accent_medium
                NORMAL -> R.string.beat_accent_normal
                MUTE -> R.string.beat_accent_mute
            }

    fun next(): BeatAccent = when (this) {
        ACCENT -> MEDIUM
        MEDIUM -> NORMAL
        NORMAL -> MUTE
        MUTE -> ACCENT
    }
}

enum class Subdivision(val factor: Int, val label: String, val symbol: String) {
    QUARTER(1, "1x", "♩"),
    EIGHTH(2, "2x", "♫"),
    TRIPLET(3, "3x", "3"),
    SIXTEENTH(4, "4x", "♬"),
    ;

    companion object {
        fun fromFactor(factor: Int): Subdivision = entries.firstOrNull { it.factor == factor } ?: QUARTER
    }
}

data class MetronomeTickEvent(
    val beatIndex: Int,
    val subdivisionIndex: Int,
    val accent: BeatAccent,
    val isDownbeat: Boolean,
)
