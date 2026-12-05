package io.appfactory.fretpulse.domain.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure-Kotlin WSOLA (Waveform Similarity Overlap-Add) time-stretcher and pitch-shifter.
 * Supports speed ratios in [0.35, 1.50] without pitch change and pitch shifts in [-12, +12] semitones.
 */
object WsolaTimeStretcher {
    private const val FRAME_SIZE = 1024
    private const val SYNTHESIS_HOP = 512
    private const val SEARCH_TOLERANCE = 192
    private val HANN = FloatArray(FRAME_SIZE) { n ->
        (0.5 * (1.0 - cos(2.0 * PI * n / (FRAME_SIZE - 1)))).toFloat()
    }

    /**
     * Time-scales mono [input] by [speedRatio] (> 1.0 = faster, < 1.0 = slower) without changing pitch.
     */
    fun timeScaleMono(input: FloatArray, speedRatio: Float): FloatArray {
        val ratio = speedRatio.coerceIn(0.25f, 2.5f)
        if (input.size <= FRAME_SIZE || kotlin.math.abs(ratio - 1f) < 0.005f) {
            return input.copyOf()
        }

        val analysisHop = ratio * SYNTHESIS_HOP
        val estOutLen = ((input.size / ratio).roundToInt() + FRAME_SIZE).coerceAtLeast(FRAME_SIZE)
        val out = FloatArray(estOutLen)
        val norm = FloatArray(estOutLen)

        var inPos = 0.0
        var outPos = 0
        var prevBestEnd = SYNTHESIS_HOP

        while (inPos.toInt() + FRAME_SIZE < input.size && outPos + FRAME_SIZE < out.size) {
            val nominalStart = inPos.toInt()
            val bestStart =
                if (outPos == 0) {
                    nominalStart
                } else {
                    findBestOffset(input, nominalStart, prevBestEnd)
                }
            overlapAddFrame(input, bestStart, out, norm, outPos)
            prevBestEnd = (bestStart + SYNTHESIS_HOP).coerceIn(0, input.lastIndex)
            inPos += analysisHop
            outPos += SYNTHESIS_HOP
        }

        val finalLength = (outPos + SYNTHESIS_HOP).coerceAtMost(out.size)
        return normalizeOutput(out, norm, finalLength)
    }

    /**
     * Processes stereo audio for both [speedRatio] (0.35..1.50) and [transposeSemitones] (-12..+12)
     * without changing tempo on transpose or pitch on speed change.
     */
    fun processStereo(audio: StereoAudioData, speedRatio: Float, transposeSemitones: Int): StereoAudioData {
        val clampedSpeed = speedRatio.coerceIn(0.35f, 1.50f)
        val clampedSemitones = transposeSemitones.coerceIn(-12, 12)
        if (kotlin.math.abs(clampedSpeed - 1f) < 0.005f && clampedSemitones == 0) {
            return audio
        }

        val pitchFactor = 2.0.pow(clampedSemitones / 12.0).toFloat()
        // Time-stretch by speedRatio / pitchFactor, then resample by pitchFactor -> duration scales by 1/speedRatio
        val stretchFactor = (clampedSpeed / pitchFactor).coerceIn(0.25f, 2.5f)
        val stretchedLeft = timeScaleMono(audio.left, stretchFactor)
        val stretchedRight = timeScaleMono(audio.right, stretchFactor)

        val outLeft = resampleLinear(stretchedLeft, pitchFactor)
        val outRight = resampleLinear(stretchedRight, pitchFactor)
        val frames = minOf(outLeft.size, outRight.size)
        return StereoAudioData(
            sampleRate = audio.sampleRate,
            left = if (outLeft.size == frames) outLeft else outLeft.copyOf(frames),
            right = if (outRight.size == frames) outRight else outRight.copyOf(frames),
        )
    }

    fun resampleLinear(input: FloatArray, factor: Float): FloatArray {
        if (input.isEmpty() || kotlin.math.abs(factor - 1f) < 0.002f) return input.copyOf()
        val outLen = (input.size / factor).roundToInt().coerceAtLeast(1)
        return FloatArray(outLen) { i ->
            val srcPos = i * factor
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, input.lastIndex)
            val frac = srcPos - idx0
            input[idx0] * (1f - frac) + input[idx1] * frac
        }
    }

    private fun findBestOffset(input: FloatArray, nominalStart: Int, referenceStart: Int): Int {
        val minCand = (nominalStart - SEARCH_TOLERANCE).coerceAtLeast(0)
        val maxCand = (nominalStart + SEARCH_TOLERANCE).coerceAtMost(input.size - FRAME_SIZE - 1)
        val refEnd = (referenceStart + SYNTHESIS_HOP).coerceAtMost(input.size)
        val compareLen = (refEnd - referenceStart).coerceAtMost(SYNTHESIS_HOP)
        if (maxCand <= minCand || compareLen <= 16) {
            return nominalStart.coerceIn(0, (input.size - FRAME_SIZE).coerceAtLeast(0))
        }

        var bestOffset = nominalStart.coerceIn(minCand, maxCand)
        var bestScore = -1.0
        var cand = minCand
        while (cand <= maxCand) {
            var dot = 0.0
            var refEnergy = 1e-9
            var candEnergy = 1e-9
            var k = 0
            while (k < compareLen) {
                val r = input[referenceStart + k].toDouble()
                val c = input[cand + k].toDouble()
                dot += r * c
                refEnergy += r * r
                candEnergy += c * c
                k += 2
            }
            val score = dot / sqrt(refEnergy * candEnergy)
            if (score > bestScore) {
                bestScore = score
                bestOffset = cand
            }
            cand += 4
        }
        return bestOffset
    }

    private fun overlapAddFrame(input: FloatArray, inStart: Int, out: FloatArray, norm: FloatArray, outStart: Int) {
        val safeIn = inStart.coerceIn(0, (input.size - FRAME_SIZE).coerceAtLeast(0))
        for (i in 0 until FRAME_SIZE) {
            val w = HANN[i]
            out[outStart + i] += input[safeIn + i] * w
            norm[outStart + i] += w
        }
    }

    private fun normalizeOutput(out: FloatArray, norm: FloatArray, length: Int): FloatArray = FloatArray(length) { i ->
        val n = norm[i]
        if (n > 1e-4f) (out[i] / n).coerceIn(-1f, 1f) else out[i].coerceIn(-1f, 1f)
    }
}
