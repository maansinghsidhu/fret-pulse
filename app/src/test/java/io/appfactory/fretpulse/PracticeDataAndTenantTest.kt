package io.appfactory.fretpulse

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import io.appfactory.fretpulse.data.local.FretPulseDatabase
import io.appfactory.fretpulse.data.repository.LocalBackupCodec
import io.appfactory.fretpulse.data.repository.PracticeRepository
import io.appfactory.fretpulse.domain.dsp.StereoAudioData
import io.appfactory.fretpulse.domain.dsp.WaveformMath
import io.appfactory.fretpulse.domain.model.BeatAccent
import io.appfactory.fretpulse.domain.model.FocusMode
import io.appfactory.fretpulse.domain.model.InstrumentKind
import io.appfactory.fretpulse.domain.model.PracticeStats
import io.appfactory.fretpulse.domain.model.SongPracticePreset
import io.appfactory.fretpulse.domain.model.TimeSignature
import io.appfactory.fretpulse.platform.AccountState
import io.appfactory.fretpulse.platform.AppTier
import io.appfactory.fretpulse.platform.CloudSyncRequest
import io.appfactory.fretpulse.platform.DeleteAccountResult
import io.appfactory.fretpulse.platform.PlatformAccountAuthRepository
import io.appfactory.fretpulse.platform.PlatformCloudSyncRepository
import io.appfactory.fretpulse.platform.TenantConfig
import io.appfactory.fretpulse.platform.audio.AudioDecoder
import io.appfactory.fretpulse.platform.audio.AudioLooperEngine
import io.appfactory.fretpulse.platform.audio.PracticeExporter
import io.appfactory.fretpulse.ui.viewmodels.MetronomeViewModel
import io.appfactory.fretpulse.ui.viewmodels.SettingsViewModel
import io.appfactory.fretpulse.ui.viewmodels.TunerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class PracticeDataAndTenantTest {
    private lateinit var context: Context
    private lateinit var db: FretPulseDatabase
    private lateinit var repository: PracticeRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = FretPulseDatabase.createInMemory(context)
        repository = PracticeRepository(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun ensureSeeded_seedsThreeTracksWithWavFiles_andIsIdempotent() = runTest {
        repository.ensureSeeded()
        val firstPass = repository.songs.first()
        assertEquals(3, firstPass.size)
        firstPass.forEach { song ->
            val wavFile = File(song.audioFilePath)
            assertTrue("Expected WAV file at ${song.audioFilePath}", wavFile.exists())
            assertTrue("Expected non-empty WAV file", wavFile.length() > 44L)
        }

        repository.ensureSeeded()
        val secondPass = repository.songs.first()
        assertEquals(3, secondPass.size)
    }

    @Test
    fun customTunings_validateAcceptAndDeleteCleanly() = runTest {
        val valid =
            repository.saveCustomTuning(
                name = "Open D Bench",
                instrument = InstrumentKind.GUITAR,
                notesCsv = "D2,A2,D3,F#3,A3,D4",
                referenceA4Hz = 440f,
            )
        assertTrue(valid.isSuccess)
        val created = valid.getOrThrow()
        assertEquals(6, created.strings.size)
        assertTrue(repository.allTunings.first().any { it.id == created.id })

        val invalid =
            repository.saveCustomTuning(
                name = "Too Short",
                instrument = InstrumentKind.GUITAR,
                notesCsv = "E2",
                referenceA4Hz = 440f,
            )
        assertTrue(invalid.isFailure)

        repository.deleteCustomTuning(created.id)
        assertTrue(repository.allTunings.first().none { it.id == created.id })
    }

    @Test
    fun recordPracticeSession_tracksConsecutiveStreaksAndResetsAfterGap() = runTest {
        repository.recordPracticeSession(minutesPracticed = 10, todayIsoDate = "2026-11-28")
        var stats = repository.stats.first()
        assertEquals(1, stats.currentStreakDays)
        assertEquals(1, stats.longestStreakDays)

        repository.recordPracticeSession(minutesPracticed = 15, todayIsoDate = "2026-11-29")
        stats = repository.stats.first()
        assertEquals(2, stats.currentStreakDays)
        assertEquals(2, stats.longestStreakDays)
        assertEquals(25, stats.totalPracticeMinutes)

        repository.recordPracticeSession(minutesPracticed = 5, todayIsoDate = "2026-12-02")
        stats = repository.stats.first()
        assertEquals(1, stats.currentStreakDays)
        assertEquals(2, stats.longestStreakDays)
        assertEquals(30, stats.totalPracticeMinutes)
    }

    @Test
    fun backupExportImport_roundtripsCleanly_andRejectsForeignTenantId() = runTest {
        repository.ensureSeeded()
        repository.saveCustomTuning("Open D", InstrumentKind.GUITAR, "D2,A2,D3,F#3,A3,D4", 440f).getOrThrow()
        repository.recordPracticeSession(12, "2026-11-29")

        val json = repository.exportBackupJson()
        val restoreDb = FretPulseDatabase.createInMemory(context)
        try {
            val restoreRepo = PracticeRepository(context, restoreDb)
            val imported = restoreRepo.importBackupJson(json)
            assertTrue(imported.isSuccess)
            assertEquals(3, restoreRepo.songs.first().size)
            assertTrue(restoreRepo.allTunings.first().any { it.name == "Open D" && it.isCustom })
            assertEquals(12, restoreRepo.stats.first().totalPracticeMinutes)
        } finally {
            restoreDb.close()
        }

        val foreignPayload = json.replace("\"fret-pulse\"", "\"veil-cam\"")
        val rejected = LocalBackupCodec.decode(foreignPayload)
        assertTrue("Expected foreign tenantId payload to be rejected", rejected.isFailure)

        val tracksDir = File(context.filesDir, "tracks")
        val traversalPath = "${tracksDir.absolutePath}/../../shared_prefs/secret.xml"
        fun encodeSongWithPath(path: String): String = LocalBackupCodec.encode(
            songs =
            listOf(
                SongPracticePreset(
                    id = "bad_song",
                    title = "Traversal",
                    artist = "",
                    audioFilePath = path,
                    durationMs = 1_000L,
                    bpm = 100,
                    timeSignature = TimeSignature.FOUR_FOUR,
                    keySignature = "C",
                    capoFret = 0,
                    tuningId = "guitar_standard",
                    loopStartMs = 0L,
                    loopEndMs = 1_000L,
                    loopBars = 1,
                    speedPercent = 100,
                    transposeSemitones = 0,
                    focusMode = FocusMode.FULL_MIX,
                    waveformPeaks = emptyList(),
                    chords = emptyList(),
                    notes = "",
                    isDemoSeed = false,
                    createdAtMs = 1L,
                    updatedAtMs = 1L,
                ),
            ),
            customTunings = emptyList(),
            stats = PracticeStats(),
        )
        assertTrue(
            "Expected path traversal in audioFilePath to be rejected",
            LocalBackupCodec.decode(encodeSongWithPath(traversalPath), allowedTracksDir = tracksDir).isFailure,
        )
        assertTrue(
            "Expected audioFilePath outside managed tracksDir to be rejected",
            LocalBackupCodec.decode(encodeSongWithPath("/etc/passwd"), allowedTracksDir = tracksDir).isFailure,
        )

        val directCollidingJson =
            """
            {
              "schemaVersion": 1,
              "tenantId": "fret-pulse",
              "exportedAtMs": 1000,
              "songs": [],
              "customTunings": [
                {
                  "id": "guitar_standard",
                  "name": "Hijack Standard",
                  "instrument": "GUITAR",
                  "notesCsv": "E2,A2,D3,G3,B3,E4"
                }
              ],
              "stats": {}
            }
            """.trimIndent()
        assertTrue(
            "Expected built-in tuning ID collision to be rejected",
            LocalBackupCodec.decode(directCollidingJson).isFailure,
        )
        assertTrue(
            "Expected oversized backup JSON to be rejected",
            LocalBackupCodec.decode(" ".repeat(1_050_000)).isFailure,
        )
    }

    @Test
    fun tenantAndPlatformRepositories_workInRobolectricPreviewMode() = runTest {
        assertEquals("fret-pulse", TenantConfig.APP_TENANT_ID)

        val authRepo = PlatformAccountAuthRepository(context)
        val signInResult = authRepo.signIn(null)
        assertTrue(signInResult.isSuccess)
        val signedIn = signInResult.getOrThrow()
        assertTrue(signedIn.isPreviewSession)
        assertTrue(authRepo.accountState.value is AccountState.SignedIn)

        val syncRepo = PlatformCloudSyncRepository(context)
        val syncResult =
            syncRepo.syncPracticeState(
                CloudSyncRequest(
                    accountState = signedIn,
                    songs = emptyList(),
                    customTunings = emptyList(),
                    stats = PracticeStats(currentStreakDays = 1, longestStreakDays = 1),
                    referenceA4Hz = 440f,
                    appVersion = "1.0.0",
                ),
            )
        assertTrue(syncResult.isSuccess)
        assertTrue(syncResult.getOrThrow().isPreviewOnly)

        val deleteResult = authRepo.deleteAccount { uid -> syncRepo.deleteUserCloudData(uid) }
        assertEquals(DeleteAccountResult.Deleted, deleteResult)
        assertTrue(authRepo.accountState.value is AccountState.SignedOut)
    }

    @Test
    fun audioDecoder_deletesTargetOnMalformedFailure_andEngineResetsOnMissingWav() = runTest {
        val badSource = File(context.cacheDir, "malformed_audio.bin").apply {
            writeBytes(byteArrayOf(0x01, 0x02, 0x03, 0x04))
        }
        val targetWav = File(context.cacheDir, "should_be_deleted.wav").apply {
            writeBytes(byteArrayOf(0x09, 0x09))
        }
        val decoder = AudioDecoder(context)
        val importRes = decoder.importAudioUri(android.net.Uri.fromFile(badSource), targetWav)
        assertTrue("Expected malformed audio import to fail", importRes.isFailure)
        assertTrue("Expected partial targetWavFile to be deleted on failure", !targetWav.exists())
        badSource.delete()

        val validAudio = StereoAudioData(44_100, FloatArray(100) { 0.25f }, FloatArray(100) { 0.25f })
        val validWav = File(context.cacheDir, "valid_before_fail.wav")
        WaveformMath.writeStereoWav(validAudio, validWav)

        val engine = AudioLooperEngine()
        assertNotNull(engine.loadWavFile(validWav.absolutePath))
        assertNotNull(engine.currentAudioData())

        val missingResult = engine.loadWavFile(File(context.cacheDir, "nonexistent_track.wav").absolutePath)
        assertEquals(null, missingResult)
        assertEquals(null, engine.currentAudioData())
        assertEquals(0L, engine.snapshot.value.durationMs)
        validWav.delete()
    }

    @Test
    fun audioLooperEngine_andPracticeExporter_handleShortClipsSafely() = runTest {
        val shortAudio = StereoAudioData(44_100, FloatArray(100) { 0.25f }, FloatArray(100) { 0.25f })
        val wavFile = File(context.cacheDir, "short_100_frames.wav")
        WaveformMath.writeStereoWav(shortAudio, wavFile)

        val engine = AudioLooperEngine()
        val loaded = engine.loadWavFile(wavFile.absolutePath)
        assertNotNull(loaded)
        assertEquals(100, loaded!!.frameCount)

        engine.updateParameters(loopStartMs = 0L, loopEndMs = 2L, speedPercent = 75, transposeSemitones = 2)
        val snap = engine.snapshot.value
        assertTrue(snap.loopEndMs >= snap.loopStartMs)
        assertEquals(75, snap.speedPercent)
        assertEquals(2, snap.transposeSemitones)

        engine.seekTo(1L)
        engine.seekTo(10_000L)
        assertTrue(engine.snapshot.value.positionMs <= snap.durationMs)

        val preset =
            SongPracticePreset(
                id = "short_preset",
                title = "Short Clip",
                artist = "FretPulse Bench",
                audioFilePath = wavFile.absolutePath,
                durationMs = 2L,
                bpm = 100,
                timeSignature = TimeSignature.FOUR_FOUR,
                keySignature = "C Major",
                capoFret = 0,
                tuningId = "guitar_standard",
                loopStartMs = 0L,
                loopEndMs = 2L,
                loopBars = 1,
                speedPercent = 100,
                transposeSemitones = 0,
                focusMode = FocusMode.FULL_MIX,
                waveformPeaks = listOf(0.5f),
                chords = emptyList(),
                notes = "",
                isDemoSeed = false,
                createdAtMs = 1_000L,
                updatedAtMs = 1_000L,
            )
        val exporter = PracticeExporter(context)
        val tooShort = StereoAudioData(44_100, FloatArray(16) { 0.1f }, FloatArray(16) { 0.1f })
        assertTrue(exporter.exportLoopClipWav(preset, tooShort).isFailure)

        val exportedResult = exporter.exportLoopClipWav(preset, shortAudio)
        assertTrue(exportedResult.isSuccess)
        val exportedFile = exportedResult.getOrThrow()
        assertTrue(exportedFile.exists() && exportedFile.length() > 44L)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun viewModels_coreTransitions_updateStateCleanly() = runTest {
        val mainDispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)
        val vmStore = ViewModelStore()
        try {
            val container = AppContainer(context)
            container.preferencesRepository.updateMetronome(bpm = 100)
            container.entitlementRepository.setPreviewTier(AppTier.FREE)

            var clockNow = 1_000L
            val vmFactory =
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T = when (modelClass) {
                        MetronomeViewModel::class.java -> MetronomeViewModel(container) { clockNow } as T
                        TunerViewModel::class.java -> TunerViewModel(container) as T
                        SettingsViewModel::class.java -> SettingsViewModel(container) as T
                        else -> error("Unexpected ViewModel: $modelClass")
                    }
                }
            val metronomeVm = ViewModelProvider(vmStore, vmFactory)[MetronomeViewModel::class.java]
            backgroundScope.launch(mainDispatcher) { metronomeVm.uiState.collect {} }
            metronomeVm.uiState.first { it.bpm == 100 }
            metronomeVm.onTapTempo()
            clockNow = 1_400L
            metronomeVm.onTapTempo()
            val tappedState = metronomeVm.uiState.first { it.bpm == 150 && it.tapCount == 2 }
            assertEquals(150, tappedState.bpm)
            metronomeVm.cycleBeatAccent(0)
            val accentedState = metronomeVm.uiState.first { it.accents.first() == BeatAccent.MEDIUM }
            assertEquals(BeatAccent.MEDIUM, accentedState.accents.first())

            val tunerVm = ViewModelProvider(vmStore, vmFactory)[TunerViewModel::class.java]
            backgroundScope.launch(mainDispatcher) { tunerVm.uiState.collect {} }
            val initialTuner = tunerVm.uiState.first { it.selectedTuning.strings.size >= 2 }
            val a2Target = initialTuner.selectedTuning.strings[1]
            tunerVm.pluckOrTestTarget(a2Target, playAudio = false)
            val lockedTuner = tunerVm.uiState.first { it.activeReading?.noteLabel == "A2" }
            assertEquals("A2", lockedTuner.selectedTargetString?.label)
            assertEquals("A2", lockedTuner.lastLockedNote)

            val settingsVm = ViewModelProvider(vmStore, vmFactory)[SettingsViewModel::class.java]
            backgroundScope.launch(mainDispatcher) { settingsVm.uiState.collect {} }
            settingsVm.uiState.first { it.tier == AppTier.FREE }
            settingsVm.setPreviewTier(AppTier.PRO)
            val proState = settingsVm.uiState.first { it.tier == AppTier.PRO }
            assertEquals(AppTier.PRO, proState.tier)
            settingsVm.logPracticeSession(10)
            val loggedState = settingsVm.uiState.first { it.stats.totalPracticeMinutes >= 10 }
            assertTrue(loggedState.stats.totalPracticeMinutes >= 10)
        } finally {
            vmStore.clear()
            Dispatchers.resetMain()
        }
    }
}
