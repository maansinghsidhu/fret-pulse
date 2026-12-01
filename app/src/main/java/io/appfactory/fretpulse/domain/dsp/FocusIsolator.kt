package io.appfactory.fretpulse.domain.dsp

import io.appfactory.fretpulse.domain.model.FocusMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class BiquadCoeffs(val b0: Double, val b1: Double, val b2: Double, val a1: Double, val a2: Double)

/**
 * Applies Mid-Side, Biquad IIR Filtering, and STFT HPSS Focus Modes on stereo audio offline.
 */
object FocusIsolator {
    fun apply(audio: StereoAudioData, mode: FocusMode, precomputedHpss: HpssResult? = null): StereoAudioData =
        when (mode) {
            FocusMode.FULL_MIX -> audio
            FocusMode.CENTER_SOLO -> isolateCenterSolo(audio)
            FocusMode.BACKING_TRACK -> attenuateCenterPreserveBass(audio)
            FocusMode.HARMONIC_SOLO -> {
                val hpss = precomputedHpss ?: HpssSeparator.separateMono(audio.toMono())
                StereoAudioData(audio.sampleRate, hpss.harmonic.copyOf(), hpss.harmonic.copyOf())
            }
            FocusMode.PERCUSSIVE_SOLO -> {
                val hpss = precomputedHpss ?: HpssSeparator.separateMono(audio.toMono())
                StereoAudioData(audio.sampleRate, hpss.percussive.copyOf(), hpss.percussive.copyOf())
            }
            FocusMode.BASS_FOCUS -> isolateBass(audio)
        }

    private fun isolateCenterSolo(audio: StereoAudioData): StereoAudioData {
        val mid = FloatArray(audio.frameCount) { i -> 0.5f * (audio.left[i] + audio.right[i]) }
        val hp = biquadHighPass(mid, audio.sampleRate, cutoffHz = 220f, q = 0.707f)
        val bp = biquadLowPass(hp, audio.sampleRate, cutoffHz = 4_800f, q = 0.707f)
        val boosted = FloatArray(bp.size) { i -> (bp[i] * 1.15f).coerceIn(-1f, 1f) }
        return StereoAudioData(audio.sampleRate, boosted, boosted.copyOf())
    }

    private fun attenuateCenterPreserveBass(audio: StereoAudioData): StereoAudioData {
        val mono = audio.toMono()
        val lowBass = biquadLowPass(mono, audio.sampleRate, cutoffHz = 180f, q = 0.707f)
        val outLeft = FloatArray(audio.frameCount)
        val outRight = FloatArray(audio.frameCount)
        for (i in 0 until audio.frameCount) {
            val side = 0.5f * (audio.left[i] - audio.right[i])
            val bass = lowBass[i] * 0.85f
            outLeft[i] = (side * 1.35f + bass).coerceIn(-1f, 1f)
            outRight[i] = (-side * 1.35f + bass).coerceIn(-1f, 1f)
        }
        return StereoAudioData(audio.sampleRate, outLeft, outRight)
    }

    private fun isolateBass(audio: StereoAudioData): StereoAudioData {
        val mono = audio.toMono()
        val pass1 = biquadLowPass(mono, audio.sampleRate, cutoffHz = 260f, q = 0.707f)
        val pass2 = biquadLowPass(pass1, audio.sampleRate, cutoffHz = 260f, q = 0.707f)
        val gained = FloatArray(pass2.size) { i -> (pass2[i] * 1.25f).coerceIn(-1f, 1f) }
        return StereoAudioData(audio.sampleRate, gained, gained.copyOf())
    }

    private fun biquadLowPass(input: FloatArray, sampleRate: Int, cutoffHz: Float, q: Float): FloatArray {
        val w0 = 2.0 * PI * cutoffHz / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha
        return runBiquad(
            input,
            BiquadCoeffs(
                b0 = ((1.0 - cosW0) / 2.0) / a0,
                b1 = (1.0 - cosW0) / a0,
                b2 = ((1.0 - cosW0) / 2.0) / a0,
                a1 = (-2.0 * cosW0) / a0,
                a2 = (1.0 - alpha) / a0,
            ),
        )
    }

    private fun biquadHighPass(input: FloatArray, sampleRate: Int, cutoffHz: Float, q: Float): FloatArray {
        val w0 = 2.0 * PI * cutoffHz / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha
        return runBiquad(
            input,
            BiquadCoeffs(
                b0 = ((1.0 + cosW0) / 2.0) / a0,
                b1 = (-(1.0 + cosW0)) / a0,
                b2 = ((1.0 + cosW0) / 2.0) / a0,
                a1 = (-2.0 * cosW0) / a0,
                a2 = (1.0 - alpha) / a0,
            ),
        )
    }

    private fun runBiquad(input: FloatArray, coeffs: BiquadCoeffs): FloatArray {
        val out = FloatArray(input.size)
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        for (i in input.indices) {
            val x0 = input[i].toDouble()
            val y0 = coeffs.b0 * x0 + coeffs.b1 * x1 + coeffs.b2 * x2 - coeffs.a1 * y1 - coeffs.a2 * y2
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0
            out[i] = y0.toFloat().coerceIn(-1f, 1f)
        }
        return out
    }

    fun computeRmsEnergy(samples: FloatArray): Float {
        if (samples.isEmpty()) return 0f
        var sum = 0.0
        for (s in samples) sum += s * s
        return sqrt(sum / samples.size).toFloat()
    }
}
