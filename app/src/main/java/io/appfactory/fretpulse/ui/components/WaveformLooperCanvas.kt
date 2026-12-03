package io.appfactory.fretpulse.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.appfactory.fretpulse.R
import io.appfactory.fretpulse.domain.export.ChordProFormatter
import io.appfactory.fretpulse.domain.model.ChordEvent
import io.appfactory.fretpulse.ui.theme.LocalLuthierTokens
import io.appfactory.fretpulse.ui.theme.TabularMetricStyle
import kotlin.math.abs

private data class WaveformDrawSpec(
    val peaks: List<Float>,
    val durationMs: Long,
    val positionMs: Long,
    val loopStartMs: Long,
    val loopEndMs: Long,
    val loopEnabled: Boolean,
    val aColor: Color,
    val bColor: Color,
    val idleBarColor: Color,
    val activeBarColor: Color,
)

@Composable
fun WaveformLooperCanvas(
    peaks: List<Float>,
    durationMs: Long,
    positionMs: Long,
    loopStartMs: Long,
    loopEndMs: Long,
    loopEnabled: Boolean,
    chords: List<ChordEvent>,
    isPro: Boolean,
    onSeekMs: (Long) -> Unit,
    onLoopRangeChange: (Long, Long) -> Unit,
    onChordClick: (ChordEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeDur = durationMs.coerceAtLeast(1L)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier = modifier.fillMaxWidth()) {
            WaveformClockHeader(loopStartMs, positionMs, safeDur, loopEndMs)
            Spacer(modifier = Modifier.height(6.dp))
            WaveformCanvasBox(
                peaks = peaks,
                safeDur = safeDur,
                positionMs = positionMs,
                loopStartMs = loopStartMs,
                loopEndMs = loopEndMs,
                loopEnabled = loopEnabled,
                onSeekMs = onSeekMs,
                onLoopRangeChange = onLoopRangeChange,
            )
            if (isPro && chords.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                ChordTimelineStrip(chords, positionMs, onChordClick)
            }
        }
    }
}

@Composable
private fun WaveformClockHeader(loopStartMs: Long, positionMs: Long, durationMs: Long, loopEndMs: Long) {
    val tokens = LocalLuthierTokens.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = "A ${ChordProFormatter.formatClockWithTenths(loopStartMs)}",
            style = TabularMetricStyle,
            color = tokens.textEmerald,
        )
        val posStr = ChordProFormatter.formatClockWithTenths(positionMs)
        val durStr = ChordProFormatter.formatClockWithTenths(durationMs)
        Text(
            text = "$posStr / $durStr",
            style = TabularMetricStyle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "B ${ChordProFormatter.formatClockWithTenths(loopEndMs)}",
            style = TabularMetricStyle,
            color = tokens.textAmber,
        )
    }
}

@Composable
private fun WaveformCanvasBox(
    peaks: List<Float>,
    safeDur: Long,
    positionMs: Long,
    loopStartMs: Long,
    loopEndMs: Long,
    loopEnabled: Boolean,
    onSeekMs: (Long) -> Unit,
    onLoopRangeChange: (Long, Long) -> Unit,
) {
    val tokens = LocalLuthierTokens.current
    val haptics = LocalHapticFeedback.current
    var activeHandle by remember { mutableIntStateOf(0) }
    val activeBarColor = MaterialTheme.colorScheme.onSurface

    val waveformCd = stringResource(R.string.looper_waveform_cd)

    Box(
        modifier =
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .semantics { contentDescription = waveformCd },
    ) {
        Canvas(
            modifier =
            Modifier
                .fillMaxWidth()
                .height(104.dp)
                .pointerInput(safeDur, loopStartMs, loopEndMs) {
                    detectTapGestures { offset ->
                        val targetMs = ((offset.x / size.width.coerceAtLeast(1)) * safeDur).toLong()
                        onSeekMs(targetMs.coerceIn(0L, safeDur))
                    }
                }
                .pointerInput(safeDur, loopStartMs, loopEndMs, loopEnabled) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val w = size.width.coerceAtLeast(1).toFloat()
                            val aX = (loopStartMs.toFloat() / safeDur) * w
                            val bX = (loopEndMs.toFloat() / safeDur) * w
                            val threshold = 42.dp.toPx()
                            activeHandle =
                                when {
                                    loopEnabled && abs(offset.x - aX) <= threshold -> 1
                                    loopEnabled && abs(offset.x - bX) <= threshold -> 2
                                    else -> 0
                                }
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onDragEnd = { activeHandle = 0 },
                        onDragCancel = { activeHandle = 0 },
                        onDrag = { change, _ ->
                            change.consume()
                            val w = size.width.coerceAtLeast(1).toFloat()
                            val targetMs = ((change.position.x / w).coerceIn(0f, 1f) * safeDur).toLong()
                            when (activeHandle) {
                                1 -> {
                                    val maxA = (loopEndMs - 300L).coerceAtLeast(0L)
                                    onLoopRangeChange(targetMs.coerceIn(0L, maxA), loopEndMs)
                                }
                                2 -> {
                                    val minB = (loopStartMs + 300L).coerceAtMost(safeDur)
                                    onLoopRangeChange(loopStartMs, targetMs.coerceIn(minB, safeDur))
                                }
                                else -> onSeekMs(targetMs)
                            }
                        },
                    )
                },
        ) {
            drawWaveformContent(
                WaveformDrawSpec(
                    peaks = peaks,
                    durationMs = safeDur,
                    positionMs = positionMs,
                    loopStartMs = loopStartMs,
                    loopEndMs = loopEndMs,
                    loopEnabled = loopEnabled,
                    aColor = tokens.signalEmerald,
                    bColor = tokens.oscilloscopeAmber,
                    idleBarColor = tokens.waveformIdle,
                    activeBarColor = activeBarColor,
                ),
            )
        }
    }
}

