package io.appfactory.fretpulse.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.appfactory.fretpulse.R
import io.appfactory.fretpulse.ui.theme.LocalLuthierTokens
import io.appfactory.fretpulse.ui.theme.TabularMetricLtrStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private data class DialDrawConfig(
    val pivot: Offset,
    val radius: Float,
    val cents: Float,
    val hasSignal: Boolean,
    val isInTune: Boolean,
    val strobeEnabled: Boolean,
    val phase: Float,
    val needleColor: Color,
    val emeraldColor: Color,
    val trackColor: Color,
    val tickColor: Color,
    val capColor: Color,
    val strobeIdleColor: Color,
)

@Composable
fun TunerOscilloscopeCanvas(
    noteName: String,
    octave: Int?,
    frequencyHz: Float?,
    centsOffset: Float?,
    confidence: Float,
    isInTune: Boolean,
    strobeEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalLuthierTokens.current
    val activeCents = (centsOffset ?: 0f).coerceIn(-50f, 50f)
    val hasSignal = frequencyHz != null && confidence >= 0.55f

    val animatedCents by animateFloatAsState(
        targetValue = if (hasSignal) activeCents else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "tunerNeedleCents",
    )

    val needleColor by animateColorAsState(
        targetValue =
        when {
            !hasSignal -> MaterialTheme.colorScheme.outline
            isInTune -> tokens.signalEmerald
            abs(activeCents) > 25f -> tokens.sharpCrimson
            else -> tokens.oscilloscopeAmber
        },
        label = "tunerNeedleColor",
    )

    val readoutColor by animateColorAsState(
        targetValue =
        when {
            !hasSignal -> MaterialTheme.colorScheme.onSurfaceVariant
            isInTune -> tokens.textEmerald
            abs(activeCents) > 25f -> tokens.textCrimson
            else -> tokens.textAmber
        },
        label = "tunerReadoutColor",
    )

    val strobePhase = rememberStrobePhase(hasSignal, strobeEnabled, isInTune, activeCents)
    val semanticsText = buildTunerSemantics(hasSignal, noteName, octave, activeCents, frequencyHz)

    Column(
        modifier =
        modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = semanticsText
                liveRegion = LiveRegionMode.Polite
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(1.65f),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                TunerDialCanvasLayer(
                    animatedCents = animatedCents,
                    hasSignal = hasSignal,
                    isInTune = isInTune,
                    strobeEnabled = strobeEnabled,
                    strobePhase = strobePhase,
                    needleColor = needleColor,
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        TunerReadoutOverlay(
            noteName = noteName,
            octave = octave,
            frequencyHz = frequencyHz,
            activeCents = activeCents,
            hasSignal = hasSignal,
            isInTune = isInTune,
            readoutColor = readoutColor,
        )
    }
}

@Composable
private fun rememberStrobePhase(
    hasSignal: Boolean,
    strobeEnabled: Boolean,
    isInTune: Boolean,
    activeCents: Float,
): Float {
    var strobePhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(hasSignal, strobeEnabled, activeCents, isInTune) {
        if (!hasSignal || !strobeEnabled || isInTune) return@LaunchedEffect
        var lastNs = withFrameNanos { it }
        while (true) {
            val nowNs = withFrameNanos { it }
            val dtSec = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNs = nowNs
            val speedRadPerSec = (activeCents / 50f) * 4.5f
            strobePhase = (strobePhase + speedRadPerSec * dtSec) % (2f * PI.toFloat())
        }
    }
    return strobePhase
}

@Composable
private fun TunerDialCanvasLayer(
    animatedCents: Float,
    hasSignal: Boolean,
    isInTune: Boolean,
    strobeEnabled: Boolean,
    strobePhase: Float,
    needleColor: Color,
) {
    val tokens = LocalLuthierTokens.current
    val surfaceContainer = MaterialTheme.colorScheme.surfaceContainerLow
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface

    Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 4.dp)) {
        val pivot = Offset(size.width / 2f, size.height * 0.90f)
        val radius = minOf(size.width * 0.43f, size.height * 0.78f)
        val cfg =
            DialDrawConfig(
                pivot = pivot,
                radius = radius,
                cents = animatedCents,
                hasSignal = hasSignal,
                isInTune = isInTune,
                strobeEnabled = strobeEnabled,
                phase = strobePhase,
                needleColor = needleColor,
                emeraldColor = tokens.signalEmerald,
                trackColor = surfaceContainer,
                tickColor = outlineColor,
                capColor = onSurfaceColor,
                strobeIdleColor = tokens.dialTrack,
            )
        drawStrobeRing(cfg)
        drawMeterScale(cfg)
        drawNeedle(cfg)
    }
}

