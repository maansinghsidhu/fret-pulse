package io.appfactory.fretpulse.data.repository

import io.appfactory.fretpulse.domain.dsp.WaveformMath
import io.appfactory.fretpulse.domain.model.BuiltInTunings
import io.appfactory.fretpulse.domain.model.ChordEvent
import io.appfactory.fretpulse.domain.model.FocusMode
import io.appfactory.fretpulse.domain.model.InstrumentKind
import io.appfactory.fretpulse.domain.model.NotePitchMath
import io.appfactory.fretpulse.domain.model.PracticeStats
import io.appfactory.fretpulse.domain.model.SongPracticePreset
import io.appfactory.fretpulse.domain.model.TimeSignature
import io.appfactory.fretpulse.domain.model.TuningPreset
import io.appfactory.fretpulse.platform.TenantConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class BackupSong(
    val id: String,
    val title: String,
    val artist: String = "",
    val audioFilePath: String = "",
    val durationMs: Long = 0L,
    val bpm: Int = 100,
    val timeSignature: String = TimeSignature.FOUR_FOUR.label,
    val keySignature: String = "",
    val capoFret: Int = 0,
    val tuningId: String = "guitar_standard",
    val loopStartMs: Long = 0L,
    val loopEndMs: Long = 0L,
    val loopBars: Int = 4,
    val speedPercent: Int = 100,
    val transposeSemitones: Int = 0,
    val focusMode: String = FocusMode.FULL_MIX.name,
    val waveformPeaks: List<Float> = emptyList(),
    val chords: List<ChordEvent> = emptyList(),
    val notes: String = "",
    val isDemoSeed: Boolean = false,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
)

@Serializable
data class BackupTuning(
    val id: String,
    val name: String,
    val instrument: String = InstrumentKind.CUSTOM.name,
    val notesCsv: String,
    val referenceA4Hz: Float = 440f,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
)

@Serializable
data class BackupStats(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val totalPracticeMinutes: Int = 0,
    val totalSessions: Int = 0,
    val lastPracticeDate: String = "",
    val lastTunedNote: String = "E2",
)

@Serializable
data class FretPulseBackupPayload(
    val schemaVersion: Int = 1,
    val tenantId: String = TenantConfig.APP_TENANT_ID,
    val exportedAtMs: Long,
    val songs: List<BackupSong>,
    val customTunings: List<BackupTuning>,
    val stats: BackupStats,
)

object LocalBackupCodec {
    private const val MAX_BACKUP_JSON_CHARS = 1_048_576
    private const val MAX_BACKUP_SONGS = 500
    private const val MAX_BACKUP_CUSTOM_TUNINGS = 200
    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val BUILT_IN_TUNING_IDS = BuiltInTunings.allBuiltIn.map { it.id }.toSet()

    val json: Json =
        Json {
            ignoreUnknownKeys = true
            prettyPrint = true
            encodeDefaults = true
        }

    fun isPathInsideManagedTracks(path: String, tracksDir: File): Boolean {
        val clean = path.trim()
        if (clean.isEmpty() || hasPathTraversal(clean)) return false
        return runCatching {
            val canonicalRoot = tracksDir.canonicalPath
            val rootPrefix =
                if (canonicalRoot.endsWith(File.separator)) {
                    canonicalRoot
                } else {
                    canonicalRoot + File.separator
                }
            File(clean).canonicalPath.startsWith(rootPrefix)
        }.getOrDefault(false)
    }

    fun encode(payload: FretPulseBackupPayload): String = json.encodeToString(payload)

    fun encode(
        songs: List<SongPracticePreset>,
        customTunings: List<TuningPreset>,
        stats: PracticeStats,
        exportedAtMs: Long = System.currentTimeMillis(),
    ): String {
        val payload =
            FretPulseBackupPayload(
                schemaVersion = 1,
                tenantId = TenantConfig.APP_TENANT_ID,
                exportedAtMs = exportedAtMs,
                songs = songs.map { it.toBackupSong() },
                customTunings = customTunings.map { it.toBackupTuning(exportedAtMs) },
                stats = stats.toBackupStats(),
            )
        return encode(payload)
    }

