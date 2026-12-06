package io.appfactory.fretpulse.platform.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import io.appfactory.fretpulse.domain.dsp.PitchDetector
import io.appfactory.fretpulse.domain.dsp.PitchReading
import io.appfactory.fretpulse.domain.model.TuningPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

sealed interface TunerMicError {
    data object Unavailable : TunerMicError

    data class StreamInterrupted(val code: Int) : TunerMicError
}

/**
 * Live 44.1kHz AudioRecord tuner capture + synthesized acoustic reference tone player.
 */
class AudioRecordTunerSource(private val pitchDetector: PitchDetector = PitchDetector(SAMPLE_RATE)) {
    private var job: Job? = null

    @SuppressLint("MissingPermission")
    fun startListening(
        scope: CoroutineScope,
        referenceA4HzProvider: () -> Float,
        activeTuningProvider: () -> TuningPreset?,
        onReading: (PitchReading?) -> Unit,
        onError: (TunerMicError) -> Unit,
    ) {
        stop()
        job = scope.launch(Dispatchers.IO) {
            val minBuf =
                AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(FRAME_SIZE * 2)

            val recorder =
                runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.UNPROCESSED,
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf * 2,
                    ).takeIf { it.state == AudioRecord.STATE_INITIALIZED }
                        ?: AudioRecord(
                            MediaRecorder.AudioSource.MIC,
                            SAMPLE_RATE,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            minBuf * 2,
                        )
                }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                onError(TunerMicError.Unavailable)
                return@launch
            }

            val shortBuf = ShortArray(HOP_SIZE)
            val ring = FloatArray(FRAME_SIZE)
            try {
                recorder.startRecording()
                var keepListening = true
                while (isActive && keepListening) {
                    val read = recorder.read(shortBuf, 0, HOP_SIZE)
                    when {
                        read > 0 -> {
                            System.arraycopy(ring, read, ring, 0, FRAME_SIZE - read)
                            val offset = FRAME_SIZE - read
                            for (i in 0 until read) {
                                ring[offset + i] = shortBuf[i] / 32_768f
                            }
                            val reading =
                                pitchDetector.detect(
                                    samples = ring,
                                    referenceA4Hz = referenceA4HzProvider(),
                                    activeTuning = activeTuningProvider(),
                                )
                            onReading(reading)
                        }
                        read < 0 -> {
                            onError(TunerMicError.StreamInterrupted(read))
                            keepListening = false
                        }
                        else -> delay(20L)
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    companion object {
        const val SAMPLE_RATE = 44_100
        private const val FRAME_SIZE = 2048
        private const val HOP_SIZE = 1024
    }
}

/**
 * Plays a warm mellow harmonic reference tone when tapping a string peg in the Tuner.
 */
class ReferenceTonePlayer {
    private var playJob: Job? = null

    fun playTone(scope: CoroutineScope, frequencyHz: Float, durationMs: Long = 1_600L) {
        stop()
        playJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 44_100
            val totalSamples = ((sampleRate * durationMs) / 1_000L).toInt()
            val pcm = ShortArray(totalSamples)
            for (i in 0 until totalSamples) {
                val t = i.toFloat() / sampleRate
                val attack = (i / 400f).coerceAtMost(1f)
                val decay = exp(-t * 2.1f)
                val wave =
                    0.65 * sin(2.0 * PI * frequencyHz * t) +
                        0.25 * sin(4.0 * PI * frequencyHz * t) +
                        0.10 * sin(6.0 * PI * frequencyHz * t)
                pcm[i] = (wave * attack * decay * 18_000.0).toInt().toShort()
            }

            val track =
                runCatching {
                    AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build(),
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build(),
                        )
                        .setBufferSizeInBytes(pcm.size * 2)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()
                }.getOrNull() ?: return@launch

            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                delay(durationMs + 40L)
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
    }
}
