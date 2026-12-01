package io.appfactory.fretpulse.domain.dsp

import io.appfactory.fretpulse.domain.model.NotePitchMath
import io.appfactory.fretpulse.domain.model.StringTarget
import io.appfactory.fretpulse.domain.model.TuningPreset
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

data class PitchReading(
    val frequencyHz: Float,
    val confidence: Float,
    val rmsDb: Float,
    val noteName: String,
    val octave: Int,
    val centsOffset: Float,
    val matchedString: StringTarget?,
) {
    val isInTune: Boolean get() = abs(centsOffset) <= 3.0f && confidence >= 0.72f
    val noteLabel: String get() = "$noteName$octave"
}

/**
 * Pure-Kotlin YIN + parabolic interpolation sub-cent pitch detector.
 * Covers low 5-string bass (B0 ~ 30.87 Hz) up through high guitar/violin harmonics (1400 Hz).
 */
class PitchDetector(
    private val sampleRate: Int = 44_100,
    private val yinThreshold: Float = 0.15f,
    private val minRmsDb: Float = -55f,
) {
    fun detect(samples: FloatArray, referenceA4Hz: Float = 440f, activeTuning: TuningPreset? = null): PitchReading? {
        val rmsDb = if (samples.size >= 1024) computeRmsDb(samples) else -120f
        val halfWindow = samples.size / 2
        val minLag = (sampleRate / 1450f).toInt().coerceAtLeast(8)
        val maxLag = (sampleRate / 27.5f).toInt().coerceAtMost(halfWindow - 2)
        val canAnalyze = rmsDb >= minRmsDb && maxLag > minLag + 2

        val reading =
            if (canAnalyze) {
                val cmndf = computeCmndf(samples, halfWindow, minLag, maxLag)
                val bestTau = pickTau(cmndf, minLag, maxLag)
                val confidence = if (bestTau != null) (1f - cmndf[bestTau]).coerceIn(0f, 1f) else 0f
                val refinedTau =
                    if (bestTau != null && confidence >= 0.55f) {
                        parabolicRefine(cmndf, bestTau, minLag, maxLag)
                    } else {
                        0f
                    }
                if (refinedTau > 0f) {
                    buildReading(sampleRate / refinedTau, confidence, rmsDb, referenceA4Hz, activeTuning)
                } else {
                    null
                }
            } else {
                null
            }
        return reading
    }

    private fun computeRmsDb(samples: FloatArray): Float {
        var sumSq = 0.0
        for (s in samples) sumSq += s * s
        val rms = sqrt(sumSq / samples.size).toFloat().coerceAtLeast(1e-7f)
        return 20f * log10(rms)
    }

    private fun computeCmndf(samples: FloatArray, halfWindow: Int, minLag: Int, maxLag: Int): FloatArray {
        val diff = FloatArray(maxLag + 1)
        for (tau in 1..maxLag) {
            var sum = 0.0
            for (i in 0 until halfWindow) {
                val delta = samples[i] - samples[i + tau]
                sum += delta * delta
            }
            diff[tau] = sum.toFloat()
        }

        val cmndf = FloatArray(maxLag + 1)
        cmndf[0] = 1f
        var runningSum = 0.0
        for (tau in 1..maxLag) {
            runningSum += diff[tau]
            cmndf[tau] =
                if (runningSum > 1e-12) {
                    (diff[tau] * tau / runningSum).toFloat()
                } else {
                    1f
                }
        }
        // Clear lags below minLag from consideration
        for (tau in 1 until minLag) {
            cmndf[tau] = 1f
        }
        return cmndf
    }

    private fun pickTau(cmndf: FloatArray, minLag: Int, maxLag: Int): Int? {
        var tau = minLag
        while (tau < maxLag) {
            if (cmndf[tau] < yinThreshold) {
                while (tau + 1 < maxLag && cmndf[tau + 1] < cmndf[tau]) {
                    tau++
                }
                return tau
            }
            tau++
        }
        var bestIdx = -1
        var bestVal = Float.MAX_VALUE
        for (i in minLag until maxLag) {
            if (cmndf[i] < bestVal) {
                bestVal = cmndf[i]
                bestIdx = i
            }
        }
        return if (bestIdx >= 0 && bestVal < 0.35f) bestIdx else null
    }

    private fun parabolicRefine(cmndf: FloatArray, tau: Int, minLag: Int, maxLag: Int): Float {
        if (tau <= minLag || tau >= maxLag - 1) return tau.toFloat()
        val s0 = cmndf[tau - 1]
        val s1 = cmndf[tau]
        val s2 = cmndf[tau + 1]
        val denom = 2f * (2f * s1 - s2 - s0)
        val shift = if (abs(denom) >= 1e-6f) ((s2 - s0) / denom).coerceIn(-1f, 1f) else 0f
        return tau + shift
    }

    private fun buildReading(
        frequencyHz: Float,
        confidence: Float,
        rmsDb: Float,
        referenceA4Hz: Float,
        activeTuning: TuningPreset?,
    ): PitchReading {
        val (chromaticNote, chromaticOctave, chromaticCents) =
            NotePitchMath.nearestChromaticNote(frequencyHz, referenceA4Hz)

        val matchedString =
            if (activeTuning != null && !activeTuning.isChromatic && activeTuning.strings.isNotEmpty()) {
                activeTuning.strings.minByOrNull { target ->
                    abs(NotePitchMath.centsBetween(frequencyHz, target.frequencyHz(referenceA4Hz)))
                }
            } else {
                null
            }

        val stringCents =
            matchedString?.let { NotePitchMath.centsBetween(frequencyHz, it.frequencyHz(referenceA4Hz)) }
        val useMatchedString =
            matchedString != null && stringCents != null && abs(stringCents) <= 250f

        return if (useMatchedString) {
            PitchReading(
                frequencyHz = frequencyHz,
                confidence = confidence,
                rmsDb = rmsDb,
                noteName = matchedString!!.noteName,
                octave = matchedString.octave,
                centsOffset = stringCents!!.coerceIn(-50f, 50f),
                matchedString = matchedString,
            )
        } else {
            PitchReading(
                frequencyHz = frequencyHz,
                confidence = confidence,
                rmsDb = rmsDb,
                noteName = chromaticNote,
                octave = chromaticOctave,
                centsOffset = chromaticCents.coerceIn(-50f, 50f),
                matchedString = matchedString,
            )
        }
    }
}
