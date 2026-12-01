package io.appfactory.fretpulse.domain.dsp

import io.appfactory.fretpulse.domain.model.TimeSignature
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

data class DemoTrackBlueprint(
    val id: String,
    val title: String,
    val artist: String,
    val bpm: Int,
    val timeSignature: TimeSignature,
    val keySignature: String,
    val tuningId: String,
    val notes: String,
    val chordMidiRootsAndOffsets: List<Pair<Int, IntArray>>,
)

private data class SynthRenderParams(
    val startIdx: Int,
    val freqHz: Float,
    val durationSamples: Int,
    val pan: Float,
    val gain: Float,
)

/**
 * Generates genuinely musical, richly harmonic offline practice tracks via Karplus-Strong
 * plucked-string synthesis, electric bass fundamentals, and crisp percussive transients.
 */
object SynthesizedPracticeTracks {
    const val SAMPLE_RATE = 44_100

    val blueprints: List<DemoTrackBlueprint> =
        listOf(
            DemoTrackBlueprint(
                id = "demo_midnight_fingerpick",
                title = "Midnight Fingerpick",
                artist = "FretPulse Bench",
                bpm = 92,
                timeSignature = TimeSignature.FOUR_FOUR,
                keySignature = "A Minor",
                tuningId = "guitar_standard",
                notes = "Arpeggiated Am - F - C - G loop. Slow to 65% to lock thumb alternating bass.",
                chordMidiRootsAndOffsets =
                listOf(
                    45 to intArrayOf(12, 19, 24, 27, 31),
                    41 to intArrayOf(12, 19, 24, 28, 31),
                    48 to intArrayOf(12, 19, 24, 28, 31),
                    43 to intArrayOf(12, 19, 24, 28, 31),
                ),
            ),
            DemoTrackBlueprint(
                id = "demo_sunburst_groove",
                title = "Sunburst Groove",
                artist = "FretPulse Bench",
                bpm = 108,
                timeSignature = TimeSignature.FOUR_FOUR,
                keySignature = "E Major",
                tuningId = "guitar_standard",
                notes = "Syncopated E7 - A7 - B7 - E7 blues comping with crisp rimshot backbeat.",
                chordMidiRootsAndOffsets =
                listOf(
                    40 to intArrayOf(12, 19, 22, 28, 31),
                    45 to intArrayOf(12, 19, 22, 28, 31),
                    47 to intArrayOf(12, 19, 22, 28, 31),
                    40 to intArrayOf(12, 19, 22, 28, 31),
                ),
            ),
            DemoTrackBlueprint(
                id = "demo_celtic_dadgad",
                title = "Celtic DADGAD Etude",
                artist = "FretPulse Bench",
                bpm = 84,
                timeSignature = TimeSignature.SIX_EIGHT,
                keySignature = "D Major",
                tuningId = "guitar_dadgad",
                notes = "Modal Dsus4 - G - A - D acoustic phrasing tuned for DADGAD practice.",
                chordMidiRootsAndOffsets =
                listOf(
                    38 to intArrayOf(12, 19, 24, 29, 31),
                    43 to intArrayOf(12, 19, 24, 28, 31),
                    45 to intArrayOf(12, 19, 24, 28, 31),
                    38 to intArrayOf(12, 19, 24, 28, 31),
                ),
            ),
        )