    fun decode(jsonText: String, allowedTracksDir: File? = null): Result<FretPulseBackupPayload> = runCatching {
        require(jsonText.isNotBlank()) { "Backup JSON is empty." }
        require(jsonText.length <= MAX_BACKUP_JSON_CHARS) {
            "Backup JSON exceeds maximum allowed size ($MAX_BACKUP_JSON_CHARS chars)."
        }
        val parsed = json.decodeFromString<FretPulseBackupPayload>(jsonText)
        require(parsed.tenantId == TenantConfig.APP_TENANT_ID) {
            "Unexpected tenantId '${parsed.tenantId}' (expected '${TenantConfig.APP_TENANT_ID}')."
        }
        require(parsed.schemaVersion in 1..100) {
            "Unsupported schemaVersion ${parsed.schemaVersion}."
        }
        require(parsed.songs.size <= MAX_BACKUP_SONGS) {
            "Backup contains too many songs (${parsed.songs.size} > $MAX_BACKUP_SONGS)."
        }
        require(parsed.customTunings.size <= MAX_BACKUP_CUSTOM_TUNINGS) {
            "Backup contains too many custom tunings (${parsed.customTunings.size} > $MAX_BACKUP_CUSTOM_TUNINGS)."
        }
        val now = System.currentTimeMillis()
        val sanitizedSongs = parsed.songs.mapNotNull { sanitizeSong(it, now, allowedTracksDir) }
        val sanitizedTunings = parsed.customTunings.mapNotNull { sanitizeTuning(it, now) }
        val sanitizedStats = sanitizeStats(parsed.stats)
        parsed.copy(
            exportedAtMs = parsed.exportedAtMs.coerceAtLeast(0L),
            songs = sanitizedSongs,
            customTunings = sanitizedTunings,
            stats = sanitizedStats,
        )
    }

    private fun sanitizeSong(song: BackupSong, fallbackTimeMs: Long, allowedTracksDir: File?): BackupSong? {
        val id = song.id.trim().take(128)
        if (id.isEmpty()) return null
        val audioPath = song.audioFilePath.trim().take(512)
        if (audioPath.isNotEmpty()) {
            require(!hasPathTraversal(audioPath)) {
                "Invalid audioFilePath traversal detected for song '$id'."
            }
            if (allowedTracksDir != null) {
                require(isPathInsideManagedTracks(audioPath, allowedTracksDir)) {
                    "audioFilePath for song '$id' must be inside managed tracks directory."
                }
            }
        }
        val duration = song.durationMs.coerceAtLeast(0L)
        val loopStart = song.loopStartMs.coerceIn(0L, duration.coerceAtLeast(song.loopStartMs.coerceAtLeast(0L)))
        val loopEnd =
            if (duration > 0L) {
                song.loopEndMs.coerceIn(loopStart, duration)
            } else {
                song.loopEndMs.coerceAtLeast(loopStart)
            }
        val createdAt = if (song.createdAtMs > 0L) song.createdAtMs else fallbackTimeMs
        val updatedAt = if (song.updatedAtMs > 0L) song.updatedAtMs else createdAt
        return BackupSong(
            id = id,
            title = song.title.trim().take(120).ifEmpty { "Untitled Track" },
            artist = song.artist.trim().take(120),
            audioFilePath = audioPath,
            durationMs = duration,
            bpm = song.bpm.coerceIn(20, 320),
            timeSignature = TimeSignature.fromLabel(song.timeSignature.trim()).label,
            keySignature = song.keySignature.trim().take(12),
            capoFret = song.capoFret.coerceIn(0, 12),
            tuningId = song.tuningId.trim().take(128).ifEmpty { "guitar_standard" },
            loopStartMs = loopStart,
            loopEndMs = loopEnd,
            loopBars = song.loopBars.coerceIn(1, 64),
            speedPercent = song.speedPercent.coerceIn(25, 200),
            transposeSemitones = song.transposeSemitones.coerceIn(-12, 12),
            focusMode = FocusMode.fromName(song.focusMode.trim()).name,
            waveformPeaks =
            song.waveformPeaks
                .take(WaveformMath.WAVEFORM_BUCKETS * 2)
                .map { if (it.isFinite()) it.coerceIn(0.03f, 1f) else 0.05f },
            chords =
            song.chords.take(512).map { c ->
                val normRoot = ((c.rootPitchClass % 12) + 12) % 12
                c.copy(
                    rootPitchClass = normRoot,
                    startMs = c.startMs.coerceAtLeast(0L),
                    endMs = c.endMs.coerceAtLeast(c.startMs),
                    confidence = if (c.confidence.isFinite()) c.confidence.coerceIn(0f, 1f) else 0f,
                )
            },
            notes = song.notes.take(2000),
            isDemoSeed = song.isDemoSeed,
            createdAtMs = createdAt,
            updatedAtMs = updatedAt,
        )
    }

