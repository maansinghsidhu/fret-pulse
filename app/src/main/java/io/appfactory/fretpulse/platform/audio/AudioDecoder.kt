package io.appfactory.fretpulse.platform.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import io.appfactory.fretpulse.domain.dsp.StereoAudioData
import io.appfactory.fretpulse.domain.dsp.WaveformMath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class ImportedAudioAsset(
    val title: String,
    val wavFile: File,
    val durationMs: Long,
    val waveformPeaks: List<Float>,
)

private class CodecStreamState(
    var srcRate: Int,
    var srcChannels: Int,
    var pcmEncoding: Int,
    val fos: FileOutputStream,
    val estTargetFrames: Long,
) {
    val peaksAccum = FloatArray(WaveformMath.WAVEFORM_BUCKETS)
    var totalWrittenFrames: Long = 0L
    var srcCursor: Double = 0.0
}

/**
 * Streaming offline MediaExtractor + MediaCodec audio importer:
 * decodes WAV/MP3/M4A/OGG/FLAC directly to a 44.1kHz stereo PCM16 WAV file on disk
 * with bounded heap usage and stall/encoding guards.
 */
class AudioDecoder(private val context: Context) {
    suspend fun importAudioUri(uri: Uri, targetWavFile: File): Result<ImportedAudioAsset> =
        withContext(Dispatchers.IO) {
            val result =
                runCatching {
                    val title = resolveDisplayName(uri)
                    val temp = File.createTempFile("fp_import_", ".audio", context.cacheDir)
                    try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(temp).use { out ->
                                copyStreamBounded(input, out, MAX_IMPORT_BYTES)
                            }
                        } ?: error("Unable to read selected audio file.")

                        val wavAudio = WaveformMath.readWav(temp)
                        if (wavAudio != null) {
                            val normalized = resampleStereoIfNeeded(wavAudio, WaveformMath.DEFAULT_SAMPLE_RATE)
                            WaveformMath.writeStereoWav(normalized, targetWavFile)
                            ImportedAudioAsset(
                                title = title,
                                wavFile = targetWavFile,
                                durationMs = normalized.durationMs,
                                waveformPeaks = WaveformMath.computeEnvelope(normalized.toMono()),
                            )
                        } else {
                            streamDecodeToTargetWav(title, temp, targetWavFile)
                        }
                    } finally {
                        temp.delete()
                    }
                }
            val failure = result.exceptionOrNull()
            if (failure != null) {
                targetWavFile.delete()
                if (failure is CancellationException) throw failure
            }
            result
        }

    private fun copyStreamBounded(input: InputStream, out: OutputStream, maxBytes: Long) {
        val buffer = ByteArray(8_192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) {
                error("Selected audio file exceeds ${maxBytes / (1024 * 1024)} MB limit.")
            }
            out.write(buffer, 0, read)
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        val raw =
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: uri.lastPathSegment ?: "Practice Track"
        return raw.substringBeforeLast('.').replace('_', ' ').trim().ifBlank { "Practice Track" }
    }

    private fun streamDecodeToTargetWav(title: String, srcFile: File, targetWavFile: File): ImportedAudioAsset {
        targetWavFile.parentFile?.mkdirs()
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(srcFile.absolutePath)
            val trackIndex = selectAudioTrack(extractor) ?: error("No audio track found in file.")
            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: error("Unknown audio MIME type.")
            val initRate =
                if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceIn(8_000, 192_000)
                } else {
                    WaveformMath.DEFAULT_SAMPLE_RATE
                }
            val initCh =
                if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 8)
                } else {
                    2
                }
            val initEnc =
                if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                    format.getInteger(MediaFormat.KEY_PCM_ENCODING)
                } else {
                    AudioFormat.ENCODING_PCM_16BIT
                }
            val estDurationUs =
                if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    format.getLong(MediaFormat.KEY_DURATION)
                } else {
                    120_000_000L
                }
            val estTargetFrames = ((estDurationUs / 1_000_000.0) * WaveformMath.DEFAULT_SAMPLE_RATE).toLong()
                .coerceAtLeast(1L)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            lateinit var state: CodecStreamState
            FileOutputStream(targetWavFile).use { fos ->
                fos.write(WaveformMath.buildWavHeader(WaveformMath.DEFAULT_SAMPLE_RATE, 2, 0))
                state = CodecStreamState(initRate, initCh, initEnc, fos, estTargetFrames)
                drainToStream(codec, extractor, state)
            }
            require(state.totalWrittenFrames > 0L) { "No decodable audio frames found." }
            patchWavSizes(targetWavFile, state.totalWrittenFrames * 4L)
            val durMs = (state.totalWrittenFrames * 1_000L) / WaveformMath.DEFAULT_SAMPLE_RATE
            val peaks = normalizePeaks(state.peaksAccum)
            return ImportedAudioAsset(title, targetWavFile, durMs, peaks)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun drainToStream(codec: MediaCodec, extractor: MediaExtractor, state: CodecStreamState) {
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var stallCount = 0

        while (!outputDone && state.totalWrittenFrames < MAX_TARGET_FRAMES) {
            if (!inputDone) inputDone = feedInput(codec, extractor)
            val outIndex = codec.dequeueOutputBuffer(info, TIMEOUT_US)
            when {
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    stallCount++
                    if (stallCount > MAX_STALL_ITERATIONS) {
                        error("Audio decoder stalled on malformed or unsupported stream.")
                    }
                    applyOutputFormatChanged(codec.outputFormat, state)
                }
                outIndex >= 0 -> {
                    stallCount = 0
                    val outBuf = codec.getOutputBuffer(outIndex)
                    if (outBuf != null && info.size > 0) {
                        writeConvertedChunk(outBuf, info, state)
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                }
                else -> {
                    // Counts INFO_TRY_AGAIN_LATER, INFO_OUTPUT_BUFFERS_CHANGED, and any unknown negative status
                    stallCount++
                    if (stallCount > MAX_STALL_ITERATIONS) {
                        error("Audio decoder stalled on malformed or unsupported stream.")
                    }
                }
            }
        }
    }

    private fun applyOutputFormatChanged(fmt: MediaFormat, state: CodecStreamState) {
        if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            state.srcRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceIn(8_000, 192_000)
        }
        if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            state.srcChannels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 8)
        }
        if (fmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
            state.pcmEncoding = fmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
        }
    }

    private fun writeConvertedChunk(buf: ByteBuffer, info: MediaCodec.BufferInfo, state: CodecStreamState) {
        val slice = buf.duplicate().apply {
            position(info.offset)
            limit(info.offset + info.size)
            order(ByteOrder.LITTLE_ENDIAN)
        }
        val (srcL, srcR) = decodePcmChannels(slice, info.size, state.srcChannels, state.pcmEncoding)
        if (srcL.isEmpty()) return

        val ratio = state.srcRate.toDouble() / WaveformMath.DEFAULT_SAMPLE_RATE
        val outBytes = ByteArray(((srcL.size / ratio).toInt() + 4) * 4)
        val outBb = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)
        val peaksAccum = state.peaksAccum

        while (state.srcCursor < srcL.size && state.totalWrittenFrames < MAX_TARGET_FRAMES) {
            val i0 = state.srcCursor.toInt().coerceIn(0, srcL.lastIndex)
            val i1 = (i0 + 1).coerceIn(0, srcL.lastIndex)
            val frac = (state.srcCursor - i0).toFloat()
            val l = (srcL[i0] * (1f - frac) + srcL[i1] * frac).coerceIn(-1f, 1f)
            val r = (srcR[i0] * (1f - frac) + srcR[i1] * frac).coerceIn(-1f, 1f)
            if (outBb.remaining() >= 4) {
                outBb.putShort((l * 32_767f).toInt().toShort())
                outBb.putShort((r * 32_767f).toInt().toShort())
            }
            val bucket = ((state.totalWrittenFrames * peaksAccum.size) / state.estTargetFrames)
                .toInt()
                .coerceIn(0, peaksAccum.lastIndex)
            val monoAmp = kotlin.math.abs(0.5f * (l + r))
            if (monoAmp > peaksAccum[bucket]) peaksAccum[bucket] = monoAmp
            state.totalWrittenFrames++
            state.srcCursor += ratio
        }
        state.srcCursor -= srcL.size
        state.fos.write(outBytes, 0, outBb.position())
    }

    private companion object {
        const val TIMEOUT_US = 10_000L
        const val MAX_STALL_ITERATIONS = 450
        const val MAX_TARGET_FRAMES = 44_100L * 60L * 15L
        const val MAX_IMPORT_BYTES = 100L * 1024L * 1024L
    }
}

