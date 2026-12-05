package io.appfactory.fretpulse.domain.dsp

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

data class StereoAudioData(val sampleRate: Int, val left: FloatArray, val right: FloatArray) {
    val frameCount: Int get() = left.size
    val durationMs: Long get() = if (sampleRate <= 0) 0L else (frameCount * 1_000L) / sampleRate

    fun toMono(): FloatArray = FloatArray(frameCount) { i -> 0.5f * (left[i] + right[i]) }
}

private data class WavHeaderInfo(
    val channels: Int,
    val sampleRate: Int,
    val bitsPerSample: Int,
    val dataOffset: Long,
    val dataSize: Long,
)

object WaveformMath {
    const val DEFAULT_SAMPLE_RATE = 44_100
    const val WAVEFORM_BUCKETS = 96
    private const val MAX_WAV_FRAMES = 40_000_000L
    private const val MAX_WAV_CHANNELS = 8

    fun computeEnvelope(mono: FloatArray, buckets: Int = WAVEFORM_BUCKETS): List<Float> {
        if (mono.isEmpty() || buckets <= 0) return List(buckets.coerceAtLeast(1)) { 0.1f }
        val result = ArrayList<Float>(buckets)
        val step = mono.size.toDouble() / buckets
        var maxPeak = 0.001f
        val raw = FloatArray(buckets)
        for (b in 0 until buckets) {
            val start = (b * step).toInt().coerceIn(0, mono.lastIndex)
            val end = ((b + 1) * step).toInt().coerceIn(start + 1, mono.size)
            var peak = 0f
            for (i in start until end) {
                val sample = mono[i]
                val v = if (sample.isFinite()) abs(sample) else 0f
                if (v > peak) peak = v
            }
            raw[b] = peak
            if (peak > maxPeak) maxPeak = peak
        }
        val norm = 1f / maxPeak
        for (b in 0 until buckets) {
            val scaled = raw[b] * norm
            result += if (scaled.isFinite()) scaled.coerceIn(0.05f, 1f) else 0.05f
        }
        return result
    }

    fun peaksToCsv(peaks: List<Float>): String = peaks.joinToString(",") {
        val safe = if (it.isFinite()) it.coerceIn(0f, 1f) else 0f
        "%.3f".format(java.util.Locale.US, safe)
    }

    fun csvToPeaks(csv: String): List<Float> = csv.split(",")
        .mapNotNull { it.trim().toFloatOrNull()?.takeIf { v -> v.isFinite() }?.coerceIn(0.03f, 1f) }
        .ifEmpty { List(WAVEFORM_BUCKETS) { 0.2f } }

    fun writeStereoWav(audio: StereoAudioData, outFile: File) {
        outFile.parentFile?.mkdirs()
        val dataSize = audio.frameCount * 4
        val header = buildWavHeader(audio.sampleRate, channels = 2, dataSize = dataSize)
        FileOutputStream(outFile).use { fos ->
            fos.write(header)
            val chunk = ByteArray(8192)
            val bb = ByteBuffer.wrap(chunk).order(ByteOrder.LITTLE_ENDIAN)
            var idx = 0
            while (idx < audio.frameCount) {
                bb.clear()
                while (idx < audio.frameCount && bb.remaining() >= 4) {
                    val l = (audio.left[idx].coerceIn(-1f, 1f) * 32_767f).toInt().toShort()
                    val r = (audio.right[idx].coerceIn(-1f, 1f) * 32_767f).toInt().toShort()
                    bb.putShort(l)
                    bb.putShort(r)
                    idx++
                }
                fos.write(chunk, 0, bb.position())
            }
        }
    }

