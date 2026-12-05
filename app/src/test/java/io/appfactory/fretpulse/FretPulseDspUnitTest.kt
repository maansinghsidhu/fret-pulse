package io.appfactory.fretpulse

import io.appfactory.fretpulse.domain.dsp.ChordKeyBpmAnalyzer
import io.appfactory.fretpulse.domain.dsp.ChordVoicingLibrary
import io.appfactory.fretpulse.domain.dsp.FftProcessor
import io.appfactory.fretpulse.domain.dsp.FocusIsolator
import io.appfactory.fretpulse.domain.dsp.HpssSeparator
import io.appfactory.fretpulse.domain.dsp.PitchDetector
import io.appfactory.fretpulse.domain.dsp.StereoAudioData
import io.appfactory.fretpulse.domain.dsp.SynthesizedPracticeTracks
import io.appfactory.fretpulse.domain.dsp.WaveformMath
import io.appfactory.fretpulse.domain.dsp.WsolaTimeStretcher
import io.appfactory.fretpulse.domain.export.ChordProFormatter
import io.appfactory.fretpulse.domain.metronome.TapTempoTracker
import io.appfactory.fretpulse.domain.model.BuiltInTunings
import io.appfactory.fretpulse.domain.model.ChordEvent
import io.appfactory.fretpulse.domain.model.ChordQuality
import io.appfactory.fretpulse.domain.model.FocusMode
import io.appfactory.fretpulse.domain.model.NotePitchMath
import io.appfactory.fretpulse.domain.model.SongPracticePreset
import io.appfactory.fretpulse.domain.model.SpeedRampConfig
import io.appfactory.fretpulse.domain.model.TimeSignature
import io.appfactory.fretpulse.domain.model.VoicingInstrument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

class FretPulseDspUnitTest {
    @Test
    fun fft_findsPeakBinOn440HzSine_andRoundtripsIfft() {
        val n = 4096
        val sampleRate = 44_100
        val original = FloatArray(n) { i -> sin(2.0 * PI * 440.0 * i / sampleRate).toFloat() }
        val real = original.copyOf()
        val imag = FloatArray(n)

        FftProcessor.fft(real, imag)
        val magnitudes = FftProcessor.magnitudeSpectrum(real, imag)
        var peakBin = 0
        var peakMag = -1f
        for (k in 1 until magnitudes.size) {
            if (magnitudes[k] > peakMag) {
                peakMag = magnitudes[k]
                peakBin = k
            }
        }
        val expectedBin = (440.0 * n / sampleRate).roundToInt()
        assertEquals(expectedBin, peakBin)

        FftProcessor.ifft(real, imag)
        for (i in 0 until n) {
            assertTrue("IFFT real error at $i", abs(real[i] - original[i]) < 1e-4f)
            assertTrue("IFFT imag error at $i", abs(imag[i]) < 1e-4f)
        }
    }

    @Test
    fun pitchDetector_detectsGuitarAndFiveStringBassWithinTwoCents() {
        val sampleRate = 44_100
        val detector = PitchDetector(sampleRate = sampleRate)
        val cases =
            listOf(
                82.41f to "E2",
                110.0f to "A2",
                440.0f to "A4",
                30.87f to "B0",
            )

        for ((freq, expectedLabel) in cases) {
            val samples = sineMono(freq, sampleRate, length = 4096, amplitude = 0.7f)
            val reading = detector.detect(samples, referenceA4Hz = 440f)
            assertNotNull("Expected reading for $expectedLabel ($freq Hz)", reading)
            assertEquals(expectedLabel, reading!!.noteLabel)
            val centsError = abs(NotePitchMath.centsBetween(reading.frequencyHz, freq))
            assertTrue("Expected <= 2 cents for $expectedLabel, got $centsError", centsError <= 2.0f)
            assertTrue("Expected centsOffset <= 2 for $expectedLabel", abs(reading.centsOffset) <= 2.0f)
        }
    }

    @Test
    fun pitchDetector_respectsReferenceA4Calibration_andReturnsNullOnSilence() {
        val sampleRate = 44_100
        val detector = PitchDetector(sampleRate = sampleRate)
        val samples432 = sineMono(432.0f, sampleRate, length = 4096, amplitude = 0.7f)

        val calibrated = detector.detect(samples432, referenceA4Hz = 432f)
        assertNotNull(calibrated)
        assertEquals("A4", calibrated!!.noteLabel)
        assertTrue(abs(calibrated.centsOffset) <= 2.0f)

        assertNull(detector.detect(FloatArray(4096)))
    }

