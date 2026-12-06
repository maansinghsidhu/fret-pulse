package io.appfactory.fretpulse.data.repository

import android.content.Context
import androidx.room.withTransaction
import io.appfactory.fretpulse.data.local.CustomTuningEntity
import io.appfactory.fretpulse.data.local.FretPulseDatabase
import io.appfactory.fretpulse.data.local.PracticeStatsEntity
import io.appfactory.fretpulse.domain.dsp.ChordKeyBpmAnalyzer
import io.appfactory.fretpulse.domain.dsp.SynthesizedPracticeTracks
import io.appfactory.fretpulse.domain.dsp.WaveformMath
import io.appfactory.fretpulse.domain.model.BuiltInTunings
import io.appfactory.fretpulse.domain.model.FocusMode
import io.appfactory.fretpulse.domain.model.InstrumentKind
import io.appfactory.fretpulse.domain.model.NotePitchMath
import io.appfactory.fretpulse.domain.model.PracticeStats
import io.appfactory.fretpulse.domain.model.SongPracticePreset
import io.appfactory.fretpulse.domain.model.TuningPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID

enum class CustomTuningValidationReason {
    EMPTY_NAME,
    INVALID_NOTES,
}

class CustomTuningValidationException(val reason: CustomTuningValidationReason, message: String) :
    IllegalArgumentException(message)

