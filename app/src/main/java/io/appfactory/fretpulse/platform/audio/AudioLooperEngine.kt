package io.appfactory.fretpulse.platform.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import io.appfactory.fretpulse.domain.dsp.FocusIsolator
import io.appfactory.fretpulse.domain.dsp.HpssResult
import io.appfactory.fretpulse.domain.dsp.HpssSeparator
import io.appfactory.fretpulse.domain.dsp.StereoAudioData
import io.appfactory.fretpulse.domain.dsp.WaveformMath
import io.appfactory.fretpulse.domain.dsp.WsolaTimeStretcher
import io.appfactory.fretpulse.domain.model.FocusMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

data class LooperPlaybackSnapshot(
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val loopEnabled: Boolean = true,
    val loopStartMs: Long = 0L,
    val loopEndMs: Long = 0L,
    val speedPercent: Int = 100,
    val transposeSemitones: Int = 0,
    val focusMode: FocusMode = FocusMode.FULL_MIX,
    val isProcessingFocus: Boolean = false,
)

private object LooperTrackSupport {
    const val SLICE_FRAMES = 3_600
    const val CROSSFADE_FRAMES = 160

    fun writeCrossfaded(track: AudioTrack, data: StereoAudioData, prevTailL: FloatArray, prevTailR: FloatArray): Int {
        val frames = data.frameCount
        if (frames <= 0) return 0
        val pcm = ShortArray(frames * 2)
        val fadeLen = minOf(prevTailL.size, frames / 2)
        for (i in 0 until frames) {
            var l = data.left[i]
            var r = data.right[i]
            if (i < fadeLen && fadeLen > 0) {
                val alpha = i.toFloat() / fadeLen
                l = prevTailL[i] * (1f - alpha) + l * alpha
                r = prevTailR[i] * (1f - alpha) + r * alpha
            }
            pcm[i * 2] = (l.coerceIn(-1f, 1f) * 32_767f).toInt().toShort()
            pcm[i * 2 + 1] = (r.coerceIn(-1f, 1f) * 32_767f).toInt().toShort()
        }
        return track.write(pcm, 0, pcm.size)
    }

    fun createStreamingTrack(sampleRate: Int): AudioTrack? {
        val minBuf =
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(16_384)
        return runCatching {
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
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build(),
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull()?.takeIf { it.state == AudioTrack.STATE_INITIALIZED }
    }

    fun msToFrame(ms: Long, sampleRate: Int, maxFrames: Int): Int {
        if (maxFrames <= 0) return 0
        return ((ms / 1_000.0) * sampleRate).roundToInt().coerceIn(0, maxFrames - 1)
    }
}

/**
 * Offline A-B Practice Looper engine combining real-time WSOLA time-stretching (0.35x-1.50x),
 * pitch-shifting (+/-12 semitones), and Mid-Side/Biquad/HPSS focus isolation.
 */
class AudioLooperEngine {
    private val _snapshot = MutableStateFlow(LooperPlaybackSnapshot())
    val snapshot: StateFlow<LooperPlaybackSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var rawAudio: StereoAudioData? = null

    @Volatile
    private var processedFocusAudio: StereoAudioData? = null

    @Volatile
    private var cachedHpss: HpssResult? = null

    @Volatile
    private var currentFrame: Int = 0

    @Volatile
    private var focusGeneration: Long = 0L

    private var playbackJob: Job? = null
    private var focusJob: Job? = null

    fun currentAudioData(): StereoAudioData? = rawAudio

    fun clear() {
        pause()
        focusJob?.cancel()
        focusJob = null
        focusGeneration++
        rawAudio = null
        processedFocusAudio = null
        cachedHpss = null
        currentFrame = 0
        _snapshot.value = LooperPlaybackSnapshot()
    }

    suspend fun loadWavFile(path: String): StereoAudioData? = withContext(Dispatchers.IO) {
        clear()
        val data = WaveformMath.readWav(File(path))
        if (data != null && data.frameCount > 0) {
            rawAudio = data
            processedFocusAudio = data
            cachedHpss = null
            currentFrame = 0
            _snapshot.value =
                LooperPlaybackSnapshot(
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = data.durationMs.coerceAtLeast(1L),
                    loopEnabled = true,
                    loopStartMs = 0L,
                    loopEndMs = data.durationMs.coerceAtLeast(1L),
                    speedPercent = 100,
                    transposeSemitones = 0,
                    focusMode = FocusMode.FULL_MIX,
                    isProcessingFocus = false,
                )
            data
        } else {
            null
        }
    }

