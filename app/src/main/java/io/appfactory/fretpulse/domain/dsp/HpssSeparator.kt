package io.appfactory.fretpulse.domain.dsp

import kotlin.math.sqrt

data class HpssResult(val harmonic: FloatArray, val percussive: FloatArray)

private data class BlockStft(
    val frameCount: Int,
    val real: Array<FloatArray>,
    val imag: Array<FloatArray>,
    val mag: Array<FloatArray>,
)

private class HpssBuffers(
    val mono: FloatArray,
    val frameStarts: IntArray,
    val harmOut: FloatArray,
    val percOut: FloatArray,
    val winNorm: FloatArray,
)

private class FrameScratch(fftSize: Int, timeHalf: Int, freqHalf: Int) {
    val timeScratch = FloatArray(timeHalf * 2 + 1)
    val freqScratch = FloatArray(freqHalf * 2 + 1)
    val hReal = FloatArray(fftSize)
    val hImag = FloatArray(fftSize)
    val pReal = FloatArray(fftSize)
    val pImag = FloatArray(fftSize)
}

/**
 * Memory-bounded STFT Harmonic-Percussive Source Separation (Fitzgerald, 2010):
 * processes audio in sliding blocks (~3 seconds per block) so even 10-minute songs
 * stay under ~6 MB peak heap instead of materializing full-song 2D STFT tables.
 */
object HpssSeparator {
    private const val FFT_SIZE = 1024
    private const val HOP_SIZE = 256
    private const val TIME_MEDIAN_HALF = 6
    private const val FREQ_MEDIAN_HALF = 6
    private const val BLOCK_CORE_FRAMES = 384
    private val WINDOW = FftProcessor.hannWindow(FFT_SIZE)

    fun separateMono(mono: FloatArray): HpssResult {
        if (mono.size < FFT_SIZE) {
            return HpssResult(harmonic = mono.copyOf(), percussive = FloatArray(mono.size))
        }

        val frameStarts = buildFrameStarts(mono.size)
        val totalFrames = frameStarts.size
        val buffers =
            HpssBuffers(
                mono = mono,
                frameStarts = frameStarts,
                harmOut = FloatArray(mono.size),
                percOut = FloatArray(mono.size),
                winNorm = FloatArray(mono.size),
            )
        val scratch = FrameScratch(FFT_SIZE, TIME_MEDIAN_HALF, FREQ_MEDIAN_HALF)

        var coreStart = 0
        while (coreStart < totalFrames) {
            val coreEnd = (coreStart + BLOCK_CORE_FRAMES).coerceAtMost(totalFrames)
            val ctxStart = (coreStart - TIME_MEDIAN_HALF).coerceAtLeast(0)
            val ctxEnd = (coreEnd + TIME_MEDIAN_HALF).coerceAtMost(totalFrames)
            processBlock(buffers, scratch, coreStart until coreEnd, ctxStart until ctxEnd)
            coreStart = coreEnd
        }

        normalizeBuffer(buffers.harmOut, buffers.winNorm)
        normalizeBuffer(buffers.percOut, buffers.winNorm)
        return HpssResult(harmonic = buffers.harmOut, percussive = buffers.percOut)
    }

    private fun processBlock(buffers: HpssBuffers, scratch: FrameScratch, coreRange: IntRange, ctxRange: IntRange) {
        val ctxStart = ctxRange.first
        val count = ctxRange.last - ctxRange.first + 1
        val numBins = FFT_SIZE / 2 + 1
        val stft =
            BlockStft(
                frameCount = count,
                real = Array(count) { FloatArray(FFT_SIZE) },
                imag = Array(count) { FloatArray(FFT_SIZE) },
                mag = Array(count) { FloatArray(numBins) },
            )
        for (localT in 0 until count) {
            val start = buffers.frameStarts[ctxStart + localT]
            val re = stft.real[localT]
            val im = stft.imag[localT]
            for (i in 0 until FFT_SIZE) {
                val idx = start + i
                re[i] = if (idx < buffers.mono.size) buffers.mono[idx] * WINDOW[i] else 0f
                im[i] = 0f
            }
            FftProcessor.fft(re, im)
            for (k in 0 until numBins) {
                stft.mag[localT][k] = sqrt(re[k] * re[k] + im[k] * im[k])
            }
        }

        for (globalT in coreRange) {
            reconstructSingleFrame(
                stft = stft,
                localT = globalT - ctxStart,
                sampleStart = buffers.frameStarts[globalT],
                scratch = scratch,
                buffers = buffers,
            )
        }
    }