class PracticeRepository(
    private val context: Context,
    private val database: FretPulseDatabase = FretPulseDatabase.getInstance(context),
) {
    private val seedMutex = Mutex()
    private val statsMutex = Mutex()
    private val tracksDir: File
        get() = File(context.filesDir, "tracks")

    val songs: Flow<List<SongPracticePreset>> =
        database.songDao().observeSongs().map { entities ->
            entities.map { PracticeEntityMapper.toDomain(it) }
        }

    val allTunings: Flow<List<TuningPreset>> =
        database.customTuningDao().observeCustomTunings().map { entities ->
            BuiltInTunings.allBuiltIn + entities.mapNotNull { PracticeEntityMapper.toDomainOrNull(it) }
        }

    val stats: Flow<PracticeStats> =
        database.practiceStatsDao().observeStats().map { entity ->
            entity?.let { PracticeEntityMapper.toDomain(it) } ?: PracticeStats()
        }

    suspend fun ensureSeeded() {
        withContext(Dispatchers.IO) {
            seedMutex.withLock {
                val statsDao = database.practiceStatsDao()
                val songDao = database.songDao()
                if (statsDao.getStats() != null || songDao.getAllSongs().isNotEmpty()) {
                    return@withLock
                }

                val now = System.currentTimeMillis()
                val dir = tracksDir.apply { mkdirs() }
                SynthesizedPracticeTracks.blueprints.forEachIndexed { index, blueprint ->
                    val wavFile = File(dir, "${blueprint.id}.wav")
                    val audio = SynthesizedPracticeTracks.synthesize(blueprint)
                    WaveformMath.writeStereoWav(audio, wavFile)
                    val mono = audio.toMono()
                    val peaks = WaveformMath.computeEnvelope(mono)
                    val analysis = ChordKeyBpmAnalyzer.analyze(mono, audio.sampleRate)
                    val durationMs = audio.durationMs
                    val ts = now - ((SynthesizedPracticeTracks.blueprints.size - index) * 1_000L)
                    val song =
                        SongPracticePreset(
                            id = blueprint.id,
                            title = blueprint.title,
                            artist = blueprint.artist,
                            audioFilePath = wavFile.absolutePath,
                            durationMs = durationMs,
                            bpm = blueprint.bpm,
                            timeSignature = blueprint.timeSignature,
                            keySignature = blueprint.keySignature,
                            capoFret = analysis.capoRecommendation.capoFret,
                            tuningId = blueprint.tuningId,
                            loopStartMs = 0L,
                            loopEndMs = durationMs,
                            loopBars = blueprint.chordMidiRootsAndOffsets.size,
                            speedPercent = 100,
                            transposeSemitones = 0,
                            focusMode = FocusMode.FULL_MIX,
                            waveformPeaks = peaks,
                            chords = analysis.chords,
                            notes = blueprint.notes,
                            isDemoSeed = true,
                            createdAtMs = ts,
                            updatedAtMs = ts,
                        )
                    songDao.upsert(PracticeEntityMapper.toEntity(song))
                }

                statsDao.upsert(
                    PracticeStatsEntity(
                        id = SUMMARY_STATS_ID,
                        currentStreakDays = 0,
                        longestStreakDays = 0,
                        totalPracticeMinutes = 0,
                        totalSessions = 0,
                        lastPracticeDate = "",
                        lastTunedNote = "E2",
                        createdAtMs = now,
                        updatedAtMs = now,
                    ),
                )
            }
        }
    }

    suspend fun getSongById(songId: String): SongPracticePreset? = withContext(Dispatchers.IO) {
        database.songDao().getSongById(songId)?.let { PracticeEntityMapper.toDomain(it) }
    }

    suspend fun saveSong(song: SongPracticePreset) {
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val normalized =
                song.copy(
                    createdAtMs = if (song.createdAtMs > 0L) song.createdAtMs else now,
                    updatedAtMs = if (song.updatedAtMs > 0L) song.updatedAtMs else now,
                )
            database.songDao().upsert(PracticeEntityMapper.toEntity(normalized))
        }
    }

    suspend fun deleteSong(songId: String) {
        withContext(Dispatchers.IO) {
            val existing = database.songDao().getSongById(songId)
            database.songDao().deleteById(songId)
            val path = existing?.audioFilePath?.trim().orEmpty()
            if (path.isNotEmpty()) {
                runCatching {
                    val file = File(path)
                    val managedRoot = tracksDir.canonicalPath + File.separator
                    if (file.canonicalPath.startsWith(managedRoot) && file.exists()) {
                        file.delete()
                    }
                }
            }
        }
    }

    suspend fun saveCustomTuning(
        name: String,
        instrument: InstrumentKind,
        notesCsv: String,
        referenceA4Hz: Float,
    ): Result<TuningPreset> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = name.trim().take(80)
            if (cleanName.isEmpty()) {
                throw CustomTuningValidationException(
                    CustomTuningValidationReason.EMPTY_NAME,
                    "Tuning name cannot be empty.",
                )
            }

            val targets = NotePitchMath.parseNotesCsv(notesCsv)
            if (targets.size !in 4..12) {
                throw CustomTuningValidationException(
                    CustomTuningValidationReason.INVALID_NOTES,
                    "Custom tuning requires between 4 and 12 valid notes (e.g. E2,A2,D3,G3,B3,E4).",
                )
            }

            val normalizedCsv = targets.joinToString(",") { it.label }
            if (normalizedCsv.length !in 7..64) {
                throw CustomTuningValidationException(
                    CustomTuningValidationReason.INVALID_NOTES,
                    "Tuning notes length must be between 7 and 64 characters.",
                )
            }

            val clampedA4 = referenceA4Hz.coerceIn(415f, 466f)
            val now = System.currentTimeMillis()
            val id = "custom_${UUID.randomUUID()}"
            val entity =
                CustomTuningEntity(
                    id = id,
                    name = cleanName,
                    instrument = instrument.name,
                    stringCount = targets.size,
                    notesCsv = normalizedCsv,
                    referenceA4Hz = clampedA4,
                    createdAtMs = now,
                    updatedAtMs = now,
                )
            database.customTuningDao().upsert(entity)
            TuningPreset(
                id = id,
                name = cleanName,
                instrument = instrument,
                strings = targets,
                isChromatic = false,
                isCustom = true,
            )
        }
    }

    suspend fun deleteCustomTuning(tuningId: String) {
        if (BuiltInTunings.allBuiltIn.any { it.id == tuningId }) return
        withContext(Dispatchers.IO) {
            database.customTuningDao().deleteById(tuningId)
        }
    }

    suspend fun recordPracticeSession(minutesPracticed: Int, todayIsoDate: String) {
        withContext(Dispatchers.IO) {
            statsMutex.withLock {
                database.withTransaction {
                    val statsDao = database.practiceStatsDao()
                    val existing = statsDao.getStats()
                    val now = System.currentTimeMillis()
                    val validMinutes = minutesPracticed.coerceAtLeast(0)
                    val today = runCatching { LocalDate.parse(todayIsoDate.trim()) }.getOrElse { LocalDate.now() }
                    val prevDate =
                        existing
                            ?.lastPracticeDate
                            ?.takeIf { it.isNotBlank() }
                            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

                    val newStreak =
                        when {
                            prevDate == null -> 1
                            prevDate == today -> existing.currentStreakDays.coerceAtLeast(1)
                            prevDate.plusDays(1) == today -> existing.currentStreakDays + 1
                            prevDate.isAfter(today) -> existing.currentStreakDays.coerceAtLeast(1)
                            else -> 1
                        }
                    val newLongest = maxOf(existing?.longestStreakDays ?: 0, newStreak)
                    val updatedDate =
                        if (prevDate != null && prevDate.isAfter(today)) {
                            existing.lastPracticeDate
                        } else {
                            today.toString()
                        }

                    statsDao.upsert(
                        PracticeStatsEntity(
                            id = SUMMARY_STATS_ID,
                            currentStreakDays = newStreak.coerceIn(0, 36_500),
                            longestStreakDays = newLongest.coerceIn(newStreak, 36_500),
                            totalPracticeMinutes = ((existing?.totalPracticeMinutes ?: 0) + validMinutes)
                                .coerceIn(0, 10_000_000),
                            totalSessions = ((existing?.totalSessions ?: 0) + 1).coerceIn(0, 10_000_000),
                            lastPracticeDate = updatedDate,
                            lastTunedNote = existing?.lastTunedNote?.ifBlank { "E2" } ?: "E2",
                            createdAtMs = existing?.createdAtMs ?: now,
                            updatedAtMs = now,
                        ),
                    )
                }
            }
        }
    }

    suspend fun updateLastTunedNote(noteLabel: String) {
        val clean = noteLabel.trim().take(16)
        if (clean.isEmpty()) return
        withContext(Dispatchers.IO) {
            statsMutex.withLock {
                database.withTransaction {
                    val statsDao = database.practiceStatsDao()
                    val existing = statsDao.getStats()
                    val now = System.currentTimeMillis()
                    statsDao.upsert(
                        PracticeStatsEntity(
                            id = SUMMARY_STATS_ID,
                            currentStreakDays = existing?.currentStreakDays ?: 0,
                            longestStreakDays = existing?.longestStreakDays ?: 0,
                            totalPracticeMinutes = existing?.totalPracticeMinutes ?: 0,
                            totalSessions = existing?.totalSessions ?: 0,
                            lastPracticeDate = existing?.lastPracticeDate ?: "",
                            lastTunedNote = clean,
                            createdAtMs = existing?.createdAtMs ?: now,
                            updatedAtMs = now,
                        ),
                    )
                }
            }
        }
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val songList = database.songDao().getAllSongs().map { PracticeEntityMapper.toDomain(it) }
        val tuningList =
            database.customTuningDao().getAllCustomTunings().mapNotNull {
                PracticeEntityMapper.toDomainOrNull(it)
            }
        val currentStats =
            database.practiceStatsDao().getStats()?.let { PracticeEntityMapper.toDomain(it) }
                ?: PracticeStats()
        LocalBackupCodec.encode(songList, tuningList, currentStats)
    }

    suspend fun importBackupJson(json: String): Result<Int> = withContext(Dispatchers.IO) {
        val dir = tracksDir.apply { mkdirs() }
        LocalBackupCodec.decode(json, allowedTracksDir = dir).map { payload ->
            val now = System.currentTimeMillis()
            database.withTransaction {
                val songDao = database.songDao()
                payload.songs.forEach { backupSong ->
                    val existing = songDao.getSongById(backupSong.id)
                    val resolvedPath = resolveRestoredAudioPath(backupSong.audioFilePath, existing?.audioFilePath, dir)
                    songDao.upsert(PracticeEntityMapper.backupToSongEntity(backupSong, resolvedPath, now))
                }

                val tuningDao = database.customTuningDao()
                payload.customTunings.forEach { backupTuning ->
                    tuningDao.upsert(PracticeEntityMapper.backupToTuningEntity(backupTuning, now))
                }

                val existingStats = database.practiceStatsDao().getStats()
                database.practiceStatsDao().upsert(
                    PracticeStatsEntity(
                        id = SUMMARY_STATS_ID,
                        currentStreakDays = payload.stats.currentStreakDays,
                        longestStreakDays = payload.stats.longestStreakDays,
                        totalPracticeMinutes = payload.stats.totalPracticeMinutes,
                        totalSessions = payload.stats.totalSessions,
                        lastPracticeDate = payload.stats.lastPracticeDate,
                        lastTunedNote = payload.stats.lastTunedNote,
                        createdAtMs = existingStats?.createdAtMs ?: now,
                        updatedAtMs = now,
                    ),
                )
            }
            payload.songs.size + payload.customTunings.size
        }
    }

    private companion object {
        const val SUMMARY_STATS_ID = "summary"
    }
}

private fun resolveRestoredAudioPath(backupPath: String, existingPath: String?, dir: File): String = when {
    backupPath.isNotEmpty() &&
        LocalBackupCodec.isPathInsideManagedTracks(backupPath, dir) &&
        File(backupPath).exists() -> backupPath
    !existingPath.isNullOrEmpty() &&
        LocalBackupCodec.isPathInsideManagedTracks(existingPath, dir) &&
        File(existingPath).exists() -> existingPath
    else -> ""
}
