package io.appfactory.fretpulse.domain.dsp

import io.appfactory.fretpulse.domain.model.CapoRecommendation
import io.appfactory.fretpulse.domain.model.ChordEvent
import io.appfactory.fretpulse.domain.model.ChordQuality
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class TrackAnalysisResult(
    val detectedBpm: Int,
    val detectedKey: String,
    val chords: List<ChordEvent>,
    val capoRecommendation: CapoRecommendation,
)

private object ChromaVectorMath {
    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        var dot = 0f
        for (i in 0 until 12) dot += a[i] * b[i]
        return dot
    }

    fun rotatedCorrelation(chroma: FloatArray, profile: FloatArray, shift: Int): Float {
        val normProf = profile.copyOf()
        normalizeL2(normProf)
        var dot = 0f
        for (i in 0 until 12) {
            dot += chroma[(i + shift) % 12] * normProf[i]
        }
        return dot
    }

    fun normalizeL2(v: FloatArray) {
        var sumSq = 0f
        for (x in v) sumSq += x * x
        if (sumSq > 1e-9f) {
            val inv = 1f / sqrt(sumSq)
            for (i in v.indices) v[i] *= inv
        }
    }
}

/**
 * On-Device DSP Chromagram / Viterbi Chord, Key & BPM Timeline Extractor + Smart Capo Suggester.
 */
object ChordKeyBpmAnalyzer {
    private const val FFT_SIZE = 4096
    private const val CHROMA_HOP_MS = 250L
    private const val ONSET_FFT_SIZE = 1024
    private const val ONSET_HOP = 512

    private val PITCH_CLASSES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val WINDOW_4096 = FftProcessor.hannWindow(FFT_SIZE)
    private val WINDOW_1024 = FftProcessor.hannWindow(ONSET_FFT_SIZE)

    private val MAJOR_KEY_PROFILE =
        floatArrayOf(6.35f, 2.23f, 3.48f, 2.33f, 4.38f, 4.09f, 2.52f, 5.19f, 2.39f, 3.66f, 2.29f, 2.88f)
    private val MINOR_KEY_PROFILE =
        floatArrayOf(6.33f, 2.68f, 3.52f, 5.38f, 2.60f, 3.53f, 2.54f, 4.75f, 3.98f, 2.69f, 3.34f, 3.17f)

    private val OPEN_SHAPES_SCORE =
        mapOf(
            "C" to 10f, "G" to 10f, "D" to 10f, "A" to 9f, "E" to 10f,
            "Am" to 10f, "Em" to 10f, "Dm" to 9f,
            "A7" to 8f, "D7" to 8f, "E7" to 9f, "G7" to 8f, "C7" to 7f,
            "Am7" to 9f, "Em7" to 9f, "Dm7" to 8f,
            "Cmaj7" to 9f, "Gmaj7" to 8f, "Dmaj7" to 8f, "Amaj7" to 8f,
            "Dsus4" to 8f, "Asus4" to 8f, "Esus4" to 8f,
            "F" to 4f, "Bm" to 4f, "B7" to 6f,
        )

    private data class ChordTemplate(val root: Int, val quality: ChordQuality, val vector: FloatArray) {
        val symbol: String get() = "${PITCH_CLASSES[root]}${quality.suffix}"
    }

    private val CHORD_TEMPLATES: List<ChordTemplate> = buildTemplates()

    fun analyze(mono: FloatArray, sampleRate: Int, referenceA4Hz: Float = 440f): TrackAnalysisResult {
        if (mono.size < FFT_SIZE || sampleRate <= 0 || referenceA4Hz <= 0f) {
            return TrackAnalysisResult(
                detectedBpm = 100,
                detectedKey = "C Major",
                chords = emptyList(),
                capoRecommendation = CapoRecommendation(0, emptyList(), 0f, "No Capo"),
            )
        }

        val chromas = extractChromaFrames(mono, sampleRate, referenceA4Hz)
        val chords = decodeChordsViterbi(chromas, CHROMA_HOP_MS, (mono.size * 1_000L) / sampleRate)
        val key = estimateKey(chromas)
        val bpm = estimateBpm(mono, sampleRate)
        val capo = suggestCapo(chords)

        return TrackAnalysisResult(
            detectedBpm = bpm,
            detectedKey = key,
            chords = chords,
            capoRecommendation = capo,
        )
    }

