package io.appfactory.fretpulse.data.repository

import io.appfactory.fretpulse.data.local.CustomTuningEntity
import io.appfactory.fretpulse.data.local.PracticeStatsEntity
import io.appfactory.fretpulse.data.local.SongEntity
import io.appfactory.fretpulse.domain.dsp.WaveformMath
import io.appfactory.fretpulse.domain.model.ChordEvent
import io.appfactory.fretpulse.domain.model.FocusMode
import io.appfactory.fretpulse.domain.model.InstrumentKind
import io.appfactory.fretpulse.domain.model.NotePitchMath
import io.appfactory.fretpulse.domain.model.PracticeStats
import io.appfactory.fretpulse.domain.model.SongPracticePreset
import io.appfactory.fretpulse.domain.model.TimeSignature
import io.appfactory.fretpulse.domain.model.TuningPreset
import kotlinx.serialization.encodeToString

internal object PracticeEntityMapper {
    fun toEntity(song: SongPracticePreset): SongEntity = SongEntity(
        id = song.id,
        title = song.title,
        artist = song.artist,
        audioFilePath = song.audioFilePath,
        durationMs = song.durationMs,
        bpm = song.bpm,
        timeSignature = song.timeSignature.label,
        keySignature = song.keySignature,
        capoFret = song.capoFret,
        tuningId = song.tuningId,
        loopStartMs = song.loopStartMs,
        loopEndMs = song.loopEndMs,
        loopBars = song.loopBars,
        speedPercent = song.speedPercent,
        transposeSemitones = song.transposeSemitones,
        focusMode = song.focusMode.name,
        waveformCsv = WaveformMath.peaksToCsv(song.waveformPeaks),
        chordChartJson = LocalBackupCodec.json.encodeToString(song.chords),
        notes = song.notes,
        isDemoSeed = song.isDemoSeed,
        createdAtMs = song.createdAtMs,
        updatedAtMs = song.updatedAtMs,
    )

    fun toDomain(entity: SongEntity): SongPracticePreset = SongPracticePreset(
        id = entity.id,
        title = entity.title,
        artist = entity.artist,
        audioFilePath = entity.audioFilePath,
        durationMs = entity.durationMs,
        bpm = entity.bpm,
        timeSignature = TimeSignature.fromLabel(entity.timeSignature),
        keySignature = entity.keySignature,
        capoFret = entity.capoFret,
        tuningId = entity.tuningId,
        loopStartMs = entity.loopStartMs,
        loopEndMs = entity.loopEndMs,
        loopBars = entity.loopBars,
        speedPercent = entity.speedPercent,
        transposeSemitones = entity.transposeSemitones,
        focusMode = FocusMode.fromName(entity.focusMode),
        waveformPeaks = WaveformMath.csvToPeaks(entity.waveformCsv),
        chords =
        runCatching {
            LocalBackupCodec.json.decodeFromString<List<ChordEvent>>(entity.chordChartJson)
        }.getOrDefault(emptyList()),
        notes = entity.notes,
        isDemoSeed = entity.isDemoSeed,
        createdAtMs = entity.createdAtMs,
        updatedAtMs = entity.updatedAtMs,
    )

    fun toDomainOrNull(entity: CustomTuningEntity): TuningPreset? {
        val targets = NotePitchMath.parseNotesCsv(entity.notesCsv)
        if (targets.isEmpty()) return null
        val kind =
            InstrumentKind.entries.firstOrNull {
                it.name.equals(entity.instrument, ignoreCase = true)
            } ?: InstrumentKind.CUSTOM
        return TuningPreset(
            id = entity.id,
            name = entity.name,
            instrument = kind,
            strings = targets,
            isChromatic = false,
            isCustom = true,
        )
    }

    fun toDomain(entity: PracticeStatsEntity): PracticeStats = PracticeStats(
        currentStreakDays = entity.currentStreakDays,
        longestStreakDays = entity.longestStreakDays,
        totalPracticeMinutes = entity.totalPracticeMinutes,
        totalSessions = entity.totalSessions,
        lastPracticeDate = entity.lastPracticeDate,
        lastTunedNote = entity.lastTunedNote,
    )

    fun backupToSongEntity(backup: BackupSong, resolvedAudioPath: String, fallbackTimeMs: Long): SongEntity =
        SongEntity(
            id = backup.id,
            title = backup.title,
            artist = backup.artist,
            audioFilePath = resolvedAudioPath,
            durationMs = backup.durationMs,
            bpm = backup.bpm,
            timeSignature = backup.timeSignature,
            keySignature = backup.keySignature,
            capoFret = backup.capoFret,
            tuningId = backup.tuningId,
            loopStartMs = backup.loopStartMs,
            loopEndMs = backup.loopEndMs,
            loopBars = backup.loopBars,
            speedPercent = backup.speedPercent,
            transposeSemitones = backup.transposeSemitones,
            focusMode = backup.focusMode,
            waveformCsv = WaveformMath.peaksToCsv(backup.waveformPeaks),
            chordChartJson = LocalBackupCodec.json.encodeToString(backup.chords),
            notes = backup.notes,
            isDemoSeed = backup.isDemoSeed,
            createdAtMs = if (backup.createdAtMs > 0L) backup.createdAtMs else fallbackTimeMs,
            updatedAtMs = if (backup.updatedAtMs > 0L) backup.updatedAtMs else fallbackTimeMs,
        )

    fun backupToTuningEntity(backup: BackupTuning, fallbackTimeMs: Long): CustomTuningEntity {
        val targets = NotePitchMath.parseNotesCsv(backup.notesCsv)
        return CustomTuningEntity(
            id = backup.id,
            name = backup.name,
            instrument = backup.instrument,
            stringCount = targets.size.coerceIn(4, 12),
            notesCsv = backup.notesCsv,
            referenceA4Hz = backup.referenceA4Hz.coerceIn(415f, 466f),
            createdAtMs = if (backup.createdAtMs > 0L) backup.createdAtMs else fallbackTimeMs,
            updatedAtMs = if (backup.updatedAtMs > 0L) backup.updatedAtMs else fallbackTimeMs,
        )
    }
}
