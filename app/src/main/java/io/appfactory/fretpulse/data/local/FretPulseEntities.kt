package io.appfactory.fretpulse.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val audioFilePath: String,
    val durationMs: Long,
    val bpm: Int,
    val timeSignature: String,
    val keySignature: String,
    val capoFret: Int,
    val tuningId: String,
    val loopStartMs: Long,
    val loopEndMs: Long,
    val loopBars: Int,
    val speedPercent: Int,
    val transposeSemitones: Int,
    val focusMode: String,
    val waveformCsv: String,
    val chordChartJson: String,
    val notes: String,
    val isDemoSeed: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "custom_tunings")
data class CustomTuningEntity(
    @PrimaryKey val id: String,
    val name: String,
    val instrument: String,
    val stringCount: Int,
    val notesCsv: String,
    val referenceA4Hz: Float,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "practice_stats")
data class PracticeStatsEntity(
    @PrimaryKey val id: String = "summary",
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val totalPracticeMinutes: Int,
    val totalSessions: Int,
    val lastPracticeDate: String,
    val lastTunedNote: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)