    fun extractChromaFrames(mono: FloatArray, sampleRate: Int, referenceA4Hz: Float = 440f): List<FloatArray> {
        val hopSamples = ((sampleRate * CHROMA_HOP_MS) / 1_000L).toInt().coerceAtLeast(512)
        val frames = ArrayList<FloatArray>((mono.size / hopSamples) + 1)
        val real = FloatArray(FFT_SIZE)
        val imag = FloatArray(FFT_SIZE)
        val minBin = ((65f * FFT_SIZE) / sampleRate).toInt().coerceAtLeast(1)
        val maxBin = ((2200f * FFT_SIZE) / sampleRate).toInt().coerceAtMost(FFT_SIZE / 2 - 1)

        var pos = 0
        while (pos + FFT_SIZE <= mono.size) {
            for (i in 0 until FFT_SIZE) {
                real[i] = mono[pos + i] * WINDOW_4096[i]
                imag[i] = 0f
            }
            FftProcessor.fft(real, imag)

            val chroma = FloatArray(12)
            for (k in minBin..maxBin) {
                val freq = (k.toFloat() * sampleRate) / FFT_SIZE
                val midi = 69.0 + 12.0 * (ln((freq / referenceA4Hz).toDouble()) / ln(2.0))
                val pitchClass = (((midi.roundToInt() % 12) + 12) % 12)
                val mag = sqrt(real[k] * real[k] + imag[k] * imag[k])
                val weight = if (freq < 600f) 1.15f else 0.85f
                chroma[pitchClass] += mag * mag * weight
            }
            ChromaVectorMath.normalizeL2(chroma)
            frames += chroma
            pos += hopSamples
        }
        return frames
    }

    fun decodeChordsViterbi(chromas: List<FloatArray>, hopMs: Long, totalDurationMs: Long): List<ChordEvent> {
        if (chromas.isEmpty()) return emptyList()
        val numStates = CHORD_TEMPLATES.size
        val numFrames = chromas.size
        val switchPenalty = 0.34f

        val scores = Array(numFrames) { FloatArray(numStates) }
        val backPtr = Array(numFrames) { IntArray(numStates) }

        for (s in 0 until numStates) {
            scores[0][s] = ChromaVectorMath.cosineSimilarity(chromas[0], CHORD_TEMPLATES[s].vector)
        }

        for (t in 1 until numFrames) {
            val prev = scores[t - 1]
            var bestPrevIdx = 0
            var bestPrevScore = prev[0]
            for (p in 1 until numStates) {
                if (prev[p] > bestPrevScore) {
                    bestPrevScore = prev[p]
                    bestPrevIdx = p
                }
            }

            for (s in 0 until numStates) {
                val stayScore = prev[s]
                val switchScore = bestPrevScore - switchPenalty
                val emit = ChromaVectorMath.cosineSimilarity(chromas[t], CHORD_TEMPLATES[s].vector)
                if (stayScore >= switchScore) {
                    scores[t][s] = stayScore + emit
                    backPtr[t][s] = s
                } else {
                    scores[t][s] = switchScore + emit
                    backPtr[t][s] = bestPrevIdx
                }
            }
        }

        val path = IntArray(numFrames)
        var lastState = 0
        for (s in 1 until numStates) {
            if (scores[numFrames - 1][s] > scores[numFrames - 1][lastState]) lastState = s
        }
        path[numFrames - 1] = lastState
        for (t in numFrames - 1 downTo 1) {
            path[t - 1] = backPtr[t][path[t]]
        }

        return mergeChordFrames(path, chromas, hopMs, totalDurationMs)
    }

    fun estimateKey(chromas: List<FloatArray>): String {
        if (chromas.isEmpty()) return "C Major"
        val avg = FloatArray(12)
        for (c in chromas) {
            for (i in 0 until 12) avg[i] += c[i]
        }
        ChromaVectorMath.normalizeL2(avg)

        var bestKey = "C Major"
        var bestCorr = -1f
        for (root in 0 until 12) {
            val majCorr = ChromaVectorMath.rotatedCorrelation(avg, MAJOR_KEY_PROFILE, root)
            if (majCorr > bestCorr) {
                bestCorr = majCorr
                bestKey = "${PITCH_CLASSES[root]} Major"
            }
            val minCorr = ChromaVectorMath.rotatedCorrelation(avg, MINOR_KEY_PROFILE, root)
            if (minCorr > bestCorr) {
                bestCorr = minCorr
                bestKey = "${PITCH_CLASSES[root]} Minor"
            }
        }
        return bestKey
    }

    fun estimateBpm(mono: FloatArray, sampleRate: Int): Int {
        val numFrames = if (mono.size >= ONSET_FFT_SIZE * 4) (mono.size - ONSET_FFT_SIZE) / ONSET_HOP else 0
        val flux = if (numFrames >= 16) computeOnsetFlux(mono, numFrames) else FloatArray(0)
        val frameRate = sampleRate.toFloat() / ONSET_HOP
        val minLag = ((60f / 195f) * frameRate).roundToInt().coerceAtLeast(2)
        val maxLag = ((60f / 55f) * frameRate).roundToInt().coerceAtMost(numFrames / 2)

        var bestBpm = 100
        if (flux.isNotEmpty() && maxLag > minLag) {
            var bestScore = -1f
            for (lag in minLag..maxLag) {
                var acf = 0.0
                for (i in 0 until (numFrames - lag)) {
                    acf += flux[i] * flux[i + lag]
                }
                val bpm = (60f * frameRate) / lag
                val prior = exp(-0.5 * ((ln(bpm.toDouble() / 108.0)) / 0.45).pow(2.0)).toFloat()
                val score = acf.toFloat() * prior
                if (score > bestScore) {
                    bestScore = score
                    bestBpm = bpm.roundToInt().coerceIn(40, 240)
                }
            }
        }
        return bestBpm
    }