private fun decodePcmChannels(
    slice: ByteBuffer,
    byteSize: Int,
    channels: Int,
    pcmEncoding: Int,
): Pair<FloatArray, FloatArray> {
    val bytesPerSample =
        when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> 4
            AudioFormat.ENCODING_PCM_8BIT -> 1
            else -> 2
        }
    val frames = byteSize / (bytesPerSample * channels)
    if (frames <= 0) return FloatArray(0) to FloatArray(0)
    val left = FloatArray(frames)
    val right = FloatArray(frames)
    for (i in 0 until frames) {
        var lVal = 0f
        var rVal = 0f
        for (ch in 0 until channels) {
            val sample = readSampleAsFloat(slice, pcmEncoding)
            if (ch == 0) lVal = sample
            if (ch == 1) rVal = sample
        }
        left[i] = lVal
        right[i] = if (channels >= 2) rVal else lVal
    }
    return left to right
}

private fun readSampleAsFloat(slice: ByteBuffer, encoding: Int): Float = when (encoding) {
    AudioFormat.ENCODING_PCM_FLOAT -> slice.float.coerceIn(-1f, 1f)
    AudioFormat.ENCODING_PCM_8BIT -> ((slice.get().toInt() and 0xFF) - 128) / 128f
    else -> slice.short / 32_768f
}