    @Test
    fun pitchDetector_matchesDropDStringD2Properly() {
        val sampleRate = 44_100
        val detector = PitchDetector(sampleRate = sampleRate)
        val dropD = BuiltInTunings.allBuiltIn.first { it.id == "guitar_drop_d" }
        val samples = sineMono(73.42f, sampleRate, length = 4096, amplitude = 0.7f)

        val reading = detector.detect(samples, referenceA4Hz = 440f, activeTuning = dropD)
        assertNotNull(reading)
        assertEquals("D2", reading!!.noteLabel)
        assertEquals(1, reading.matchedString?.stringNumber)
        assertEquals("D2", reading.matchedString?.label)
        assertTrue(abs(reading.centsOffset) <= 2.0f)
    }

    @Test
    fun wsolaTimeStretcher_scalesDurationWithinTolerance() {
        val sampleRate = 44_100
        val input = sineMono(440f, sampleRate, length = sampleRate, amplitude = 0.6f)

        val slow = WsolaTimeStretcher.timeScaleMono(input, 0.50f)
        val expectedSlow = (input.size / 0.50f).roundToInt()
        assertTrue(
            "Slow length ${slow.size} out of 15% bounds around $expectedSlow",
            slow.size in (expectedSlow * 0.85).toInt()..(expectedSlow * 1.15).toInt(),
        )

        val fast = WsolaTimeStretcher.timeScaleMono(input, 1.50f)
        val expectedFast = (input.size / 1.50f).roundToInt()
        assertTrue(
            "Fast length ${fast.size} out of 15% bounds around $expectedFast",
            fast.size in (expectedFast * 0.85).toInt()..(expectedFast * 1.15).toInt(),
        )
    }

    @Test
    fun wsolaTimeStretcher_frameSizeExactInput_doesNotReturnSilence() {
        val input = sineMono(440f, 44_100, length = 1024, amplitude = 0.6f)
        val out = WsolaTimeStretcher.timeScaleMono(input, 0.75f)
        assertEquals(1024, out.size)
        val rms = FocusIsolator.computeRmsEnergy(out)
        assertTrue("Expected non-silent output for 1024-sample input, got RMS=$rms", rms > 0.3f)
    }

    @Test
    fun wsolaTimeStretcher_preservesPitchOnSlowdown_andTransposesOctaveWithoutDurationDrift() {
        val sampleRate = 44_100
        val detector = PitchDetector(sampleRate = sampleRate)

        val stereo440 = sineStereo(440f, sampleRate, length = sampleRate, amplitude = 0.6f)
        val slowed = WsolaTimeStretcher.processStereo(stereo440, speedRatio = 0.75f, transposeSemitones = 0)
        val midSlow = slowed.left.size / 2
        val slowReading = detector.detect(slowed.left.sliceArray(midSlow - 2048 until midSlow + 2048))
        assertNotNull(slowReading)
        val slowCents = abs(NotePitchMath.centsBetween(slowReading!!.frequencyHz, 440f))
        assertTrue("Expected slowdown pitch within 15 cents, got $slowCents", slowCents <= 15f)

        val stereo220 = sineStereo(220f, sampleRate, length = sampleRate, amplitude = 0.6f)
        val transposed = WsolaTimeStretcher.processStereo(stereo220, speedRatio = 1.0f, transposeSemitones = 12)
        assertTrue(
            "Expected duration ~1.0x, got ${transposed.frameCount}",
            transposed.frameCount in (sampleRate * 0.85).toInt()..(sampleRate * 1.15).toInt(),
        )
        val midTrans = transposed.left.size / 2
        val transReading = detector.detect(transposed.left.sliceArray(midTrans - 2048 until midTrans + 2048))
        assertNotNull(transReading)
        val transCents = abs(NotePitchMath.centsBetween(transReading!!.frequencyHz, 440f))
        assertTrue("Expected +12st pitch ~440Hz within 20 cents, got $transCents", transCents <= 20f)
    }