    private fun computeOnsetFlux(mono: FloatArray, numFrames: Int): FloatArray {
        val real = FloatArray(ONSET_FFT_SIZE)
        val imag = FloatArray(ONSET_FFT_SIZE)
        val prevMag = FloatArray(ONSET_FFT_SIZE / 2 + 1)
        val flux = FloatArray(numFrames)
        for (t in 0 until numFrames) {
            val start = t * ONSET_HOP
            for (i in 0 until ONSET_FFT_SIZE) {
                real[i] = mono[start + i] * WINDOW_1024[i]
                imag[i] = 0f
            }
            FftProcessor.fft(real, imag)
            var frameFlux = 0f
            for (k in 1 until prevMag.size) {
                val mag = sqrt(real[k] * real[k] + imag[k] * imag[k])
                val diff = mag - prevMag[k]
                if (diff > 0f) frameFlux += diff
                prevMag[k] = mag
            }
            flux[t] = frameFlux
        }
        return flux
    }

    fun suggestCapo(chords: List<ChordEvent>): CapoRecommendation {
        if (chords.isEmpty()) {
            return CapoRecommendation(0, emptyList(), 0f, "No Capo (Open)")
        }
        val uniqueChords = chords.distinctBy { it.symbol }
        var bestCapo = 0
        var bestScore = -1f
        var bestShapes = uniqueChords.map { it.symbol }

        for (capo in 0..7) {
            var score = -capo * 0.25f
            val shapes = ArrayList<String>(uniqueChords.size)
            for (ev in uniqueChords) {
                val shapedRoot = ((ev.rootPitchClass - capo) % 12 + 12) % 12
                val shapeSymbol = "${PITCH_CLASSES[shapedRoot]}${ev.quality.suffix}"
                shapes += shapeSymbol
                score += OPEN_SHAPES_SCORE[shapeSymbol] ?: 2f
            }
            if (score > bestScore) {
                bestScore = score
                bestCapo = capo
                bestShapes = shapes
            }
        }

        val distinctShapes = bestShapes.distinct().take(4)
        val summary =
            if (bestCapo == 0) {
                "No Capo · Open (${distinctShapes.joinToString(" · ")})"
            } else {
                "Capo $bestCapo (${distinctShapes.joinToString(" · ")})"
            }
        return CapoRecommendation(
            capoFret = bestCapo,
            simplifiedProgression = distinctShapes,
            playabilityScore = bestScore,
            summary = summary,
        )
    }

    private fun mergeChordFrames(
        path: IntArray,
        chromas: List<FloatArray>,
        hopMs: Long,
        totalDurationMs: Long,
    ): List<ChordEvent> {
        val merged = ArrayList<ChordEvent>()
        var runStart = 0
        for (t in 1..path.size) {
            val ended = t == path.size || path[t] != path[runStart]
            if (ended) {
                val tpl = CHORD_TEMPLATES[path[runStart]]
                var simSum = 0f
                for (k in runStart until t) {
                    simSum += ChromaVectorMath.cosineSimilarity(chromas[k], tpl.vector)
                }
                val startMs = runStart * hopMs
                val endMs = if (t == path.size) max(startMs + hopMs, totalDurationMs) else t * hopMs
                val conf = (simSum / (t - runStart)).coerceIn(0f, 1f)
                merged += ChordEvent(startMs, endMs, tpl.symbol, tpl.root, tpl.quality, conf)
                runStart = t
            }
        }
        return merged
    }

    private fun buildTemplates(): List<ChordTemplate> {
        val intervalsByQuality =
            mapOf(
                ChordQuality.MAJOR to intArrayOf(0, 4, 7),
                ChordQuality.MINOR to intArrayOf(0, 3, 7),
                ChordQuality.DOMINANT_SEVEN to intArrayOf(0, 4, 7, 10),
                ChordQuality.MINOR_SEVEN to intArrayOf(0, 3, 7, 10),
                ChordQuality.MAJOR_SEVEN to intArrayOf(0, 4, 7, 11),
                ChordQuality.SUS4 to intArrayOf(0, 5, 7),
                ChordQuality.DIMINISHED to intArrayOf(0, 3, 6),
            )
        val list = ArrayList<ChordTemplate>(12 * intervalsByQuality.size)
        for (root in 0 until 12) {
            for ((quality, intervals) in intervalsByQuality) {
                val vec = FloatArray(12)
                intervals.forEachIndexed { idx, step ->
                    val weight = if (idx == 0) {
                        1.3f
                    } else if (idx == 2) {
                        1.0f
                    } else {
                        1.1f
                    }
                    vec[(root + step) % 12] = weight
                }
                ChromaVectorMath.normalizeL2(vec)
                list += ChordTemplate(root, quality, vec)
            }
        }
        return list
    }
}
