package io.appfactory.fretpulse.domain.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin in-place Radix-2 Cooley-Tukey FFT/IFFT and windowing utilities.
 */
object FftProcessor {
    fun hannWindow(size: Int): FloatArray = FloatArray(size) { n ->
        if (size <= 1) 1f else (0.5 * (1.0 - cos(2.0 * PI * n / (size - 1)))).toFloat()
    }

    fun fft(real: FloatArray, imag: FloatArray) {
        transform(real, imag, inverse = false)
    }

    fun ifft(real: FloatArray, imag: FloatArray) {
        transform(real, imag, inverse = true)
    }

    fun magnitudeSpectrum(real: FloatArray, imag: FloatArray): FloatArray {
        val half = real.size / 2 + 1
        return FloatArray(half) { i ->
            val r = real[i]
            val im = imag[i]
            sqrt(r * r + im * im)
        }
    }

    private fun transform(real: FloatArray, imag: FloatArray, inverse: Boolean) {
        val n = real.size
        require(n > 0 && (n and (n - 1)) == 0) { "FFT size must be a power of 2, got $n" }
        require(imag.size == n) { "Imaginary buffer size must match real buffer size" }

        bitReversePermute(real, imag)

        var len = 2
        val sign = if (inverse) 1.0 else -1.0
        while (len <= n) {
            val halfLen = len / 2
            val angleStep = sign * 2.0 * PI / len
            val wLenReal = cos(angleStep)
            val wLenImag = sin(angleStep)
            var i = 0
            while (i < n) {
                var wReal = 1.0
                var wImag = 0.0
                for (j in 0 until halfLen) {
                    val evenIdx = i + j
                    val oddIdx = i + j + halfLen
                    val uReal = real[evenIdx].toDouble()
                    val uImag = imag[evenIdx].toDouble()
                    val vReal = real[oddIdx] * wReal - imag[oddIdx] * wImag
                    val vImag = real[oddIdx] * wImag + imag[oddIdx] * wReal
                    real[evenIdx] = (uReal + vReal).toFloat()
                    imag[evenIdx] = (uImag + vImag).toFloat()
                    real[oddIdx] = (uReal - vReal).toFloat()
                    imag[oddIdx] = (uImag - vImag).toFloat()

                    val nextWReal = wReal * wLenReal - wImag * wLenImag
                    wImag = wReal * wLenImag + wImag * wLenReal
                    wReal = nextWReal
                }
                i += len
            }
            len = len shl 1
        }

        if (inverse) {
            val invN = 1f / n
            for (k in 0 until n) {
                real[k] *= invN
                imag[k] *= invN
            }
        }
    }

    private fun bitReversePermute(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]
                real[i] = real[j]
                real[j] = tr
                val ti = imag[i]
                imag[i] = imag[j]
                imag[j] = ti
            }
        }
    }
}