    @Test
    fun hpssAndFocusIsolator_separateHarmonicImpulsesAndBassFocus() {
        val sampleRate = 44_100
        val steadyHarmonic = sineStereo(440f, sampleRate, length = sampleRate, amplitude = 0.5f)
        val harmonicOnly = FocusIsolator.apply(steadyHarmonic, FocusMode.HARMONIC_SOLO)
        val percussiveFromHarmonic = FocusIsolator.apply(steadyHarmonic, FocusMode.PERCUSSIVE_SOLO)
        val steadyHarmRms = FocusIsolator.computeRmsEnergy(harmonicOnly.left)
        val steadyPercRms = FocusIsolator.computeRmsEnergy(percussiveFromHarmonic.left)
        assertTrue("Expected high harmonic RMS ($steadyHarmRms)", steadyHarmRms > 0.25f)
        assertTrue("Expected harmonic RMS >> percussive ($steadyPercRms)", steadyHarmRms > steadyPercRms * 3f)

        val impulses = FloatArray(sampleRate)
        for (idx in listOf(6_000, 14_000, 22_000, 30_000, 38_000)) {
            impulses[idx] = 0.95f
            impulses[idx + 1] = -0.85f
        }
        val impulseAudio = StereoAudioData(sampleRate, impulses, impulses.copyOf())
        val harmImpulse = FocusIsolator.apply(impulseAudio, FocusMode.HARMONIC_SOLO)
        val percImpulse = FocusIsolator.apply(impulseAudio, FocusMode.PERCUSSIVE_SOLO)
        val harmImpRms = FocusIsolator.computeRmsEnergy(harmImpulse.left)
        val percImpRms = FocusIsolator.computeRmsEnergy(percImpulse.left)
        assertTrue(
            "Expected HARMONIC_SOLO impulse RMS ($harmImpRms) << PERCUSSIVE_SOLO ($percImpRms)",
            harmImpRms < percImpRms * 0.35f,
        )

        val bassInput = sineStereo(110f, sampleRate, length = sampleRate, amplitude = 0.6f)
        val bassOut = FocusIsolator.apply(bassInput, FocusMode.BASS_FOCUS)
        val bassInRms = FocusIsolator.computeRmsEnergy(bassInput.left)
        val bassOutRms = FocusIsolator.computeRmsEnergy(bassOut.left)
        assertTrue("Expected 110Hz preserved ($bassOutRms vs $bassInRms)", bassOutRms >= bassInRms * 0.75f)

        val highInput = sineStereo(1500f, sampleRate, length = sampleRate, amplitude = 0.6f)
        val highOut = FocusIsolator.apply(highInput, FocusMode.BASS_FOCUS)
        val highInRms = FocusIsolator.computeRmsEnergy(highInput.left)
        val highOutRms = FocusIsolator.computeRmsEnergy(highOut.left)
        assertTrue("Expected 1500Hz attenuated ($highOutRms vs $highInRms)", highOutRms <= highInRms * 0.10f)
    }

    @Test
    fun chordKeyBpmAnalyzer_andVoicingLibrary_produceValidAnalysisAndVoicings() {
        val blueprint = SynthesizedPracticeTracks.blueprints.first { it.id == "demo_midnight_fingerpick" }
        val audio = SynthesizedPracticeTracks.synthesize(blueprint)
        val analysis = ChordKeyBpmAnalyzer.analyze(audio.toMono(), audio.sampleRate)

        assertTrue(analysis.chords.isNotEmpty())
        assertTrue(analysis.detectedKey.isNotBlank())
        assertTrue("Expected BPM in 60..180, got ${analysis.detectedBpm}", analysis.detectedBpm in 60..180)
        assertTrue(analysis.capoRecommendation.capoFret in 0..7)
        assertTrue(analysis.capoRecommendation.simplifiedProgression.isNotEmpty())
        assertTrue(analysis.capoRecommendation.summary.isNotBlank())

        val voicingCases =
            listOf(
                Triple("Am", 9, ChordQuality.MINOR),
                Triple("F#m", 6, ChordQuality.MINOR),
                Triple("E7", 4, ChordQuality.DOMINANT_SEVEN),
                Triple("Dsus4", 2, ChordQuality.SUS4),
            )
        for ((symbol, rootPc, quality) in voicingCases) {
            val guitar = ChordVoicingLibrary.guitarVoicing(symbol, rootPc, quality)
            assertEquals(VoicingInstrument.GUITAR, guitar.instrument)
            assertEquals(6, guitar.stringCount)
            assertEquals(6, guitar.frets.size)
            assertEquals(6, guitar.fingers.size)
            assertTrue(guitar.baseFret >= 1)

            val ukulele = ChordVoicingLibrary.ukuleleVoicing(symbol, rootPc, quality)
            assertEquals(VoicingInstrument.UKULELE, ukulele.instrument)
            assertEquals(4, ukulele.stringCount)
            assertEquals(4, ukulele.frets.size)
            assertEquals(4, ukulele.fingers.size)
            assertTrue(ukulele.frets.all { it >= 0 })

            val piano = ChordVoicingLibrary.pianoVoicing(symbol, rootPc, quality)
            assertEquals(symbol, piano.chordSymbol)
            assertTrue(piano.highlightedSemitones.size >= 3)
            assertEquals(piano.highlightedSemitones.size, piano.noteLabels.size)
        }
    }