private fun DrawScope.drawWaveformContent(spec: WaveformDrawSpec) {
    val w = size.width
    val h = size.height
    val aX = (spec.loopStartMs.toFloat() / spec.durationMs) * w
    val bX = (spec.loopEndMs.toFloat() / spec.durationMs) * w
    val playX = (spec.positionMs.toFloat() / spec.durationMs) * w

    if (spec.loopEnabled && bX > aX) {
        drawRoundRect(
            color = spec.bColor.copy(alpha = 0.14f),
            topLeft = Offset(aX, 0f),
            size = Size(bX - aX, h),
            cornerRadius = CornerRadius(4.dp.toPx()),
        )
    }

    val safePeaks = if (spec.peaks.isNotEmpty()) spec.peaks else List(64) { 0.25f }
    val barSlot = w / safePeaks.size
    val barWidth = (barSlot * 0.62f).coerceAtLeast(2.dp.toPx())
    val midY = h / 2f

    safePeaks.forEachIndexed { idx, amp ->
        val x = idx * barSlot + barSlot * 0.5f
        val barH = amp.coerceIn(0.06f, 1f) * (h * 0.72f)
        val inLoop = !spec.loopEnabled || (x in aX..bX)
        val color =
            when {
                x <= playX && inLoop -> spec.bColor
                inLoop -> spec.activeBarColor.copy(alpha = 0.78f)
                else -> spec.idleBarColor.copy(alpha = 0.45f)
            }
        drawLine(
            color = color,
            start = Offset(x, midY - barH / 2f),
            end = Offset(x, midY + barH / 2f),
            strokeWidth = barWidth,
            cap = StrokeCap.Round,
        )
    }

    if (spec.loopEnabled) {
        drawLine(spec.aColor, Offset(aX, 0f), Offset(aX, h), strokeWidth = 2.5.dp.toPx())
        drawCircle(spec.aColor, radius = 6.dp.toPx(), center = Offset(aX, 10.dp.toPx()))
        drawLine(spec.bColor, Offset(bX, 0f), Offset(bX, h), strokeWidth = 2.5.dp.toPx())
        drawCircle(spec.bColor, radius = 6.dp.toPx(), center = Offset(bX, h - 10.dp.toPx()))
    }
    drawLine(spec.activeBarColor, Offset(playX, 0f), Offset(playX, h), strokeWidth = 2.dp.toPx())
}

@Composable
private fun ChordTimelineStrip(chords: List<ChordEvent>, positionMs: Long, onChordClick: (ChordEvent) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chords.forEach { chord ->
            val isActive = positionMs in chord.startMs..chord.endMs
            val chipBg =
                if (isActive) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
            val chipBorder =
                if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            val clockLabel = ChordProFormatter.formatClock(chord.startMs)
            val jumpCd = stringResource(R.string.looper_jump_chord_cd_format, chord.symbol, clockLabel)
            Column(
                modifier =
                Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(chipBg)
                    .border(1.dp, chipBorder, RoundedCornerShape(8.dp))
                    .semantics { contentDescription = jumpCd }
                    .clickable { onChordClick(chord) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = chord.symbol,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color =
                    if (isActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                Text(
                    text = clockLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