    fun updateParameters(
        loopStartMs: Long? = null,
        loopEndMs: Long? = null,
        loopEnabled: Boolean? = null,
        speedPercent: Int? = null,
        transposeSemitones: Int? = null,
    ) {
        _snapshot.update { cur ->
            val dur = cur.durationMs.coerceAtLeast(1L)
            val minGap = minOf(250L, dur)
            val maxStart = (dur - minGap).coerceAtLeast(0L)
            val safeStart = (loopStartMs ?: cur.loopStartMs).coerceIn(0L, maxStart)
            val minEnd = (safeStart + minGap).coerceAtMost(dur)
            val safeEnd = (loopEndMs ?: cur.loopEndMs).coerceIn(minEnd, dur)
            cur.copy(
                loopStartMs = safeStart,
                loopEndMs = safeEnd,
                loopEnabled = loopEnabled ?: cur.loopEnabled,
                speedPercent = (speedPercent ?: cur.speedPercent).coerceIn(35, 150),
                transposeSemitones = (transposeSemitones ?: cur.transposeSemitones).coerceIn(-12, 12),
            )
        }
    }

    fun seekTo(positionMs: Long) {
        val audio = rawAudio ?: return
        if (audio.frameCount <= 0) return
        val dur = audio.durationMs.coerceAtLeast(1L)
        val clamped = positionMs.coerceIn(0L, dur)
        currentFrame = ((clamped / 1_000.0) * audio.sampleRate).roundToInt().coerceIn(0, audio.frameCount - 1)
        _snapshot.update { it.copy(positionMs = clamped) }
    }

    fun setFocusMode(scope: CoroutineScope, mode: FocusMode) {
        val base = rawAudio
        _snapshot.update { it.copy(focusMode = mode) }
        if (base == null) return
        focusJob?.cancel()
        val gen = ++focusGeneration
        if (mode == FocusMode.FULL_MIX) {
            processedFocusAudio = base
            _snapshot.update { it.copy(isProcessingFocus = false) }
            return
        }
        focusJob =
            scope.launch(Dispatchers.Default) {
                _snapshot.update { it.copy(isProcessingFocus = true) }
                try {
                    val hpss =
                        if (mode == FocusMode.HARMONIC_SOLO || mode == FocusMode.PERCUSSIVE_SOLO) {
                            cachedHpss ?: HpssSeparator.separateMono(base.toMono()).also { cachedHpss = it }
                        } else {
                            null
                        }
                    processedFocusAudio = FocusIsolator.apply(base, mode, hpss)
                } finally {
                    if (focusGeneration == gen) {
                        _snapshot.update { it.copy(isProcessingFocus = false) }
                    }
                }
            }
    }

    fun start(scope: CoroutineScope, onLoopWrapped: () -> Unit) {
        if (rawAudio == null || playbackJob?.isActive == true) return
        _snapshot.update { it.copy(isPlaying = true) }
        playbackJob =
            scope.launch(Dispatchers.IO) {
                val sampleRate = rawAudio?.sampleRate ?: WaveformMath.DEFAULT_SAMPLE_RATE
                val track = LooperTrackSupport.createStreamingTrack(sampleRate)
                if (track == null) {
                    runHeadlessLoop(
                        snapshot = _snapshot,
                        sampleRateProvider = { rawAudio?.sampleRate ?: WaveformMath.DEFAULT_SAMPLE_RATE },
                        frameCountProvider = { (rawAudio?.frameCount ?: 1).coerceAtLeast(1) },
                        onFrameUpdate = { currentFrame = it },
                        onLoopWrapped = onLoopWrapped,
                    )
                } else {
                    try {
                        runAudioLoop(track, onLoopWrapped)
                    } finally {
                        runCatching { track.stop() }
                        runCatching { track.release() }
                    }
                }
            }
    }

    fun pause() {
        playbackJob?.cancel()
        playbackJob = null
        _snapshot.update { it.copy(isPlaying = false) }
    }

    private suspend fun runAudioLoop(track: AudioTrack, onLoopWrapped: () -> Unit) {
        var prevTailL = FloatArray(0)
        var prevTailR = FloatArray(0)
        track.play()

        var running = true
        while (kotlinx.coroutines.currentCoroutineContext().isActive && running) {
            val audio = processedFocusAudio ?: rawAudio
            if (audio == null || audio.frameCount < 32) {
                _snapshot.update { it.copy(isPlaying = false) }
                running = false
            } else {
                val step = runCatching { stepAudioSlice(track, audio, prevTailL, prevTailR, onLoopWrapped) }.getOrNull()
                if (step == null) {
                    _snapshot.update { it.copy(isPlaying = false) }
                    running = false
                } else {
                    prevTailL = step.first
                    prevTailR = step.second
                }
            }
        }
    }