    fun synthesize(blueprint: DemoTrackBlueprint): StereoAudioData {
        val beatsPerChord = blueprint.timeSignature.beatsPerBar
        val beatDurationSec = 60.0 / blueprint.bpm
        val chordSamples = (beatDurationSec * beatsPerChord * SAMPLE_RATE).toInt()
        val totalBars = blueprint.chordMidiRootsAndOffsets.size
        val totalFrames = chordSamples * totalBars

        val left = FloatArray(totalFrames)
        val right = FloatArray(totalFrames)
        val audio = StereoAudioData(SAMPLE_RATE, left, right)
        val rng = Random(blueprint.id.hashCode())

        blueprint.chordMidiRootsAndOffsets.forEachIndexed { barIdx, (bassMidi, intervals) ->
            val barStart = barIdx * chordSamples
            val stepSamples = chordSamples / beatsPerChord

            addBassNote(
                audio,
                SynthRenderParams(barStart, midiToHz(bassMidi), (stepSamples * 1.8f).toInt(), 0f, 0.34f),
            )
            if (beatsPerChord >= 4) {
                addBassNote(
                    audio,
                    SynthRenderParams(barStart + stepSamples * 2, midiToHz(bassMidi + 7), stepSamples, 0f, 0.24f),
                )
            }

            intervals.forEachIndexed { noteIdx, interval ->
                val pluckOffset = barStart + (noteIdx * (SAMPLE_RATE / 45))
                val pan = -0.35f + (noteIdx * 0.14f)
                addPluckedString(
                    audio = audio,
                    params =
                    SynthRenderParams(
                        startIdx = pluckOffset,
                        freqHz = midiToHz(bassMidi + interval),
                        durationSamples = chordSamples - (noteIdx * (SAMPLE_RATE / 50)),
                        pan = pan,
                        gain = 0.16f,
                    ),
                    rng = rng,
                )
            }

            for (beat in 0 until beatsPerChord) {
                addPercussionHit(audio, barStart + beat * stepSamples, beat % 2 == 1, rng)
            }
        }

        softLimit(left)
        softLimit(right)
        return audio
    }

    private fun addPluckedString(audio: StereoAudioData, params: SynthRenderParams, rng: Random) {
        if (params.startIdx >= audio.left.size || params.freqHz <= 20f) return
        val delayLen = (SAMPLE_RATE / params.freqHz).toInt().coerceIn(8, 2000)
        val ring = FloatArray(delayLen) { (rng.nextFloat() * 2f - 1f) * 0.8f }
        val lGain = params.gain * (0.5f - params.pan * 0.45f)
        val rGain = params.gain * (0.5f + params.pan * 0.45f)

        var ringIdx = 0
        val limit = minOf(params.durationSamples, audio.left.size - params.startIdx)
        for (i in 0 until limit) {
            val nextIdx = (ringIdx + 1) % delayLen
            val sample = ring[ringIdx]
            ring[ringIdx] = 0.9965f * 0.5f * (sample + ring[nextIdx])
            val env = if (i > limit - 400) ((limit - i) / 400f) else 1f
            val out = sample * env
            audio.left[params.startIdx + i] += out * lGain
            audio.right[params.startIdx + i] += out * rGain
            ringIdx = nextIdx
        }
    }

    private fun addBassNote(audio: StereoAudioData, params: SynthRenderParams) {
        val limit = minOf(params.durationSamples, audio.left.size - params.startIdx)
        if (limit <= 0) return
        for (i in 0 until limit) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 3.5f) * (i / 180f).coerceAtMost(1f)
            val wave = sin(2.0 * PI * params.freqHz * t) + 0.35 * sin(4.0 * PI * params.freqHz * t)
            val s = (wave * env * params.gain).toFloat()
            audio.left[params.startIdx + i] += s
            audio.right[params.startIdx + i] += s
        }
    }

    private fun addPercussionHit(audio: StereoAudioData, startIdx: Int, isSnare: Boolean, rng: Random) {
        val len = if (isSnare) 2200 else 1600
        val limit = minOf(len, audio.left.size - startIdx)
        if (limit <= 0) return
        for (i in 0 until limit) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * (if (isSnare) 38f else 52f))
            val body =
                if (isSnare) {
                    (rng.nextFloat() * 2f - 1f) * 0.22f
                } else {
                    val f = 110f * exp(-t * 35f) + 52f
                    sin(2.0 * PI * f * t).toFloat() * 0.26f
                }
            val s = body * env
            audio.left[startIdx + i] += s * if (isSnare) 0.85f else 1f
            audio.right[startIdx + i] += s * if (isSnare) 1.05f else 1f
        }
    }

    private fun softLimit(buf: FloatArray) {
        var maxPeak = 0.001f
        for (s in buf) {
            val a = kotlin.math.abs(s)
            if (a > maxPeak) maxPeak = a
        }
        val scale = if (maxPeak > 0.92f) 0.92f / maxPeak else 1f
        if (scale < 1f) {
            for (i in buf.indices) buf[i] *= scale
        }
    }

    private fun midiToHz(midi: Int): Float = (440.0 * 2.0.pow((midi - 69) / 12.0)).toFloat()
}
