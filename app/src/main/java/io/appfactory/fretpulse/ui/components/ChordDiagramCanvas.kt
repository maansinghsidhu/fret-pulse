package io.appfactory.fretpulse.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.appfactory.fretpulse.R
import io.appfactory.fretpulse.domain.dsp.ChordVoicingLibrary
import io.appfactory.fretpulse.domain.model.ChordEvent
import io.appfactory.fretpulse.domain.model.FrettedVoicing
import io.appfactory.fretpulse.domain.model.PianoVoicing
import io.appfactory.fretpulse.domain.model.VoicingInstrument
import io.appfactory.fretpulse.ui.theme.LocalLuthierTokens
import io.appfactory.fretpulse.ui.theme.TabularMetricStyle

@Composable
fun ChordDiagramCanvas(chord: ChordEvent, instrument: VoicingInstrument, modifier: Modifier = Modifier) {
    val tokens = LocalLuthierTokens.current
    val gridColor = MaterialTheme.colorScheme.outline
    val nutColor = MaterialTheme.colorScheme.onSurface
    val dotColor = tokens.oscilloscopeAmber
    val openColor = tokens.signalEmerald

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (instrument == VoicingInstrument.PIANO) {
            val piano = ChordVoicingLibrary.pianoVoicing(chord.symbol, chord.rootPitchClass, chord.quality)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                PianoKeyboardDiagram(
                    voicing = piano,
                    activeKeyColor = dotColor,
                    borderColor = gridColor,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.looper_piano_keys_format, piano.noteLabels.joinToString(" · ")),
                style = TabularMetricStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val voicing =
                if (instrument == VoicingInstrument.UKULELE) {
                    ChordVoicingLibrary.ukuleleVoicing(chord.symbol, chord.rootPitchClass, chord.quality)
                } else {
                    ChordVoicingLibrary.guitarVoicing(chord.symbol, chord.rootPitchClass, chord.quality)
                }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                FrettedChordDiagram(
                    voicing = voicing,
                    gridColor = gridColor,
                    nutColor = nutColor,
                    dotColor = dotColor,
                    openColor = openColor,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            val fretPattern = voicing.frets.joinToString("-") { if (it < 0) "x" else it.toString() }
            Text(
                text =
                if (voicing.baseFret > 1) {
                    stringResource(R.string.looper_fret_pos_format, voicing.baseFret, fretPattern)
                } else {
                    stringResource(R.string.looper_open_pos_format, fretPattern)
                },
                style = TabularMetricStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FrettedChordDiagram(
    voicing: FrettedVoicing,
    gridColor: Color,
    nutColor: Color,
    dotColor: Color,
    openColor: Color,
) {
    val instrumentLabel = stringResource(voicing.instrument.labelRes)
    val desc = stringResource(R.string.looper_fretted_diagram_cd_format, instrumentLabel, voicing.chordSymbol)
    Canvas(
        modifier =
        Modifier
            .fillMaxWidth()
            .height(116.dp)
            .semantics { contentDescription = desc },
    ) {
        val boardWidth = minOf(size.width * 0.7f, 180.dp.toPx())
        val left = (size.width - boardWidth) / 2f
        val top = 18.dp.toPx()
        val height = size.height - 26.dp.toPx()
        val fretCount = 4
        val stringSpacing = boardWidth / (voicing.stringCount - 1).coerceAtLeast(1)
        val fretSpacing = height / fretCount

        for (s in 0 until voicing.stringCount) {
            val x = left + s * stringSpacing
            drawLine(gridColor, Offset(x, top), Offset(x, top + height), strokeWidth = 1.4.dp.toPx())
        }
        for (f in 0..fretCount) {
            val y = top + f * fretSpacing
            val isNut = (f == 0 && voicing.baseFret == 1)
            drawLine(
                color = if (isNut) nutColor else gridColor,
                start = Offset(left, y),
                end = Offset(left + boardWidth, y),
                strokeWidth = if (isNut) 4.dp.toPx() else 1.3.dp.toPx(),
            )
        }

        voicing.frets.forEachIndexed { sIdx, fret ->
            val x = left + sIdx * stringSpacing
            when {
                fret < 0 -> {
                    val r = 4.dp.toPx()
                    val cy = top - 9.dp.toPx()
                    drawLine(gridColor, Offset(x - r, cy - r), Offset(x + r, cy + r), strokeWidth = 1.8.dp.toPx())
                    drawLine(gridColor, Offset(x - r, cy + r), Offset(x + r, cy - r), strokeWidth = 1.8.dp.toPx())
                }
                fret == 0 -> {
                    drawCircle(
                        color = openColor,
                        radius = 4.5.dp.toPx(),
                        center = Offset(x, top - 9.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
                else -> {
                    val rel = (fret - voicing.baseFret + 1).coerceIn(1, fretCount)
                    val cy = top + (rel - 0.5f) * fretSpacing
                    drawCircle(color = dotColor, radius = 6.5.dp.toPx(), center = Offset(x, cy))
                }
            }
        }
    }
}

@Composable
private fun PianoKeyboardDiagram(voicing: PianoVoicing, activeKeyColor: Color, borderColor: Color) {
    val whiteSemitones = listOf(0, 2, 4, 5, 7, 9, 11, 12, 14, 16, 17, 19, 21, 23)
    val blackKeySlots = listOf(0 to 1, 1 to 3, 3 to 6, 4 to 8, 5 to 10, 7 to 13, 8 to 15, 10 to 18, 11 to 20, 12 to 22)
    val desc =
        stringResource(
            R.string.looper_piano_diagram_cd_format,
            voicing.chordSymbol,
            voicing.noteLabels.joinToString(),
        )

    Canvas(
        modifier =
        Modifier
            .fillMaxWidth()
            .height(86.dp)
            .semantics { contentDescription = desc },
    ) {
        val whiteW = size.width / whiteSemitones.size
        val h = size.height
        whiteSemitones.forEachIndexed { idx, semi ->
            val isPressed = semi in voicing.highlightedSemitones
            val x = idx * whiteW
            drawRoundRect(
                color = if (isPressed) activeKeyColor else Color.White,
                topLeft = Offset(x + 1f, 0f),
                size = Size(whiteW - 2f, h - 2f),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(x + 1f, 0f),
                size = Size(whiteW - 2f, h - 2f),
                cornerRadius = CornerRadius(4.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        val blackW = whiteW * 0.62f
        val blackH = h * 0.60f
        blackKeySlots.forEach { (whiteIdx, semi) ->
            val isPressed = semi in voicing.highlightedSemitones
            val x = (whiteIdx + 1) * whiteW - blackW / 2f
            drawRoundRect(
                color = if (isPressed) activeKeyColor else Color(0xFF1E2025),
                topLeft = Offset(x, 0f),
                size = Size(blackW, blackH),
                cornerRadius = CornerRadius(3.dp.toPx()),
            )
        }
    }
}

@Composable
fun PianoKeyboardTitle(chord: ChordEvent): String = "${chord.symbol} (${stringResource(chord.quality.displayNameRes)})"