    @Test
    fun tapTempo_speedRamp_andChordProFormatter_behaveAsExpected() {
        val tracker = TapTempoTracker()
        assertNull(tracker.recordTap(1_000L))
        assertEquals(120, tracker.recordTap(1_500L))
        assertEquals(120, tracker.recordTap(2_000L))
        assertEquals(3, tracker.tapCount())
        assertNull(tracker.recordTap(4_600L))
        assertEquals(1, tracker.tapCount())

        val ramp =
            SpeedRampConfig(
                enabled = true,
                startPercent = 65,
                targetPercent = 80,
                stepPercent = 10,
                loopsPerStep = 2,
            )
        assertEquals(65 to 1, ramp.nextSpeedPercent(65, 0))
        assertEquals(75 to 0, ramp.nextSpeedPercent(65, 1))
        assertEquals(75 to 1, ramp.nextSpeedPercent(75, 0))
        assertEquals(80 to 0, ramp.nextSpeedPercent(75, 1))
        assertEquals(80 to 0, ramp.nextSpeedPercent(80, 1))

        val preset =
            SongPracticePreset(
                id = "test_song",
                title = "Midnight Fingerpick",
                artist = "FretPulse Bench",
                audioFilePath = "/tmp/test.wav",
                durationMs = 10_000L,
                bpm = 92,
                timeSignature = TimeSignature.FOUR_FOUR,
                keySignature = "A Minor",
                capoFret = 0,
                tuningId = "guitar_standard",
                loopStartMs = 0L,
                loopEndMs = 10_000L,
                loopBars = 4,
                speedPercent = 75,
                transposeSemitones = 0,
                focusMode = FocusMode.FULL_MIX,
                waveformPeaks = listOf(0.5f),
                chords = listOf(ChordEvent(0L, 2_500L, "Am", 9, ChordQuality.MINOR, 0.9f)),
                notes = "Keep thumb steady",
                isDemoSeed = true,
                createdAtMs = 1_000L,
                updatedAtMs = 1_000L,
            )
        val formatted = ChordProFormatter.format(preset)
        assertTrue(formatted.contains("{title: Midnight Fingerpick}"))
        assertTrue(formatted.contains("{tempo: 92}"))
        assertTrue(formatted.contains("[Am]"))
    }

    @Test
    fun hpssSeparator_chunkedMultiBlock_preservesEnergyWithoutBoundaryGlitch() {
        val sampleRate = 44_100
        val totalSamples = 154_350
        val mixed = sineMono(440f, sampleRate, length = totalSamples, amplitude = 0.45f)
        for (idx in 4_000 until 150_000 step 11_025) {
            mixed[idx] = (mixed[idx] + 0.5f).coerceIn(-1f, 1f)
            mixed[idx + 1] = (mixed[idx + 1] - 0.45f).coerceIn(-1f, 1f)
        }

        val result = HpssSeparator.separateMono(mixed)
        assertEquals(totalSamples, result.harmonic.size)
        assertEquals(totalSamples, result.percussive.size)
        assertTrue(result.harmonic.all { it.isFinite() })
        assertTrue(result.percussive.all { it.isFinite() })

        val block0Rms = FocusIsolator.computeRmsEnergy(result.harmonic.sliceArray(2_048 until 96_000))
        val boundaryRms = FocusIsolator.computeRmsEnergy(result.harmonic.sliceArray(97_500 until 99_200))
        val block1Rms = FocusIsolator.computeRmsEnergy(result.harmonic.sliceArray(104_000 until 150_000))
        assertTrue("Expected steady harmonic RMS in block 0 ($block0Rms)", block0Rms > 0.22f)
        assertTrue("Expected no boundary dropout ($boundaryRms vs $block0Rms)", boundaryRms > block0Rms * 0.7f)
        assertTrue("Expected no boundary spike ($boundaryRms vs $block0Rms)", boundaryRms < block0Rms * 1.3f)
        assertTrue("Expected steady harmonic RMS in block 1 ($block1Rms)", block1Rms > 0.22f)

        val percRms = FocusIsolator.computeRmsEnergy(result.percussive)
        assertTrue("Expected percussive impulse energy ($percRms)", percRms > 0.004f)
    }