    private fun sanitizeTuning(tuning: BackupTuning, fallbackTimeMs: Long): BackupTuning? {
        val id = tuning.id.trim().take(128)
        if (id.isEmpty()) return null
        require(id !in BUILT_IN_TUNING_IDS) {
            "Custom tuning id '$id' collides with a built-in tuning."
        }
        val targets = NotePitchMath.parseNotesCsv(tuning.notesCsv)
        val normalizedCsv = targets.joinToString(",") { it.label }
        val isValid = targets.size in 4..12 && normalizedCsv.length in 7..64
        return if (!isValid) {
            null
        } else {
            val instrument =
                InstrumentKind.entries.firstOrNull {
                    it.name.equals(tuning.instrument.trim(), ignoreCase = true) ||
                        it.firestoreKey.equals(tuning.instrument.trim(), ignoreCase = true)
                } ?: InstrumentKind.CUSTOM
            val createdAt = if (tuning.createdAtMs > 0L) tuning.createdAtMs else fallbackTimeMs
            val updatedAt = if (tuning.updatedAtMs > 0L) tuning.updatedAtMs else createdAt
            BackupTuning(
                id = id,
                name = tuning.name.trim().take(80).ifEmpty { "Custom Tuning" },
                instrument = instrument.name,
                notesCsv = normalizedCsv,
                referenceA4Hz = tuning.referenceA4Hz.coerceIn(415f, 466f),
                createdAtMs = createdAt,
                updatedAtMs = updatedAt,
            )
        }
    }

    private fun sanitizeStats(stats: BackupStats): BackupStats {
        val currentStreak = stats.currentStreakDays.coerceIn(0, 36_500)
        val longestStreak = stats.longestStreakDays.coerceIn(currentStreak, 36_500)
        val lastDate = stats.lastPracticeDate.trim().takeIf { ISO_DATE_REGEX.matches(it) } ?: ""
        return BackupStats(
            currentStreakDays = currentStreak,
            longestStreakDays = longestStreak,
            totalPracticeMinutes = stats.totalPracticeMinutes.coerceIn(0, 10_000_000),
            totalSessions = stats.totalSessions.coerceIn(0, 10_000_000),
            lastPracticeDate = lastDate,
            lastTunedNote = stats.lastTunedNote.trim().take(16).ifEmpty { "E2" },
        )
    }

    private fun SongPracticePreset.toBackupSong(): BackupSong = BackupSong(
        id = id,
        title = title,
        artist = artist,
        audioFilePath = audioFilePath,
        durationMs = durationMs,
        bpm = bpm,
        timeSignature = timeSignature.label,
        keySignature = keySignature,
        capoFret = capoFret,
        tuningId = tuningId,
        loopStartMs = loopStartMs,
        loopEndMs = loopEndMs,
        loopBars = loopBars,
        speedPercent = speedPercent,
        transposeSemitones = transposeSemitones,
        focusMode = focusMode.name,
        waveformPeaks = waveformPeaks,
        chords = chords,
        notes = notes,
        isDemoSeed = isDemoSeed,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs,
    )

    private fun TuningPreset.toBackupTuning(nowMs: Long): BackupTuning = BackupTuning(
        id = id,
        name = name,
        instrument = instrument.name,
        notesCsv = notesCsv,
        referenceA4Hz = 440f,
        createdAtMs = nowMs,
        updatedAtMs = nowMs,
    )

    private fun PracticeStats.toBackupStats(): BackupStats = BackupStats(
        currentStreakDays = currentStreakDays,
        longestStreakDays = longestStreakDays,
        totalPracticeMinutes = totalPracticeMinutes,
        totalSessions = totalSessions,
        lastPracticeDate = lastPracticeDate,
        lastTunedNote = lastTunedNote,
    )
}

private fun hasPathTraversal(path: String): Boolean {
    if (path.contains('\u0000')) return true
    val segments = path.replace('\\', '/').split('/')
    return segments.any { it == ".." }
}