@Composable
private fun TunerReadoutOverlay(
    noteName: String,
    octave: Int?,
    frequencyHz: Float?,
    activeCents: Float,
    hasSignal: Boolean,
    isInTune: Boolean,
    readoutColor: Color,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalLuthierTokens.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Center) {
                Text(
                    text = if (hasSignal) noteName else "—",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 48.sp),
                    color = if (hasSignal && isInTune) tokens.textEmerald else MaterialTheme.colorScheme.onSurface,
                )
                if (hasSignal && octave != null) {
                    Text(
                        text = octave.toString(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 2.dp, bottom = 6.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text =
                if (hasSignal) {
                    stringResource(R.string.tuner_cents_format, activeCents)
                } else {
                    stringResource(R.string.tuner_cents_zero)
                },
                style = TabularMetricLtrStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = readoutColor,
            )
            Text(
                text =
                if (frequencyHz != null) {
                    stringResource(R.string.tuner_freq_format, frequencyHz)
                } else {
                    stringResource(R.string.tuner_freq_idle)
                },
                style = TabularMetricLtrStyle.copy(fontSize = 15.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun buildTunerSemantics(
    hasSignal: Boolean,
    noteName: String,
    octave: Int?,
    activeCents: Float,
    frequencyHz: Float?,
): String = if (hasSignal) {
    val centsStr = String.format(Locale.US, "%+.1f", activeCents)
    val hzStr = String.format(Locale.US, "%.1f", frequencyHz)
    stringResource(R.string.tuner_semantics_reading_format, "$noteName${octave ?: ""}", centsStr, hzStr)
} else {
    stringResource(R.string.tuner_semantics_idle)
}

private fun DrawScope.drawStrobeRing(cfg: DialDrawConfig) {
    if (!cfg.strobeEnabled) return
    val segments = 30
    val ringRadius = cfg.radius + 14.dp.toPx()
    for (i in 0 until segments) {
        val norm = i.toFloat() / (segments - 1)
        val angleDeg = 200f + norm * 140f + ((cfg.phase * 180f / PI.toFloat()) % 12f)
        if (angleDeg in 194f..346f) {
            val rad = angleDeg * (PI / 180.0)
            val isLit = (i % 2 == 0)
            val p1 =
                Offset(
                    x = cfg.pivot.x + (ringRadius - 5.dp.toPx()) * cos(rad).toFloat(),
                    y = cfg.pivot.y + (ringRadius - 5.dp.toPx()) * sin(rad).toFloat(),
                )
            val p2 =
                Offset(
                    x = cfg.pivot.x + (ringRadius + 4.dp.toPx()) * cos(rad).toFloat(),
                    y = cfg.pivot.y + (ringRadius + 4.dp.toPx()) * sin(rad).toFloat(),
                )
            val segColor =
                when {
                    !cfg.hasSignal -> cfg.strobeIdleColor.copy(alpha = 0.45f)
                    cfg.isInTune -> cfg.needleColor.copy(alpha = if (isLit) 0.95f else 0.35f)
                    else -> cfg.needleColor.copy(alpha = if (isLit) 0.90f else 0.22f)
                }
            drawLine(color = segColor, start = p1, end = p2, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawMeterScale(cfg: DialDrawConfig) {
    val topLeft = Offset(cfg.pivot.x - cfg.radius, cfg.pivot.y - cfg.radius)
    val arcSize = Size(cfg.radius * 2f, cfg.radius * 2f)
    drawArc(
        color = cfg.trackColor,
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
    )
    drawArc(
        color = cfg.emeraldColor.copy(alpha = if (cfg.hasSignal && cfg.isInTune) 0.95f else 0.35f),
        startAngle = 266f,
        sweepAngle = 8f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round),
    )

    for (cent in -50..50 step 5) {
        val frac = (cent + 50) / 100f
        val rad = (200f + frac * 140f) * (PI / 180.0)
        val isMajor = cent % 25 == 0
        val inner = cfg.radius - (if (isMajor) 18.dp.toPx() else 11.dp.toPx())
        val outer = cfg.radius - 3.dp.toPx()
        val p1 = Offset(cfg.pivot.x + inner * cos(rad).toFloat(), cfg.pivot.y + inner * sin(rad).toFloat())
        val p2 = Offset(cfg.pivot.x + outer * cos(rad).toFloat(), cfg.pivot.y + outer * sin(rad).toFloat())
        drawLine(
            color = if (cent == 0) cfg.emeraldColor else cfg.tickColor,
            start = p1,
            end = p2,
            strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.3.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawNeedle(cfg: DialDrawConfig) {
    val norm = ((cfg.cents + 50f) / 100f).coerceIn(0f, 1f)
    val rad = (200f + norm * 140f) * (PI / 180.0)
    val tip =
        Offset(
            x = cfg.pivot.x + (cfg.radius - 10.dp.toPx()) * cos(rad).toFloat(),
            y = cfg.pivot.y + (cfg.radius - 10.dp.toPx()) * sin(rad).toFloat(),
        )
    drawLine(
        color = cfg.needleColor.copy(alpha = if (cfg.hasSignal) 1f else 0.4f),
        start = cfg.pivot,
        end = tip,
        strokeWidth = 3.5.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawCircle(color = cfg.capColor, radius = 6.dp.toPx(), center = cfg.pivot)
    drawCircle(color = cfg.needleColor, radius = 3.dp.toPx(), center = cfg.pivot)
}