    @Test
    fun waveformMath_handlesValidWavRoundtrip_andRejectsOverflowingChunkSize() {
        val tempDir = Files.createTempDirectory("fretpulse_wav_test").toFile()
        try {
            val validFile = File(tempDir, "valid_stereo.wav")
            val audio =
                StereoAudioData(
                    sampleRate = 44_100,
                    left = sineMono(440f, 44_100, length = 1024, amplitude = 0.5f),
                    right = sineMono(880f, 44_100, length = 1024, amplitude = 0.25f),
                )
            WaveformMath.writeStereoWav(audio, validFile)

            val roundtrip = WaveformMath.readWav(validFile)
            assertNotNull(roundtrip)
            assertEquals(44_100, roundtrip!!.sampleRate)
            assertEquals(1024, roundtrip.frameCount)
            assertTrue(abs(roundtrip.left[25] - audio.left[25]) < 1e-3f)
            assertTrue(abs(roundtrip.right[25] - audio.right[25]) < 1e-3f)

            val malformedFile = File(tempDir, "malformed_chunk.wav")
            val header = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray(Charsets.US_ASCII))
            header.putInt(56)
            header.put("WAVE".toByteArray(Charsets.US_ASCII))
            header.put("JUNK".toByteArray(Charsets.US_ASCII))
            header.putInt(0x7FFFFFFF)
            malformedFile.writeBytes(header.array())

            assertNull(WaveformMath.readWav(malformedFile))

            val hugeChannelsFile = File(tempDir, "huge_channels.wav")
            val badFmt = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            badFmt.put("RIFF".toByteArray(Charsets.US_ASCII))
            badFmt.putInt(36)
            badFmt.put("WAVE".toByteArray(Charsets.US_ASCII))
            badFmt.put("fmt ".toByteArray(Charsets.US_ASCII))
            badFmt.putInt(16)
            badFmt.putShort(1)
            badFmt.putShort(256)
            badFmt.putInt(44_100)
            badFmt.putInt(44_100 * 256 * 2)
            badFmt.putShort(512)
            badFmt.putShort(16)
            badFmt.put("data".toByteArray(Charsets.US_ASCII))
            badFmt.putInt(1024)
            hugeChannelsFile.writeBytes(badFmt.array())
            assertNull(WaveformMath.readWav(hugeChannelsFile))

            val nonFinite = floatArrayOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, 0.5f, -0.5f)
            val envelope = WaveformMath.computeEnvelope(nonFinite, buckets = 5)
            assertEquals(5, envelope.size)
            assertTrue("Expected all envelope values finite", envelope.all { it.isFinite() && it in 0.05f..1f })
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun chordVoicingLibrary_pianoVoicing_handlesNegativePitchClassSafely() {
        val voicing = ChordVoicingLibrary.pianoVoicing("B", -1, ChordQuality.MAJOR)
        assertEquals("B", voicing.chordSymbol)
        assertTrue(voicing.noteLabels.isNotEmpty())
        assertEquals(voicing.highlightedSemitones.size, voicing.noteLabels.size)
        assertEquals(listOf("B", "D#", "F#"), voicing.noteLabels)
    }

    private fun sineMono(freqHz: Float, sampleRate: Int, length: Int, amplitude: Float): FloatArray =
        FloatArray(length) { i -> (amplitude * sin(2.0 * PI * freqHz * i / sampleRate)).toFloat() }

    private fun sineStereo(freqHz: Float, sampleRate: Int, length: Int, amplitude: Float): StereoAudioData {
        val mono = sineMono(freqHz, sampleRate, length, amplitude)
        return StereoAudioData(sampleRate, mono, mono.copyOf())
    }
}
