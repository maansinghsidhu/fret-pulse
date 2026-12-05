package io.appfactory.fretpulse.platform.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import io.appfactory.fretpulse.domain.model.BeatAccent
import io.appfactory.fretpulse.domain.model.MetronomeTickEvent
import io.appfactory.fretpulse.domain.model.Subdivision
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToLong
import kotlin.math.sin

data class MetronomeEngineConfig(
    val bpm: Int,
    val accents: List<BeatAccent>,
    val subdivision: Subdivision,
    val soundEnabled: Boolean,
    val hapticsEnabled: Boolean,
)

/**
 * Sample-exact zero-drift metronome audio + vibrator pulse engine.
 * Synthesizes woodblock click transients directly into a continuous streaming AudioTrack buffer
 * so ticks fall on exact integer sample boundaries with zero timer drift.
 */
class MetronomeAudioEngine(private val context: Context) {
    private var runJob: Job? = null

    @Volatile
    private var currentConfig =
        MetronomeEngineConfig(
            bpm = 100,
            accents = listOf(BeatAccent.ACCENT, BeatAccent.NORMAL, BeatAccent.NORMAL, BeatAccent.NORMAL),
            subdivision = Subdivision.QUARTER,
            soundEnabled = true,
            hapticsEnabled = true,
        )

    private val accentClick = buildWoodblockSample(freqHz = 1_560f, gain = 0.85f)
    private val mediumClick = buildWoodblockSample(freqHz = 1_240f, gain = 0.65f)
    private val normalClick = buildWoodblockSample(freqHz = 980f, gain = 0.52f)
    private val subClick = buildWoodblockSample(freqHz = 740f, gain = 0.30f)

    fun updateConfig(config: MetronomeEngineConfig) {
        currentConfig = config
    }

    fun start(scope: CoroutineScope, initialConfig: MetronomeEngineConfig, onTick: (MetronomeTickEvent) -> Unit) {
        stop()
        currentConfig = initialConfig
        runJob = scope.launch(Dispatchers.IO) {
            val minBuf =
                AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(CHUNK_SAMPLES * 4)

            val track =
                runCatching {
                    AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build(),
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(SAMPLE_RATE)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build(),
                        )
                        .setBufferSizeInBytes(minBuf)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                }.getOrNull()

            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { track?.release() }
                runTimerFallback(onTick)
                return@launch
            }

            try {
                streamLoop(track, onTick)
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }

    fun stop() {
        runJob?.cancel()
        runJob = null
    }

    private suspend fun streamLoop(track: AudioTrack, onTick: (MetronomeTickEvent) -> Unit) {
        val chunk = ShortArray(CHUNK_SAMPLES)
        var totalSamplesWritten = 0L
        var nextTickSample = 0L
        var stepCounter = 0L
        val pendingTicks = ArrayDeque<Pair<Long, MetronomeTickEvent>>()

        track.play()
        while (kotlinx.coroutines.currentCoroutineContext().isActive) {
            chunk.fill(0)
            val cfg = currentConfig
            val subdiv = cfg.subdivision.factor.coerceAtLeast(1)
            val samplesPerSub = ((60.0 / cfg.bpm.coerceIn(20, 320)) * SAMPLE_RATE / subdiv).roundToLong()
                .coerceAtLeast(600L)

            val chunkStart = totalSamplesWritten
            val chunkEnd = chunkStart + CHUNK_SAMPLES

            while (nextTickSample < chunkEnd) {
                val beatCount = cfg.accents.size.coerceAtLeast(1)
                val subIdx = (stepCounter % subdiv).toInt()
                val beatIdx = ((stepCounter / subdiv) % beatCount).toInt()
                val accent = cfg.accents.getOrElse(beatIdx) { BeatAccent.NORMAL }
                val effectiveAccent = if (subIdx == 0) accent else BeatAccent.NORMAL
                val sampleBuf = selectClickSample(accent, subIdx, cfg.soundEnabled)

                if (sampleBuf != null) {
                    val localOffset = (nextTickSample - chunkStart).toInt().coerceAtLeast(0)
                    mixIntoChunk(chunk, localOffset, sampleBuf)
                }

                pendingTicks.addLast(
                    nextTickSample to
                        MetronomeTickEvent(
                            beatIndex = beatIdx,
                            subdivisionIndex = subIdx,
                            accent = effectiveAccent,
                            isDownbeat = subIdx == 0 && beatIdx == 0,
                        ),
                )
                stepCounter++
                nextTickSample += samplesPerSub
            }

            val written = track.write(chunk, 0, CHUNK_SAMPLES)
            if (written < 0) break
            totalSamplesWritten += CHUNK_SAMPLES

            val playedHead = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
            while (pendingTicks.isNotEmpty() && pendingTicks.first().first <= playedHead + CHUNK_SAMPLES / 2) {
                val (_, evt) = pendingTicks.removeFirst()
                if (evt.subdivisionIndex == 0 && evt.accent != BeatAccent.MUTE && cfg.hapticsEnabled) {
                    pulseHaptic(evt.accent)
                }
                onTick(evt)
            }
        }
    }

    private suspend fun runTimerFallback(onTick: (MetronomeTickEvent) -> Unit) {
        var step = 0L
        while (kotlinx.coroutines.currentCoroutineContext().isActive) {
            val cfg = currentConfig
            val subdiv = cfg.subdivision.factor.coerceAtLeast(1)
            val beatCount = cfg.accents.size.coerceAtLeast(1)
            val subIdx = (step % subdiv).toInt()
            val beatIdx = ((step / subdiv) % beatCount).toInt()
            val accent = cfg.accents.getOrElse(beatIdx) { BeatAccent.NORMAL }
            val evt = MetronomeTickEvent(beatIdx, subIdx, accent, subIdx == 0 && beatIdx == 0)
            if (subIdx == 0 && accent != BeatAccent.MUTE && cfg.hapticsEnabled) {
                pulseHaptic(accent)
            }
            onTick(evt)
            step++
            val waitMs = ((60_000.0 / cfg.bpm.coerceIn(20, 320)) / subdiv).roundToLong().coerceAtLeast(40L)
            delay(waitMs)
        }
    }

    private fun selectClickSample(accent: BeatAccent, subIdx: Int, soundEnabled: Boolean): ShortArray? = when {
        !soundEnabled || accent == BeatAccent.MUTE -> null
        subIdx > 0 -> subClick
        accent == BeatAccent.ACCENT -> accentClick
        accent == BeatAccent.MEDIUM -> mediumClick
        else -> normalClick
    }

    private fun mixIntoChunk(chunk: ShortArray, offset: Int, sample: ShortArray) {
        val count = minOf(sample.size, chunk.size - offset)
        for (i in 0 until count) {
            val mixed = chunk[offset + i] + sample[i]
            chunk[offset + i] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun buildWoodblockSample(freqHz: Float, gain: Float): ShortArray {
        val len = 1_100
        return ShortArray(len) { i ->
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 65f)
            val tone = sin(2.0 * PI * freqHz * t) + 0.3 * sin(2.0 * PI * (freqHz * 1.52) * t)
            (tone * env * gain * 26_000.0).toInt().toShort()
        }
    }

    private fun pulseHaptic(accent: BeatAccent) {
        val vibrator = resolveVibrator() ?: return
        if (!vibrator.hasVibrator()) return
        val durationMs = if (accent == BeatAccent.ACCENT) 24L else 14L
        val amp = if (accent == BeatAccent.ACCENT) 220 else 130
        runCatching {
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amp))
        }
    }

    private fun resolveVibrator(): Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        mgr?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
        const val CHUNK_SAMPLES = 1_024
    }
}