private fun patchWavSizes(wavFile: File, dataSize: Long) {
    val clampedData = dataSize.coerceAtMost(Int.MAX_VALUE.toLong() - 36L).toInt()
    RandomAccessFile(wavFile, "rw").use { raf ->
        val lenBuf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
        lenBuf.putInt(36 + clampedData)
        raf.seek(4L)
        raf.write(lenBuf.array())
        lenBuf.clear()
        lenBuf.putInt(clampedData)
        raf.seek(40L)
        raf.write(lenBuf.array())
    }
}

private fun normalizePeaks(raw: FloatArray): List<Float> {
    val maxVal = raw.maxOrNull()?.coerceAtLeast(0.001f) ?: 1f
    return raw.map { (it / maxVal).coerceIn(0.05f, 1f) }
}

private fun selectAudioTrack(extractor: MediaExtractor): Int? = (0 until extractor.trackCount).firstOrNull { index ->
    extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
}

private fun feedInput(codec: MediaCodec, extractor: MediaExtractor): Boolean {
    val inIndex = codec.dequeueInputBuffer(10_000L)
    val inBuf = if (inIndex >= 0) codec.getInputBuffer(inIndex) else null
    return if (inBuf == null) {
        false
    } else {
        val size = extractor.readSampleData(inBuf, 0)
        if (size < 0) {
            codec.queueInputBuffer(inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            true
        } else {
            codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
            extractor.advance()
            false
        }
    }
}

private fun resampleStereoIfNeeded(input: StereoAudioData, targetRate: Int): StereoAudioData {
    if (input.sampleRate == targetRate) return input
    val ratio = input.sampleRate.toDouble() / targetRate
    val outLen = (input.frameCount / ratio).toInt().coerceAtLeast(1)
    val outLeft = FloatArray(outLen)
    val outRight = FloatArray(outLen)
    for (i in 0 until outLen) {
        val pos = i * ratio
        val i0 = pos.toInt().coerceIn(0, input.left.lastIndex)
        val i1 = (i0 + 1).coerceIn(0, input.left.lastIndex)
        val frac = (pos - i0).toFloat()
        outLeft[i] = input.left[i0] * (1f - frac) + input.left[i1] * frac
        outRight[i] = input.right[i0] * (1f - frac) + input.right[i1] * frac
    }
    return StereoAudioData(targetRate, outLeft, outRight)
}