    private fun stepAudioSlice(
        track: AudioTrack,
        audio: StereoAudioData,
        prevTailL: FloatArray,
        prevTailR: FloatArray,
        onLoopWrapped: () -> Unit,
    ): Pair<FloatArray, FloatArray>? {
        val snap = _snapshot.value
        val maxFrame = audio.frameCount
        val loopStartFrame = LooperTrackSupport.msToFrame(snap.loopStartMs, audio.sampleRate, maxFrame)
        val rawEndFrame = LooperTrackSupport.msToFrame(snap.loopEndMs, audio.sampleRate, maxFrame) + 1
        val loopEndFrame = rawEndFrame.coerceIn((loopStartFrame + 1).coerceAtMost(maxFrame), maxFrame)

        if (!snap.loopEnabled && currentFrame >= maxFrame - 32) {
            currentFrame = 0
            _snapshot.update { it.copy(isPlaying = false, positionMs = 0L) }
            return null
        }

        val clampedFrame =
            if (snap.loopEnabled) {
                if (currentFrame < loopStartFrame || currentFrame >= loopEndFrame) loopStartFrame else currentFrame
            } else {
                currentFrame.coerceIn(0, maxFrame - 1)
            }

        val boundEnd = if (snap.loopEnabled) loopEndFrame else maxFrame
        val sliceEnd = (clampedFrame + LooperTrackSupport.SLICE_FRAMES).coerceIn(clampedFrame + 1, boundEnd)
        val slice =
            StereoAudioData(
                sampleRate = audio.sampleRate,
                left = audio.left.copyOfRange(clampedFrame, sliceEnd),
                right = audio.right.copyOfRange(clampedFrame, sliceEnd),
            )
        val transformed =
            WsolaTimeStretcher.processStereo(
                audio = slice,
                speedRatio = snap.speedPercent / 100f,
                transposeSemitones = snap.transposeSemitones,
            )
        val writeCount =
            if (transformed.frameCount > 0) {
                LooperTrackSupport.writeCrossfaded(track, transformed, prevTailL, prevTailR)
            } else {
                -1
            }
        var nextTail: Pair<FloatArray, FloatArray>? = null
        if (writeCount >= 0) {
            currentFrame = sliceEnd
            if (snap.loopEnabled && currentFrame >= loopEndFrame) {
                currentFrame = loopStartFrame
                onLoopWrapped()
            }
            val posMs = ((currentFrame * 1_000L) / audio.sampleRate).coerceIn(0L, audio.durationMs)
            _snapshot.update { it.copy(positionMs = posMs) }

            val overlap = minOf(LooperTrackSupport.CROSSFADE_FRAMES, transformed.frameCount / 4)
            nextTail =
                transformed.left.copyOfRange(transformed.frameCount - overlap, transformed.frameCount) to
                transformed.right.copyOfRange(transformed.frameCount - overlap, transformed.frameCount)
        }
        return nextTail
    }
}

private suspend fun runHeadlessLoop(
    snapshot: MutableStateFlow<LooperPlaybackSnapshot>,
    sampleRateProvider: () -> Int,
    frameCountProvider: () -> Int,
    onFrameUpdate: (Int) -> Unit,
    onLoopWrapped: () -> Unit,
) {
    var keepRunning = true
    while (kotlinx.coroutines.currentCoroutineContext().isActive && keepRunning) {
        delay(80L)
        val snap = snapshot.value
        val dur = snap.durationMs.coerceAtLeast(1L)
        val advanceMs = (80L * snap.speedPercent / 100L).coerceAtLeast(20L)
        var nextPos = snap.positionMs + advanceMs
        if (snap.loopEnabled && nextPos >= snap.loopEndMs) {
            nextPos = snap.loopStartMs
            onLoopWrapped()
        } else if (!snap.loopEnabled && nextPos >= dur) {
            snapshot.update { it.copy(isPlaying = false, positionMs = 0L) }
            keepRunning = false
        }
        if (keepRunning) {
            val sr = sampleRateProvider()
            val maxF = frameCountProvider()
            onFrameUpdate(((nextPos / 1_000.0) * sr).roundToInt().coerceIn(0, maxF - 1))
            snapshot.update { it.copy(positionMs = nextPos) }
        }
    }
}