    private fun reconstructSingleFrame(
        stft: BlockStft,
        localT: Int,
        sampleStart: Int,
        scratch: FrameScratch,
        buffers: HpssBuffers,
    ) {
        val numBins = FFT_SIZE / 2 + 1
        val tStart = (localT - TIME_MEDIAN_HALF).coerceAtLeast(0)
        val tEnd = (localT + TIME_MEDIAN_HALF).coerceAtMost(stft.frameCount - 1)
        val re = stft.real[localT]
        val im = stft.imag[localT]

        for (k in 0 until numBins) {
            var tCount = 0
            for (ti in tStart..tEnd) scratch.timeScratch[tCount++] = stft.mag[ti][k]
            val harm = medianOfPrefix(scratch.timeScratch, tCount)

            val fStart = (k - FREQ_MEDIAN_HALF).coerceAtLeast(0)
            val fEnd = (k + FREQ_MEDIAN_HALF).coerceAtMost(numBins - 1)
            var fCount = 0
            for (fi in fStart..fEnd) scratch.freqScratch[fCount++] = stft.mag[localT][fi]
            val perc = medianOfPrefix(scratch.freqScratch, fCount)

            val h2 = harm * harm
            val p2 = perc * perc
            val denom = h2 + p2 + 1e-12f
            val mH = h2 / denom
            val mP = p2 / denom

            scratch.hReal[k] = re[k] * mH
            scratch.hImag[k] = im[k] * mH
            scratch.pReal[k] = re[k] * mP
            scratch.pImag[k] = im[k] * mP

            if (k in 1 until (FFT_SIZE / 2)) {
                val mirror = FFT_SIZE - k
                scratch.hReal[mirror] = scratch.hReal[k]
                scratch.hImag[mirror] = -scratch.hImag[k]
                scratch.pReal[mirror] = scratch.pReal[k]
                scratch.pImag[mirror] = -scratch.pImag[k]
            }
        }

        FftProcessor.ifft(scratch.hReal, scratch.hImag)
        FftProcessor.ifft(scratch.pReal, scratch.pImag)

        val limit = minOf(FFT_SIZE, buffers.harmOut.size - sampleStart)
        for (i in 0 until limit) {
            val dst = sampleStart + i
            val w = WINDOW[i]
            buffers.harmOut[dst] += scratch.hReal[i] * w
            buffers.percOut[dst] += scratch.pReal[i] * w
            buffers.winNorm[dst] += w * w
        }
    }

    private fun buildFrameStarts(sampleCount: Int): IntArray {
        val starts = ArrayList<Int>((sampleCount / HOP_SIZE) + 2)
        var pos = 0
        while (pos + FFT_SIZE <= sampleCount) {
            starts += pos
            pos += HOP_SIZE
        }
        if (starts.isEmpty()) starts += 0
        return starts.toIntArray()
    }

    private fun normalizeBuffer(buf: FloatArray, winNorm: FloatArray) {
        for (i in buf.indices) {
            val n = winNorm[i]
            if (n > 1e-4f) {
                buf[i] = (buf[i] / n).coerceIn(-1f, 1f)
            }
        }
    }

    private fun medianOfPrefix(arr: FloatArray, count: Int): Float {
        arr.sort(0, count)
        return arr[count / 2]
    }
}
