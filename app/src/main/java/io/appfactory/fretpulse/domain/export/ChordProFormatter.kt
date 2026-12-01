package io.appfactory.fretpulse.domain.export

import io.appfactory.fretpulse.domain.model.ChordEvent
import io.appfactory.fretpulse.domain.model.SongPracticePreset
import java.util.Locale

object ChordProFormatter {
    fun format(song: SongPracticePreset): String = buildString {
        appendLine("{title: ${song.title}}")
        if (song.artist.isNotBlank()) {
            appendLine("{artist: ${song.artist}}")
        }
        if (song.keySignature.isNotBlank()) {
            appendLine("{key: ${song.keySignature}}")
        }
        appendLine("{tempo: ${song.bpm}}")
        appendLine("{time: ${song.timeSignature.label}}")
        if (song.capoFret > 0) {
            appendLine("{capo: ${song.capoFret}}")
        }
        val noteSummary =
            "Generated offline by FretPulse (${song.speedPercent}% speed, " +
                "${formatTranspose(song.transposeSemitones)})"
        appendLine("{comment: $noteSummary}")
        appendLine()

        if (song.chords.isEmpty()) {
            appendLine("{comment: No chords analyzed yet — use Pro Chord Lab to extract progression}")
        } else {
            val grouped = song.chords.chunked(4)
            grouped.forEachIndexed { lineIdx, row ->
                val rangeStart = formatClock(row.first().startMs)
                append("{comment: Section ${lineIdx + 1} ($rangeStart)} ")
                row.forEachIndexed { idx, chord ->
                    append("[${chord.symbol}]")
                    if (idx < row.lastIndex) append("  |  ")
                }
                appendLine()
            }
        }

        if (song.notes.isNotBlank()) {
            appendLine()
            appendLine("{start_of_tab}")
            appendLine(song.notes.trim())
            appendLine("{end_of_tab}")
        }
    }

    fun formatClock(ms: Long): String {
        val totalSeconds = (ms / 1_000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%d:%02d", minutes, seconds)
    }

    fun formatClockWithTenths(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val minutes = clamped / 60_000L
        val seconds = (clamped % 60_000L) / 1_000L
        val tenths = (clamped % 1_000L) / 100L
        return String.format(Locale.US, "%d:%02d.%d", minutes, seconds, tenths)
    }

    fun summarizeProgression(chords: List<ChordEvent>, maxItems: Int = 12): String =
        chords.take(maxItems).joinToString(" → ") { it.symbol }

    private fun formatTranspose(semitones: Int): String = when {
        semitones > 0 -> "+$semitones st"
        semitones < 0 -> "$semitones st"
        else -> "0 st"
    }
}