    fun buildWavHeader(sampleRate: Int, channels: Int, dataSize: Int): ByteArray =
        ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            val byteRate = sampleRate * channels * 2
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channels * 2).toShort())
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

    fun readWav(file: File): StereoAudioData? {
        if (!file.exists() || file.length() < 44L) return null
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val info = parseWavHeader(raf)
                if (info != null && info.isSupportedPcm16()) {
                    val frames = info.dataSize / (info.channels * 2L)
                    if (frames in 1L..MAX_WAV_FRAMES) decodePcm16Frames(raf, info, frames.toInt()) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun WavHeaderInfo.isSupportedPcm16(): Boolean =
        bitsPerSample == 16 && channels in 1..MAX_WAV_CHANNELS && sampleRate in 8_000..192_000

    private fun parseWavHeader(raf: RandomAccessFile): WavHeaderInfo? {
        val fileLen = raf.length()
        if (!hasValidRiffHeader(raf, fileLen)) return null

        var pos = 12L
        var fmt = FmtSpec()
        var foundData: WavHeaderInfo? = null
        val chunkHead = ByteArray(8)

        while (pos + 8L <= fileLen && foundData == null) {
            raf.seek(pos)
            if (raf.read(chunkHead) != 8) break
            val chunkId = String(chunkHead, 0, 4, Charsets.US_ASCII)
            val size = ByteBuffer.wrap(chunkHead, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
            val payloadStart = pos + 8L
            val nextPos = payloadStart + size + (size and 1L)
            when {
                chunkId == "fmt " && size >= 16L && payloadStart + 16L <= fileLen -> {
                    fmt = readFmtSpec(raf)
                    pos = nextPos
                }
                chunkId == "data" && fmt.isPcm -> {
                    val safeSize = size.coerceAtMost(fileLen - payloadStart)
                    foundData = WavHeaderInfo(fmt.channels, fmt.sampleRate, fmt.bitsPerSample, payloadStart, safeSize)
                }
                else -> pos = maxOf(nextPos, pos + 8L)
            }
        }
        return foundData
    }

    private fun decodePcm16Frames(raf: RandomAccessFile, info: WavHeaderInfo, frames: Int): StereoAudioData {
        val frameSize = info.channels * 2
        val left = FloatArray(frames)
        val right = FloatArray(frames)
        raf.seek(info.dataOffset)

        val bufFrames = 2048
        val byteBuf = ByteArray(bufFrames * frameSize)
        val bb = ByteBuffer.wrap(byteBuf).order(ByteOrder.LITTLE_ENDIAN)
        var written = 0
        while (written < frames) {
            val toReadFrames = minOf(bufFrames, frames - written)
            val bytesNeeded = toReadFrames * frameSize
            raf.readFully(byteBuf, 0, bytesNeeded)
            bb.position(0)
            for (i in 0 until toReadFrames) {
                val l = bb.short / 32_768f
                val r = if (info.channels >= 2) bb.short / 32_768f else l
                repeat((info.channels - 2).coerceAtLeast(0)) { bb.short }
                left[written + i] = l
                right[written + i] = r
            }
            written += toReadFrames
        }
        return StereoAudioData(sampleRate = info.sampleRate, left = left, right = right)
    }

    fun encodeMonoWavBytes(samples: FloatArray, sampleRate: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val dataSize = samples.size * 2
        out.write(buildWavHeader(sampleRate, channels = 1, dataSize = dataSize))
        val pcm = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) {
            pcm.putShort((s.coerceIn(-1f, 1f) * 32_767f).toInt().toShort())
        }
        out.write(pcm.array())
        return out.toByteArray()
    }
}

private data class FmtSpec(
    val isPcm: Boolean = true,
    val channels: Int = 1,
    val sampleRate: Int = WaveformMath.DEFAULT_SAMPLE_RATE,
    val bitsPerSample: Int = 16,
)

private fun hasValidRiffHeader(raf: RandomAccessFile, fileLen: Long): Boolean {
    val riffHeader = ByteArray(12)
    return fileLen >= 44L &&
        raf.read(riffHeader) == 12 &&
        String(riffHeader, 0, 4, Charsets.US_ASCII) == "RIFF" &&
        String(riffHeader, 8, 4, Charsets.US_ASCII) == "WAVE"
}

private fun readFmtSpec(raf: RandomAccessFile): FmtSpec {
    val fmtBytes = ByteArray(16)
    raf.readFully(fmtBytes)
    val buf = ByteBuffer.wrap(fmtBytes).order(ByteOrder.LITTLE_ENDIAN)
    return FmtSpec(
        isPcm = (buf.getShort(0).toInt() and 0xFFFF) == 1,
        channels = buf.getShort(2).toInt() and 0xFFFF,
        sampleRate = buf.getInt(4),
        bitsPerSample = buf.getShort(14).toInt() and 0xFFFF,
    )
}
